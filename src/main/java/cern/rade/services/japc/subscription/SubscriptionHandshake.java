package cern.rade.services.japc.subscription;

import cern.rade.services.codec.CodecException;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.ErrorLog;
import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.format.Formats;
import cern.rade.services.japc.ratelimit.RateLimiter;
import cern.rade.services.japc.stats.Client;
import cern.rade.services.japc.stats.Operation;
import cern.rade.services.japc.stats.RequestMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.io.IOException;
import java.util.Map;

/**
 * What every subscription handshake does before its feature takes over: pick the format, apply the rate limit and the
 * per-user limit on open subscriptions, record the request, and answer a refusal in the client's format.
 */
public abstract class SubscriptionHandshake implements HandshakeInterceptor {
    private final RequestMetrics requestMetrics;
    private final RateLimiter rateLimiter;
    private final OpenSubscriptions subscriptions;
    private final Logger logger = LoggerFactory.getLogger(getClass());

    protected SubscriptionHandshake(RequestMetrics requestMetrics, RateLimiter rateLimiter, OpenSubscriptions subscriptions) {
        this.requestMetrics = requestMetrics;
        this.rateLimiter = rateLimiter;
        this.subscriptions = subscriptions;
    }

    @Override
    public final boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
        long start = System.nanoTime();
        Client client = Client.of(((ServletServerHttpRequest) request).getServletRequest());
        boolean accepted = false;
        try {
            accepted = handshake(request, response, attributes, client);
            return accepted;
        } finally {
            int status = accepted ? HttpStatus.SWITCHING_PROTOCOLS.value() : ((ServletServerHttpResponse) response).getServletResponse().getStatus();
            requestMetrics.record(client, Operation.SUBSCRIBE, request.getURI().getPath(), status, start);
        }
    }

    private boolean handshake(ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> attributes, Client client) throws Exception {
        Format format = Formats.forHandshake(request.getHeaders());
        if (format == null) {
            rejectClient(Formats.preferred(), request, response, HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Sec-WebSocket-Protocol must be one of " + Formats.subprotocols(), null);
            return false;
        }
        try {
            rateLimiter.check(client.user(), ((ServletServerHttpResponse) response).getServletResponse());
            rateLimiter.checkSubscriptions(client.user(), subscriptions.count(client.user()));
            return join(format, request, response, attributes, client);
        } catch (Exception e) {
            rejectClient(format, request, response, ErrorCode.httpStatus(e), ErrorCode.of(e), ErrorCode.message(e), e);
            return false;
        }
    }

    /**
     * Accepts or refuses the subscription. It refuses by answering through {@link #rejectClient} and returning false, or
     * by throwing, which is answered from the exception.
     *
     * @param attributes what the connection handler needs, see {@link SessionAttributes}
     */
    protected abstract boolean join(Format format, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> attributes, Client client) throws Exception;

    protected void rejectClient(Format format, ServerHttpRequest request, ServerHttpResponse response, HttpStatusCode status, ErrorCode errorCode, String message, Throwable cause) throws CodecException, IOException {
        String origin = "GET " + request.getURI().getPath();
        String clientMessage = ErrorLog.log(logger, "Subscription handshake " + origin, status, message, cause);
        errorCode.count("websocket", status);
        format.writeError(response, status, errorCode, origin, clientMessage);
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
    }
}
