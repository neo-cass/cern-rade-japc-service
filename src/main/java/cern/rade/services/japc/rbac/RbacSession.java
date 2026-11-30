package cern.rade.services.japc.rbac;

import cern.rbac.client.authentication.AuthenticationException;
import cern.rbac.common.MasterToken;
import cern.rbac.common.RbaToken;
import cern.rbac.common.Role;
import cern.rbac.util.holder.MiddleTierRbaTokenHolder;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * An authenticated RBAC client of this service. It holds the application token used for JAPC calls and, when this
 * service performed the login, the master token used to renew it. Tokens the client presents itself were issued to
 * its machine, so RBAC refuses to renew them here: they are used until they expire. A session with a
 * {@link MasterLogin} gets a new master token when the old one expires; others end with it.
 */
public class RbacSession {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String id = UUID.randomUUID().toString();
    private final String handle = randomHandle();
    private final LoginType loginType;
    private final MasterLogin masterLogin;
    private final TokenRenewer renewer;
    private final Authorizer authorizer;
    private final ClientContext client;
    private final Clock clock;
    private final Instant created;
    private volatile MasterToken master;
    private volatile RbaToken token;
    private volatile Instant lastUsed;
    private volatile boolean revoked;
    private volatile boolean issued;

    /**
     * Renews the application token from the master token.
     */
    @FunctionalInterface
    public interface TokenRenewer {
        RbaToken renew(MasterToken master);
    }

    /**
     * Logs in again to obtain a new master token.
     */
    @FunctionalInterface
    public interface MasterLogin {
        MasterToken login();
    }

    /**
     * Asks RBAC whether the user of a token may subscribe to a property.
     */
    @FunctionalInterface
    public interface Authorizer {
        boolean isAuthorized(RbaToken token, String device, String property);
    }

    @FunctionalInterface
    public interface Action<T, E extends Exception> {
        T run() throws E;
    }

    @FunctionalInterface
    public interface VoidAction<E extends Exception> {
        void run() throws E;
    }

    RbacSession(LoginType loginType, RbaToken token, MasterToken master, MasterLogin masterLogin,
                TokenRenewer renewer, Authorizer authorizer, ClientContext client, Clock clock) {
        this.loginType = loginType;
        this.token = token;
        this.master = master;
        this.masterLogin = masterLogin;
        this.renewer = renewer;
        this.authorizer = authorizer;
        this.client = client;
        this.clock = clock;
        this.created = clock.instant();
        this.lastUsed = created;
    }

    /**
     * Runs a JAPC call with the session's token, or without RBAC when there is no session.
     */
    public static <T, E extends Exception> T callAs(RbacSession session, Action<T, E> action) throws E {
        return session == null ? action.run() : session.callAs(action);
    }

    public static <E extends Exception> void runAs(RbacSession session, VoidAction<E> action) throws E {
        callAs(session, () -> {
            action.run();
            return null;
        });
    }

    public <T, E extends Exception> T callAs(Action<T, E> action) throws E {
        MiddleTierRbaTokenHolder.set(applicationToken());
        try {
            return action.run();
        } finally {
            MiddleTierRbaTokenHolder.clear();
        }
    }

    /**
     * Returns a valid application token, renewing it from the master token when it has expired.
     * If the master token has expired too, a session with a {@link MasterLogin} logs in again first.
     *
     * @throws AuthenticationException if the session can no longer be renewed
     */
    public synchronized RbaToken applicationToken() {
        if (revoked) {
            throw new AuthenticationException("RBAC session was revoked. Please log in again");
        }
        lastUsed = clock.instant();
        if (token.isValid()) {
            return token;
        }
        if (!renewable()) {
            throw new AuthenticationException("RBAC session has expired. Please log in again");
        }
        if (masterLogin != null && !master.isValid()) {
            master = masterLogin.login();
        }
        token = renewer.renew(master);
        return token;
    }

    /**
     * @return whether RBAC lets this session's user subscribe to the property of the device
     * @throws AuthenticationException if the session can no longer be renewed
     */
    public boolean maySubscribe(String device, String property) {
        return authorizer.isAuthorized(applicationToken(), device, property);
    }

    public boolean isExpired() {
        return !token.isValid() && !renewable();
    }

    /**
     * False once revoked or expired: whoever holds the session, a cached id or a browser login, must log in again.
     */
    public boolean isActive() {
        return !revoked && !isExpired();
    }

    void revoke() {
        revoked = true;
    }

    /**
     * Records that the client was given the cached id, so the session must be kept for it.
     */
    void markIssued() {
        issued = true;
    }

    public boolean issued() {
        return issued;
    }

    /**
     * Secret identifier, sent back to the client as {@code Rbac: Cached <id>}. Never show it to anyone else.
     */
    public String id() {
        return id;
    }

    /**
     * Public identifier for the admin API.
     */
    public String handle() {
        return handle;
    }

    public LoginType loginType() {
        return loginType;
    }

    /**
     * The client that logged in.
     */
    public ClientContext client() {
        return client;
    }

    public String user() {
        return token.getUser().getName();
    }

    public Set<String> roles() {
        return Arrays.stream(token.getUser().roles()).map(Role::name).collect(Collectors.toUnmodifiableSet());
    }

    public String location() {
        return token.getLocation() == null ? null : token.getLocation().getName();
    }

    public Instant created() {
        return created;
    }

    public Instant lastUsed() {
        return lastUsed;
    }

    public Instant tokenExpiry() {
        return token.getExpirationTime();
    }

    /**
     * When the session can no longer be used: the end of the master token, or of the token itself if it cannot be renewed.
     */
    public Instant sessionExpiry() {
        return master == null ? tokenExpiry() : master.getExpirationTime();
    }

    private boolean renewable() {
        return masterLogin != null || master != null && master.isValid();
    }

    private static String randomHandle() {
        byte[] bytes = new byte[6];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
