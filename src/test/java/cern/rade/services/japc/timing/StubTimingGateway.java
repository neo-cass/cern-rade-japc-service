package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.rade.services.japc.rbac.RbacSession;
import cern.timing.client.TimingListener;
import cern.timing.client.TimingValue;
import cern.timing.domain.Bcd;
import cern.timing.domain.Cycle;
import cern.timing.domain.EnumItem;
import cern.timing.domain.FieldDescriptor;
import cern.timing.domain.FieldValueType;
import cern.timing.domain.PlayedCycle;
import cern.timing.domain.SuperCycle;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A timing system with one cycle, two users and one BCD, and counters for the listeners that are added and removed.
 */
public class StubTimingGateway extends TimingGateway {
    public final Map<TimingEvent, AtomicInteger> added = new ConcurrentHashMap<>();
    public final Map<TimingEvent, AtomicInteger> removed = new ConcurrentHashMap<>();
    private final Map<TimingEvent, TimingListener<Object>> listeners = new ConcurrentHashMap<>();

    public StubTimingGateway() {
        super(new StaticListableBeanFactory().getBeanProvider(RbacSession.class));
    }

    private static final Map<Class<?>, Object> EMPTY = Map.of(boolean.class, false, int.class, 0, long.class, 0L, short.class, (short) 0,
            float.class, 0f, double.class, 0d, String.class, "", Map.class, Map.of(), List.class, List.of(), Set.class, Set.of());

    /**
     * Answers the getters of an interface from {@code values}, and anything else with an empty value.
     */
    @SuppressWarnings("unchecked")
    static <T> T stub(Class<T> type, Map<String, Object> values) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (values.containsKey(method.getName())) {
                return values.get(method.getName());
            }
            return EMPTY.get(method.getReturnType());
        });
    }

    private static EnumItem item(String name, int value) {
        return stub(EnumItem.class, Map.of("getName", name, "getValue", value));
    }

    private static final FieldDescriptor USER = stub(FieldDescriptor.class, Map.of("getName", "USER", "getDomain", CernTimingDomain.CPS,
            "getValueType", FieldValueType.ENUM, "getEnumItems", Set.of(item("SFTPRO1", 3), item("LHC1", 4))));
    private static final FieldDescriptor BEAM_ID = stub(FieldDescriptor.class, Map.of("getName", "BEAM_ID", "getDomain", CernTimingDomain.CPS,
            "getValueType", FieldValueType.INT));

    static Cycle cycle() {
        return stub(Cycle.class, Map.of("getName", "CPS.USER.SFTPRO1", "getCycleStamp", 2_000_000_000L, "getDomain", CernTimingDomain.CPS,
                "getBeamName", "SFTPRO", "getUser", "SFTPRO1", "getDurationBp", 2));
    }

    private static SuperCycle superCycle() {
        Cycle cycle = cycle();
        return stub(SuperCycle.class, Map.of("getDomain", CernTimingDomain.CPS, "getDurationBp", 2, "getNormalCycles", List.of(cycle),
                "getAllCycles", List.of(cycle)));
    }

    private static Bcd bcd() {
        return stub(Bcd.class, Map.of("getId", 7L, "getName", "BCD7", "getDomainOffsets", Map.of(CernTimingDomain.CPS, 0),
                "getSuperCycle", superCycle()));
    }

    private static <T> TimingValue<T> value(T data) {
        return new TimingValue<>(2000, 1000, 0, "CPS.USER.SFTPRO1", true, data);
    }

    @Override
    public Set<FieldDescriptor> fieldDescriptors(CernTimingDomain domain) {
        return Set.of(USER, BEAM_ID);
    }

    @Override
    public FieldDescriptor fieldDescriptor(CernTimingDomain domain, String field) {
        return switch (field) {
            case "USER" -> USER;
            case "BEAM_ID" -> BEAM_ID;
            default -> null;
        };
    }

    @Override
    public TimingValue<Set<String>> activeUsers(CernTimingDomain domain) {
        return value(Set.of("SFTPRO1", "LHC1"));
    }

    @Override
    public TimingValue<SuperCycle> superCycle(CernTimingDomain domain) {
        return value(superCycle());
    }

    @Override
    public TimingValue<Map<String, String>> lsaCycles(CernTimingDomain domain) {
        return value(Map.of("SFTPRO1", "CPS_SFTPRO"));
    }

    @Override
    public Bcd scheduledBcd(BcdVariant variant) {
        return bcd();
    }

    @Override
    public Set<Bcd> loadedBcds(BcdVariant variant) {
        return Set.of(bcd());
    }

    @Override
    public Set<String> beamNames(long cycleId) {
        return cycleId == 5 ? Set.of("SFTPRO", "LHC1") : Set.of();
    }

    @Override
    public boolean isValidSelector(String selector) {
        return selector.matches("[A-Z]{3}\\.USER\\.[A-Z0-9_]+");
    }

    @Override
    public List<String> resolve(String selector) {
        return selector.contains("*") ? List.of("CPS.USER.SFTPRO1", "CPS.USER.LHC1") : List.of(selector);
    }

    /**
     * Like timing-client, delivers the current value to a new listener at once.
     */
    @Override
    public void addListener(CernTimingDomain domain, TimingEvent event, TimingListener<Object> listener) {
        added.computeIfAbsent(event, key -> new AtomicInteger()).incrementAndGet();
        listeners.put(event, listener);
        listener.onValue(value(switch (event) {
            case START_CYCLE, ACQUISITION_READY -> stub(PlayedCycle.class, Map.of("getName", "CPS.USER.SFTPRO1", "getDomain", CernTimingDomain.CPS, "getBeamStamp", 3L));
            case ACTIVE_USERS -> Set.of("SFTPRO1");
            case SUPERCYCLE -> superCycle();
            case LSA_CYCLES -> Map.of("SFTPRO1", "CPS_SFTPRO");
        }));
    }

    @Override
    public void removeListener(CernTimingDomain domain, TimingEvent event, TimingListener<Object> listener) {
        removed.computeIfAbsent(event, key -> new AtomicInteger()).incrementAndGet();
        listeners.remove(event, listener);
    }

    /**
     * Delivers a value to the listener of the event, as timing-client does when the event happens.
     */
    public void happen(TimingEvent event, TimingValue<Object> value) {
        listeners.get(event).onValue(value);
    }

    public int added(TimingEvent event) {
        return added.getOrDefault(event, new AtomicInteger()).get();
    }

    public int removed(TimingEvent event) {
        return removed.getOrDefault(event, new AtomicInteger()).get();
    }
}
