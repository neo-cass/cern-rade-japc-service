package cern.rade.services.japc.rbac;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The service account under which every subscription runs, from {@code service-properties.rbac.subscriber}. Without
 * a username subscriptions start without a token (local development).
 *
 * @param username the service account, e.g. {@code rsjapcsubs}
 * @param password its password
 */
@ConfigurationProperties(prefix = "service-properties.rbac.subscriber")
public record SubscriberProperties(String username, String password) {

    public boolean configured() {
        return username != null && !username.isBlank();
    }

    @Override
    public String toString() {
        return "SubscriberProperties[username=" + username + "]";
    }
}
