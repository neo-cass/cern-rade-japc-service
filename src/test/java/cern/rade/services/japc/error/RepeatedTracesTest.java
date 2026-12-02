package cern.rade.services.japc.error;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RepeatedTracesTest {
    private final AtomicLong nanos = new AtomicLong();
    private final RepeatedTraces traces = new RepeatedTraces(nanos::get);

    private static IllegalStateException failure() {
        return new IllegalStateException("one");
    }

    private static IllegalStateException otherFailure() {
        return new IllegalStateException("two");
    }

    private static RuntimeException failureAtLine(int line) {
        RuntimeException e = new RuntimeException();
        e.setStackTrace(new StackTraceElement[]{new StackTraceElement("C", "m", "C.java", line)});
        return e;
    }

    @Test
    void theFirstOccurrenceIsTracedAndTheNextOnesCountedUntilTenMinutesPass() {
        assertEquals(0, traces.suppressed(failure()));
        assertEquals(1, traces.suppressed(failure()));
        assertEquals(2, traces.suppressed(failure()));

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(10) - 1);
        assertEquals(3, traces.suppressed(failure()));

        nanos.addAndGet(1);
        assertEquals(0, traces.suppressed(failure()));
        assertEquals(1, traces.suppressed(failure()));
    }

    @Test
    void aDifferentFirstFrameOrClassOfTheRootCauseIsAnotherFailure() {
        assertEquals(0, traces.suppressed(failure()));
        assertEquals(0, traces.suppressed(otherFailure()));
        assertEquals(0, traces.suppressed(new IllegalArgumentException("x", failure())));
        assertEquals(1, traces.suppressed(new IllegalArgumentException("y", failure())));
    }

    @Test
    void theMapIsClearedWhenItHoldsTooManyKeys() {
        for (int line = 0; line < 1100; line++) {
            assertEquals(0, traces.suppressed(failureAtLine(line)), "line " + line);
        }
        // Line 0 was forgotten when the map was cleared, so it is traced again.
        assertEquals(0, traces.suppressed(failureAtLine(0)));
    }
}
