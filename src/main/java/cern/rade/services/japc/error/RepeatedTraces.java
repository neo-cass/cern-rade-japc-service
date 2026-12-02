package cern.rade.services.japc.error;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Tells whether an exception was already logged with its stack trace recently, so that a failure repeating thousands of
 * times does not flood the log. Two exceptions are the same failure if they have the same class and the same first stack
 * frame of their root cause.
 */
final class RepeatedTraces {
    private static final long WINDOW_NANOS = TimeUnit.MINUTES.toNanos(10);
    private static final int MAX_KEYS = 1000;

    private record Seen(long tracedAt, int suppressed) {
    }

    private final LongSupplier nanos;
    private final Map<String, Seen> seen = new ConcurrentHashMap<>();

    RepeatedTraces(LongSupplier nanos) {
        this.nanos = nanos;
    }

    /**
     * @return 0 if this occurrence is to be logged with its trace, else the number of occurrences since the last trace,
     * this one included
     */
    int suppressed(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        StackTraceElement[] frames = root.getStackTrace();
        String key = e.getClass().getName() + " " + (frames.length == 0 ? "" : frames[0]);
        long now = nanos.getAsLong();
        if (seen.size() > MAX_KEYS) {
            seen.clear();
        }
        int[] suppressed = new int[1];
        seen.compute(key, (k, previous) -> {
            if (previous == null || now - previous.tracedAt() >= WINDOW_NANOS) {
                suppressed[0] = 0;
                return new Seen(now, 0);
            }
            suppressed[0] = previous.suppressed() + 1;
            return new Seen(previous.tracedAt(), suppressed[0]);
        });
        return suppressed[0];
    }
}
