package com.shu.gateway.server;

import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static io.netty.handler.codec.http.HttpVersion.HTTP_1_1;

import java.time.Duration;
import java.time.Instant;

import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.common.RequestIds;
import com.shu.gateway.config.GatewayProperties;
import com.shu.gateway.router.RouteRegistry;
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
    private final Instant startedAt = Instant.now();

    public GatewayRequestHandler(GatewayProperties properties, RouteRegistry routeRegistry) {
        this.properties = properties;
        this.routeRegistry = routeRegistry;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        RequestContext context = RequestContext.create(
                ctx, request, properties.getProxy().isTrustForwardedHeaders());
        MDC.put(TRACE_ID_KEY, context.traceId());
        try {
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
                            context.traceId(), HttpUtil.isKeepAlive(request));
                    return;
                }
                writeJson(ctx, request, HttpResponseStatus.OK,
                        new ReadyResponse("READY"), context.traceId());
                return;
            }

            ErrorResponseWriter.write(ctx, ErrorCode.ROUTE_NOT_FOUND,
                    context.traceId(), HttpUtil.isKeepAlive(request));
        } finally {
            MDC.remove(TRACE_ID_KEY);
        }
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
