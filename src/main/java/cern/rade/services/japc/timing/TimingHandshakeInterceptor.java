package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.rade.services.japc.ApiPaths;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.ratelimit.RateLimiter;
import cern.rade.services.japc.security.RbacAuthentication;
import cern.rade.services.japc.stats.Client;
import cern.rade.services.japc.stats.RequestMetrics;
import cern.rade.services.japc.subscription.OpenSubscriptions;
import cern.rade.services.japc.subscription.SessionAttributes;
import cern.rade.services.japc.subscription.SubscriptionHandshake;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriTemplate;

import java.time.Clock;
import java.util.Map;

/**
 * Validates the handshake of a timing subscription: the domain, the event and a format that has a timing encoder.
 */
@Component
public class TimingHandshakeInterceptor extends SubscriptionHandshake {
    private static final UriTemplate EVENT_PATH = new UriTemplate("/domains/{domain:[^/]+}/{event:[^/]+}");
    private final TimingEncoders encoders;
    private final Clock clock;

    public TimingHandshakeInterceptor(RequestMetrics requestMetrics, RateLimiter rateLimiter, OpenSubscriptions subscriptions,
                                      TimingEncoders encoders, Clock clock) {
        super(requestMetrics, rateLimiter, subscriptions);
        this.encoders = encoders;
        this.clock = clock;
    }

    @Override
    protected boolean join(Format format, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> attributes, Client client) throws Exception {
        HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
        String path = ApiPaths.stripWebSocketBase(request.getURI().getPath().substring(servletRequest.getContextPath().length()));
        if (path == null || !EVENT_PATH.matches(path)) {
            return reject(format, request, response, HttpStatus.NOT_FOUND, "Timing subscription path not recognized: " + request.getURI().getPath());
        }
        Map<String, String> vars = EVENT_PATH.match(path);
        if (!CernTimingDomain.exists(vars.get("domain"))) {
            return reject(format, request, response, HttpStatus.NOT_FOUND, "Unknown timing domain " + vars.get("domain"));
        }
        TimingEvent event = TimingEvent.of(vars.get("event")).orElse(null);
        if (event == null) {
            return reject(format, request, response, HttpStatus.NOT_FOUND, "Unknown timing event " + vars.get("event"));
        }
        TimingEncoder encoder = encoders.forFormat(format);
        if (encoder == null) {
            return reject(format, request, response, HttpStatus.NOT_ACCEPTABLE, "Timing events are not available in the " + format.subprotocol() + " format");
        }
        attributes.put(TimingConnection.DOMAIN, CernTimingDomain.valueOf(vars.get("domain")));
        attributes.put(TimingConnection.EVENT, event);
        attributes.put(TimingConnection.ENCODER, encoder);
        attributes.put(TimingConnection.USER, RbacAuthentication.required());
        attributes.put(SessionAttributes.FORMAT, format);
        attributes.put(SessionAttributes.CLIENT, client);
        attributes.put(SessionAttributes.OPENED_AT, clock.instant());
        return true;
    }

    private boolean reject(Format format, ServerHttpRequest request, ServerHttpResponse response, HttpStatus status, String message) throws Exception {
        rejectClient(format, request, response, status, ErrorCode.BAD_REQUEST, message, null);
        return false;
    }
}
