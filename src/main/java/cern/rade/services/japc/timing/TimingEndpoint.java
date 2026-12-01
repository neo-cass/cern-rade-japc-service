package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.rade.services.japc.ApiPaths;
import cern.rade.services.japc.format.Format;
import cern.timing.domain.FieldDescriptor;
import cern.timing.domain.TimingFields;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Reads the timing system: its domains, users, fields, supercycles, BCDs and beams. Live events are subscribed to over
 * WebSocket, see {@link TimingConnection}.
 */
@RestController
@RequestMapping({ApiPaths.API + ApiPaths.TIMING, ApiPaths.API_V1 + ApiPaths.TIMING})
public class TimingEndpoint {
    private final TimingGateway timing;
    private final TimingEncoders encoders;

    public TimingEndpoint(TimingGateway timing, TimingEncoders encoders) {
        this.timing = timing;
        this.encoders = encoders;
    }

    @GetMapping("/domains")
    public ResponseEntity<byte[]> domains(HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, Arrays.stream(CernTimingDomain.values()).map(TimingViews::domain).toList());
    }

    @GetMapping("/domains/{domain}/users")
    public ResponseEntity<byte[]> users(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, TimingViews.users(fieldOf(domain, TimingFields.USER)));
    }

    @GetMapping("/domains/{domain}/fields")
    public ResponseEntity<byte[]> fields(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        List<TimingViews.Field> fields = timing.fieldDescriptors(domain(domain)).stream()
                .map(TimingViews::field).sorted(Comparator.comparing(TimingViews.Field::name)).toList();
        return respond(request, fields);
    }

    @GetMapping("/domains/{domain}/fields/{field}")
    public ResponseEntity<byte[]> field(@PathVariable("domain") String domain, @PathVariable("field") String field, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, TimingViews.field(fieldOf(domain, field)));
    }

    @GetMapping("/domains/{domain}/active-users")
    public ResponseEntity<byte[]> activeUsers(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respondData(request, TimingViews.data(timing.activeUsers(domain(domain))));
    }

    @GetMapping("/domains/{domain}/supercycle")
    public ResponseEntity<byte[]> superCycle(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respondData(request, TimingViews.data(timing.superCycle(domain(domain))));
    }

    @GetMapping("/domains/{domain}/lsa-cycles")
    public ResponseEntity<byte[]> lsaCycles(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respondData(request, TimingViews.data(timing.lsaCycles(domain(domain))));
    }

    @GetMapping("/domains/{domain}/xtims")
    public ResponseEntity<byte[]> xtims(@PathVariable("domain") String domain, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, TimingViews.xtims(domain(domain).getName()));
    }

    @GetMapping("/bcds/scheduled")
    public ResponseEntity<byte[]> scheduledBcd(@RequestParam(value = "variant", required = false) String variant, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, TimingViews.bcd(timing.scheduledBcd(BcdVariant.of(variant))));
    }

    @GetMapping("/bcds/loaded")
    public ResponseEntity<byte[]> loadedBcds(@RequestParam(value = "variant", required = false) String variant, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, timing.loadedBcds(BcdVariant.of(variant)).stream()
                .map(TimingViews::bcd).sorted(Comparator.comparingLong(TimingViews.Bcd::id)).toList());
    }

    @GetMapping("/cycles/{id:[0-9]{1,18}}/beams")
    public ResponseEntity<byte[]> beams(@PathVariable("id") long id, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        return respond(request, timing.beamNames(id).stream().sorted().toList());
    }

    @GetMapping("/selectors/{selector}")
    public ResponseEntity<byte[]> selector(@PathVariable("selector") String selector, HttpServletRequest request) throws HttpMediaTypeNotAcceptableException {
        List<String> resolved = timing.resolve(selector);
        boolean valid = !resolved.isEmpty() && resolved.stream().allMatch(timing::isValidSelector);
        return respond(request, new TimingViews.Selector(selector, valid, resolved.stream().sorted().toList()));
    }

    private ResponseEntity<byte[]> respond(HttpServletRequest request, Object body) throws HttpMediaTypeNotAcceptableException {
        TimingEncoder encoder = encoders.negotiate(request);
        return ResponseEntity.ok().contentType(encoder.format().mediaType()).body(encoder.encode(body));
    }

    private ResponseEntity<byte[]> respondData(HttpServletRequest request, TimingViews.Data data) throws HttpMediaTypeNotAcceptableException {
        TimingEncoder encoder = encoders.negotiate(request);
        return ResponseEntity.ok()
                .headers(Format.metadataHeaders(data.acqStamp(), data.cycleStamp(), data.selector()))
                .contentType(encoder.format().mediaType())
                .body(encoder.encode(data.value()));
    }

    private CernTimingDomain domain(String name) {
        if (!CernTimingDomain.exists(name)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown timing domain " + name);
        }
        return CernTimingDomain.valueOf(name);
    }

    private FieldDescriptor fieldOf(String domain, String field) {
        FieldDescriptor descriptor = timing.fieldDescriptor(domain(domain), field);
        if (descriptor == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Domain " + domain + " has no field " + field);
        }
        return descriptor;
    }
}
