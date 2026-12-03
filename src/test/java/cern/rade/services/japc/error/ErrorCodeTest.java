package cern.rade.services.japc.error;

import cern.japc.core.ParameterException;
import cern.rade.services.codec.CodecException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The mapping from exceptions to error code, HTTP status and client message.
 */
class ErrorCodeTest {
    /**
     * A LabVIEW body is decoded by the endpoint, so a CodecException reaches the error handler as is. It must give the
     * response the converter gave when it wrapped it in an HttpMessageNotReadableException.
     */
    @Test
    void codecErrorOfARequestBodyIsABadRequestWhetherOrNotItIsWrapped() {
        CodecException codec = new CodecException("bad data");
        HttpMessageNotReadableException wrapped = new HttpMessageNotReadableException(codec.getMessage(), codec, null);

        assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.httpStatus(codec));
        assertEquals(ErrorCode.httpStatus(wrapped), ErrorCode.httpStatus(codec));
        assertEquals(ErrorCode.CODEC_ERROR, ErrorCode.of(codec));
        assertEquals(ErrorCode.of(wrapped), ErrorCode.of(codec));
        assertEquals(ErrorCode.message(wrapped), ErrorCode.message(codec));
    }

    @Test
    void internalErrorsHideTheirDetailFromTheClient() {
        IllegalStateException internal = new IllegalStateException("secret detail");

        assertEquals(ErrorCode.INTERNAL_ERROR, ErrorCode.of(internal));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.httpStatus(internal));
        assertEquals("Internal error", ErrorCode.message(internal));
    }

    @Test
    void clientErrorsKeepTheirMessage() {
        assertEquals("bad data", ErrorCode.message(new CodecException("bad data")));
        assertEquals("bad login", ErrorCode.message(new cern.rbac.client.authentication.AuthenticationException("bad login")));

        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field x not found");
        assertEquals("Field x not found", ErrorCode.message(notFound));
        assertEquals(ErrorCode.BAD_REQUEST, ErrorCode.of(notFound));
        assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.httpStatus(notFound));
    }

    @Test
    void aRefusalStatesItsOwnCodeStatusAndCloseCode() {
        RefusedException refused = new RefusedException(ErrorCode.SUBSCRIBER_DENIED, HttpStatus.FORBIDDEN, "no Monitor");

        assertEquals(ErrorCode.SUBSCRIBER_DENIED, ErrorCode.of(refused));
        assertEquals(HttpStatus.FORBIDDEN, ErrorCode.httpStatus(refused));
        assertEquals("no Monitor", ErrorCode.message(refused));
        assertEquals(4007, ErrorCode.of(refused).closeStatus("x").getCode());
        assertEquals(4006, ErrorCode.ACCESS_DENIED.closeStatus("x").getCode());
    }

    @Test
    void rateLimitedIs429() {
        cern.rade.services.japc.ratelimit.RateLimitedException limited = new cern.rade.services.japc.ratelimit.RateLimitedException("slow down");

        assertEquals(ErrorCode.RATE_LIMITED, ErrorCode.of(limited));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.httpStatus(limited));
    }

    @Test
    void aMissingRoleIsForbiddenWithItsMessage() {
        AccessDeniedException refused = new AccessDeniedException("RBAC role USER required");

        assertEquals(ErrorCode.ROLE_MISSING, ErrorCode.of(refused));
        assertEquals(HttpStatus.FORBIDDEN, ErrorCode.httpStatus(refused));
        assertEquals("RBAC role USER required", ErrorCode.message(refused));
        assertEquals(4008, ErrorCode.ROLE_MISSING.closeStatus("x").getCode());
    }

    @Test
    void aDeviceRbacRefusalOfTheUserIsAccessDenied() {
        ParameterException refused = new ParameterException("DEV/Prop", "denied", new cern.cmw.rda3.common.exception.SecurityException("denied"));

        assertEquals(ErrorCode.ACCESS_DENIED, ErrorCode.of(refused));
        assertEquals(HttpStatus.FORBIDDEN, ErrorCode.httpStatus(refused));
    }

    @Test
    void anInvalidTokenOrLoginIsUnauthenticated() {
        assertEquals(ErrorCode.UNAUTHENTICATED, ErrorCode.of(new cern.rbac.client.authentication.AuthenticationException("bad login")));
        assertEquals(HttpStatus.UNAUTHORIZED, ErrorCode.httpStatus(new cern.rbac.client.authentication.AuthenticationException("bad login")));
    }

    @Test
    void rbacUnavailableIsA503() {
        RefusedException refused = new RefusedException(ErrorCode.RBAC_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE, "RBAC server cannot be reached");

        assertEquals(ErrorCode.RBAC_UNAVAILABLE, ErrorCode.of(refused));
        assertEquals("RBAC server cannot be reached", ErrorCode.message(refused));
        assertEquals(4009, ErrorCode.RBAC_UNAVAILABLE.closeStatus("x").getCode());
    }

    @Test
    void deviceErrorsThatBlameTheClientGetAPreciseStatusAndStayDeviceErrors() {
        ParameterException missing = new ParameterException("X/P", "UNKNOWN_PROPERTY: Device 'X' has no property named 'P'");
        ParameterException selector = new ParameterException("X/P", "INVALID_SELECTOR: bad");
        ParameterException other = new ParameterException("X/P", "SOMETHING_ELSE: boom");

        assertEquals(HttpStatus.NOT_FOUND, ErrorCode.httpStatus(missing));
        assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.httpStatus(selector));
        assertEquals(ErrorCode.DEVICE_ERROR, ErrorCode.of(missing));
        assertEquals(HttpStatus.BAD_GATEWAY, ErrorCode.httpStatus(other));
        assertEquals(HttpStatus.BAD_GATEWAY, ErrorCode.httpStatus(new ParameterException("X/P", "no prefix")));
    }
}
