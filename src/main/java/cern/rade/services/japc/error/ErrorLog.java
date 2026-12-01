package cern.rade.services.japc.error;

import org.slf4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Logs errors that are answered to a client: internal errors at error level with the cause, client mistakes at info, other failures at warn.
 */
public final class ErrorLog {
    private ErrorLog() {
    }

    public static void log(Logger logger, String context, HttpStatusCode status, String message, Throwable cause) {
        if (status.isSameCodeAs(HttpStatus.INTERNAL_SERVER_ERROR)
                || cause != null && ErrorCode.of(cause) == ErrorCode.INTERNAL_ERROR) {
            logger.error("{} failed with {}: {}", context, status.value(), message, cause);
        } else if (status.is4xxClientError()) {
            logger.info("{} failed with {}: {}", context, status.value(), message);
        } else {
            logger.warn("{} failed with {}: {}", context, status.value(), message);
        }
    }

    public static void log(Logger logger, String context, HttpStatusCode status, Throwable e) {
        log(logger, context, status, ErrorCode.message(e), e);
    }

    public static void log(Logger logger, String context, Throwable e) {
        log(logger, context, ErrorCode.httpStatus(e), e);
    }
}
