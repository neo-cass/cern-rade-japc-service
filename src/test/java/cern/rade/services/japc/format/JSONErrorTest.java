package cern.rade.services.japc.format;

import cern.rade.services.japc.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.socket.TextMessage;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The JSON error body and frame: status, code, the code's name, source and message, in this order.
 */
class JSONErrorTest {
    @Test
    void errorBodyHasTheNameRightAfterTheCode() throws Exception {
        byte[] body = new JSONFormat().errorResponse(HttpStatus.FORBIDDEN, ErrorCode.ROLE_MISSING, "GET /api/x", "RBAC role USER required").getBody();

        assertEquals("{\"status\":true,\"code\":5008,\"name\":\"ROLE_MISSING\",\"source\":\"rade-japc GET /api/x\",\"message\":\"RBAC role USER required\"}",
                new String(body, StandardCharsets.UTF_8));
    }

    @Test
    void errorFrameStartsWithTheTypeAndHasTheName() throws Exception {
        TextMessage frame = (TextMessage) new JSONFormat().errorFrame(ErrorCode.DEVICE_ERROR, "GET /ws/x", "no \"XTIM\"");

        assertEquals("{\"type\":\"error\",\"status\":true,\"code\":5000,\"name\":\"DEVICE_ERROR\",\"source\":\"rade-japc GET /ws/x\",\"message\":\"no \\\"XTIM\\\"\"}",
                frame.getPayload());
    }
}
