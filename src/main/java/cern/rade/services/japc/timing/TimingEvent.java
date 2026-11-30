package cern.rade.services.japc.timing;

import java.util.Arrays;
import java.util.Optional;

/**
 * The live events of a timing domain that clients can subscribe to, named as in the last segment of the WebSocket path.
 */
public enum TimingEvent {
    START_CYCLE("start-cycle"),
    ACQUISITION_READY("acquisition-ready"),
    ACTIVE_USERS("active-users"),
    SUPERCYCLE("supercycle"),
    LSA_CYCLES("lsa-cycles");

    private final String path;

    TimingEvent(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static Optional<TimingEvent> of(String path) {
        return Arrays.stream(values()).filter(event -> event.path.equals(path)).findFirst();
    }
}
