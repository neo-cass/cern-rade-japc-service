package cern.rade.services.japc.error;

import cern.japc.core.ParameterException;
import cern.rade.services.japc.ratelimit.RateLimitedException;
import org.junit.jupiter.api.Test;
import org.slf4j.Marker;
import org.slf4j.event.Level;
import org.slf4j.helpers.LegacyAbstractLogger;
import org.slf4j.helpers.MessageFormatter;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The level of each kind of error, the error id of internal errors, and the suppression of repeated traces.
 */
class ErrorLogTest {
    private record Entry(Level level, String message, Throwable cause) {
    }

    private static final class RecordingLogger extends LegacyAbstractLogger {
        final List<Entry> entries = new ArrayList<>();

        @Override
        public boolean isTraceEnabled() {
            return true;
        }

        @Override
        public boolean isDebugEnabled() {
            return true;
        }

        @Override
        public boolean isInfoEnabled() {
            return true;
        }

        @Override
        public boolean isWarnEnabled() {
            return true;
        }

        @Override
        public boolean isErrorEnabled() {
            return true;
        }

        @Override
        protected String getFullyQualifiedCallerName() {
            return null;
        }

        @Override
        protected void handleNormalizedLoggingCall(Level level, Marker marker, String message, Object[] arguments, Throwable throwable) {
            entries.add(new Entry(level, MessageFormatter.basicArrayFormat(message, arguments), throwable));
        }

        Entry only() {
            assertEquals(1, entries.size(), entries.toString());
            return entries.get(0);
        }
    }

    private static final Pattern CLIENT_MESSAGE = Pattern.compile("^Internal error, id ([0-9a-f]{12})$");

    private final RecordingLogger logger = new RecordingLogger();

    // Each one is its own first stack frame, so they are different failures for the suppression of repeated traces.
    private static IllegalStateException bugA() {
        return new IllegalStateException("secret detail A");
    }

    private static IllegalStateException bugB() {
        return new IllegalStateException("secret detail B");
    }

    private static IllegalStateException bugC() {
        return new IllegalStateException("secret detail C");
    }

    @Test
    void clientErrorsAreOneInfoLineWithoutTrace() {
        for (HttpStatus status : List.of(HttpStatus.BAD_REQUEST, HttpStatus.NOT_FOUND, HttpStatus.NOT_ACCEPTABLE, HttpStatus.CONFLICT,
                HttpStatus.UNSUPPORTED_MEDIA_TYPE, HttpStatus.UNPROCESSABLE_CONTENT, HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN)) {
            RecordingLogger each = new RecordingLogger();

            String message = ErrorLog.log(each, "GET /api/x", status, "bad", null);

            assertEquals("bad", message);
            Entry entry = each.only();
            assertEquals(Level.INFO, entry.level(), status.toString());
            assertEquals("GET /api/x failed with " + status.value() + ": bad", entry.message());
            assertNull(entry.cause());
        }
    }

    @Test
    void tooManyRequestsIsDebug() {
        RateLimitedException limited = new RateLimitedException("slow down");

        String message = ErrorLog.log(logger, "GET /api/x", ErrorCode.httpStatus(limited), limited);

        assertEquals("slow down", message);
        assertEquals(Level.DEBUG, logger.only().level());
    }

    @Test
    void failuresWithAKnownCauseAreOneWarnLineWithoutTrace() {
        ParameterException device = new ParameterException("DEV/Prop", "no such device");
        ErrorLog.log(logger, "GET /api/x", ErrorCode.httpStatus(device), device);
        ErrorLog.log(logger, "GET /api/x", HttpStatus.GATEWAY_TIMEOUT, "timed out", null);

        assertEquals(2, logger.entries.size());
        for (Entry entry : logger.entries) {
            assertEquals(Level.WARN, entry.level());
            assertNull(entry.cause());
        }
    }

    @Test
    void anInternalErrorIsAnErrorWithTraceAndAnIdThatIsAlsoInTheClientMessage() {
        IllegalStateException bug = bugA();

        String message = ErrorLog.log(logger, "GET /api/x", ErrorCode.httpStatus(bug), bug);

        Matcher clientMessage = CLIENT_MESSAGE.matcher(message);
        assertTrue(clientMessage.matches(), message);
        Entry entry = logger.only();
        assertEquals(Level.ERROR, entry.level());
        assertTrue(entry.message().contains("error id " + clientMessage.group(1)), entry.message());
        assertEquals(bug, entry.cause());
        assertFalse(message.contains("secret"), message);
    }

    @Test
    void everyOccurrenceHasItsOwnId() {
        String first = ErrorLog.log(logger, "GET /api/x", HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", bugB());
        String second = ErrorLog.log(logger, "GET /api/x", HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", bugB());

        assertNotEquals(first, second);
    }

    @Test
    void aRepeatedInternalErrorIsOneLineWithTheCauseAndTheCountInsteadOfAnotherTrace() {
        ErrorLog.log(logger, "GET /api/x", HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", bugC());
        String message = ErrorLog.log(logger, "GET /api/y", HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", bugC());
        ErrorLog.log(logger, "GET /api/y", HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", bugC());

        Matcher clientMessage = CLIENT_MESSAGE.matcher(message);
        assertTrue(clientMessage.matches(), message);
        assertNotNull(logger.entries.get(0).cause());
        Entry repeated = logger.entries.get(1);
        assertEquals(Level.ERROR, repeated.level());
        assertNull(repeated.cause());
        assertTrue(repeated.message().contains("error id " + clientMessage.group(1)), repeated.message());
        assertTrue(repeated.message().contains("java.lang.IllegalStateException: secret detail C"), repeated.message());
        assertTrue(repeated.message().contains("(1 like it since the last trace)"), repeated.message());
        assertTrue(logger.entries.get(2).message().contains("(2 like it since the last trace)"), logger.entries.get(2).message());
    }
}
