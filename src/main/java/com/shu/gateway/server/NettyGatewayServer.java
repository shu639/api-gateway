package com.shu.gateway.server;

import java.util.concurrent.TimeUnit;

import com.shu.gateway.config.GatewayProperties;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.util.concurrent.DefaultEventExecutorGroup;
import io.netty.util.concurrent.DefaultThreadFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NettyGatewayServer {

    private static final int BOSS_THREADS = 1;
    private static final int BUSINESS_THREADS = 16;

    private final GatewayProperties properties;
    private final GatewayRequestHandler requestHandler;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private DefaultEventExecutorGroup businessGroup;
    private Channel serverChannel;
    private volatile boolean running;

    public NettyGatewayServer(GatewayProperties properties, GatewayRequestHandler requestHandler) {
        this.properties = properties;
        this.requestHandler = requestHandler;
    }

    @Order(Ordered.LOWEST_PRECEDENCE)
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (running) {
            return;
        }
        bossGroup = new NioEventLoopGroup(BOSS_THREADS, new DefaultThreadFactory("gateway-boss"));
        workerGroup = new NioEventLoopGroup(0, new DefaultThreadFactory("gateway-worker"));
        businessGroup = new DefaultEventExecutorGroup(BUSINESS_THREADS,
                new DefaultThreadFactory("gateway-business"));

        try {
            ServerBootstrap bootstrap = new ServerBootstrap()
                    .group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1024)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childHandler(new GatewayChannelInitializer(
                            properties, businessGroup, requestHandler));

            serverChannel = bootstrap.bind(properties.getBindAddress(), properties.getPort())
                    .sync().channel();
            running = true;
            log.info("Netty gateway started on {}:{}", properties.getBindAddress(), getPort());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            shutdownGroups();
            throw new IllegalStateException("Interrupted while starting Netty gateway", e);
        } catch (RuntimeException e) {
            shutdownGroups();
            throw e;
        }
    }

    @EventListener(ContextClosedEvent.class)
    public synchronized void stop() {
        if (!running && serverChannel == null) {
            return;
        }
        running = false;
        log.info("Stopping Netty gateway");
        if (serverChannel != null) {
            serverChannel.close().syncUninterruptibly();
            serverChannel = null;
        }
        shutdownGroups();
    }

    private void shutdownGroups() {
        if (businessGroup != null) {
            businessGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
            businessGroup = null;
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
            workerGroup = null;
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
            bossGroup = null;
        }
    }

    public boolean isReady() {
        return running && serverChannel != null && serverChannel.isActive();
    }

    public int getPort() {
        Channel channel = serverChannel;
        if (channel == null || !(channel.localAddress() instanceof java.net.InetSocketAddress address)) {
            return 0;
        }
        return address.getPort();
    }
}
