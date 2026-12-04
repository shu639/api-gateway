package com.shu.gateway.server;

import java.util.concurrent.TimeUnit;

import com.shu.gateway.config.GatewayProperties;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpServerExpectContinueHandler;
import io.netty.handler.codec.http.HttpServerKeepAliveHandler;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.concurrent.EventExecutorGroup;

public class GatewayChannelInitializer extends ChannelInitializer<SocketChannel> {

    private static final int MAX_INITIAL_LINE_LENGTH = 4096;
    private static final int MAX_HEADER_SIZE = 8192;
    private static final int MAX_CHUNK_SIZE = 8192;

    private final GatewayProperties properties;
    private final EventExecutorGroup businessGroup;
    private final GatewayRequestHandler requestHandler;

    public GatewayChannelInitializer(GatewayProperties properties,
                                     EventExecutorGroup businessGroup,
                                     GatewayRequestHandler requestHandler) {
        this.properties = properties;
        this.businessGroup = businessGroup;
        this.requestHandler = requestHandler;
    }

    @Override
    protected void initChannel(SocketChannel channel) {
        ChannelPipeline pipeline = channel.pipeline();
        pipeline.addLast("idle-timeout", new IdleStateHandler(0, 0,
                properties.getProxy().getIdleTimeoutSeconds(), TimeUnit.SECONDS));
        pipeline.addLast("http-codec", new HttpServerCodec(
                MAX_INITIAL_LINE_LENGTH, MAX_HEADER_SIZE, MAX_CHUNK_SIZE));
        pipeline.addLast("expect-continue", new HttpServerExpectContinueHandler());
        pipeline.addLast("http-aggregator",
                new HttpObjectAggregator(properties.getProxy().getMaxRequestBytes()));
        pipeline.addLast("keep-alive", new HttpServerKeepAliveHandler());
        pipeline.addLast(businessGroup, "gateway-handler", requestHandler);
    }
}
