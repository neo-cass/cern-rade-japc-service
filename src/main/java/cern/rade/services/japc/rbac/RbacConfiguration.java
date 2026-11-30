package cern.rade.services.japc.rbac;

import cern.rade.services.japc.rbac.gateway.RbacGateway;
import cern.rade.services.japc.rbac.login.CachedLogin;
import cern.rade.services.japc.rbac.login.ExplicitLogin;
import cern.rade.services.japc.rbac.login.KerberosLogin;
import cern.rade.services.japc.rbac.login.OauthLogin;
import cern.rade.services.japc.rbac.login.RbacLogin;
import cern.rade.services.japc.rbac.login.RbacLoginService;
import cern.rade.services.japc.rbac.login.TokenLogin;
import cern.rbac.client.ClientConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

/**
 * Wires the RBAC beans: gateway, session factory and registry, and one login per {@code Rbac} scheme.
 */
@Configuration
@EnableConfigurationProperties({RbacProperties.class, SubscriberProperties.class})
public class RbacConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RbacGateway rbacGateway(RbacProperties properties) {
        // The RBAC client keeps each isAuthorized answer for 5 s by default. The answer is per token, so keep it as long as a token lives.
        System.getProperties().putIfAbsent(ClientConfiguration.AUTHORIZATION_CACHE_EXPIRY_MILLIS_PROPERTY,
                String.valueOf(properties.tokenLifetime().toMillis()));
        return new RbacGateway(ClientConfiguration.create());
    }

    @Bean
    public RbacSessionFactory rbacSessionFactory(RbacGateway gateway, RbacProperties properties, Clock clock) {
        return new RbacSessionFactory(gateway, properties, clock);
    }

    @Bean
    public RbacSessionRegistry rbacSessionRegistry(RbacProperties properties, Clock clock) {
        return new RbacSessionRegistry(properties, clock);
    }

    @Bean
    public ExplicitLogin explicitLogin(RbacGateway gateway, RbacSessionFactory sessions, RbacProperties properties) {
        return new ExplicitLogin(gateway, sessions, properties);
    }

    @Bean
    public KerberosLogin kerberosLogin(RbacGateway gateway, RbacSessionFactory sessions, RbacProperties properties) {
        return new KerberosLogin(gateway, sessions, properties);
    }

    @Bean
    public OauthLogin oauthLogin(RbacGateway gateway, RbacSessionFactory sessions, RbacProperties properties) {
        return new OauthLogin(gateway, sessions, properties);
    }

    @Bean
    public TokenLogin tokenLogin(TokenValidationCache tokenCache, RbacSessionFactory sessions) {
        return new TokenLogin(tokenCache, sessions);
    }

    @Bean
    public TokenValidationCache tokenValidationCache(RbacGateway gateway, RbacProperties properties, Clock clock) {
        return new TokenValidationCache(gateway, properties, clock);
    }

    /**
     * The session of the subscriber account, renewed like any session; null when no account is configured. Its master
     * token is requested for the RBAC maximum, not {@code session-lifetime}, which is meant for users, and replaced by
     * a new login when it expires.
     */
    @Bean
    public RbacSession subscriberSession(RbacGateway gateway, RbacSessionFactory sessions, SubscriberProperties subscriber) {
        if (!subscriber.configured()) {
            return null;
        }
        RbacSession.MasterLogin login = () -> gateway.explicitMaster(subscriber.username(),
                subscriber.password().toCharArray(), RbacProperties.MAX_SESSION_LIFETIME);
        return sessions.fromMaster(LoginType.EXPLICIT, login.login(), login, null);
    }

    @Bean
    public CachedLogin cachedLogin(RbacSessionRegistry registry) {
        return new CachedLogin(registry);
    }

    @Bean
    public RbacLoginService rbacLoginService(List<RbacLogin> logins, RbacSessionRegistry registry) {
        return new RbacLoginService(logins, registry);
    }
}
