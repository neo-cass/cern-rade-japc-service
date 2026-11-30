package cern.rade.services.japc.rbac;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The service account under which every subscription runs, from {@code service-properties.rbac.subscriber}. Without
 * a username subscriptions start without a token (local development), unless {@code required} is set.
 *
 * @param username the service account, e.g. {@code rsjapcsubs}
 * @param password its password
 * @param required refuse to start without both, set by the {@code prod} profile
 */
@ConfigurationProperties(prefix = "service-properties.rbac.subscriber")
public record SubscriberProperties(String username, String password, @DefaultValue("false") boolean required) {

    public SubscriberProperties {
        if (required && (isBlank(username) || isBlank(password))) {
            throw new IllegalStateException("The subscriber account is required: set service-properties.rbac.subscriber.username "
                    + "and .password (environment variables SUBSCRIBER_USERNAME and SUBSCRIBER_PASSWORD)");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public boolean configured() {
        return !isBlank(username);
    }

    @Override
    public String toString() {
        return "SubscriberProperties[username=" + username + "]";
    }
}
