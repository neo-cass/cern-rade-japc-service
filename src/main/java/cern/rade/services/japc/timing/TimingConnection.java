package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.rade.services.codec.CodecException;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.ErrorLog;
import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.stats.Client;
import cern.rade.services.japc.subscription.SessionAttributes;
import cern.rade.services.japc.subscription.SubscriptionConnection;
import cern.rade.services.japc.subscription.SubscriptionInfo;
import cern.rade.services.japc.subscription.UserAccess;
import cern.timing.client.TimingValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Streams one timing event of one domain to one WebSocket client, from the shared listener. The client has its own
 * bounded queue, which drops the oldest value when the client is too slow.
 */
public class TimingConnection implements SubscriptionConnection {
    static final String DOMAIN = "timingDomain";
    static final String EVENT = "timingEvent";
    static final String ENCODER = "timingEncoder";
    static final String USER = "timingUser";

    private final Logger logger = LoggerFactory.getLogger(TimingConnection.class);
    private final TimingListeners listeners;
    private final LinkedBlockingQueue<TimingValue<?>> queue;
    private final ExecutorService sendService = Executors.newSingleThreadExecutor();
    private final AtomicBoolean released = new AtomicBoolean();
    private ConcurrentWebSocketSessionDecorator session;
    private Runnable leave = () -> {
    };
    private String origin;
    private Format format;
    private TimingEncoder encoder;
    private CernTimingDomain domain;
    private TimingEvent event;
    private final String requiredRole;
    private UserAccess access;

    public TimingConnection(TimingListeners listeners, int queueSize, String requiredRole) {
        this.listeners = listeners;
        this.requiredRole = requiredRole;
        this.queue = new LinkedBlockingQueue<>(queueSize);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        this.session = (ConcurrentWebSocketSessionDecorator) session;
        this.origin = "GET " + session.getUri().getPath();
        this.format = (Format) session.getAttributes().get(SessionAttributes.FORMAT);
        this.encoder = (TimingEncoder) session.getAttributes().get(ENCODER);
        this.domain = (CernTimingDomain) session.getAttributes().get(DOMAIN);
        this.event = (TimingEvent) session.getAttributes().get(EVENT);
        this.access = new UserAccess((RbacSession) session.getAttributes().get(USER), requiredRole);
        try {
            leave = listeners.join(domain, event, this::enqueue);
        } catch (Exception e) {
            close(ErrorCode.of(e).closeStatus(logError(e)));
            return;
        }
        sendService.submit(this::sendUpdates);
    }

    private void enqueue(TimingValue<?> value) {
        while (!queue.offer(value)) {
            if (queue.poll() != null) {
                logger.debug("Timing {}: queue full, dropped oldest update", origin);
            }
        }
    }

    private void sendUpdates() {
        while (session.isOpen() && !Thread.currentThread().isInterrupted()) {
            try {
                session.sendMessage(frame(queue.take()));
            } catch (InterruptedException e) {
                return;
            } catch (IOException e) {
                logger.warn("Timing {} ({}): could not send to client: {}", getId(), origin, e.getMessage());
                close(CloseStatus.SERVER_ERROR);
            } catch (Exception e) {
                close(ErrorCode.of(e).closeStatus(logError(e)));
            }
        }
    }

    // A value that holds an exception is an error for the client, which stays subscribed.
    private WebSocketMessage<?> frame(TimingValue<?> value) throws CodecException {
        if (value.hasException()) {
            Exception e = TimingViews.error(value);
            return format.errorFrame(ErrorCode.of(e), origin, logError(e));
        }
        return encoder.dataFrame(TimingViews.data(value));
    }

    /**
     * @return the message to send to the client
     */
    private String logError(Exception e) {
        HttpStatusCode status = ErrorCode.httpStatus(e);
        ErrorCode.of(e).count("websocket", status);
        return ErrorLog.log(logger, "Timing " + getId() + " (" + origin + ")", status, e);
    }

    private void close(CloseStatus closeStatus) {
        try {
            closeSession(closeStatus);
        } catch (IOException e) {
            logger.warn("Timing {} ({}): could not close: {}", getId(), origin, e.getMessage());
        }
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) {
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        this.session.close();
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
        release(closeStatus);
    }

    @Override
    public void release(CloseStatus closeStatus) {
        if (released.compareAndSet(false, true)) {
            sendService.shutdownNow();
            leave.run();
            logger.info("Timing {} has been closed with reason {}", getId(), closeStatus.getReason());
        }
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    @Override
    public void ping() throws IOException {
        session.sendMessage(new PingMessage());
    }

    /**
     * Closes the connection once the user's session was revoked or ended, its {@code Token} expired, or its renewed token
     * lost the required role.
     */
    @Override
    public void checkAccess() {
        try {
            access.renew();
        } catch (Exception e) {
            close(ErrorCode.of(e).closeStatus(logError(e)));
        }
    }

    @Override
    public void closeSession(CloseStatus closeStatus) throws IOException {
        session.close(closeStatus);
    }

    @Override
    public String getId() {
        return session.getId();
    }

    @Override
    public SubscriptionInfo info() {
        Client client = (Client) session.getAttributes().get(SessionAttributes.CLIENT);
        return new SubscriptionInfo(getId(), "timing/" + domain.getName() + "/" + event.path(), "", format.subprotocol(),
                client.user(), client.address(), (Instant) session.getAttributes().get(SessionAttributes.OPENED_AT));
    }
}
