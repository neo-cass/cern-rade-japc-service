package cern.rade.services.japc.format;

import cern.japc.core.ValueHeader;
import cern.japc.value.ParameterValue;
import cern.rade.services.codec.CodecException;
import cern.rade.services.codec.json.JSONCodec;
import cern.rade.services.japc.error.ErrorCode;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The {@code application/json} format, WebSocket subprotocol {@code json}.
 */
public class JSONFormat extends Format {
    public static final String MEDIA_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    @Override
    public MediaType mediaType() {
        return MediaType.APPLICATION_JSON;
    }

    @Override
    public String subprotocol() {
        return "json";
    }

    @Override
    public HttpMessageConverter<?> converter(int maxBodyBytes) {
        return new JSONConverter(mediaType(), maxBodyBytes);
    }

    @Override
    protected byte[] encodeError(ErrorCode code, String origin, String message) throws CodecException {
        return error(null, code, origin, message).getBytes(StandardCharsets.UTF_8);
    }

    private static String error(String type, ErrorCode code, String origin, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        if (type != null) {
            error.put("type", type);
        }
        error.put("status", true);
        error.put("code", code.value());
        error.put("name", code.name());
        error.put("source", "rade-japc " + origin);
        error.put("message", message);
        return JSON.writeValueAsString(error);
    }

    @Override
    public WebSocketMessage<?> dataFrame(ParameterValue value, ValueHeader header, Map<String, Object> attributes) throws CodecException {
        String json = JSONCodec.encode(value);
        return new TextMessage("{\"type\":\"data\",\"selector\":" + JSON.writeValueAsString(selectorOf(header))
                + ",\"acqStamp\":" + header.getAcqStamp()
                + ",\"cycleStamp\":" + header.getCycleStamp()
                + ",\"value\":" + json + "}");
    }

    @Override
    public WebSocketMessage<?> errorFrame(ErrorCode code, String origin, String message) throws CodecException {
        return new TextMessage(error("error", code, origin, message));
    }
}
