package cern.rade.services.japc.format;

import cern.japc.core.ValueHeader;
import cern.japc.value.ParameterValue;
import cern.rade.services.codec.CodecException;
import cern.rade.services.codec.cbor.CBORCodec;
import cern.rade.services.japc.error.ErrorCode;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.WebSocketMessage;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The {@code application/cbor} format, WebSocket subprotocol {@code cbor}. Documents have the shape of the JSON ones;
 * primitive arrays are RFC 8746 typed arrays.
 */
public class CBORFormat extends Format {
    public static final String MEDIA_TYPE = "application/cbor";
    private static final ObjectMapper CBOR = CBORMapper.builder().build();
    private static final byte MAP_OF_5 = (byte) 0xA5;

    @Override
    public MediaType mediaType() {
        return MediaType.parseMediaType(MEDIA_TYPE);
    }

    @Override
    public String subprotocol() {
        return "cbor";
    }

    @Override
    public HttpMessageConverter<?> converter(int maxBodyBytes) {
        return new CBORConverter(mediaType(), maxBodyBytes);
    }

    @Override
    protected byte[] encodeError(ErrorCode code, String origin, String message) {
        return error(null, code, origin, message);
    }

    private static byte[] error(String type, ErrorCode code, String origin, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        if (type != null) {
            error.put("type", type);
        }
        error.put("status", true);
        error.put("code", code.value());
        error.put("name", code.name());
        error.put("source", "rade-japc " + origin);
        error.put("message", message);
        return CBOR.writeValueAsBytes(error);
    }

    @Override
    public WebSocketMessage<?> dataFrame(ParameterValue value, ValueHeader header, Map<String, Object> attributes) throws CodecException {
        // the value is already a complete CBOR item, so it is appended to the map instead of being encoded twice
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(MAP_OF_5);
        write(frame, "type");
        write(frame, "data");
        write(frame, "selector");
        write(frame, selectorOf(header));
        write(frame, "acqStamp");
        write(frame, header.getAcqStamp());
        write(frame, "cycleStamp");
        write(frame, header.getCycleStamp());
        write(frame, "value");
        frame.writeBytes(CBORCodec.encode(value));
        return new BinaryMessage(frame.toByteArray());
    }

    private static void write(ByteArrayOutputStream out, Object item) {
        out.writeBytes(CBOR.writeValueAsBytes(item));
    }

    @Override
    public WebSocketMessage<?> errorFrame(ErrorCode code, String origin, String message) {
        return new BinaryMessage(error("error", code, origin, message));
    }
}
