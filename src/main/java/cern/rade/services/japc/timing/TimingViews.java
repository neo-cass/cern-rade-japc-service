package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.accsoft.commons.util.Named;
import cern.timing.client.TimingException;
import cern.timing.client.TimingValue;
import cern.timing.client.Xtims;
import cern.timing.domain.EnumItem;
import cern.timing.domain.FieldDescriptor;
import cern.timing.domain.FieldValue;
import cern.timing.domain.PlayedCycle;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * What the timing API returns, as values that every {@link TimingEncoder} can write: the timing-client types turned into
 * names, numbers, lists and maps.
 */
public final class TimingViews {
    private static final long NANOS_PER_MILLI = 1_000_000;

    private TimingViews() {
    }

    public record Domain(String name, boolean cycling, boolean superCycling, int basicPeriodDurationMs) {
    }

    public record User(String name, int number) {
    }

    public record Item(String name, int value) {
    }

    public record Field(String name, String valueType, List<Item> enumItems) {
    }

    /**
     * A cycle; {@code beamStamp} is only set for a played cycle.
     */
    public record Cycle(String name, long cycleStamp, String domain, String beamName, int beamId, int beamInstanceId,
                        String user, int durationBp, Map<String, Object> fieldValues, Long beamStamp) {
    }

    public record SuperCycle(String domain, int durationBp, List<Cycle> normalCycles, List<Cycle> spareCycles,
                             List<Cycle> allCycles) {
    }

    public record Device(String device, String property) {
    }

    public record DomainXtims(Device startSuperCycle, Device startCycle, Device endCycle, Device startBasicPeriod) {
    }

    public record BeamCycle(Cycle cycle, int offset) {
    }

    public record Beam(long id, String name, int offset, List<BeamCycle> cycles, List<Beam> spareBeams) {
    }

    public record Bcd(long id, String name, long editStampMs, Map<String, Integer> domainOffsets, List<Beam> beams,
                      Map<String, SuperCycle> superCycles) {
    }

    public record Selector(String selector, boolean valid, List<String> resolved) {
    }

    /**
     * A timing value with the cycle it belongs to: the envelope of a WebSocket data frame. The REST routes that read live
     * values send the same metadata as headers. Stamps are nanoseconds since the epoch, as in device frames.
     */
    public record Data(String selector, long acqStamp, long cycleStamp, Object value) {
    }

    public static Domain domain(CernTimingDomain domain) {
        return new Domain(domain.getName(), domain.isCycling(), domain.isSuperCycling(), domain.getBasicPeriodDurationMs());
    }

    public static Item item(EnumItem item) {
        return new Item(item.getName(), item.getValue());
    }

    public static Field field(FieldDescriptor field) {
        return new Field(field.getName(), field.getValueType().name(), items(field));
    }

    /**
     * The values of the enumeration field {@code field}, ordered by name.
     */
    public static List<Item> items(FieldDescriptor field) {
        return sorted(field.getEnumItems().stream()).stream().map(TimingViews::item).toList();
    }

    /**
     * The users of a domain with their numbers: the values of its {@code USER} field.
     */
    public static List<User> users(FieldDescriptor userField) {
        return items(userField).stream().map(item -> new User(item.name(), item.value())).toList();
    }

    public static DomainXtims xtims(String domain) {
        return new DomainXtims(
                device(Xtims.getStartSuperCycleDeviceName(domain), Xtims.getStartSuperCycleParameterName(domain)),
                device(Xtims.getStartCycleDeviceName(domain), Xtims.getStartCycleParameterName(domain)),
                device(Xtims.getEndCycleDeviceName(domain), Xtims.getEndCycleParameterName(domain)),
                device(Xtims.getStartBasicPeriodDeviceName(domain), Xtims.getStartBasicPeriodParameterName(domain)));
    }

    // timing-client names the parameter as device/property, and gives null for an event the domain has no XTIM for
    // (no start-super-cycle in LNA, LHC, ADE)
    private static Device device(String device, String parameter) {
        if (parameter == null) {
            return null;
        }
        return new Device(device, parameter.substring(parameter.indexOf('/') + 1));
    }

