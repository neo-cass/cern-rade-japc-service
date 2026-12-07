package cern.rade.services.japc.format;

import cern.japc.core.Selector;
import cern.japc.core.ValueHeader;
import cern.japc.core.factory.SelectorFactory;
import cern.japc.core.factory.SimpleParameterValueFactory;
import cern.japc.value.ParameterValue;
import cern.rade.services.codec.labview.LVTypeEncoder;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.TextMessage;

import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The layout of the data frames: type, stamps, the selector the value was acquired for, then the value.
 */
class DataFrameTest {
    private static final ParameterValue VALUE = SimpleParameterValueFactory.newSimpleParameterValue(1.5);

    private static ValueHeader header(Selector selector) {
        return (ValueHeader) Proxy.newProxyInstance(ValueHeader.class.getClassLoader(), new Class<?>[]{ValueHeader.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAcqStamp" -> 111L;
                    case "getCycleStamp" -> 222L;
                    case "getSelector" -> selector;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void jsonFrameHasTheSelector() throws Exception {
        TextMessage frame = (TextMessage) new JSONFormat().dataFrame(VALUE, header(SelectorFactory.newSelector("CPS.USER.SFTPRO1")), Map.of());
        assertTrue(frame.getPayload().startsWith("{\"type\":\"data\",\"selector\":\"CPS.USER.SFTPRO1\",\"acqStamp\":111,\"cycleStamp\":222,\"value\":"), frame.getPayload());
    }

    @Test
    void jsonFrameEscapesTheSelector() throws Exception {
        TextMessage frame = (TextMessage) new JSONFormat().dataFrame(VALUE, header(SelectorFactory.newSelector("A\"B")), Map.of());
        assertTrue(frame.getPayload().contains("\"selector\":\"A\\\"B\""), frame.getPayload());
    }

    @Test
    void jsonFrameOfAnUnmultiplexedParameterHasAnEmptySelector() throws Exception {
        TextMessage frame = (TextMessage) new JSONFormat().dataFrame(VALUE, header(null), Map.of());
        assertTrue(frame.getPayload().startsWith("{\"type\":\"data\",\"selector\":\"\","), frame.getPayload());
    }

    @Test
    void labViewFrameHasTheSelectorAsAFlattenedStringBeforeTheData() throws Exception {
        Map<String, Object> attributes = Map.of("typeDescriptor", LVTypeEncoder.describe("Prop", VALUE, () -> null));
        ByteBuffer frame = ((BinaryMessage) new LabVIEWFormat().dataFrame(VALUE, header(SelectorFactory.newSelector("CPS.USER.SFTPRO1")), attributes)).getPayload();
        assertEquals(LabVIEWFormat.DATA_MESSAGE, frame.get());
        assertEquals(111L, frame.getLong());
        assertEquals(222L, frame.getLong());
        byte[] selector = new byte[frame.getInt()];
        frame.get(selector);
        assertEquals("CPS.USER.SFTPRO1", new String(selector, StandardCharsets.UTF_8));
        assertEquals(8, frame.remaining());
        assertEquals(1.5, frame.getDouble());
    }

    @Test
    void labViewFrameOfAnUnmultiplexedParameterHasAnEmptySelector() throws Exception {
        Map<String, Object> attributes = Map.of("typeDescriptor", LVTypeEncoder.describe("Prop", VALUE, () -> null));
        ByteBuffer frame = ((BinaryMessage) new LabVIEWFormat().dataFrame(VALUE, header(null), attributes)).getPayload();
        frame.position(17);
        assertEquals(0, frame.getInt());
        assertEquals(1.5, frame.getDouble());
    }
}
