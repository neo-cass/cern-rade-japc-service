package cern.rade.services.japc.rbac.gateway;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rbac.client.authentication.AuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A network failure towards RBAC is a 503, an error answer of RBAC stays an authentication error.
 */
class RbacGatewayTest {
    @Test
    void aNetworkFailureIsRbacUnavailable() {
        RuntimeException feign = new RuntimeException("connect failed", new ConnectException("refused"));

        RefusedException refused = assertThrows(RefusedException.class, () -> RbacGateway.unreachableAs503(() -> {
            throw feign;
        }));

        assertEquals(ErrorCode.RBAC_UNAVAILABLE, refused.code());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, refused.status());
        assertEquals("RBAC server cannot be reached", refused.getMessage());
        assertSame(feign, refused.getCause());
    }

    @Test
    void anAuthenticationErrorStaysAnAuthenticationErrorEvenWithAnIoCause() {
        AuthenticationException bad = new AuthenticationException("bad login", new IOException("x"));

        assertSame(bad, assertThrows(AuthenticationException.class, () -> RbacGateway.unreachableAs503(() -> {
            throw bad;
        })));
    }

    @Test
    void otherFailuresAreNotChanged() {
        IllegalStateException other = new IllegalStateException("bug");

        assertSame(other, assertThrows(IllegalStateException.class, () -> RbacGateway.unreachableAs503(() -> {
            throw other;
        })));
        assertEquals("ok", RbacGateway.unreachableAs503(() -> "ok"));
    }
}
