package cern.rade.services.japc.subscription;


import cern.rade.services.japc.format.Formats;
import jakarta.websocket.Session;
import org.apache.tomcat.websocket.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.Closeable;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * Creates a connection handler for each client of one feature and keeps the connections alive by pinging clients. The
 * same ping re-checks that each client may still have its subscription.
 */
public class SubscriptionManager implements WebSocketHandler, SubProtocolCapable, Closeable, SubscriptionRegistry {
    private static final CloseStatus CLOSED_BY_ADMIN = CloseStatus.NORMAL.withReason("Closed by admin");
    private static final CloseStatus PING_FAILED = CloseStatus.SESSION_NOT_RELIABLE.withReason("Could not ping client");
    private final SubscriptionProperties properties;
    private final Supplier<? extends SubscriptionConnection> connections;
    private final ConcurrentHashMap<WebSocketSession, SubscriptionConnection> handlers = new ConcurrentHashMap<>();
    private final ScheduledExecutorService pingSchedulerService = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService pingService = Executors.newCachedThreadPool();
    private final Logger logger = LoggerFactory.getLogger(SubscriptionManager.class);

    public SubscriptionManager(SubscriptionProperties properties, Supplier<? extends SubscriptionConnection> connections) {
        this.properties = properties;
        this.connections = connections;
        pingSchedulerService.scheduleAtFixedRate(this::pingSockets, 0, properties.pingInterval().toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public List<String> getSubProtocols() {
        return Formats.subprotocols();
    }
    public void pingSockets(){
        handlers.forEach((session, handler) -> pingService.submit(() -> keepAlive(session, handler)));
    }

    /**
     * Pings the client and checks its access, and removes the subscription if the ping cannot be sent. Clients that stop answering are closed
     * by Tomcat's read idle timeout (see {@link #afterConnectionEstablished}).
     */
    private void keepAlive(WebSocketSession session, SubscriptionConnection handler) {
        try {
            handler.ping();
            handler.checkAccess();
        } catch (IOException e) {
            removeDead(session, handler, PING_FAILED);
        }
    }

    private void removeDead(WebSocketSession session, SubscriptionConnection handler, CloseStatus status) {
        logger.warn("Subscription {}: {}, closing it", handler.getId(), status.getReason());
        try {
            handler.closeSession(status);
        } catch (IOException | IllegalStateException e) {
            logger.debug("Subscription {}: close failed: {}", handler.getId(), e.getMessage());
        }
        handler.release(status);
        handlers.remove(session);
    }
    public void clearSubscriptionHandlers() throws IOException{
        for (Map.Entry<WebSocketSession, SubscriptionConnection> entry : handlers.entrySet()) {
            SubscriptionConnection handler = entry.getValue();
            handler.closeSession(new CloseStatus(CloseStatus.GOING_AWAY.getCode(), "Cleanup from subscription manager"));
        }
    }
    @Override
    public void close() throws IOException {
        clearSubscriptionHandlers();
        pingService.shutdown();
        pingSchedulerService.shutdown();
    }

    //SubscriptionRegistry methods
    @Override
    public List<SubscriptionInfo> subscriptions() {
        return handlers.values().stream().map(SubscriptionConnection::info).toList();
    }

    @Override
    public boolean closeSubscription(String id) {
        for (SubscriptionConnection handler : handlers.values()) {
            if (handler.getId().equals(id)) {
                try {
                    handler.closeSession(CLOSED_BY_ADMIN);
                } catch (IOException e) {
                    logger.warn("Could not close subscription with ID {}", id, e);
                }
                return true;
            }
        }
        return false;
    }

    //WebSocketHandler methods
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        closeWhenClientGoesSilent(session);
        SubscriptionConnection handler = connections.get();
        this.handlers.put(session, handler);
        handler.afterConnectionEstablished(new ConcurrentWebSocketSessionDecorator(session, 32768, 32768));
    }

    // A handler can already be gone when its dead connection was removed by keepAlive, so these ignore unknown sessions.
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) throws Exception {
        WebSocketHandler handler = this.handlers.get(session);
        if (handler != null) {
            handler.handleMessage(session, message);
        }
    }

    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        WebSocketHandler handler = this.handlers.get(session);
        if (handler != null) {
            handler.handleTransportError(session, exception);
        }
    }

    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) throws Exception {
        WebSocketHandler handler = this.handlers.get(session);
        try {
            if (handler != null) {
                handler.afterConnectionClosed(session, closeStatus);
            }
        } finally {
            this.handlers.remove(session);
        }
    }

    public boolean supportsPartialMessages() {
        return false;
    }

    /**
     * Tomcat's session idle timeout only fires when nothing is read *and* nothing is written, and our pings are writes,
     * so it never fires. Its read idle timeout closes the session when the client sends nothing, pongs included.
     */
    private void closeWhenClientGoesSilent(WebSocketSession session) {
        if (session instanceof NativeWebSocketSession nativeSession) {
            Session tomcatSession = nativeSession.getNativeSession(Session.class);
            if (tomcatSession != null) {
                tomcatSession.getUserProperties().put(Constants.READ_IDLE_TIMEOUT_MS, properties.socketIdleTimeout().toMillis());
            }
        }
    }
}
