package cern.rade.services.japc.rbac;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The subscriber account is optional unless required.
 */
class SubscriberPropertiesTest {

    @Test
    void requiredWithoutUsernameFails() {
        assertThrows(IllegalStateException.class, () -> new SubscriberProperties("", "secret", true));
    }

    @Test
    void requiredWithoutPasswordFails() {
        assertThrows(IllegalStateException.class, () -> new SubscriberProperties("rsjapcsubs", null, true));
    }

    @Test
    void requiredWithBothIsConfigured() {
        assertTrue(new SubscriberProperties("rsjapcsubs", "secret", true).configured());
    }

    @Test
    void optionalWithoutAccountIsNotConfigured() {
        assertFalse(new SubscriberProperties(null, null, false).configured());
    }
}
