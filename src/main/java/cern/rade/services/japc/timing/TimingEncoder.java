package cern.rade.services.japc.timing;

import cern.rade.services.japc.format.Format;
import org.springframework.web.socket.WebSocketMessage;

/**
 * Writes what the timing API returns in one wire format, for REST bodies and for WebSocket data frames. Errors are
 * written by the {@link Format} itself.
 */
public interface TimingEncoder {
    /**
     * @return the format this encoder writes
     */
    Format format();

    /**
     * @param body a value of {@link TimingViews}, or a list of them
     */
    byte[] encode(Object body);

    WebSocketMessage<?> dataFrame(TimingViews.Data data);
}
