package cern.rade.services.japc.parameter.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.rbac.RbacProperties;
import cern.rade.services.japc.rbac.RbacSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Whether a client may keep its subscription. When the client joins and again each time the user's token is renewed,
 * the token must carry the service's required role and RBAC must allow the user to subscribe to the device, so a removed
 * role, a changed access rule, or a session that was revoked or has ended, ends the subscription. Devices only see the
 * subscriber account, so the log line of each check is the record of who received the data.
 */
final class SubscriptionAccess {
    private static final Logger logger = LoggerFactory.getLogger(SubscriptionAccess.class);
    private final RbacSession user;
    private final String requiredRole;
    private final ParameterAddress address;
    private Instant checkedTokenExpiry;

    SubscriptionAccess(RbacSession user, String requiredRole, ParameterAddress address) {
        this.user = user;
        this.requiredRole = requiredRole;
        this.address = address;
    }

    /**
     * @throws RefusedException if the renewed token lacks the required role or RBAC refuses the user; a session that
     *                          was revoked or has ended is an RBAC authentication error
     */
    synchronized void require() {
        // Renews an expired token, which is what makes the next check necessary
        user.applicationToken();
        Instant tokenExpiry = user.tokenExpiry();
        if (tokenExpiry.equals(checkedTokenExpiry)) {
            return;
        }
        if (!user.roles().contains(requiredRole)) {
            throw new RefusedException(ErrorCode.RBAC_ERROR, HttpStatus.FORBIDDEN, RbacProperties.roleRequired(requiredRole));
        }
        boolean authorized = user.maySubscribe(address.device(), address.property());
        logger.info("Subscription {}: user={}, parameter={}, selector={}, authorized={}",
                checkedTokenExpiry == null ? "join" : "recheck", user.user(), address.parameterName(), address.selector(), authorized);
        if (!authorized) {
            throw new RefusedException(ErrorCode.SUBSCRIBE_DENIED, HttpStatus.FORBIDDEN, "RBAC does not allow " + user.user()
                    + " to subscribe to " + address.parameterName() + ": the device's access rules give none of the user's roles the Monitor operation");
        }
        checkedTokenExpiry = tokenExpiry;
    }
}
