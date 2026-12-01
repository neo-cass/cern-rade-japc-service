package cern.rade.services.japc.subscription;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * All open subscriptions of the service, whichever feature serves them. This is what the admin panel, the metrics and
 * the per-user limit look at.
 */
@Component
public class OpenSubscriptions implements MeterBinder {
    private final List<SubscriptionRegistry> registries;

    // Lazy: the registries are the WebSocket handlers, whose handshakes need this class.
    public OpenSubscriptions(@Lazy List<SubscriptionRegistry> registries) {
        this.registries = registries;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("japc.subscriptions.active", this, s -> s.list().size()).register(registry);
    }

    public List<SubscriptionInfo> list() {
        return registries.stream().flatMap(registry -> registry.subscriptions().stream()).toList();
    }

    public long count(String user) {
        return list().stream().filter(subscription -> subscription.user().equals(user)).count();
    }

    /**
     * @return false if no subscription has this id
     */
    public boolean close(String id) {
        return registries.stream().anyMatch(registry -> registry.closeSubscription(id));
    }
}
