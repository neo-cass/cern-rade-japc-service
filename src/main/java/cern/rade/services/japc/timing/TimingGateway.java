package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.japc.svc.timing.selector.TimingWildcardSelectorResolver;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.subscription.SubscriberLogin;
import cern.timing.client.DomainService;
import cern.timing.client.Timing;
import cern.timing.client.TimingClient;
import cern.timing.client.TimingListener;
import cern.timing.client.TimingValue;
import cern.timing.domain.Bcd;
import cern.timing.domain.FieldDescriptor;
import cern.timing.domain.PlayedCycle;
import cern.timing.domain.SuperCycle;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The only class that calls {@code timing-client}. Every call runs under the subscriber account, or without a token when
 * none is configured: the XTIM devices that timing-client reads over RDA3 need one on LHC front-ends.
 */
@Component
public class TimingGateway {
    private final RbacSession subscriber;

    public TimingGateway(ObjectProvider<RbacSession> subscriberSession) {
        this.subscriber = subscriberSession.getIfAvailable();
    }

    private <T> T call(Supplier<T> action) {
        return SubscriberLogin.callAs(subscriber, action::get);
    }

    public Set<FieldDescriptor> fieldDescriptors(CernTimingDomain domain) {
        return call(() -> service(domain).getFieldDescriptors());
    }

    /**
     * @return the field, or null if the domain has none of that name
     */
    public FieldDescriptor fieldDescriptor(CernTimingDomain domain, String field) {
        return call(() -> service(domain).getFieldDescriptor(field));
    }

    public TimingValue<Set<String>> activeUsers(CernTimingDomain domain) {
        return call(() -> service(domain).getActiveUsersValue());
    }

    public TimingValue<SuperCycle> superCycle(CernTimingDomain domain) {
        return call(() -> service(domain).getSuperCycleValue());
    }

    public TimingValue<Map<String, String>> lsaCycles(CernTimingDomain domain) {
        return call(() -> service(domain).getUserToLsaCycleMappingValue());
    }

    public Bcd scheduledBcd(BcdVariant variant) {
        return call(() -> switch (variant) {
            case DEFAULT -> TimingClient.getInstance().getBcdService().getScheduledBcd();
            case SPS_ALONE -> TimingClient.getInstance().getBcdService().getScheduledSpsAloneBcd();
            case LEI_ALONE -> TimingClient.getInstance().getBcdService().getScheduledLeiAloneBcd();
        });
    }

    public Set<Bcd> loadedBcds(BcdVariant variant) {
        return call(() -> switch (variant) {
            case DEFAULT -> TimingClient.getInstance().getBcdService().getLoadedBcds();
            case SPS_ALONE -> TimingClient.getInstance().getBcdService().getLoadedSpsAloneBcds();
            case LEI_ALONE -> TimingClient.getInstance().getBcdService().getLoadedLeiAloneBcds();
        });
    }

    public Set<String> beamNames(long cycleId) {
        return call(() -> TimingClient.getInstance().getBeamService().getBeamNamesByCycleId(cycleId));
    }

    public boolean isValidSelector(String selector) {
        return call(() -> Timing.isValidTimingSelector(selector));
    }

    /**
     * @return the selectors a wildcard selector stands for, or the selector itself if it has no wildcard
     */
    public List<String> resolve(String selector) {
        return call(() -> List.of(TimingWildcardSelectorResolver.resolveSelector(selector)));
    }

    public void addListener(CernTimingDomain domain, TimingEvent event, TimingListener<Object> listener) {
        call(() -> {
            DomainService service = service(domain);
            switch (event) {
                case START_CYCLE -> service.addStartCycleListener(listener(listener));
                case ACQUISITION_READY -> service.addAcquisitionReadyListener(listener(listener));
                case ACTIVE_USERS -> service.addActiveUsersListener(listener(listener));
                case SUPERCYCLE -> service.addStartSuperCycleListener(listener(listener));
                case LSA_CYCLES -> service.addLsaCycleMappingListener(listener(listener));
            }
            return null;
        });
    }

    public void removeListener(CernTimingDomain domain, TimingEvent event, TimingListener<Object> listener) {
        call(() -> {
            DomainService service = service(domain);
            switch (event) {
                case START_CYCLE -> service.removeStartCycleListener(listener(listener));
                case ACQUISITION_READY -> service.removeAcquisitionReadyListener(listener(listener));
                case ACTIVE_USERS -> service.removeActiveUsersListener(listener(listener));
                case SUPERCYCLE -> service.removeStartSuperCycleListener(listener(listener));
                case LSA_CYCLES -> service.removeLsaCycleMappingListener(listener(listener));
            }
            return null;
        });
    }

    private static DomainService service(CernTimingDomain domain) {
        return TimingClient.getInstance().getDomainService(domain);
    }

    // The event decides the type of the values the listener receives; the listener only forwards them.
    @SuppressWarnings("unchecked")
    private static <T> TimingListener<T> listener(TimingListener<Object> listener) {
        return (TimingListener<T>) (TimingListener<?>) listener;
    }
}
