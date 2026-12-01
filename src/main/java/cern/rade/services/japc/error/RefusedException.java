package cern.rade.services.japc.error;

import org.springframework.http.HttpStatusCode;

/**
 * A refusal that states its own error code and HTTP status.
 */
public class RefusedException extends RuntimeException {
    private final ErrorCode code;
    private final HttpStatusCode status;

    public RefusedException(ErrorCode code, HttpStatusCode status, String message) {
        this(code, status, message, null);
    }

    public RefusedException(ErrorCode code, HttpStatusCode status, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.status = status;
    }

    public ErrorCode code() {
        return code;
    }

    public HttpStatusCode status() {
        return status;
    }
}
