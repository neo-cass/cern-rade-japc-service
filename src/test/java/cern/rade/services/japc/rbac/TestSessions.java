package cern.rade.services.japc.rbac;

import cern.rbac.client.authentication.AuthenticationException;
import cern.rbac.common.RbaToken;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;

/**
 * A session with a chosen user and roles, since tests cannot create a signed RBAC token. A test can change what RBAC
 * answers, renew the token and end the session.
 */
public final class TestSessions {
    private TestSessions() {
    }

    public static TestSession of(String user, String... roles) {
        return new TestSession(user, roles);
    }

    public static final class TestSession extends RbacSession {
        private final String user;
        private volatile Set<String> roles;
        private final AtomicInteger tokenUses = new AtomicInteger();
        private final AtomicInteger authorizationChecks = new AtomicInteger();
        private volatile BiPredicate<String, String> authorized = (device, property) -> true;
        private volatile Instant tokenExpiry = Instant.now().plusSeconds(3600);
        private volatile boolean ended;

        private TestSession(String user, String... roles) {
            super(LoginType.EXPLICIT, RbaToken.EMPTY_TOKEN, null, null, null, null, ClientContext.UNKNOWN, Clock.systemUTC());
            this.user = user;
            this.roles = Set.of(roles);
        }

        /**
         * Sets which (device, property) RBAC lets the user subscribe to.
         */
        public void authorize(BiPredicate<String, String> authorized) {
            this.authorized = authorized;
        }

        /**
         * Sets the roles of the user's token, as when RBAC issues the renewed token with other ones.
         */
        public void roles(String... roles) {
            this.roles = Set.of(roles);
        }

        /**
         * Renews the token: it ends later than the previous one.
         */
        public void renewToken() {
            tokenExpiry = tokenExpiry.plusSeconds(1);
        }

        /**
         * Makes the session unusable, as when it is revoked or its token expires.
         */
        public void end() {
            ended = true;
        }

        public int tokenUses() {
            return tokenUses.get();
        }

        public int authorizationChecks() {
            return authorizationChecks.get();
        }

        @Override
        public String user() {
            return user;
        }

        @Override
        public Set<String> roles() {
            return roles;
        }

        @Override
        public RbaToken applicationToken() {
            if (ended || !isActive()) {
                throw new AuthenticationException("RBAC session has expired or was revoked. Please log in again");
            }
            tokenUses.incrementAndGet();
            return RbaToken.EMPTY_TOKEN;
        }

        @Override
        public boolean maySubscribe(String device, String property) {
            applicationToken();
            authorizationChecks.incrementAndGet();
            return authorized.test(device, property);
        }

        @Override
        public boolean isExpired() {
            return false;
        }

        @Override
        public Instant tokenExpiry() {
            return tokenExpiry;
        }

        @Override
        public Instant sessionExpiry() {
            return Instant.now().plusSeconds(3600);
        }

        @Override
        public String location() {
            return null;
        }
    }
}
