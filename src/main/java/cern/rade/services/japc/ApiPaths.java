package cern.rade.services.japc;

import java.util.List;

/**
 * Route prefixes and path patterns of the API, shared by the controllers and the security configuration.
 * <p>
 * Every API version has its own prefix ({@code /api/v1}, {@code /ws/v1}). The unversioned prefixes {@code /api} and
 * {@code /ws} always serve the latest version, today v1. When a v2 is added, its controllers list
 * {@code {API, API_V2}} and the v1 controllers keep only {@code API_V1}.
 */
public final class ApiPaths {
    public static final String API = "/api";
    public static final String API_V1 = "/api/v1";
    public static final String WS = "/ws";
    public static final String WS_V1 = "/ws/v1";
    public static final String ADMIN = "/admin";
    public static final String ADMIN_API = ADMIN + "/api";
    public static final String RBAC = "/rbac";
    public static final String RBAC_SESSION = RBAC + "/session";
    public static final String DEVICES = "/devices";
    public static final String TIMING = "/timing";
    public static final String DEVICE = DEVICES + "/{device}";
    public static final String DEVICE_PROPERTY = DEVICE + "/{property}";
    public static final String DEVICE_PROPERTY_FIELD = DEVICE_PROPERTY + "/{field}";

    private static final List<String> WEB_SOCKET_BASES = List.of(
            WS_V1 + DEVICES, WS + DEVICES, WS_V1 + TIMING, WS + TIMING);

    private ApiPaths() {
    }

    /**
     * @return the path after the device or timing WebSocket prefix that matched, or null if none did
     */
    public static String stripWebSocketBase(String path) {
        for (String base : WEB_SOCKET_BASES) {
            if (path.startsWith(base + "/")) {
                return path.substring(base.length());
            }
        }
        return null;
    }
}
