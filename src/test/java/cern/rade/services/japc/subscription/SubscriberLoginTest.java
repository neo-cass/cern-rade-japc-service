package cern.rade.services.japc.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.rbac.TestSessions;
import cern.rade.services.japc.rbac.TestSessions.TestSession;
import cern.rbac.client.authentication.AuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A subscriber account that cannot log in is the service's fault: an internal error, not the 401 of an end user's session.
 */
class SubscriberLoginTest {
    private final TestSession subscriber = TestSessions.of("subscriber", "SUBSCRIBER");

    @Test
    void runsTheCallUnderTheSubscriber() {
        assertEquals("done", SubscriberLogin.callAs(subscriber, () -> "done"));
        assertEquals("done", SubscriberLogin.callAs(null, () -> "done"));
    }

    @Test
    void subscriberThatCannotLogInIsAnInternalError() {
        subscriber.end();
        RefusedException refused = assertThrows(RefusedException.class, () -> SubscriberLogin.callAs(subscriber, () -> "done"));
        assertEquals(ErrorCode.INTERNAL_ERROR, ErrorCode.of(refused));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.httpStatus(refused));
        assertInstanceOf(AuthenticationException.class, refused.getCause());
    }

    @Test
    void authenticationErrorDuringTheCallIsTheSubscribers() {
        AuthenticationException failure = new AuthenticationException("token rejected");
        RefusedException refused = assertThrows(RefusedException.class, () -> SubscriberLogin.callAs(subscriber, () -> {
            throw failure;
        }));
        assertEquals(ErrorCode.INTERNAL_ERROR, ErrorCode.of(refused));
        assertEquals(failure, refused.getCause());
    }

    @Test
    void withoutSubscriberAnAuthenticationErrorIsUnchanged() {
        assertThrows(AuthenticationException.class, () -> SubscriberLogin.callAs(null, () -> {
            throw new AuthenticationException("token rejected");
        }));
    }
}
