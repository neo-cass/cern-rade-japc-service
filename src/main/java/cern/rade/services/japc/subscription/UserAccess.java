package cern.rade.services.japc.subscription;

import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.error.RefusedException;
import cern.rade.services.japc.rbac.RbacProperties;
import cern.rade.services.japc.rbac.RbacSession;
import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * What every subscription checks about its user: the token is renewed when it has expired, and each renewed token must
 * carry the service's required role, so a removed role, or a session that was revoked or has ended, ends the subscription.
 */
public final class UserAccess {
    private final RbacSession user;
    private final String requiredRole;
    private Instant checkedTokenExpiry;

    public UserAccess(RbacSession user, String requiredRole) {
        this.user = user;
        this.requiredRole = requiredRole;
    }

    /**
     * @return whether the token was renewed since the last call, the moment for checks that depend on the token
     * @throws RefusedException if the renewed token lacks the required role
     * @throws cern.rbac.client.authentication.AuthenticationException if the session was revoked or has ended
     */
    public synchronized boolean renew() {
        user.applicationToken();
        Instant tokenExpiry = user.tokenExpiry();
        if (tokenExpiry.equals(checkedTokenExpiry)) {
            return false;
        }
        if (!user.roles().contains(requiredRole)) {
            throw new RefusedException(ErrorCode.ROLE_MISSING, HttpStatus.FORBIDDEN, RbacProperties.roleRequired(requiredRole));
        }
        checkedTokenExpiry = tokenExpiry;
        return true;
    }

    /**
     * Makes the next {@link #renew()} report the current token as renewed again, for a caller whose own check of it failed.
     */
    public synchronized void forgetRenewal() {
        checkedTokenExpiry = null;
    }
}
