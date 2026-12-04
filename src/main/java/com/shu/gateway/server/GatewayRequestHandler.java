package com.shu.gateway.server;

import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static io.netty.handler.codec.http.HttpVersion.HTTP_1_1;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

import com.shu.gateway.auth.ApiKeyPrincipal;
import com.shu.gateway.auth.ApiKeyService;
import com.shu.gateway.auth.AuthResult;
import com.shu.gateway.circuitbreaker.CircuitBreaker;
import com.shu.gateway.circuitbreaker.CircuitBreakerRegistry;
import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.common.RequestIds;
import com.shu.gateway.config.GatewayProperties;
import com.shu.gateway.logging.RequestRecorder;
import com.shu.gateway.proxy.HeaderSanitizer;
import com.shu.gateway.proxy.ProxyRequest;
import com.shu.gateway.proxy.ProxyRequestFactory;
import com.shu.gateway.proxy.ProxyResponse;
import com.shu.gateway.proxy.UpstreamClient;
import com.shu.gateway.proxy.UpstreamException;
import com.shu.gateway.ratelimit.RateLimitResult;
import com.shu.gateway.ratelimit.RateLimitService;
import com.shu.gateway.ratelimit.RateLimitUnavailableException;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.router.RouteMatcher;
import com.shu.gateway.router.RouteRegistry;
import com.shu.gateway.router.Upstream;
import com.shu.gateway.router.UpstreamLoadBalancer;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.TooLongFrameException;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Slf4j
@Sharable
@Component
public class GatewayRequestHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final String SERVICE_NAME = "api-gateway";
    private static final String TRACE_ID_KEY = "traceId";

    private final GatewayProperties properties;
    private final RouteRegistry routeRegistry;
    private final RouteMatcher routeMatcher;
    private final UpstreamLoadBalancer loadBalancer;
    private final ProxyRequestFactory proxyRequestFactory;
    private final UpstreamClient upstreamClient;
    private final ApiKeyService apiKeyService;
    private final RateLimitService rateLimitService;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RequestRecorder requestRecorder;
    private final Instant startedAt = Instant.now();

    public GatewayRequestHandler(GatewayProperties properties,
                                 RouteRegistry routeRegistry,
                                 RouteMatcher routeMatcher,
                                 UpstreamLoadBalancer loadBalancer,
                                 ProxyRequestFactory proxyRequestFactory,
                                 UpstreamClient upstreamClient,
                                 ApiKeyService apiKeyService,
                                 RateLimitService rateLimitService,
                                 CircuitBreakerRegistry circuitBreakerRegistry,
                                 RequestRecorder requestRecorder) {
        this.properties = properties;
        this.routeRegistry = routeRegistry;
        this.routeMatcher = routeMatcher;
        this.loadBalancer = loadBalancer;
        this.proxyRequestFactory = proxyRequestFactory;
        this.upstreamClient = upstreamClient;
        this.apiKeyService = apiKeyService;
        this.rateLimitService = rateLimitService;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.requestRecorder = requestRecorder;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        RequestContext context = RequestContext.create(
                ctx, request, properties.getProxy().isTrustForwardedHeaders());
        MDC.put(TRACE_ID_KEY, context.traceId());
        try {
            boolean keepAlive = HttpUtil.isKeepAlive(request);

            if (request.headers().contains(HttpHeaderNames.CONTENT_LENGTH)
                    && request.headers().contains(HttpHeaderNames.TRANSFER_ENCODING)) {
                requestRecorder.recordError(context, null, null, ErrorCode.BAD_REQUEST);
                ErrorResponseWriter.write(ctx, ErrorCode.BAD_REQUEST,
                        context.traceId(), keepAlive);
                return;
            }

            if ("/__health".equals(context.path())) {
                writeJson(ctx, request, HttpResponseStatus.OK,
                        new HealthResponse("UP", SERVICE_NAME, startedAt,
                                Duration.between(startedAt, Instant.now()).toSeconds()),
                        context.traceId());
                return;
            }
            if ("/__ready".equals(context.path())) {
                if (!routeRegistry.isLoaded()) {
                    ErrorResponseWriter.write(ctx, ErrorCode.GATEWAY_NOT_READY,
                            context.traceId(), keepAlive);
                    return;
                }
                writeJson(ctx, request, HttpResponseStatus.OK,
                        new ReadyResponse("READY"), context.traceId());
                return;
            }

            Optional<RouteDefinition> matched = routeMatcher.match(
                    context.path(), context.method(), routeRegistry.snapshot());
            if (matched.isEmpty()) {
                requestRecorder.recordError(context, null, null, ErrorCode.ROUTE_NOT_FOUND);
                ErrorResponseWriter.write(ctx, ErrorCode.ROUTE_NOT_FOUND,
                        context.traceId(), keepAlive);
                return;
            }

            RouteDefinition route = matched.get();
            ApiKeyPrincipal principal = null;
            if (route.authRequired()) {
                String plaintextKey = request.headers().get(properties.getAuth().getHeader());
                AuthResult authResult = apiKeyService.authenticate(plaintextKey);
                if (!authResult.authenticated()) {
                    requestRecorder.recordError(context, route, null, authResult.errorCode());
                    ErrorResponseWriter.write(ctx, authResult.errorCode(),
                            context.traceId(), keepAlive);
                    return;
                }
                principal = authResult.principal();
                log.debug("Authenticated API key {} for route {}", principal.id(), route.id());
            }

            RateLimitResult rateLimit;
            try {
                rateLimit = rateLimitService.check(route, principal, context.clientIp());
            } catch (RateLimitUnavailableException e) {
                log.warn("Rate limiter unavailable [{}]: {}", context.traceId(), e.getMessage());
                requestRecorder.recordError(context, route, principal, ErrorCode.GATEWAY_OVERLOADED);
                ErrorResponseWriter.write(ctx, ErrorCode.GATEWAY_OVERLOADED,
                        context.traceId(), keepAlive);
                return;
            }
            if (rateLimit.limited() && !rateLimit.allowed()) {
                requestRecorder.recordError(context, route, principal, ErrorCode.RATE_LIMITED);
                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("X-RateLimit-Limit", String.valueOf(rateLimit.limit()));
                headers.put("X-RateLimit-Remaining", "0");
                headers.put("Retry-After", String.valueOf(
                        Math.max(1, (rateLimit.retryAfterMs() + 999) / 1000)));
                ErrorResponseWriter.write(ctx, ErrorCode.RATE_LIMITED,
                        context.traceId(), keepAlive, headers);
                return;
            }

            CircuitBreaker breaker = circuitBreakerRegistry.get(route);
            CircuitBreaker.AcquireResult breakerPermit = breaker == null
                    ? null
                    : breaker.tryAcquire();
            if (breakerPermit != null && !breakerPermit.allowed()) {
                requestRecorder.recordError(context, route, principal, ErrorCode.CIRCUIT_OPEN);
                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("Retry-After", String.valueOf(
                        Math.max(1, (breakerPermit.retryAfterMs() + 999) / 1000)));
                ErrorResponseWriter.write(ctx, ErrorCode.CIRCUIT_OPEN,
                        context.traceId(), keepAlive, headers);
                return;
            }

            Optional<Upstream> selected = loadBalancer.select(route);
            if (selected.isEmpty()) {
                recordOutcome(breaker, false);
                requestRecorder.recordError(context, route, principal, ErrorCode.UPSTREAM_ERROR);
                ErrorResponseWriter.write(ctx, ErrorCode.UPSTREAM_ERROR,
                        context.traceId(), keepAlive);
                return;
            }

            ProxyRequest proxyRequest = proxyRequestFactory.create(
                    context, request, route, selected.get());
            boolean retryAllowed = properties.getProxy().isRetryEnabled()
                    && route.retryCount() > 0
                    && isIdempotent(context.method());

            forwardWithRetry(ctx, context, route, principal, keepAlive,
                    proxyRequest, 1, retryAllowed, rateLimit, breaker);
        } catch (RuntimeException e) {
            log.warn("Gateway request failed [{}]: {}", context.traceId(), e.getMessage());
            ErrorResponseWriter.write(ctx, ErrorCode.INTERNAL_ERROR,
                    context.traceId(), HttpUtil.isKeepAlive(request));
        } finally {
            MDC.remove(TRACE_ID_KEY);
        }
    }

    private void forwardWithRetry(ChannelHandlerContext ctx,
                                  RequestContext context,
                                  RouteDefinition route,
                                  ApiKeyPrincipal principal,
                                  boolean keepAlive,
                                  ProxyRequest currentRequest,
                                  int attempt,
                                  boolean retryAllowed,
                                  RateLimitResult rateLimit,
                                  CircuitBreaker breaker) {
        upstreamClient.forward(currentRequest).whenComplete((response, error) -> {
            if (error == null) {
                writeProxyResponse(ctx, context, route, principal,
                        response, keepAlive, rateLimit, breaker);
                return;
            }

            Throwable cause = unwrap(error);
            if (retryAllowed
                    && attempt <= route.retryCount()
                    && cause instanceof UpstreamException upstreamException
                    && upstreamException.isRetryable()) {
                Optional<Upstream> next = loadBalancer.select(route);
                if (next.isPresent()) {
                    ProxyRequest retryRequest = proxyRequestFactory.withUpstream(
                            currentRequest, route, next.get(), context);
                    log.debug("Retrying upstream request [{}] attempt {}",
                            context.traceId(), attempt + 1);
                    forwardWithRetry(ctx, context, route, principal, keepAlive,
                            retryRequest, attempt + 1, true, rateLimit, breaker);
                    return;
                }
            }

            handleProxyError(ctx, context, route, principal, cause, keepAlive, breaker);
        });
    }

    private static boolean isIdempotent(String method) {
        return "GET".equalsIgnoreCase(method)
                || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method);
    }

    private static void recordOutcome(CircuitBreaker breaker, boolean success) {
        if (breaker == null) {
            return;
        }
        if (success) {
            breaker.onSuccess();
        } else {
            breaker.onFailure();
        }
    }

    private void handleProxyError(ChannelHandlerContext ctx,
                                  RequestContext context,
                                  RouteDefinition route,
                                  ApiKeyPrincipal principal,
                                  Throwable error,
                                  boolean keepAlive,
                                  CircuitBreaker breaker) {
        recordOutcome(breaker, false);
        Throwable cause = unwrap(error);
        ErrorCode errorCode = cause instanceof UpstreamException upstreamException
                ? upstreamException.getErrorCode()
                : ErrorCode.UPSTREAM_ERROR;
        requestRecorder.recordError(context, route, principal, errorCode);
        if (cause instanceof UpstreamException) {
            ErrorResponseWriter.write(ctx, errorCode, context.traceId(), keepAlive);
            return;
        }
        log.warn("Upstream request failed [{}]: {}", context.traceId(), cause.getMessage());
        ErrorResponseWriter.write(ctx, errorCode, context.traceId(), keepAlive);
    }

    private void writeProxyResponse(ChannelHandlerContext ctx,
                                    RequestContext context,
                                    RouteDefinition route,
                                    ApiKeyPrincipal principal,
                                    ProxyResponse response,
                                    boolean keepAlive,
                                    RateLimitResult rateLimit,
                                    CircuitBreaker breaker) {
        int status = response.status();
        recordOutcome(breaker, status < 500);
        int upstreamBytes = response.body().length;
        requestRecorder.record(context, route, principal,
                status, status, upstreamBytes, null);
        if (!ctx.channel().isActive()) {
            return;
        }

        byte[] body = response.body();
        boolean headRequest = "HEAD".equalsIgnoreCase(context.method());
        boolean bodyForbidden = headRequest || status == 204 || status == 304;
        if (bodyForbidden) {
            body = new byte[0];
        }

        FullHttpResponse nettyResponse = new DefaultFullHttpResponse(
                HTTP_1_1,
                HttpResponseStatus.valueOf(status),
                Unpooled.wrappedBuffer(body));
        HeaderSanitizer.sanitizeResponseHeaders(response.headers())
                .forEach((name, values) ->
                        values.forEach(value -> nettyResponse.headers().add(name, value)));
        if (status == 204 || status == 304) {
            nettyResponse.headers().remove(CONTENT_LENGTH);
        } else if (headRequest) {
            nettyResponse.headers().set(CONTENT_LENGTH, upstreamBytes);
        } else {
            nettyResponse.headers().set(CONTENT_LENGTH, body.length);
        }
        nettyResponse.headers().set("X-Request-Id", context.traceId());
        nettyResponse.headers().set("X-Gateway-Route",
                route.id() == null ? "-" : route.id().toString());
        if (rateLimit.limited()) {
            nettyResponse.headers().set("X-RateLimit-Limit",
                    String.valueOf(rateLimit.limit()));
            nettyResponse.headers().set("X-RateLimit-Remaining",
                    String.valueOf(rateLimit.remaining()));
        }

        HttpUtil.setKeepAlive(nettyResponse, keepAlive);
        ChannelFuture future = ctx.writeAndFlush(nettyResponse);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    private static Throwable unwrap(Throwable error) {
        Throwable current = error;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static void writeJson(ChannelHandlerContext ctx,
                                  FullHttpRequest request,
                                  HttpResponseStatus status,
                                  Object body,
                                  String traceId) {
        byte[] bytes = JsonUtils.toBytes(body);
        FullHttpResponse response = new DefaultFullHttpResponse(
                HTTP_1_1, status, Unpooled.wrappedBuffer(bytes));
        response.headers().set(CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().setInt(CONTENT_LENGTH, bytes.length);
        response.headers().set("X-Gateway", SERVICE_NAME);
        response.headers().set("X-Request-Id", traceId);

        boolean keepAlive = HttpUtil.isKeepAlive(request);
        HttpUtil.setKeepAlive(response, keepAlive);
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) throws Exception {
        if (event instanceof IdleStateEvent) {
            log.debug("Closing idle gateway connection {}", ctx.channel().remoteAddress());
            ctx.close();
            return;
        }
        super.userEventTriggered(ctx, event);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        String traceId = RequestIds.generate();
        if (cause instanceof TooLongFrameException) {
            ErrorResponseWriter.write(ctx, ErrorCode.REQUEST_TOO_LARGE, traceId, false);
            return;
        }
        log.warn("Gateway connection error [{}]: {}", traceId, cause.getMessage());
        if (ctx.channel().isActive()) {
            ErrorResponseWriter.write(ctx, ErrorCode.INTERNAL_ERROR, traceId, false);
        } else {
            ctx.close();
        }
    }

    public record HealthResponse(
            String status,
            String service,
            Instant startedAt,
            long uptimeSeconds) {
    }

    public record ReadyResponse(String status) {
    }
}
