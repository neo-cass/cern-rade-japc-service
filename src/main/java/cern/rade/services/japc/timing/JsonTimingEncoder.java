package cern.rade.services.japc.timing;

import cern.rade.services.japc.format.Format;
import cern.rade.services.japc.format.JSONFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The {@code json} timing encoder. A frame is {@code {"type":"data","selector":…,"acqStamp":…,"cycleStamp":…,"value":…}},
 * the envelope of device frames.
 */
@Component
public class JsonTimingEncoder implements TimingEncoder {
    private static final ObjectMapper JSON = JsonMapper.builder().changeDefaultPropertyInclusion(inclusion -> inclusion.withValueInclusion(JsonInclude.Include.NON_NULL)).build();
    private static final Format FORMAT = new JSONFormat();

    private record Frame(String type, String selector, long acqStamp, long cycleStamp, Object value) {
    }

    @Override
    public Format format() {
        return FORMAT;
    }

    @Override
    public byte[] encode(Object body) {
        return JSON.writeValueAsBytes(body);
    }

    @Override
    public WebSocketMessage<?> dataFrame(TimingViews.Data data) {
        return new TextMessage(JSON.writeValueAsString(new Frame("data", data.selector(), data.acqStamp(), data.cycleStamp(), data.value())));
    }
}
