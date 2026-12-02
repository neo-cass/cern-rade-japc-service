package cern.rade.services.japc.parameter.subscription;

import cern.japc.core.ParameterException;
import cern.rade.services.codec.CodecException;
import cern.rade.services.japc.parameter.Fields;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.ErrorLog;
import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.stats.Client;
import cern.rade.services.japc.subscription.SessionAttributes;
import cern.rade.services.japc.subscription.SubscriptionConnection;
import cern.rade.services.japc.subscription.SubscriptionInfo;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Streams the latest values of one subscription to one WebSocket client.
 */
public class SubscriptionWebSocketHandler implements SubscriptionConnection {
    private final Logger logger = LoggerFactory.getLogger(SubscriptionWebSocketHandler.class);
    private final long updateWaitMillis;
    protected ConcurrentWebSocketSessionDecorator session;
    protected String ID;
    protected SubscriptionService subscriptionService;
    protected SubscriptionAccess access;
    protected Format format;
    protected String origin;
    protected List<String> fields;
    private final ExecutorService sendService = Executors.newSingleThreadExecutor();
    private final AtomicBoolean released = new AtomicBoolean();

    public SubscriptionWebSocketHandler(Duration updateWaitTimeout) {
        this.updateWaitMillis = updateWaitTimeout.toMillis();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        this.session = (ConcurrentWebSocketSessionDecorator) session;
        this.ID = session.getId();
        this.subscriptionService = (SubscriptionService) this.session.getAttributes().get(SessionAttributes.SUBSCRIPTION_SERVICE);
        this.access = (SubscriptionAccess) this.session.getAttributes().get(SessionAttributes.ACCESS);
        this.format = (Format) this.session.getAttributes().get(SessionAttributes.FORMAT);
        this.origin = "GET " + session.getUri().getPath();
        this.fields = (List<String>) this.session.getAttributes().get(SessionAttributes.FIELDS);
        streamData();
    }

    private void streamData() {
        sendService.submit(this::iterativelySendData);
    }
    private void iterativelySendData(){
        boolean sendHeldValue = true;
        while(session.isOpen() && !released.get() && !Thread.currentThread().isInterrupted()){
            boolean waitForUpdate = !sendHeldValue;
            sendHeldValue = false;
            try {
                sendData(waitForUpdate);
            } catch (ParameterException e) {
                sendError(e, logError(e));
            } catch (IOException e) {
                logger.warn("Subscription {} ({}): could not send to client: {}", ID, origin, e.getMessage());
                close(CloseStatus.SERVER_ERROR);
            } catch (Exception e) {
                close(ErrorCode.of(e).closeStatus(logError(e)));
            }
        }
    }

    private void sendData(boolean waitForUpdate) throws IOException, CodecException, ParameterException {
        if (waitForUpdate && !subscriptionService.awaitUpdate(updateWaitMillis)) {
            return;
        }
        SubscriptionService.Latest latest = subscriptionService.latest();
        session.sendMessage(format.dataFrame(Fields.select(latest.value(), fields), latest.header(), session.getAttributes()));
        Metrics.counter("japc.subscription.updates.sent", "format", format.subprotocol()).increment();
    }

    /**
     * @return the message to send to the client
     */
    private String logError(Exception e) {
        HttpStatusCode status = ErrorCode.httpStatus(e);
        ErrorCode.of(e).count("websocket", status);
        return ErrorLog.log(logger, "Subscription " + ID + " (" + origin + ")", status, e);
    }

    private void sendError(Exception e, String message) {
        try {
            session.sendMessage(format.errorFrame(ErrorCode.of(e), origin, message));
        } catch (Exception sendException) {
            logger.warn("Subscription {} ({}): could not send error to client: {}", ID, origin, sendException.getMessage());
            close(ErrorCode.of(e).closeStatus(message));
        }
    }

    private void close(CloseStatus closeStatus) {
        try {
            closeSession(closeStatus);
        } catch (IOException e) {
            logger.warn("Subscription {} ({}): could not close: {}", ID, origin, e.getMessage());
        }
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) throws Exception {

    }
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        this.session.close();
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) throws Exception {
        release(closeStatus);
    }

    /**
     * Stops the JAPC subscription and the sending thread. Safe to call more than once, e.g. when a dead connection is
     * cleaned up before, or without, the container reporting it closed.
     */
    @Override
    public void release(CloseStatus closeStatus) {
        if (released.compareAndSet(false, true)) {
            sendService.shutdownNow();
            subscriptionService.stopSubscription();
            logger.info("Subscription with ID {} has been closed with reason {}", ID, closeStatus.getReason());
        }
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    @Override
    public void ping() throws IOException {
        PingMessage pingMessage = new PingMessage();
        session.sendMessage(pingMessage);
    }

    /**
     * Closes the connection if the user may no longer have this subscription.
     */
    @Override
    public void checkAccess() {
        try {
            access.require();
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
        return ID;
    }

    @Override
    public SubscriptionInfo info() {
        Client client = (Client) session.getAttributes().get(SessionAttributes.CLIENT);
        return new SubscriptionInfo(ID, subscriptionService.getParameterName(), subscriptionService.getSelectorName(),
                format.subprotocol(), client.user(), client.address(),
                (Instant) session.getAttributes().get(SessionAttributes.OPENED_AT));
    }
}