    public static Bcd bcd(cern.timing.domain.Bcd bcd) {
        Map<String, Integer> offsets = new TreeMap<>();
        Map<String, SuperCycle> superCycles = new TreeMap<>();
        bcd.getDomainOffsets().forEach((domain, offset) -> {
            offsets.put(domain.getName(), offset);
            superCycles.put(domain.getName(), superCycle(bcd.getSuperCycle(domain)));
        });
        List<Beam> beams = bcd.getBeams().stream().map(TimingViews::beam).sorted(Comparator.comparing(Beam::name)).toList();
        return new Bcd(bcd.getId(), bcd.getName(), bcd.getEditStampMs(), offsets, beams, superCycles);
    }

    /**
     * The data of a timing value with its cycle.
     *
     * @throws TimingException if the timing value holds an exception instead of data
     */
    public static Data data(TimingValue<?> value) {
        if (value.hasException()) {
            throw error(value);
        }
        return new Data(value.getCycleName(), value.getAcqStampMs() * NANOS_PER_MILLI, value.getCycleStampMs() * NANOS_PER_MILLI, view(value.getData()));
    }

    public static TimingException error(TimingValue<?> value) {
        Exception cause = value.getException();
        return new TimingException(cause.getMessage(), cause);
    }

    @SuppressWarnings("unchecked")
    private static Object view(Object data) {
        return switch (data) {
            case null -> null;
            case PlayedCycle cycle -> cycle(cycle, cycle.getBeamStamp());
            case cern.timing.domain.SuperCycle superCycle -> superCycle(superCycle);
            case Set<?> set -> set.stream().map(Object::toString).sorted().toList();
            case Map<?, ?> map -> new TreeMap<>((Map<String, String>) map);
            default -> data;
        };
    }

    private static SuperCycle superCycle(cern.timing.domain.SuperCycle superCycle) {
        return new SuperCycle(superCycle.getDomain().getName(), superCycle.getDurationBp(), cycles(superCycle.getNormalCycles()),
                cycles(superCycle.getSpareCycles()), cycles(superCycle.getAllCycles()));
    }

    private static List<Cycle> cycles(List<cern.timing.domain.Cycle> cycles) {
        return cycles.stream().map(cycle -> cycle(cycle, null)).toList();
    }

    private static Cycle cycle(cern.timing.domain.Cycle cycle, Long beamStamp) {
        Map<String, Object> fields = new TreeMap<>();
        cycle.getFieldValues().forEach((name, value) -> fields.put(name, fieldValue(value)));
        return new Cycle(cycle.getName(), cycle.getCycleStamp(), cycle.getDomain().getName(), cycle.getBeamName(), cycle.getBeamId(),
                cycle.getBeamInstanceId(), cycle.getUser(), cycle.getDurationBp(), fields, beamStamp);
    }

    private static Object fieldValue(FieldValue value) {
        return switch (value.getType()) {
            case BOOLEAN -> value.getBoolean();
            case SHORT -> value.getShort();
            case INT -> value.getInt();
            case LONG -> value.getLong();
            case FLOAT -> value.getFloat();
            case DOUBLE -> value.getDouble();
            case ENUM -> value.getString();
        };
    }

    private static Beam beam(cern.timing.domain.NormalBeam beam) {
        List<Beam> spares = beam.getSpareBeams().stream().map(spare -> beam(spare, List.of())).sorted(Comparator.comparing(Beam::name)).toList();
        return beam(beam, spares);
    }

    private static Beam beam(cern.timing.domain.BcdBeam beam, List<Beam> spareBeams) {
        List<BeamCycle> cycles = beam.getBeamCycles().stream()
                .map(cycle -> new BeamCycle(cycle(cycle, null), cycle.getOffset()))
                .sorted(Comparator.comparingInt(BeamCycle::offset)).toList();
        return new Beam(beam.getId(), beam.getName(), beam.getOffset(), cycles, spareBeams);
    }

    private static <T extends Named> List<T> sorted(Stream<T> named) {
        return named.sorted(Comparator.comparing(Named::getName)).toList();
    }
}
