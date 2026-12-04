package com.shu.gateway.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.shu.gateway.admin.dto.ApiKeyCreateResponse;
import com.shu.gateway.admin.dto.ApiKeyRequest;
import com.shu.gateway.admin.dto.RouteRequest;
import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.common.JsonUtils;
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
class GatewayAuthIT {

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
    void authenticatesValidKeyAndCachesResult() throws Exception {
        createProtectedRoute();
        ApiKeyCreateResponse key = createKey(
                new ApiKeyRequest("valid", true, null, 0, 0));
        String plaintext = key.plaintextKey();

        HttpResponse<String> missing = send("/secure/echo", null);
        assertThat(missing.statusCode()).isEqualTo(401);
        assertThat(errorCode(missing)).isEqualTo("AUTH_MISSING");

        HttpResponse<String> invalid = send("/secure/echo", "gw_wrong-key");
        assertThat(invalid.statusCode()).isEqualTo(401);
        assertThat(errorCode(invalid)).isEqualTo("AUTH_INVALID");

        HttpResponse<String> valid = send("/secure/echo", plaintext);
        assertThat(valid.statusCode()).isEqualTo(200);
        assertThat(redisTemplate.hasKey(
                "gw:apikey:" + ApiKeyGenerator.hash(plaintext))).isTrue();
    }

    @Test
    void rejectsDisabledAndExpiredKeys() throws Exception {
        createProtectedRoute();
        ApiKeyCreateResponse key = createKey(
                new ApiKeyRequest("disable-me", true, null, 0, 0));

        setEnabled(key.id(), false);
        HttpResponse<String> disabled = send("/secure/echo", key.plaintextKey());
        assertThat(disabled.statusCode()).isEqualTo(403);
        assertThat(errorCode(disabled)).isEqualTo("AUTH_EXPIRED");

        setEnabled(key.id(), true);
        HttpResponse<String> enabled = send("/secure/echo", key.plaintextKey());
        assertThat(enabled.statusCode()).isEqualTo(200);

        ApiKeyCreateResponse expired = createKey(new ApiKeyRequest(
                "expired", true, LocalDateTime.now().minusDays(1), 0, 0));
        HttpResponse<String> expiredResponse = send("/secure/echo", expired.plaintextKey());
        assertThat(expiredResponse.statusCode()).isEqualTo(403);
        assertThat(errorCode(expiredResponse)).isEqualTo("AUTH_EXPIRED");
    }

    @Test
    void rejectsDeletedKey() throws Exception {
        createProtectedRoute();
        ApiKeyCreateResponse key = createKey(
                new ApiKeyRequest("delete-me", true, null, 0, 0));

        adminClient.exchange(
                "/admin/api/keys/" + key.id(),
                HttpMethod.DELETE,
                new HttpEntity<>(adminHeaders()),
                String.class);

        HttpResponse<String> response = send("/secure/echo", key.plaintextKey());
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(errorCode(response)).isEqualTo("AUTH_INVALID");
    }

    private void createProtectedRoute() {
        RouteRequest request = new RouteRequest(
                "secure",
                "/secure/**",
                RouteMethod.ALL,
                "/secure",
                true,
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
    }

    private ApiKeyCreateResponse createKey(ApiKeyRequest request) {
        ResponseEntity<ApiResponse<ApiKeyCreateResponse>> response = adminClient.exchange(
                "/admin/api/keys",
                HttpMethod.POST,
                new HttpEntity<>(request, adminHeaders()),
                new ParameterizedTypeReference<>() {
                });
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        return response.getBody().data();
    }

    private void setEnabled(Long keyId, boolean enabled) {
        adminClient.exchange(
                "/admin/api/keys/" + keyId + "/enabled?enabled=" + enabled,
                HttpMethod.PATCH,
                new HttpEntity<>(adminHeaders()),
                String.class);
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

    private static String errorCode(HttpResponse<String> response) throws Exception {
        JsonNode body = JsonUtils.mapper().readTree(response.body());
        return body.path("code").asText();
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
