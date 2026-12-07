package cern.rade.services.japc.parameter.subscription;

import cern.rade.services.japc.ApiPaths;
import cern.rade.services.japc.parameter.Fields;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.parameter.ParameterProvider;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.ratelimit.RateLimiter;
import cern.rade.services.japc.rbac.RbacProperties;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.security.RbacAuthentication;
import cern.rade.services.japc.stats.Client;
import cern.rade.services.japc.stats.RequestMetrics;
import cern.rade.services.japc.subscription.OpenSubscriptions;
import cern.rade.services.japc.subscription.SessionAttributes;
import cern.rade.services.japc.subscription.SubscriptionHandshake;
import cern.rade.services.japc.subscription.SubscriptionProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.util.UriTemplate;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Validates a WebSocket handshake, asks RBAC whether the user may subscribe and starts the JAPC subscription, under the
 * subscriber account, before the connection is upgraded.
 */
@Component
public class SubscriptionHandshakeInterceptor extends SubscriptionHandshake {
    private static final UriTemplate FIELD_PATH = new UriTemplate("/{device:[^/]+}/{property:[^/]+}/{field:[^/]+}");
    private static final UriTemplate PROPERTY_PATH = new UriTemplate("/{device:[^/]+}/{property:[^/]+}");
    private static final UriTemplate DEVICE_PATH = new UriTemplate("/{device:[^/]+}");
    private final Clock clock;
    private final SubscriptionProperties properties;
    private final ParameterProvider parameters;
    private final RbacSession subscriber;
    private final String requiredRole;
    private final Logger logger = LoggerFactory.getLogger(SubscriptionHandshakeInterceptor.class);

    public SubscriptionHandshakeInterceptor(RequestMetrics requestMetrics, RateLimiter rateLimiter,
                                            OpenSubscriptions subscriptions, Clock clock,
                                            SubscriptionProperties properties, ParameterProvider parameters,
                                            ObjectProvider<RbacSession> subscriberSession, RbacProperties rbac) {
        super(requestMetrics, rateLimiter, subscriptions);
        this.clock = clock;
        this.properties = properties;
        this.parameters = parameters;
        this.subscriber = subscriberSession.getIfAvailable();
        this.requiredRole = rbac.requiredRole();
    }

    @Override
    protected boolean join(Format format, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> attributes, Client client) throws Exception {
        HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
        HttpHeaders headers = request.getHeaders();
        HttpHeaders retHeaders = response.getHeaders();
        String path = ApiPaths.stripWebSocketBase(request.getURI().getPath().substring(servletRequest.getContextPath().length()));
        String selector = servletRequest.getParameter("selector");

        String headerProperty = path != null && DEVICE_PATH.matches(path) ? format.propertyFromHeaders(headers) : null;
        Map<String, String> vars;
        if (path != null && FIELD_PATH.matches(path)){
            vars = FIELD_PATH.match(path);
        }
        else if (path != null && PROPERTY_PATH.matches(path)){
            vars = PROPERTY_PATH.match(path);
        }
        else if (headerProperty != null){
            vars = new HashMap<>(DEVICE_PATH.match(path));
            vars.put("property", headerProperty);
        }
        else{
            rejectClient(format, request, response, HttpStatus.NOT_FOUND, ErrorCode.BAD_REQUEST, "Subscription path not recognized for " + format.subprotocol() + ": " + request.getURI().getPath(), null);
            return false;
        }
        String property = vars.get("property");
        String field = vars.get("field");

        ParameterAddress address = new ParameterAddress(vars.get("device"), property, field, selector);
        SubscriptionAccess access = new SubscriptionAccess(RbacAuthentication.required(), requiredRole, address);
        access.require();
        SubscriptionService subscriptionService = new SubscriptionService(parameters, address, subscriber, properties);
        subscriptionService.execute();
        try {
            attributes.put(SessionAttributes.SUBSCRIPTION_SERVICE, subscriptionService);
            attributes.put(SessionAttributes.ACCESS, access);
            servletRequest.setAttribute(SessionAttributes.SUBSCRIPTION_SERVICE, subscriptionService);
            attributes.put(SessionAttributes.FORMAT, format);
            attributes.put(SessionAttributes.CLIENT, client);
            attributes.put(SessionAttributes.OPENED_AT, clock.instant());
            List<String> fields = Fields.parse(servletRequest.getParameter("fields"));
            if (fields != null){
                attributes.put(SessionAttributes.FIELDS, fields);
            }
            format.prepareSubscription(servletRequest, retHeaders, property, field, Fields.select(subscriptionService.latest().value(), fields), subscriptionService::valueDescriptor, attributes);
            return true;
        } catch (Exception e) {
            subscriptionService.stopSubscription();
            throw e;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        // The JAPC subscription starts in beforeHandshake; if the upgrade then fails, no handler will ever stop it.
        if (exception != null && request instanceof ServletServerHttpRequest servletRequest
                && servletRequest.getServletRequest().getAttribute(SessionAttributes.SUBSCRIPTION_SERVICE) instanceof SubscriptionService subscriptionService) {
            logger.warn("Subscription handshake {} failed after subscribing: {}", request.getURI().getPath(), exception.getMessage());
            subscriptionService.stopSubscription();
        }
    }
}
