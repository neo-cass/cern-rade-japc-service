package cern.rade.services.japc.timing;

import cern.rade.services.japc.ApiPaths;
import cern.rade.services.japc.subscription.OpenSubscriptions;
import cern.rade.services.japc.subscription.SubscriptionManager;
import cern.rade.services.japc.subscription.SubscriptionProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Registers the timing subscription WebSocket endpoint. Its connections count with the device subscriptions.
 */
@Configuration
public class TimingWebSocketConfigurator implements WebSocketConfigurer {
    private final OpenSubscriptions openSubscriptions;
    private final TimingHandshakeInterceptor handshakeInterceptor;
    private final TimingListeners listeners;
    private final SubscriptionProperties properties;

    public TimingWebSocketConfigurator(OpenSubscriptions openSubscriptions, TimingHandshakeInterceptor handshakeInterceptor,
                                       TimingListeners listeners, SubscriptionProperties properties) {
        this.openSubscriptions = openSubscriptions;
        this.handshakeInterceptor = handshakeInterceptor;
        this.listeners = listeners;
        this.properties = properties;
    }

    @Bean
    public SubscriptionManager timingManager() {
        SubscriptionManager manager = new SubscriptionManager(properties, () -> new TimingConnection(listeners, properties.queueSize()));
        openSubscriptions.add(manager);
        return manager;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(timingManager(), ApiPaths.WS + ApiPaths.TIMING + "/**", ApiPaths.WS_V1 + ApiPaths.TIMING + "/**")
                .addInterceptors(handshakeInterceptor);
    }
}
