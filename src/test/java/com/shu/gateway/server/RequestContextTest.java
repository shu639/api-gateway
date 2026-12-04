package com.shu.gateway.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.InetSocketAddress;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RequestContextTest {

    private ChannelHandlerContext ctx;

    @BeforeEach
    void setUp() {
        Channel channel = mock(Channel.class);
        when(channel.remoteAddress()).thenReturn(new InetSocketAddress("127.0.0.1", 12345));
        ctx = mock(ChannelHandlerContext.class);
        when(ctx.channel()).thenReturn(channel);
    }

    @Test
    void buildsContextFromRequest() {
        FullHttpRequest request = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1, HttpMethod.GET, "/api/users?page=1");
        request.headers().set("X-Request-Id", "trace-12345678");

        RequestContext context = RequestContext.create(ctx, request, false);

        assertThat(context.traceId()).isEqualTo("trace-12345678");
        assertThat(context.method()).isEqualTo("GET");
        assertThat(context.path()).isEqualTo("/api/users");
        assertThat(context.query()).isEqualTo("page=1");
        assertThat(context.clientIp()).isEqualTo("127.0.0.1");
        request.release();
    }

    @Test
    void ignoresForwardedHeadersWhenTrustIsDisabled() {
        FullHttpRequest request = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1, HttpMethod.GET, "/api/users");
        request.headers().set("X-Forwarded-For", "203.0.113.9, 10.0.0.1");

        RequestContext context = RequestContext.create(ctx, request, false);

        assertThat(context.clientIp()).isEqualTo("127.0.0.1");
        request.release();
    }

    @Test
    void usesFirstForwardedAddressWhenTrusted() {
        FullHttpRequest request = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1, HttpMethod.GET, "/api/users");
        request.headers().set("X-Forwarded-For", "203.0.113.9, 10.0.0.1");

        RequestContext context = RequestContext.create(ctx, request, true);

        assertThat(context.clientIp()).isEqualTo("203.0.113.9");
        request.release();
    }

    @Test
    void fallsBackWhenForwardedAddressIsUnsafe() {
        FullHttpRequest request = new DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1, HttpMethod.GET, "/api/users");
        request.headers().set("X-Forwarded-For", "not-an-ip<script>");

        RequestContext context = RequestContext.create(ctx, request, true);

        assertThat(context.clientIp()).isEqualTo("127.0.0.1");
        request.release();
    }
}
