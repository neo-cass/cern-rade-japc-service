package cern.rade.services.japc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** How WebSocket paths are reduced to what follows their resource prefix, with and without a version. */
class ApiPathsTest {
    @Test
    void versionedAndUnversionedPrefixesAreStripped() {
        assertEquals("/DEV/Prop", ApiPaths.stripWebSocketBase("/ws/v1/devices/DEV/Prop"));
        assertEquals("/DEV/Prop", ApiPaths.stripWebSocketBase("/ws/devices/DEV/Prop"));
        assertEquals("/DEV", ApiPaths.stripWebSocketBase("/ws/devices/DEV"));
        assertEquals("/domains/CPS/supercycle", ApiPaths.stripWebSocketBase("/ws/v1/timing/domains/CPS/supercycle"));
        assertEquals("/domains/CPS/supercycle", ApiPaths.stripWebSocketBase("/ws/timing/domains/CPS/supercycle"));
    }

    @Test
    void anyDeviceNameIsKept() {
        assertEquals("/v1/Prop", ApiPaths.stripWebSocketBase("/ws/v1/devices/v1/Prop"));
        assertEquals("/vacuum/Prop", ApiPaths.stripWebSocketBase("/ws/v1/devices/vacuum/Prop"));
    }

    @Test
    void otherPathsAreNotRecognized() {
        assertNull(ApiPaths.stripWebSocketBase("/ws/v2/devices/DEV/Prop"));
        assertNull(ApiPaths.stripWebSocketBase("/ws/v1/DEV/Prop"));
        assertNull(ApiPaths.stripWebSocketBase("/other/devices/DEV/Prop"));
    }
}
