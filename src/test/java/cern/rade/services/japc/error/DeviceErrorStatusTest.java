package cern.rade.services.japc.error;

import cern.japc.core.ParameterException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeviceErrorStatusTest {

    @Test
    void eachKnownCodeHasItsStatus() {
        assertEquals(HttpStatus.NOT_FOUND, status("UNKNOWN_PROPERTY: Device 'X' has no property named 'P'"));
        assertEquals(HttpStatus.NOT_FOUND, status("NO_DATA_AVAILABLE_FOR_USER: Access point 'X/P' has no data"));
        assertEquals(HttpStatus.BAD_REQUEST, status("INVALID_SELECTOR: The selector 'A' is invalid"));
        assertEquals(HttpStatus.BAD_REQUEST, status("ACCESS_POINT_NEEDS_SELECTOR: Access point 'X/P' needs a selector"));
        assertEquals(HttpStatus.BAD_REQUEST, status("SELECTOR_ALL_SUBSCRIPTION_ONLY: matches all users"));
    }

    @Test
    void theCodeIsFoundInAWrappedCause() {
        ParameterException e = new ParameterException("X/P", "failed", new RuntimeException("UNKNOWN_PROPERTY: no property"));

        assertEquals(Optional.of(HttpStatus.NOT_FOUND), DeviceErrorStatus.of(e));
    }

    @Test
    void anUnknownOrMissingPrefixHasNoStatus() {
        assertEquals(Optional.empty(), DeviceErrorStatus.of(new ParameterException("X/P", "SOMETHING_ELSE: boom")));
        assertEquals(Optional.empty(), DeviceErrorStatus.of(new ParameterException("X/P", "an UNKNOWN_PROPERTY: in the middle")));
        assertEquals(Optional.empty(), DeviceErrorStatus.of(new ParameterException("X/P", "no prefix")));
    }

    private static HttpStatus status(String message) {
        return DeviceErrorStatus.of(new ParameterException("X/P", message)).orElseThrow();
    }
}
