package com.shu.gateway.server;

import static io.netty.handler.codec.http.HttpHeaderNames.CONNECTION;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.shu.gateway.common.ErrorCode;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderValues;
import org.junit.jupiter.api.Test;

class ErrorResponseWriterTest {

    @Test
    void writesJsonErrorWithTraceHeader() {
        CtxCapture capture = new CtxCapture();
        EmbeddedChannel channel = new EmbeddedChannel(capture);

        ErrorResponseWriter.write(capture.ctx, ErrorCode.ROUTE_NOT_FOUND,
                "trace-12345678", true);
        channel.runPendingTasks();

        FullHttpResponse response = channel.readOutbound();
        assertThat(response).isNotNull();
        assertThat(response.status().code()).isEqualTo(404);
        assertThat(response.headers().get("X-Request-Id")).isEqualTo("trace-12345678");
        assertThat(response.headers().get(CONTENT_TYPE)).contains("application/json");
        assertThat(response.headers().get(CONNECTION)).isEqualTo(HttpHeaderValues.KEEP_ALIVE.toString());

        String body = response.content().toString(StandardCharsets.UTF_8);
        assertThat(body).contains("\"code\":\"ROUTE_NOT_FOUND\"");
        assertThat(body).contains("\"traceId\":\"trace-12345678\"");

        response.release();
        channel.finishAndReleaseAll();
    }

    @Test
    void closesConnectionWhenKeepAliveIsDisabled() {
        CtxCapture capture = new CtxCapture();
        EmbeddedChannel channel = new EmbeddedChannel(capture);

        ErrorResponseWriter.write(capture.ctx, ErrorCode.RATE_LIMITED,
                "trace-12345678", false);
        channel.runPendingTasks();

        FullHttpResponse response = channel.readOutbound();
        assertThat(response).isNotNull();
        assertThat(response.status().code()).isEqualTo(429);
        assertThat(response.headers().get(CONNECTION)).isEqualTo(HttpHeaderValues.CLOSE.toString());

        response.release();
        channel.finishAndReleaseAll();
    }

    private static final class CtxCapture extends ChannelInboundHandlerAdapter {
        private ChannelHandlerContext ctx;

        @Override
        public void handlerAdded(ChannelHandlerContext ctx) {
            this.ctx = ctx;
        }
    }
}
