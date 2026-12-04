package com.shu.gateway.circuitbreaker;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.shu.gateway.admin.dto.CircuitBreakerResponse;
import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.router.RouteMethod;
import com.shu.gateway.router.RouteRegistry;
import com.shu.gateway.server.NettyGatewayServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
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
class GatewayCircuitBreakerIT {

    private static final String ADMIN_TOKEN = "test-admin-token";

    @LocalServerPort
    private int adminPort;

    @Autowired
    private TestRestTemplate adminClient;

    @Autowired
    private NettyGatewayServer gatewayServer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RouteRegistry routeRegistry;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM gateway_upstream");
        jdbcTemplate.update("DELETE FROM gateway_route");
        routeRegistry.refresh(List.of());
    }

    @Test
    void opensOnFailuresRecoversOnHalfOpenSuccessAndCanBeReset() throws Exception {
        Long routeId = createRoute();

        assertThat(send("/cb/status/500").statusCode()).isEqualTo(500);

        HttpResponse<String> open = send("/cb/echo");
        assertThat(open.statusCode()).isEqualTo(503);
        assertThat(open.headers().firstValue("Retry-After")).isPresent();
        assertThat(open.body()).contains("CIRCUIT_OPEN");

        CircuitBreakerResponse state = breakerState(routeId);
        assertThat(state.state()).isEqualTo("OPEN");
        assertThat(state.failures()).isEqualTo(1);

        Thread.sleep(700);
        assertThat(send("/cb/echo").statusCode()).isEqualTo(200);

        assertThat(send("/cb/status/500").statusCode()).isEqualTo(500);
        assertThat(breakerState(routeId).state()).isEqualTo("OPEN");

        reset(routeId);
        assertThat(breakerState(routeId).state()).isEqualTo("CLOSED");
        assertThat(send("/cb/status/500").statusCode()).isEqualTo(500);
    }

    private Long createRoute() {
        RouteRequest request = new RouteRequest(
                "cb",
                "/cb/**",
                RouteMethod.ALL,
                "/cb",
                false,
                3000,
                0,
                0,
                0,
                true,
                5,
                1,
                50,
                500,
                List.of(new RouteRequest.UpstreamRequest(demoUpstream(), 1, true)),
                true);

        ResponseEntity<String> response = adminClient.exchange(
                "/admin/api/routes",
                HttpMethod.POST,
                new HttpEntity<>(request, adminHeaders()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return routeRegistry.snapshot().stream()
                .filter(route -> "/cb/**".equals(route.pathPattern()))
                .findFirst()
                .orElseThrow()
                .id();
    }

    private CircuitBreakerResponse breakerState(Long routeId) {
        ResponseEntity<ApiResponse<List<CircuitBreakerResponse>>> response = adminClient.exchange(
                "/admin/api/breakers",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody().data().stream()
                .filter(breaker -> routeId.equals(breaker.routeId()))
                .findFirst()
                .orElseThrow();
    }

    private void reset(Long routeId) {
        adminClient.exchange(
                "/admin/api/breakers/" + routeId + "/reset",
                HttpMethod.POST,
                new HttpEntity<>(adminHeaders()),
                String.class);
    }

    private HttpResponse<String> send(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + gatewayServer.getPort() + path))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpHeaders adminHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Admin-Token", ADMIN_TOKEN);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private String demoUpstream() {
        return "http://127.0.0.1:" + adminPort + "/demo";
    }
}
