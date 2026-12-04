package com.shu.gateway.proxy;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.config.GatewayProperties;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelOption;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.codec.http.HttpMethod;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.HttpClientResponse;
import reactor.netty.resources.ConnectionProvider;
@Slf4j
@Component
public class ReactorNettyUpstreamClient implements UpstreamClient {

    private final GatewayProperties properties;
    private final ConnectionProvider connectionProvider;
    private final HttpClient httpClient;

    public ReactorNettyUpstreamClient(GatewayProperties properties) {
        this.properties = properties;
        this.connectionProvider = ConnectionProvider.builder("gateway-upstream")
                .maxConnections(500)
                .pendingAcquireTimeout(Duration.ofSeconds(2))
                .maxIdleTime(Duration.ofSeconds(30))
                .maxLifeTime(Duration.ofMinutes(5))
                .build();
        this.httpClient = HttpClient.create(connectionProvider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS,
                        properties.getProxy().getConnectTimeoutMs())
                .followRedirect(false)
                .compress(false);
    }

    @Override
    public CompletableFuture<ProxyResponse> forward(ProxyRequest request) {
        HttpClient configuredClient = httpClient.headers(headers ->
                request.headers().forEach((name, values) ->
                        values.forEach(value -> headers.add(name, value))));

        HttpClient.RequestSender sender = configuredClient
                .request(HttpMethod.valueOf(request.method()))
                .uri(request.url());

        HttpClient.ResponseReceiver<?> receiver = request.body().length == 0
                ? sender
                : sender.send(Mono.just(Unpooled.wrappedBuffer(request.body())));

        return receiver
                .responseSingle((response, bytes) -> bytes.asByteArray()
                        .map(body -> {
                            if (body.length > properties.getProxy().getMaxResponseBytes()) {
                                throw new UpstreamException(ErrorCode.UPSTREAM_ERROR, false,
                                        new IllegalStateException("Upstream response exceeds size limit"));
                            }
                            return new ProxyResponse(
                                    response.status().code(),
                                    copyHeaders(response),
                                    body);
                        }))
                .timeout(Duration.ofMillis(request.timeoutMs()))
                .onErrorMap(this::mapError)
                .toFuture();
    }

    private Throwable mapError(Throwable throwable) {
        if (throwable instanceof UpstreamException) {
            return throwable;
        }
        if (throwable instanceof TimeoutException) {
            return new UpstreamException(ErrorCode.UPSTREAM_TIMEOUT, false, throwable);
        }
        if (throwable instanceof ConnectTimeoutException
                || throwable instanceof ConnectException
                || throwable instanceof UnknownHostException
                || throwable instanceof NoRouteToHostException) {
            return new UpstreamException(ErrorCode.UPSTREAM_ERROR, true, throwable);
        }
        return new UpstreamException(ErrorCode.UPSTREAM_ERROR, false, throwable);
    }

    private static Map<String, List<String>> copyHeaders(HttpClientResponse response) {
        Map<String, List<String>> headers = new LinkedHashMap<>();
        response.responseHeaders().forEach(entry ->
                headers.computeIfAbsent(entry.getKey(), key -> new ArrayList<>())
                        .add(entry.getValue()));
        return headers;
    }

    @PreDestroy
    public void close() {
        connectionProvider.dispose();
    }
}
