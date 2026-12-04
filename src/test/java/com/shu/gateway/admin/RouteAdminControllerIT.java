package com.shu.gateway.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.admin.dto.RouteResponse;
import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.router.RouteMethod;
import com.shu.gateway.router.RouteRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RouteAdminControllerIT {

    private static final String ADMIN_TOKEN = "test-admin-token";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RouteRegistry routeRegistry;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM gateway_upstream");
        jdbcTemplate.update("DELETE FROM gateway_route");
        routeRegistry.refresh(List.of());
    }

    @Test
    void supportsRouteCrudAndRegistryRefresh() {
        RouteRequest createRequest = request("demo", "/demo/**", 3000, 1);

        ResponseEntity<ApiResponse<RouteResponse>> created = exchange(
                HttpMethod.POST, "/admin/api/routes", createRequest);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().code()).isEqualTo("OK");
        RouteResponse route = created.getBody().data();
        assertThat(route.id()).isNotNull();
        assertThat(route.pathPattern()).isEqualTo("/demo/**");
        assertThat(route.upstreams()).hasSize(1);
        assertThat(route.createdAt()).isNotNull();
        assertThat(route.updatedAt()).isNotNull();
        assertThat(routeRegistry.size()).isEqualTo(1);

        RouteRequest updateRequest = request("demo-updated", "/demo/**", 5000, 2);
        ResponseEntity<ApiResponse<RouteResponse>> updated = exchange(
                HttpMethod.PUT, "/admin/api/routes/" + route.id(), updateRequest);

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updated.getBody().data().name()).isEqualTo("demo-updated");
        assertThat(updated.getBody().data().timeoutMs()).isEqualTo(5000);
        assertThat(updated.getBody().data().upstreams().getFirst().weight()).isEqualTo(2);
        assertThat(routeRegistry.size()).isEqualTo(1);

        ResponseEntity<ApiResponse<RouteResponse>> disabled = exchange(
                HttpMethod.PATCH,
                "/admin/api/routes/" + route.id() + "/enabled?enabled=false",
                null);
        assertThat(disabled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(disabled.getBody().data().enabled()).isFalse();

        ResponseEntity<ApiResponse<RouteResponse>> enabled = exchange(
                HttpMethod.PATCH,
                "/admin/api/routes/" + route.id() + "/enabled?enabled=true",
                null);
        assertThat(enabled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(enabled.getBody().data().enabled()).isTrue();

        ResponseEntity<ApiResponse<Void>> deleted = restTemplate.exchange(
                "/admin/api/routes/" + route.id(),
                HttpMethod.DELETE,
                new HttpEntity<>(adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(routeRegistry.size()).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gateway_route", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gateway_upstream", Integer.class)).isZero();
    }

    @Test
    void rejectsDuplicateRouteAndInvalidUpstream() {
        RouteRequest request = request("duplicate", "/duplicate/**", 3000, 1);
        assertThat(exchange(HttpMethod.POST, "/admin/api/routes", request).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<ApiResponse<RouteResponse>> duplicate = exchange(
                HttpMethod.POST, "/admin/api/routes", request);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().code()).isEqualTo("CONFLICT");

        RouteRequest invalid = new RouteRequest(
                "invalid", "/invalid/**", RouteMethod.ALL, null, false,
                3000, 0, 0, 0, false, 20, 10, 50, 10000,
                List.of(new RouteRequest.UpstreamRequest("ftp://example.com", 1, true)),
                true);
        ResponseEntity<ApiResponse<RouteResponse>> rejected = exchange(
                HttpMethod.POST, "/admin/api/routes", invalid);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rejected.getBody().code()).isEqualTo("BAD_REQUEST");
    }

    private ResponseEntity<ApiResponse<RouteResponse>> exchange(
            HttpMethod method, String url, Object body) {
        return restTemplate.exchange(
                url,
                method,
                new HttpEntity<>(body, adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
    }

    private static HttpHeaders adminHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Admin-Token", ADMIN_TOKEN);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private static RouteRequest request(String name, String path, int timeoutMs, int weight) {
        return new RouteRequest(
                name,
                path,
                RouteMethod.ALL,
                path.substring(0, path.indexOf("/**")),
                false,
                timeoutMs,
                0,
                0,
                0,
                false,
                20,
                10,
                50,
                10000,
                List.of(new RouteRequest.UpstreamRequest(
                        "http://127.0.0.1:8081/demo", weight, true)),
                true);
    }
}
