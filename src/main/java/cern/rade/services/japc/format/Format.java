package cern.rade.services.japc.format;

import cern.japc.core.Selector;
import cern.japc.core.ValueHeader;
import cern.japc.value.ParameterValue;
import cern.japc.value.ValueDescriptor;
import cern.rade.services.codec.CodecException;
import cern.rade.services.japc.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.WebSocketMessage;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * One wire format (JSON, LabVIEW or CBOR): its media type, WebSocket subprotocol, converter, and how it encodes errors and
 * subscription frames.
 */
public abstract class Format {
    public static final String ACQ_STAMP_HEADER = "Acq-Stamp";
    public static final String CYCLE_STAMP_HEADER = "Cycle-Stamp";
    public static final String SELECTOR_HEADER = "Selector";

    /**
     * Reads a request body, refusing one larger than {@code maxBytes} instead of buffering it.
     *
     * @throws ResponseStatusException (413) if the body is larger than {@code maxBytes}
     */
    public static byte[] readBody(HttpInputMessage message, int maxBytes) throws IOException {
        byte[] body = message.getBody().readNBytes(maxBytes + 1);
        if (body.length > maxBytes) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Request body exceeds " + maxBytes + " bytes");
        }
        return body;
    }

    public abstract MediaType mediaType();

    public abstract String subprotocol();

    public abstract HttpMessageConverter<?> converter(int maxBodyBytes);

    protected HttpHeaders errorHeaders() throws CodecException {
        return new HttpHeaders();
    }

    /**
     * The fields of an error body or frame, shared by the formats that write them as a map.
     *
     * @param type "error" for a frame, null for a body
     */
    protected static Map<String, Object> errorMap(String type, ErrorCode code, String origin, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        if (type != null) {
            error.put("type", type);
        }
        error.put("status", true);
        error.put("code", code.value());
        error.put("name", code.name());
        error.put("source", "rade-japc " + origin);
        error.put("message", message);
        return error;
    }

    protected abstract byte[] encodeError(ErrorCode code, String origin, String message) throws CodecException;

    public ResponseEntity<byte[]> errorResponse(HttpStatusCode status, ErrorCode code, String origin, String message) throws CodecException {
        return ResponseEntity.status(status)
                .contentType(mediaType())
                .headers(errorHeaders())
                .body(encodeError(code, origin, message));
    }

    public void writeError(ServerHttpResponse response, HttpStatusCode status, ErrorCode code, String origin, String message) throws CodecException, IOException {
        response.setStatusCode(status);
        response.getHeaders().setContentType(mediaType());
        response.getHeaders().addAll(errorHeaders());
        response.getBody().write(encodeError(code, origin, message));
    }

    public String propertyFromHeaders(HttpHeaders headers) throws CodecException {
        return null;
    }

    /**
     * @param valueDescriptor gives the JAPC descriptor of the subscribed parameter, only when the format needs it; may give null
     */
    public void prepareSubscription(HttpServletRequest request, HttpHeaders responseHeaders, String property, String field, ParameterValue latest,
                                    Supplier<ValueDescriptor> valueDescriptor, Map<String, Object> attributes) throws CodecException {
    }

    /**
     * @return the selector the value was acquired for; empty when the parameter is not multiplexed
     */
    public static String selectorOf(ValueHeader header) {
        Selector selector = header.getSelector();
        return selector == null || selector.getId() == null ? "" : selector.getId();
    }

    public static HttpHeaders metadataHeaders(long acqStamp, long cycleStamp, String selector) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(ACQ_STAMP_HEADER, Long.toString(acqStamp));
        headers.set(CYCLE_STAMP_HEADER, Long.toString(cycleStamp));
        // timing-client may attach no cycle; empty, as for a non-multiplexed device value
        headers.set(SELECTOR_HEADER, Objects.requireNonNullElse(selector, ""));
        return headers;
    }

    public abstract WebSocketMessage<?> dataFrame(ParameterValue value, ValueHeader header, Map<String, Object> attributes) throws CodecException;

    public abstract WebSocketMessage<?> errorFrame(ErrorCode code, String origin, String message) throws CodecException;
}
