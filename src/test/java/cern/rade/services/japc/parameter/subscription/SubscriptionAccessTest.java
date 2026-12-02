package cern.rade.services.japc.parameter.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.rbac.TestSessions;
import cern.rade.services.japc.rbac.TestSessions.TestSession;
import cern.rbac.client.authentication.AuthenticationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The role and RBAC are checked when a client joins and again only when the user's token was renewed; a refusal or an
 * ended session ends the subscription.
 */
class SubscriptionAccessTest {
    private final TestSession user = TestSessions.of("alice", "USER");
    private final SubscriptionAccess access = new SubscriptionAccess(user, "USER", new ParameterAddress("DEV", "Prop", null, "CPS.USER.*"));

    @Test
    void joinAsksRbacOnceAndAllowsTheUser() {
        access.require();
        access.require();
        assertEquals(1, user.authorizationChecks());
    }

    @Test
    void joinIsRefusedWhenRbacRefuses() {
        user.authorize((device, property) -> false);
        assertThrows(RefusedException.class, access::require);
    }

    @Test
    void renewedTokenIsCheckedAgain() {
        access.require();
        user.renewToken();
        access.require();
        access.require();
        assertEquals(2, user.authorizationChecks());
    }

    @Test
    void renewedTokenWhoseRoleWasRemovedIsRefused() {
        access.require();
        user.authorize((device, property) -> false);
        assertDoesNotThrow(access::require);
        user.renewToken();
        assertThrows(RefusedException.class, access::require);
    }

    @Test
    void renewedTokenWithoutTheRequiredRoleIsRefusedWithoutAskingRbac() {
        access.require();
        user.roles("OTHER");
        assertDoesNotThrow(access::require);
        user.renewToken();
        RefusedException refused = assertThrows(RefusedException.class, access::require);
        assertEquals(ErrorCode.RBAC_ERROR, refused.code());
        assertEquals("RBAC role USER required", refused.getMessage());
        assertEquals(1, user.authorizationChecks());
    }

    @Test
    void renewedTokenKeepingTheRequiredRoleIsAllowed() {
        access.require();
        user.roles("USER", "OTHER");
        user.renewToken();
        assertDoesNotThrow(access::require);
    }

    @Test
    void joinWithoutTheRequiredRoleIsRefused() {
        user.roles("OTHER");
        assertEquals(ErrorCode.RBAC_ERROR, assertThrows(RefusedException.class, access::require).code());
        assertEquals(0, user.authorizationChecks());
    }

    @Test
    void refusedClientIsRefusedAgainAtTheNextCheck() {
        access.require();
        user.authorize((device, property) -> false);
        user.renewToken();
        assertThrows(RefusedException.class, access::require);
        assertThrows(RefusedException.class, access::require);
    }

    @Test
    void endedSessionEndsTheSubscription() {
        access.require();
        user.end();
        assertThrows(AuthenticationException.class, access::require);
    }

    @Test
    void asksRbacAboutTheDeviceAndPropertyOnly() {
        user.authorize((device, property) -> device.equals("DEV") && property.equals("Prop"));
        assertDoesNotThrow(access::require);
    }
}
