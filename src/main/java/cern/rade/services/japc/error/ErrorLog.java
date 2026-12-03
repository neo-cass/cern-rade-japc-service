package cern.rade.services.japc.error;

import org.slf4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.UUID;

/**
 * Logs an error that is answered to a client, once, where it is answered.
 * <ul>
 * <li>Internal errors (500 or {@link ErrorCode#INTERNAL_ERROR}) and 503 (RBAC unreachable): error level with the stack trace and an error id; a
 * failure that repeats is logged with its trace once per 10 minutes, and as one line otherwise.</li>
 * <li>429 (they come in bursts by design): debug.</li>
 * <li>Other client errors (4xx), including 401 and 403: info.</li>
 * <li>Failures with a known cause (502, 504, ...): warn, one line.</li>
 * </ul>
 */
public final class ErrorLog {
    private static final RepeatedTraces TRACES = new RepeatedTraces(System::nanoTime);

    private ErrorLog() {
    }

    /**
     * @return the message to send to the client: {@code message}, with the error id of the log line added if the error
     * is an internal one
     */
    public static String log(Logger logger, String context, HttpStatusCode status, String message, Throwable cause) {
        boolean internal = cause != null && ErrorCode.of(cause) == ErrorCode.INTERNAL_ERROR;
        if (internal || status.isSameCodeAs(HttpStatus.INTERNAL_SERVER_ERROR) || status.isSameCodeAs(HttpStatus.SERVICE_UNAVAILABLE)) {
            String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            int suppressed = cause == null ? 0 : TRACES.suppressed(cause);
            if (suppressed == 0) {
                logger.error("{} failed with {}, error id {}: {}", context, status.value(), id, message, cause);
            } else {
                logger.error("{} failed with {}, error id {}: {}: {} ({} like it since the last trace)", context, status.value(), id,
                        cause.getClass().getName(), cause.getMessage(), suppressed);
            }
            return internal ? message + ", id " + id : message;
        }
        if (status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
            logger.debug("{} failed with {}: {}", context, status.value(), message);
        } else if (status.is4xxClientError()) {
            logger.info("{} failed with {}: {}", context, status.value(), message);
        } else {
            logger.warn("{} failed with {}: {}", context, status.value(), message);
        }
        return message;
    }

    public static String log(Logger logger, String context, HttpStatusCode status, Throwable e) {
        return log(logger, context, status, ErrorCode.message(e), e);
    }
}
