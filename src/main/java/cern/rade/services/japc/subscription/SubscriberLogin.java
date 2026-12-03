package cern.rade.services.japc.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rbac.client.authentication.AuthenticationException;
import org.springframework.http.HttpStatus;

/**
 * Runs calls under the subscriber account. Its login failing is the service's fault, which the end user cannot fix:
 * an internal error, not the 401 of the user's own session.
 */
public final class SubscriberLogin {
    private SubscriberLogin() {
    }

    /**
     * Like {@link RbacSession#callAs(RbacSession, RbacSession.Action)}, with {@code subscriber} null when it is not configured.
     *
     * @throws RefusedException if the subscriber session cannot get a token
     */
    public static <T, E extends Exception> T callAs(RbacSession subscriber, RbacSession.Action<T, E> action) throws E {
        if (subscriber != null) {
            try {
                subscriber.applicationToken();
            } catch (AuthenticationException e) {
                throw new RefusedException(ErrorCode.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR,
                        "The subscriber account could not get an RBAC token", e);
            }
        }
        return RbacSession.callAs(subscriber, action);
    }
}
