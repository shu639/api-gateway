package com.shu.gateway.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.admin.dto.RouteResponse;
import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.router.RouteMethod;
import com.shu.gateway.router.RouteRegistry;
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
class GatewayProxyIT {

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
    void forwardsRequestAndSanitizesHeaders() throws Exception {
        RouteResponse route = createRoute(
                "demo-e2e", "/demo/**", "/demo", demoUpstream(), 3000);

        HttpResponse<String> response = send("/demo/echo?x=1",
                "X-API-Key", "must-not-leak",
                "X-Request-Id", "e2e-trace-12345");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("X-Request-Id"))
                .contains("e2e-trace-12345");
        assertThat(response.headers().firstValue("X-Gateway-Route"))
                .contains(route.id().toString());

        JsonNode body = JsonUtils.mapper().readTree(response.body());
        assertThat(body.path("path").asText()).isEqualTo("/demo/echo");
        assertThat(body.path("query").asText()).isEqualTo("x=1");
        JsonNode headers = body.path("headers");
        assertThat(headers.has("x-api-key")).isFalse();
        assertThat(headers.path("x-forwarded-for").asText()).isEqualTo("127.0.0.1");
        assertThat(headers.has("x-forwarded-host")).isTrue();
        assertThat(headers.path("x-request-id").asText()).isEqualTo("e2e-trace-12345");
    }

    @Test
    void returnsNotFoundForUnmatchedRoute() throws Exception {
        HttpResponse<String> response = send("/missing", null, null, null, null);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(JsonUtils.mapper().readTree(response.body()).path("code").asText())
                .isEqualTo("ROUTE_NOT_FOUND");
    }

    @Test
    void mapsSlowUpstreamToGatewayTimeout() throws Exception {
        createRoute("slow-e2e", "/slow/**", "/slow", demoUpstream(), 300);

        HttpResponse<String> response = send("/slow/delay/1500", null, null, null, null);

        assertThat(response.statusCode()).isEqualTo(504);
        assertThat(JsonUtils.mapper().readTree(response.body()).path("code").asText())
                .isEqualTo("UPSTREAM_TIMEOUT");
    }

    @Test
    void mapsConnectionFailureToBadGateway() throws Exception {
        createRoute("dead-e2e", "/dead/**", "/dead",
                "http://127.0.0.1:65500/demo", 1000);

        HttpResponse<String> response = send("/dead/echo", null, null, null, null);

        assertThat(response.statusCode()).isEqualTo(502);
        assertThat(JsonUtils.mapper().readTree(response.body()).path("code").asText())
                .isEqualTo("UPSTREAM_ERROR");
    }

    private RouteResponse createRoute(String name,
                                      String path,
                                      String stripPrefix,
                                      String upstream,
                                      int timeoutMs) {
        RouteRequest request = new RouteRequest(
                name,
                path,
                RouteMethod.ALL,
                stripPrefix,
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
                List.of(new RouteRequest.UpstreamRequest(upstream, 1, true)),
                true);

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Admin-Token", ADMIN_TOKEN);
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<ApiResponse<RouteResponse>> response = adminClient.exchange(
                "/admin/api/routes",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                new ParameterizedTypeReference<>() {
                });

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        return response.getBody().data();
    }

    private HttpResponse<String> send(String path,
                                      String header1,
                                      String value1,
                                      String header2,
                                      String value2) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + gatewayServer.getPort() + path))
                .timeout(Duration.ofSeconds(5))
                .GET();
        if (header1 != null) {
            builder.header(header1, value1);
        }
        if (header2 != null) {
            builder.header(header2, value2);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String demoUpstream() {
        return "http://127.0.0.1:" + adminPort + "/demo";
    }
}
