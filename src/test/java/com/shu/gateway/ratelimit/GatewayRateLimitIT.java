package com.shu.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.shu.gateway.admin.dto.ApiKeyCreateResponse;
import com.shu.gateway.admin.dto.ApiKeyRequest;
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
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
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
class GatewayRateLimitIT {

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
    private StringRedisTemplate redisTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void cleanState() {
        jdbcTemplate.update("DELETE FROM gateway_upstream");
        jdbcTemplate.update("DELETE FROM gateway_route");
        jdbcTemplate.update("DELETE FROM gateway_api_key");
        routeRegistry.refresh(List.of());
        RedisConnection connection = redisTemplate.getConnectionFactory().getConnection();
        try {
            connection.serverCommands().flushDb();
        } finally {
            connection.close();
        }
    }

    @Test
    void rejectsRequestsAboveRouteLimitAndRecovers() throws Exception {
        createRoute("rate", "/rate/**", "/rate", false, 1, 1);

        HttpResponse<String> first = send("/rate/echo", null);
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(first.headers().firstValue("X-RateLimit-Limit")).contains("1");

        HttpResponse<String> second = send("/rate/echo", null);
        assertThat(second.statusCode()).isEqualTo(429);
        assertThat(second.headers().firstValue("Retry-After")).isPresent();
        assertThat(second.body()).contains("RATE_LIMITED");

        Thread.sleep(1_100);
        HttpResponse<String> third = send("/rate/echo", null);
        assertThat(third.statusCode()).isEqualTo(200);
    }

    @Test
    void appliesKeyLevelOverride() throws Exception {
        createRoute("key-limit", "/key-limit/**", "/key-limit", true, 100, 100);
        ApiKeyCreateResponse key = createKey(new ApiKeyRequest(
                "limited-key", true, null, 2, 2));

        assertThat(send("/key-limit/echo", key.plaintextKey()).statusCode()).isEqualTo(200);
        assertThat(send("/key-limit/echo", key.plaintextKey()).statusCode()).isEqualTo(200);

        HttpResponse<String> third = send("/key-limit/echo", key.plaintextKey());
        assertThat(third.statusCode()).isEqualTo(429);
        assertThat(third.body()).contains("RATE_LIMITED");
    }

    private void createRoute(String name,
                             String path,
                             String stripPrefix,
                             boolean authRequired,
                             int qps,
                             int burst) {
        RouteRequest request = new RouteRequest(
                name,
                path,
                RouteMethod.ALL,
                stripPrefix,
                authRequired,
                3000,
                0,
                qps,
                burst,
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
    }

    private ApiKeyCreateResponse createKey(ApiKeyRequest request) {
        ResponseEntity<ApiResponse<ApiKeyCreateResponse>> response = adminClient.exchange(
                "/admin/api/keys",
                HttpMethod.POST,
                new HttpEntity<>(request, adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().data();
    }

    private HttpResponse<String> send(String path, String apiKey) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + gatewayServer.getPort() + path))
                .timeout(Duration.ofSeconds(5))
                .GET();
        if (apiKey != null) {
            builder.header("X-API-Key", apiKey);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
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
