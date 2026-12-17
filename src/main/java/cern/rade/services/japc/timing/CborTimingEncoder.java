package cern.rade.services.japc.timing;

import cern.rade.services.japc.format.CBORFormat;
import cern.rade.services.japc.format.Format;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.WebSocketMessage;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

/**
 * The {@code cbor} timing encoder: the tree of {@link JsonTimingEncoder}, as CBOR.
 */
@Component
public class CborTimingEncoder implements TimingEncoder {
    private static final ObjectMapper CBOR = CBORMapper.builder().changeDefaultPropertyInclusion(inclusion -> inclusion.withValueInclusion(JsonInclude.Include.NON_NULL)).build();
    private static final Format FORMAT = new CBORFormat();

    private record Frame(String type, String selector, long acqStamp, long cycleStamp, Object value) {
    }

    @Override
    public Format format() {
        return FORMAT;
    }

    @Override
    public byte[] encode(Object body) {
        return CBOR.writeValueAsBytes(body);
    }

    @Override
    public WebSocketMessage<?> dataFrame(TimingViews.Data data) {
        return new BinaryMessage(CBOR.writeValueAsBytes(new Frame("data", data.selector(), data.acqStamp(), data.cycleStamp(), data.value())));
    }
}
