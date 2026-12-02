package cern.rade.services.japc.parameter.subscription;

import cern.japc.core.*;
import cern.japc.core.factory.SelectorFactory;
import cern.japc.value.ParameterValue;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.parameter.ParameterProvider;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.subscription.SubscriptionProperties;
import cern.rbac.client.authentication.AuthenticationException;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;


import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs one JAPC subscription and queues its updates for a single client.
 */
public class SubscriptionService implements ParameterValueListener {
    private final ParameterProvider parameters;
    private final String parameterName;
    private final String device;
    private final String property;
    private final String selectorName;
    private Parameter parameter;
    private Selector selector;
    private final RbacSession subscriber;
    private volatile Latest latest;
    private SubscriptionHandle sh;
    private LinkedBlockingQueue<Update> valueQueue;
    private final int queueSize;
    private final long firstUpdateTimeout;
    private boolean executed = false;
    private final Logger logger = LoggerFactory.getLogger(SubscriptionService.class);
    /**
     * @param subscriber the session the subscription runs under: the subscriber account, or none when it is not configured
     */
    public SubscriptionService(ParameterProvider parameters, ParameterAddress address, RbacSession subscriber,
                               SubscriptionProperties properties){
        this.parameters = parameters;
        this.parameterName = address.parameterName();
        this.device = address.device();
        this.property = address.property();
        this.selectorName = address.selector();
        this.subscriber = subscriber;
        this.queueSize = properties.queueSize();
        this.firstUpdateTimeout = properties.firstUpdateTimeout().toMillis();
    }

    public void init() {
        this.parameter = parameters.newParameter(parameterName);
        this.selector = SelectorFactory.newSelector(selectorName);
        this.sh = parameter.createSubscription(selector, this);
        this.valueQueue = new LinkedBlockingQueue<>(queueSize);
    }

    private void subscribe() throws ParameterException {
        RbacSession.runAs(subscriber, sh::startMonitoring);
    }

    public void stopSubscription() {
        sh.stopMonitoring();
    }

    @Override
    public void valueReceived(String parameterName, AcquiredParameterValue value) {
        enqueue(new Update(value, null));
    }

    @Override
    public void exceptionOccured(String parameterName, String description, ParameterException exception) {
        logger.debug("JAPC subscription to {} reported {}: {}", parameterName, description, exception.getOriginalMessage());
        enqueue(new Update(null, exception));
    }

    private void enqueue(Update update) {
        while (!valueQueue.offer(update)) {
            if (valueQueue.poll() != null) {
                Metrics.counter("japc.subscription.updates.dropped").increment();
                logger.debug("JAPC subscription to {}: queue full, dropped oldest update", parameterName);
            }
        }
    }

    /**
     * Waits for the next update from the subscription and makes it the latest value.
     * @param timeout the amount of time to wait in milliseconds for an update before timing out.
     * @return true if a new value is available, false if the timeout was reached
     * @throws ParameterException if the subscription reported an exception instead of a value
     */
    public boolean awaitUpdate(long timeout) throws ParameterException {
        if(!isMonitoring()){throw new RuntimeException("SubscriptionService not initialised");}
        Update update;
        try {
            update = valueQueue.poll(timeout, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        if (update == null){return false;}
        if (update.exception() != null){throw update.exception();}
        latest = new Latest(update.value().getValue(), update.value().getHeader());
        return true;
    }

    /**
     * Initialises the subscription, starts monitoring and waits for the first update.
     * @throws ParameterException if the subscription could not be started, reported an exception, or sent no first update in time.
     * @throws RefusedException if the device refuses the subscriber account, or the subscriber account cannot log in
     */
    public void execute() throws ParameterException {
        init();
        try {
            subscribe();
            if (!awaitUpdate(firstUpdateTimeout)) {
                throw new ParameterException(parameterName, "No first update from " + parameterName + " within " + firstUpdateTimeout + " ms", new TimeoutException());
            }
        } catch (RuntimeException e) {
            stopSubscription();
            if (subscriber != null) {
                // This service only uses the subscriber's token, so an AuthenticationException is its own login failing,
                // which the end user cannot fix: an internal error, not the 401 of the user's session
                if (e instanceof AuthenticationException) {
                    throw new RefusedException(ErrorCode.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR,
                            "The subscriber account could not get an RBAC token", e);
                }
                if (ErrorCode.of(e) == ErrorCode.RBAC_ERROR) {
                    throw subscriberDenied(e);
                }
            }
            throw e;
        }
        this.executed = true;
    }

    private RefusedException subscriberDenied(RuntimeException cause) {
        return new RefusedException(ErrorCode.SUBSCRIBER_DENIED, HttpStatus.FORBIDDEN,
                "The device " + device + " refuses this service the subscription to " + device + "/" + property
                        + ": the device owner must add an access rule on " + device + "/" + property + " that gives the role "
                        + String.join(", ", subscriber.roles()) + " the Monitor operation, on the role alone (no location or application)", cause);
    }

    public Latest latest() {
        if(!isExecuted()){throw new RuntimeException("SubscriptionService not initialised");}
        return latest;
    }

    public boolean isExecuted() {
        return executed;
    }

    public boolean isMonitoring() {
        return sh.isMonitoring();
    }

    public String getParameterName() {
        return parameterName;
    }

    public String getSelectorName() {
        return selectorName;
    }

    public record Latest(ParameterValue value, ValueHeader header) {
    }

    private record Update(AcquiredParameterValue value, ParameterException exception) {
    }
}
