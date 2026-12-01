package cern.rade.services.japc.parameter.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.parameter.ParameterAddress;
import cern.rade.services.japc.rbac.RbacSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Whether a client may keep its subscription. RBAC is asked when the client joins and again each time the user's token
 * is renewed, so a removed role, or a session that was revoked or has ended, ends the subscription. Devices only see
 * the subscriber account, so the log line of each check is the record of who received the data.
 */
final class SubscriptionAccess {
    private static final Logger logger = LoggerFactory.getLogger(SubscriptionAccess.class);
    private final RbacSession user;
    private final ParameterAddress address;
    private Instant checkedTokenExpiry;

    SubscriptionAccess(RbacSession user, ParameterAddress address) {
        this.user = user;
        this.address = address;
    }

    /**
     * @throws RefusedException if RBAC refuses the user; a session that was revoked or has ended is an RBAC
     *                               authentication error
     */
    synchronized void require() {
        // Renews an expired token, which is what makes the next check necessary
        user.applicationToken();
        Instant tokenExpiry = user.tokenExpiry();
        if (tokenExpiry.equals(checkedTokenExpiry)) {
            return;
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
