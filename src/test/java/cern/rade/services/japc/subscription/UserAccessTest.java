package cern.rade.services.japc.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.rbac.TestSessions;
import cern.rade.services.japc.rbac.TestSessions.TestSession;
import cern.rbac.client.authentication.AuthenticationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The required role is checked when a client joins and again only when the user's token was renewed.
 */
class UserAccessTest {
    private final TestSession user = TestSessions.of("alice", "USER");
    private final UserAccess access = new UserAccess(user, "USER");

    @Test
    void reportsEachRenewalOnce() {
        assertTrue(access.renew());
        assertFalse(access.renew());
        user.renewToken();
        assertTrue(access.renew());
        assertFalse(access.renew());
    }

    @Test
    void forgottenRenewalIsReportedAgain() {
        access.renew();
        access.forgetRenewal();
        assertTrue(access.renew());
    }

    @Test
    void renewedTokenWithoutTheRequiredRoleIsRefused() {
        access.renew();
        user.roles("OTHER");
        assertFalse(access.renew());
        user.renewToken();
        RefusedException refused = assertThrows(RefusedException.class, access::renew);
        assertEquals(ErrorCode.ROLE_MISSING, refused.code());
        assertEquals("RBAC role USER required", refused.getMessage());
        assertEquals(ErrorCode.ROLE_MISSING, assertThrows(RefusedException.class, access::renew).code());
    }

    @Test
    void renewedTokenKeepingTheRequiredRoleIsAllowed() {
        access.renew();
        user.roles("USER", "OTHER");
        user.renewToken();
        assertTrue(access.renew());
    }

    @Test
    void joinWithoutTheRequiredRoleIsRefused() {
        user.roles("OTHER");
        assertEquals(ErrorCode.ROLE_MISSING, assertThrows(RefusedException.class, access::renew).code());
    }

    @Test
    void endedSessionIsAnAuthenticationError() {
        access.renew();
        user.end();
        assertThrows(AuthenticationException.class, access::renew);
    }
}
