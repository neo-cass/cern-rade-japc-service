package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.rbac.TestSessions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A subscriber account that cannot log in is an internal error for timing reads and listeners, as for device subscriptions.
 */
class TimingGatewayTest {
    private final TimingGateway gateway;

    TimingGatewayTest() {
        TestSessions.TestSession subscriber = TestSessions.of("subscriber", "SUBSCRIBER");
        subscriber.end();
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("subscriber", (RbacSession) subscriber);
        gateway = new TimingGateway(beans.getBeanProvider(RbacSession.class));
    }

    @Test
    void readsFailAsAnInternalError() {
        assertInternalError(assertThrows(RefusedException.class, () -> gateway.isValidSelector("CPS.USER.ALL")));
    }

    @Test
    void listenersFailAsAnInternalError() {
        assertInternalError(assertThrows(RefusedException.class,
                () -> gateway.addListener(CernTimingDomain.CPS, TimingEvent.ACTIVE_USERS, value -> {
                })));
    }

    private static void assertInternalError(RefusedException refused) {
        assertEquals(ErrorCode.INTERNAL_ERROR, ErrorCode.of(refused));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.httpStatus(refused));
    }
}
