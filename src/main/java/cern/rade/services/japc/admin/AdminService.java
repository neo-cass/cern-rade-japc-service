package cern.rade.services.japc.admin;

import cern.rade.services.japc.admin.view.ServiceInfoView;
import cern.rade.services.japc.admin.view.SessionView;
import cern.rade.services.japc.admin.view.SubscriptionGroupView;
import cern.rade.services.japc.rbac.RbacProperties;
import cern.rade.services.japc.rbac.RbacSessionRegistry;
import cern.rade.services.japc.rbac.gateway.RbacGateway;
import cern.rade.services.japc.stats.ClientRequests;
import cern.rade.services.japc.stats.RequestMetrics;
import cern.rade.services.japc.subscription.SubscriptionInfo;
import cern.rade.services.japc.subscription.OpenSubscriptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What the admin panel shows and can change.
 */
@Service
public class AdminService {
    private static final String UNKNOWN_VERSION = "unknown";
    private final RbacSessionRegistry sessions;
    private final OpenSubscriptions subscriptions;
    private final RequestMetrics requestMetrics;
    private final RbacProperties properties;
    private final RbacGateway gateway;
    private final ObjectProvider<BuildProperties> buildProperties;
    private final Clock clock;

    public AdminService(RbacSessionRegistry sessions, OpenSubscriptions subscriptions, RequestMetrics requestMetrics,
                        RbacProperties properties, RbacGateway gateway, ObjectProvider<BuildProperties> buildProperties,
                        Clock clock) {
        this.sessions = sessions;
        this.subscriptions = subscriptions;
        this.requestMetrics = requestMetrics;
        this.properties = properties;
        this.gateway = gateway;
        this.buildProperties = buildProperties;
        this.clock = clock;
    }

    public ServiceInfoView info() {
        Instant startedAt = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
        String version = buildProperties.stream().map(BuildProperties::getVersion).findFirst().orElse(UNKNOWN_VERSION);
        return new ServiceInfoView(version, startedAt, Duration.between(startedAt, clock.instant()).toString(),
                gateway.environment(), properties.requiredRole(), properties.adminRole(),
                properties.tokenLifetime().toString(), properties.sessionLifetime().toString(),
                properties.sessionIdleTimeout().toString(), properties.sessionsPerUser(), sessions.list().size(),
                subscriptions.list().size());
    }

    /**
     * Sessions grouped by user, each user's most recently used first.
     */
    public List<SessionView> sessions() {
        return sessions.list().stream()
                .map(SessionView::of)
                .sorted(Comparator.comparing(SessionView::user).thenComparing(SessionView::lastUsed, Comparator.reverseOrder()))
                .toList();
    }

    public boolean revokeSession(String handle) {
        return sessions.revoke(handle);
    }

    public int revokeUserSessions(String user) {
        return sessions.revokeUser(user);
    }

    public int revokeAllSessions() {
        return sessions.revokeAll();
    }

    public List<SubscriptionInfo> subscriptions() {
        return subscriptions.list().stream()
                .sorted(Comparator.comparing(SubscriptionInfo::openedAt).reversed())
                .toList();
    }

    /**
     * The open subscriptions grouped by parameter and selector, the most shared first.
     */
    public List<SubscriptionGroupView> subscriptionGroups() {
        return subscriptions.list().stream()
                .collect(Collectors.groupingBy(s -> List.of(s.parameter(), s.selector()), Collectors.counting()))
                .entrySet().stream()
                .map(group -> new SubscriptionGroupView(group.getKey().get(0), group.getKey().get(1), group.getValue()))
                .sorted(Comparator.comparingLong(SubscriptionGroupView::clients).reversed()
                        .thenComparing(SubscriptionGroupView::parameter).thenComparing(SubscriptionGroupView::selector))
                .toList();
    }

    public boolean closeSubscription(String id) {
        return subscriptions.close(id);
    }

    public List<ClientRequests> clients() {
        return requestMetrics.clients();
    }
}
