package cern.rade.services.japc.format;

import cern.japc.core.Selector;
import cern.japc.core.ValueHeader;
import cern.japc.core.factory.MapParameterValueFactory;
import cern.japc.core.factory.SelectorFactory;
import cern.japc.value.MapParameterValue;
import cern.rade.services.codec.cbor.CBORCodec;
import cern.rade.services.japc.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.socket.BinaryMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The CBOR error body and frame, the data frame layout, and the close codes, which do not depend on the format.
 */
class CBORFormatTest {
    private static final ObjectMapper CBOR = CBORMapper.builder().build();

    private static ValueHeader header(Selector selector) {
        return (ValueHeader) Proxy.newProxyInstance(ValueHeader.class.getClassLoader(), new Class<?>[]{ValueHeader.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAcqStamp" -> 111L;
                    case "getCycleStamp" -> 222L;
                    case "getSelector" -> selector;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static List<String> keys(JsonNode map) {
        return new ArrayList<>(map.propertyNames());
    }

    private static byte[] bytes(BinaryMessage message) {
        ByteBuffer payload = message.getPayload();
        byte[] bytes = new byte[payload.remaining()];
        payload.get(bytes);
        return bytes;
    }

    private static boolean contains(byte[] bytes, int... sequence) {
        for (int i = 0; i + sequence.length <= bytes.length; i++) {
            int j = 0;
            while (j < sequence.length && (bytes[i + j] & 0xFF) == sequence[j]) {
                j++;
            }
            if (j == sequence.length) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theFormatIsApplicationCborAndSubprotocolCbor() {
        CBORFormat format = new CBORFormat();
        assertEquals("application/cbor", format.mediaType().toString());
        assertEquals("cbor", format.subprotocol());
    }

    @Test
    void everyErrorCodeHasACborBodyWithTheKeysOfTheJsonOne() throws Exception {
        assertEquals(10, ErrorCode.values().length);
        for (ErrorCode code : ErrorCode.values()) {
            ResponseEntity<byte[]> response = new CBORFormat().errorResponse(HttpStatus.BAD_REQUEST, code, "GET /api/x", "a message");
            assertEquals("application/cbor", response.getHeaders().getContentType().toString());
            JsonNode error = CBOR.readTree(response.getBody());
            assertEquals(List.of("status", "code", "name", "source", "message"), keys(error), code.name());
            assertTrue(error.get("status").asBoolean());
            assertEquals(code.value(), error.get("code").asInt());
            assertEquals(code.name(), error.get("name").asString());
            assertEquals("rade-japc GET /api/x", error.get("source").asString());
            assertEquals("a message", error.get("message").asString());
        }
    }

    @Test
    void everyErrorCodeHasACborErrorFrameStartingWithTheType() throws Exception {
        for (ErrorCode code : ErrorCode.values()) {
            JsonNode error = CBOR.readTree(bytes((BinaryMessage) new CBORFormat().errorFrame(code, "GET /ws/x", "no \"XTIM\"")));
            assertEquals(List.of("type", "status", "code", "name", "source", "message"), keys(error), code.name());
            assertEquals("error", error.get("type").asString());
            assertEquals(code.value(), error.get("code").asInt());
            assertEquals("no \"XTIM\"", error.get("message").asString());
        }
    }

    @Test
    void closeCodesAre4000To4009WhateverTheFormat() {
        for (ErrorCode code : ErrorCode.values()) {
            assertEquals(code.value() - 1000, code.closeStatus("x").getCode(), code.name());
        }
        assertEquals(4000, ErrorCode.DEVICE_ERROR.closeStatus("x").getCode());
        assertEquals(4009, ErrorCode.RBAC_UNAVAILABLE.closeStatus("x").getCode());
    }

    @Test
    void dataFrameIsOneMapWithTheKeysOfTheJsonFrame() throws Exception {
        MapParameterValue value = MapParameterValueFactory.newMapParameterValue();
        value.setDouble("number", 1.5);
        byte[] frame = bytes((BinaryMessage) new CBORFormat().dataFrame(value, header(SelectorFactory.newSelector("CPS.USER.SFTPRO1")), Map.of()));

        JsonNode tree = CBOR.readTree(frame);
        assertEquals(List.of("type", "selector", "acqStamp", "cycleStamp", "value"), keys(tree));
        assertEquals("data", tree.get("type").asString());
        assertEquals("CPS.USER.SFTPRO1", tree.get("selector").asString());
        assertEquals(111, tree.get("acqStamp").asLong());
        assertEquals(222, tree.get("cycleStamp").asLong());
        assertEquals(CBOR.readTree(CBORCodec.encode(value)), tree.get("value"));
    }

    @Test
    void dataFrameOfAnUnmultiplexedParameterHasAnEmptySelector() throws Exception {
        MapParameterValue value = MapParameterValueFactory.newMapParameterValue();
        value.setDouble("number", 1.5);
        JsonNode tree = CBOR.readTree(bytes((BinaryMessage) new CBORFormat().dataFrame(value, header(null), Map.of())));
        assertEquals("", tree.get("selector").asString());
    }

    @Test
    void primitiveArraysAreTypedArrays() throws Exception {
        MapParameterValue value = MapParameterValueFactory.newMapParameterValue();
        value.setDoubles("doubles", new double[]{1, 2});
        value.setFloats("floats", new float[]{1, 2});
        value.setLongs("longs", new long[]{1, 2});
        value.setInts("ints", new int[]{1, 2});
        value.setShorts("shorts", new short[]{1, 2});
        byte[] frame = bytes((BinaryMessage) new CBORFormat().dataFrame(value, header(null), Map.of()));
        // tag 86, 85, 79, 78, 77 (RFC 8746), each followed by a byte string of the little-endian elements
        assertTrue(contains(frame, 0xD8, 86, 0x50), "double[]");
        assertTrue(contains(frame, 0xD8, 85, 0x48), "float[]");
        assertTrue(contains(frame, 0xD8, 79, 0x50), "long[]");
        assertTrue(contains(frame, 0xD8, 78, 0x48), "int[]");
        assertTrue(contains(frame, 0xD8, 77, 0x44), "short[]");
    }
}
