package cern.rade.services.japc.error;

import cern.cmw.rda3.common.exception.InvalidArgumentException;
import cern.cmw.rda3.common.exception.InvalidRequestException;
import cern.cmw.rda3.common.exception.NameServiceException;
import cern.cmw.rda3.common.exception.SecurityException;
import cern.cmw.rda3.common.exception.TimeoutException;
import cern.japc.core.ParameterException;
import cern.rade.services.codec.CodecException;
import cern.rade.services.japc.ratelimit.RateLimitedException;
import cern.rbac.client.authentication.AuthenticationException;
import cern.rbac.common.authorization.AuthorizationException;
import cern.rbac.common.TokenFormatException;
import cern.timing.client.TimingException;
import io.micrometer.core.instrument.Metrics;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.socket.CloseStatus;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * The error codes of the service (5000 to 5009) and the only mapping from an exception to its code, HTTP status and
 * client message.
 */
public enum ErrorCode {
    DEVICE_ERROR(5000),
    CODEC_ERROR(5001),
    UNAUTHENTICATED(5002),
    BAD_REQUEST(5003),
    INTERNAL_ERROR(5004),
    RATE_LIMITED(5005),
    ACCESS_DENIED(5006),
    SUBSCRIBER_DENIED(5007),
    ROLE_MISSING(5008),
    RBAC_UNAVAILABLE(5009);

    private static final int MAX_CLOSE_REASON_BYTES = 123;
    private final int value;

    ErrorCode(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }

    public CloseStatus closeStatus(String message) {
        String reason = message;
        while (reason.getBytes(StandardCharsets.UTF_8).length > MAX_CLOSE_REASON_BYTES) {
            reason = reason.substring(0, reason.length() - 1);
        }
        return new CloseStatus(4000 + (value - DEVICE_ERROR.value), reason);
    }

    /**
     * Counts the error as {@code japc.errors}; channel is "rest" or "websocket".
     */
    public void count(String channel, HttpStatusCode status) {
        Metrics.counter("japc.errors", "code", String.valueOf(value), "status", String.valueOf(status.value()), "channel", channel).increment();
    }

    public static ErrorCode of(Throwable e) {
        if (e instanceof RefusedException refused) {
            return refused.code();
        }
        if (e instanceof RateLimitedException) {
            return RATE_LIMITED;
        }
        if (e instanceof HttpMessageConversionException && e.getCause() != null) {
            return of(e.getCause());
        }
        if (e instanceof HttpMessageNotReadableException) {
            return BAD_REQUEST;
        }
        if (e instanceof TokenFormatException || e instanceof AuthenticationException) {
            return UNAUTHENTICATED;
        }
        if (e instanceof AccessDeniedException) {
            return ROLE_MISSING;
        }
        if (causedBy(e, AuthorizationException.class) || causedBy(e, SecurityException.class)) {
            return ACCESS_DENIED;
        }
        if (e instanceof ParameterException || e instanceof TimingException) {
            return DEVICE_ERROR;
        }
        if (e instanceof CodecException) {
            return CODEC_ERROR;
        }
        if (e instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            return BAD_REQUEST;
        }
        return INTERNAL_ERROR;
    }

    public static HttpStatusCode httpStatus(Throwable e) {
        if (e instanceof RefusedException refused) {
            return refused.status();
        }
        if (e instanceof HttpMessageNotReadableException) {
            return HttpStatus.BAD_REQUEST;
        }
        if (e instanceof HttpMessageNotWritableException) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        if (e instanceof RateLimitedException) {
            return HttpStatus.TOO_MANY_REQUESTS;
        }
        if (e instanceof ErrorResponse errorResponse) {
            return errorResponse.getStatusCode();
        }
        if (e instanceof TokenFormatException || e instanceof AuthenticationException) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (e instanceof AccessDeniedException || causedBy(e, SecurityException.class) || causedBy(e, AuthorizationException.class)) {
            return HttpStatus.FORBIDDEN;
        }
        if (causedBy(e, NameServiceException.class)) {
            return HttpStatus.NOT_FOUND;
        }
        if (causedBy(e, InvalidArgumentException.class) || causedBy(e, InvalidRequestException.class)) {
            return HttpStatus.BAD_REQUEST;
        }
        if (causedBy(e, TimeoutException.class) || causedBy(e, java.util.concurrent.TimeoutException.class)) {
            return HttpStatus.GATEWAY_TIMEOUT;
        }
        if (e instanceof ParameterException || e instanceof TimingException) {
            return DeviceErrorStatus.of(e).orElse(HttpStatus.BAD_GATEWAY);
        }
        if (e instanceof CodecException) {
            return HttpStatus.BAD_REQUEST;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private static boolean causedBy(Throwable e, Class<? extends Throwable> type) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (type.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }

    public static String message(Throwable e) {
        // Internal errors may carry class names or state: the client gets a fixed text, the log gets the cause.
        if (of(e) == INTERNAL_ERROR) {
            return "Internal error";
        }
        if (e instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null) {
            return errorResponse.getBody().getDetail();
        }
        if (e instanceof ParameterException parameterException) {
            // JAPC 9 appends " (parameterName)" to getMessage(); the parameter is reported separately as the origin.
            return Objects.toString(parameterException.getOriginalMessage(), e.getClass().getSimpleName());
        }
        return Objects.toString(e.getMessage(), e.getClass().getSimpleName());
    }
}
