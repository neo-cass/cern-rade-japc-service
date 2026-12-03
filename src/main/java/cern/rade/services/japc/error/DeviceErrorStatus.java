package cern.rade.services.japc.error;

import cern.japc.core.ParameterException;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.Optional;

/**
 * HTTP status of the FESA device errors that are the client's mistake. RDA3 gives them no category, only the FESA
 * error code as the prefix of the message.
 */
final class DeviceErrorStatus {

    private static final Map<String, HttpStatus> BY_CODE = Map.of(
            "UNKNOWN_PROPERTY", HttpStatus.NOT_FOUND,
            "NO_DATA_AVAILABLE_FOR_USER", HttpStatus.NOT_FOUND,
            "INVALID_SELECTOR", HttpStatus.BAD_REQUEST,
            "ACCESS_POINT_NEEDS_SELECTOR", HttpStatus.BAD_REQUEST,
            "SELECTOR_ALL_SUBSCRIPTION_ONLY", HttpStatus.BAD_REQUEST);

    private DeviceErrorStatus() {
    }

    static Optional<HttpStatus> of(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            String message = cause instanceof ParameterException p ? p.getOriginalMessage() : cause.getMessage();
            int colon = message == null ? -1 : message.indexOf(':');
            if (colon > 0 && BY_CODE.containsKey(message.substring(0, colon))) {
                return Optional.of(BY_CODE.get(message.substring(0, colon)));
            }
        }
        return Optional.empty();
    }
}
