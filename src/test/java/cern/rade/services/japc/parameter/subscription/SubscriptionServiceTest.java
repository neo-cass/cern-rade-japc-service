package cern.rade.services.japc.parameter.subscription;

import cern.japc.core.Parameter;
import cern.japc.core.SubscriptionHandle;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.rbac.TestSessions;
import cern.rade.services.japc.rbac.TestSessions.TestSession;
import cern.rade.services.japc.subscription.SubscriptionProperties;
import cern.rbac.client.authentication.AuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A subscriber account that cannot log in is the service's fault: an internal error, not the 401 of an end user's session.
 */
class SubscriptionServiceTest {
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final TestSession subscriber = TestSessions.of("subscriber", "SUBSCRIBER");

    @Test
    void subscriberThatCannotLogInIsAnInternalError() {
        subscriber.end();
        RefusedException refused = assertThrows(RefusedException.class, service()::execute);
        assertEquals(ErrorCode.INTERNAL_ERROR, ErrorCode.of(refused));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.httpStatus(refused));
        assertEquals("Internal error", ErrorCode.message(refused));
        assertInstanceOf(AuthenticationException.class, refused.getCause());
        assertTrue(stopped.get(), "the device subscription must be stopped");
    }

    private SubscriptionService service() {
        SubscriptionHandle handle = (SubscriptionHandle) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{SubscriptionHandle.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("stopMonitoring")) {
                        stopped.set(true);
                    }
                    return null;
                });
        Parameter parameter = (Parameter) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Parameter.class},
                (proxy, method, args) -> method.getName().equals("createSubscription") ? handle : null);
        SubscriptionProperties properties = new SubscriptionProperties(Duration.ofSeconds(5), Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(1), 10);
        return new SubscriptionService(name -> parameter, new ParameterAddress("DEV", "Prop", null, "CPS.USER.*"), subscriber, properties);
    }
}
