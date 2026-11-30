package cern.rade.services.japc.subscription;

import cern.rade.services.japc.ApiPaths;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/**
 * Registers the device subscription WebSocket endpoint and the container limits of all WebSocket endpoints.
 */
@Configuration
@EnableWebSocket
@EnableConfigurationProperties(SubscriptionProperties.class)
public class SubscriptionWebSocketConfigurator implements WebSocketConfigurer {
    private final SubscriptionManager subscriptionManager;
    private final SubscriptionHandshakeInterceptor handshakeInterceptor;
    private final SubscriptionProperties properties;

    public SubscriptionWebSocketConfigurator(SubscriptionManager subscriptionManager,
                                             SubscriptionHandshakeInterceptor handshakeInterceptor,
                                             SubscriptionProperties properties) {
        this.subscriptionManager = subscriptionManager;
        this.handshakeInterceptor = handshakeInterceptor;
        this.properties = properties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        //We intercept the HTTP handshake, so we can initialise the SubscriptionService
        //with the subscriber session and return the type descriptor as required.
        registry.addHandler(subscriptionManager, ApiPaths.WS + ApiPaths.DEVICES + "/**", ApiPaths.WS_V1 + ApiPaths.DEVICES + "/**")
                .addInterceptors(handshakeInterceptor);
    }

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(8192);
        container.setMaxBinaryMessageBufferSize(8192);
        container.setMaxSessionIdleTimeout(properties.socketIdleTimeout().toMillis());
        return container;
    }

}
