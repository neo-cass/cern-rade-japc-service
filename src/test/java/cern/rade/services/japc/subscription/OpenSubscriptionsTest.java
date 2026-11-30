package cern.rade.services.japc.subscription;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The subscriptions of every feature count together, for the per-user limit, the admin panel and closing.
 */
class OpenSubscriptionsTest {
    private static SubscriptionInfo info(String id, String user) {
        return new SubscriptionInfo(id, "P", "", "json", user, "10.0.0.1", Instant.EPOCH);
    }

    private static SubscriptionRegistry registry(List<String> closed, SubscriptionInfo... open) {
        return new SubscriptionRegistry() {
            @Override
            public List<SubscriptionInfo> subscriptions() {
                return List.of(open);
            }

            @Override
            public boolean closeSubscription(String id) {
                boolean found = List.of(open).stream().anyMatch(s -> s.id().equals(id));
                if (found) {
                    closed.add(id);
                }
                return found;
            }
        };
    }

    @Test
    void listsAndCountsThePerUserSubscriptionsOfAllRegistries() {
        List<String> closed = new ArrayList<>();
        OpenSubscriptions all = new OpenSubscriptions();
        all.add(registry(closed, info("1", "alice"), info("2", "bob")));
        all.add(registry(closed, info("3", "alice")));
        assertEquals(3, all.list().size());
        assertEquals(2, all.count("alice"));
        assertEquals(1, all.count("bob"));
        assertEquals(0, all.count("carol"));
    }

    @Test
    void closesTheSubscriptionInTheRegistryThatHasIt() {
        List<String> closed = new ArrayList<>();
        OpenSubscriptions all = new OpenSubscriptions();
        all.add(registry(closed, info("1", "alice")));
        all.add(registry(closed, info("2", "bob")));
        assertTrue(all.close("2"));
        assertEquals(List.of("2"), closed);
        assertFalse(all.close("9"));
    }
}
