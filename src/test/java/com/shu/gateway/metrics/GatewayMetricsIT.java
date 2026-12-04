package com.shu.gateway.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import com.shu.gateway.admin.dto.MetricsHistoryResponse;
import com.shu.gateway.admin.dto.MetricsOverviewResponse;
import com.shu.gateway.admin.dto.RouteMetricsResponse;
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
class GatewayMetricsIT {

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

    @Autowired
    private MetricsCollector metricsCollector;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void cleanState() {
        jdbcTemplate.update("DELETE FROM gateway_access_log");
        jdbcTemplate.update("DELETE FROM gateway_metrics_minute");
        jdbcTemplate.update("DELETE FROM gateway_upstream");
        jdbcTemplate.update("DELETE FROM gateway_route");
        routeRegistry.refresh(List.of());
        metricsCollector.reset();
    }

    @Test
    void exposesMetricsAndPersistsAccessLogs() throws Exception {
        Long routeId = createRoute();

        send("/metrics/echo?token=secret");
        send("/metrics/echo");
        send("/metrics/status/500");

        awaitAccessLogs(routeId, 3);
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT query_string FROM gateway_access_log "
                        + "WHERE route_id = ? AND request_path = '/metrics/echo' "
                        + "AND query_string = 'token=***' "
                        + "ORDER BY id DESC LIMIT 1",
                routeId);
        assertThat(logRow.get("query_string")).isEqualTo("token=***");

        ResponseEntity<ApiResponse<List<RouteMetricsResponse>>> routes = adminClient.exchange(
                "/admin/api/metrics/routes",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(routes.getStatusCode()).isEqualTo(HttpStatus.OK);
        RouteMetricsResponse routeMetrics = routes.getBody().data().stream()
                .filter(metric -> routeId.equals(metric.routeId()))
                .findFirst()
                .orElseThrow();
        assertThat(routeMetrics.requests()).isEqualTo(3);
        assertThat(routeMetrics.errors()).isEqualTo(1);
        assertThat(routeMetrics.errorRate()).isCloseTo(1.0 / 3.0, within(0.01));
        assertThat(routeMetrics.qps()).isCloseTo(0.3, within(0.05));

        ResponseEntity<ApiResponse<MetricsOverviewResponse>> overview = adminClient.exchange(
                "/admin/api/metrics/overview",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(overview.getBody().data().requests()).isGreaterThanOrEqualTo(3);
        assertThat(overview.getBody().data().activeRoutes()).isGreaterThanOrEqualTo(1);

        jdbcTemplate.update(
                "INSERT INTO gateway_metrics_minute "
                        + "(route_id, minute_start, request_count, error_count, qps, "
                        + "avg_latency_ms, p50_ms, p95_ms, p99_ms) "
                        + "VALUES (0, ?, 10, 1, 0.167, 20, 10, 30, 40)",
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        ResponseEntity<ApiResponse<List<MetricsHistoryResponse>>> history = adminClient.exchange(
                "/admin/api/metrics/history?routeId=0&minutes=60",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(history.getBody().data()).anySatisfy(metric -> {
            assertThat(metric.requestCount()).isEqualTo(10);
            assertThat(metric.errorCount()).isEqualTo(1);
            assertThat(metric.p95Ms()).isEqualTo(30);
        });
    }

    private Long createRoute() {
        RouteRequest request = new RouteRequest(
                "metrics",
                "/metrics/**",
                RouteMethod.ALL,
                "/metrics",
                false,
                3000,
                0,
                0,
                0,
                false,
                20,
                10,
                50,
                10000,
                List.of(new RouteRequest.UpstreamRequest(demoUpstream(), 1, true)),
                true);

        ResponseEntity<String> response = adminClient.exchange(
                "/admin/api/routes",
                HttpMethod.POST,
                new HttpEntity<>(request, adminHeaders()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return routeRegistry.snapshot().stream()
                .filter(route -> "/metrics/**".equals(route.pathPattern()))
                .findFirst()
                .orElseThrow()
                .id();
    }

    private void awaitAccessLogs(Long routeId, int expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (System.nanoTime() < deadline) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM gateway_access_log WHERE route_id = ?",
                    Integer.class, routeId);
            if (count != null && count >= expected) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Timed out waiting for access logs");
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
