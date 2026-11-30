package cern.rade.services.japc.subscription;

import java.util.List;

/**
 * Read and close access to the open subscriptions of one feature, without exposing the WebSocket handling. See
 * {@link OpenSubscriptions} for all of them.
 */
public interface SubscriptionRegistry {
    List<SubscriptionInfo> subscriptions();

    /**
     * @return false if no subscription has this id
     */
    boolean closeSubscription(String id);
}
