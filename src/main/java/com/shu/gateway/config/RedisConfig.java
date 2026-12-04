package com.shu.gateway.config;

import com.shu.gateway.auth.ApiKeyCache;
import com.shu.gateway.auth.ApiKeyInvalidationSubscriber;
import com.shu.gateway.router.RouteRefreshPublisher;
import com.shu.gateway.router.RouteRefreshSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class RedisConfig {

    @Bean
    public RedisMessageListenerContainer routeRefreshListenerContainer(
            RedisConnectionFactory connectionFactory,
            RouteRefreshSubscriber routeRefreshSubscriber,
            ApiKeyInvalidationSubscriber apiKeyInvalidationSubscriber) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(
                routeRefreshSubscriber,
                new ChannelTopic(RouteRefreshPublisher.CHANNEL));
        container.addMessageListener(
                apiKeyInvalidationSubscriber,
                new ChannelTopic(ApiKeyCache.INVALIDATION_CHANNEL));
        return container;
    }
}
