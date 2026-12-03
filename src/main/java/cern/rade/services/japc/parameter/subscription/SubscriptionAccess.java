package cern.rade.services.japc.parameter.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.subscription.UserAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

/**
 * Whether a client may keep its subscription. When the client joins and again each time the user's token is renewed,
 * RBAC must allow the user to subscribe to the device, on top of the {@link UserAccess} checks, so a changed access rule
 * ends the subscription. Devices only see the subscriber account, so the log line of each check is the record of who
 * received the data.
 */
final class SubscriptionAccess {
    private static final Logger logger = LoggerFactory.getLogger(SubscriptionAccess.class);
    private final RbacSession user;
    private final UserAccess userAccess;
    private final ParameterAddress address;
    private boolean joined;

    SubscriptionAccess(RbacSession user, String requiredRole, ParameterAddress address) {
        this.user = user;
        this.userAccess = new UserAccess(user, requiredRole);
        this.address = address;
    }

    /**
     * @throws RefusedException if the renewed token lacks the required role or RBAC refuses the user; a session that
     *                          was revoked or has ended is an RBAC authentication error
     */
    synchronized void require() {
        if (!userAccess.renew()) {
            return;
        }
        boolean authorized = user.maySubscribe(address.device(), address.property());
        logger.info("Subscription {}: user={}, parameter={}, selector={}, authorized={}",
                joined ? "recheck" : "join", user.user(), address.parameterName(), address.selector(), authorized);
        if (!authorized) {
            userAccess.forgetRenewal();
            throw new RefusedException(ErrorCode.SUBSCRIBE_DENIED, HttpStatus.FORBIDDEN, "RBAC does not allow " + user.user()
                    + " to subscribe to " + address.parameterName() + ": the device's access rules give none of the user's roles the Monitor operation");
        }
        joined = true;
    }
}
