package cern.rade.services.japc.rbac;

import cern.rbac.client.authentication.AuthenticationException;
import cern.rbac.common.MasterToken;
import cern.rbac.common.RbaToken;
import cern.rbac.common.TokenType;
import cern.rbac.common.test.TestTokenBuilder;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Renewal of the application token, and what happens when the master token it is renewed from has expired.
 */
class RbacSessionTest {
    private static final int HOUR = 3600;
    private static final int HOUR_IN_MINUTES = 60;

    private final AtomicInteger logins = new AtomicInteger();
    private final RbaToken freshToken = token(TokenType.APPLICATION, 0, HOUR_IN_MINUTES);

    /** Seconds from now for the authentication time, but minutes for the lifetime: that is how the builder counts. */
    private static RbaToken token(TokenType type, int authenticatedAt, int lifetime) {
        return TestTokenBuilder.create().tokenType(type).authenticationTime((int) Instant.now().getEpochSecond() + authenticatedAt).lifeTime(lifetime).build();
    }

    private static MasterToken master(int authenticatedAt, int lifetime) {
        return new MasterToken(token(TokenType.MASTER, authenticatedAt, lifetime));
    }

    private RbacSession session(MasterToken master, RbacSession.MasterLogin masterLogin) {
        RbaToken expired = token(TokenType.APPLICATION, -2 * HOUR, HOUR_IN_MINUTES);
        return new RbacSession(LoginType.EXPLICIT, expired, master, masterLogin, m -> freshToken, null,
                ClientContext.UNKNOWN, Clock.systemUTC());
    }

    @Test
    void logsInAgainWhenTheMasterTokenHasExpired() {
        MasterToken renewed = master(0, HOUR_IN_MINUTES);
        RbacSession session = session(master(-2 * HOUR, HOUR_IN_MINUTES), () -> {
            logins.incrementAndGet();
            return renewed;
        });

        assertSame(freshToken, session.applicationToken());
        assertEquals(1, logins.get());
        assertEquals(renewed.getExpirationTime(), session.sessionExpiry());
        assertFalse(session.isExpired());
    }

    @Test
    void doesNotLogInWhileTheMasterTokenIsValid() {
        RbacSession session = session(master(0, HOUR_IN_MINUTES), () -> {
            logins.incrementAndGet();
            return master(0, HOUR_IN_MINUTES);
        });

        assertSame(freshToken, session.applicationToken());
        assertEquals(0, logins.get());
    }

    @Test
    void userSessionEndsWithItsMasterToken() {
        RbacSession session = session(master(-2 * HOUR, HOUR_IN_MINUTES), null);

        assertTrue(session.isExpired());
        assertThrows(AuthenticationException.class, session::applicationToken);
    }
}
