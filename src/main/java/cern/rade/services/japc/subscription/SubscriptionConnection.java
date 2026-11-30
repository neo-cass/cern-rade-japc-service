package cern.rade.services.japc.subscription;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;

import java.io.IOException;

/**
 * One client connection of a {@link SubscriptionManager}: it sends the client its updates, answers for its entry in the
 * admin panel and can be pinged, checked and closed.
 */
public interface SubscriptionConnection extends WebSocketHandler {
    String getId();

    SubscriptionInfo info();

    void ping() throws IOException;

    /**
     * Closes the connection if the client may no longer have it. Does nothing for a connection that is not re-checked.
     */
    default void checkAccess() {
    }

    void closeSession(CloseStatus closeStatus) throws IOException;

    /**
     * Stops what feeds the connection. Safe to call more than once.
     */
    void release(CloseStatus closeStatus);
}
