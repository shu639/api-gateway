package com.shu.gateway.server;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.regex.Pattern;

import com.shu.gateway.common.RequestIds;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.QueryStringDecoder;

public record RequestContext(
        String traceId,
        String clientIp,
        String method,
        String path,
        String query,
        Instant receivedAt,
        long startNanos,
        int requestBytes) {

    private static final Pattern SAFE_IP = Pattern.compile("^[0-9a-fA-F:.%]{3,64}$");

    public static RequestContext create(ChannelHandlerContext ctx,
                                        FullHttpRequest request,
                                        boolean trustForwardedHeaders) {
        QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
        String remoteAddress = remoteAddress(ctx);
        String clientIp = trustForwardedHeaders
                ? forwardedClientIp(request, remoteAddress)
                : remoteAddress;
        return new RequestContext(
                RequestIds.resolve(request.headers().get("X-Request-Id")),
                clientIp,
                request.method().name(),
                decoder.path(),
                decoder.rawQuery(),
                Instant.now(),
                System.nanoTime(),
                request.content().readableBytes());
    }

    private static String remoteAddress(ChannelHandlerContext ctx) {
        if (ctx.channel().remoteAddress() instanceof InetSocketAddress address
                && address.getAddress() != null) {
            return address.getAddress().getHostAddress();
        }
        return String.valueOf(ctx.channel().remoteAddress());
    }

    private static String forwardedClientIp(FullHttpRequest request, String fallback) {
        String forwardedFor = request.headers().get("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            String first = forwardedFor.split(",")[0].trim();
            if (SAFE_IP.matcher(first).matches()) {
                return first;
            }
        }
        String realIp = request.headers().get("X-Real-IP");
        if (realIp != null && SAFE_IP.matcher(realIp.trim()).matches()) {
            return realIp.trim();
        }
        return fallback;
    }
}
