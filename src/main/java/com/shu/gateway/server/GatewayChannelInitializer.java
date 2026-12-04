package com.shu.gateway.server;

import com.shu.gateway.config.GatewayProperties;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.util.concurrent.EventExecutorGroup;

public class GatewayChannelInitializer extends ChannelInitializer<SocketChannel> {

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
        pipeline.addLast("http-codec", new HttpServerCodec());
        pipeline.addLast("http-aggregator",
                new HttpObjectAggregator(properties.getProxy().getMaxRequestBytes()));
        pipeline.addLast(businessGroup, "gateway-handler", requestHandler);
    }
}
