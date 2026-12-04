package com.shu.gateway.server;

import static io.netty.handler.codec.http.HttpHeaderNames.CONNECTION;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static io.netty.handler.codec.http.HttpVersion.HTTP_1_1;

import java.time.Instant;
import java.util.Map;

import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.common.ErrorResponse;
import com.shu.gateway.common.JsonUtils;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpResponseStatus;

public final class ErrorResponseWriter {

    private ErrorResponseWriter() {
    }

    public static ChannelFuture write(ChannelHandlerContext ctx,
                                      ErrorCode errorCode,
                                      String traceId,
                                      boolean keepAlive) {
        return write(ctx, errorCode, traceId, keepAlive, Map.of());
    }

    public static ChannelFuture write(ChannelHandlerContext ctx,
                                      ErrorCode errorCode,
                                      String traceId,
                                      boolean keepAlive,
                                      Map<String, String> extraHeaders) {
        ErrorResponse payload = new ErrorResponse(
                errorCode.name(), errorCode.getMessage(), traceId, Instant.now());
        byte[] body = JsonUtils.toBytes(payload);
        FullHttpResponse response = new DefaultFullHttpResponse(
                HTTP_1_1,
                HttpResponseStatus.valueOf(errorCode.getStatus()),
                Unpooled.wrappedBuffer(body));
        response.headers().set(CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().setInt(CONTENT_LENGTH, body.length);
        response.headers().set("X-Gateway", "api-gateway");
        if (traceId != null && !traceId.isBlank()) {
            response.headers().set("X-Request-Id", traceId);
        }
        extraHeaders.forEach(response.headers()::set);
        if (keepAlive) {
            response.headers().set(CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        } else {
            response.headers().set(CONNECTION, HttpHeaderValues.CLOSE);
        }
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
        return future;
    }
}
