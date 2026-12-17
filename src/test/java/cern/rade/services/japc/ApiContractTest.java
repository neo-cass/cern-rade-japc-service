package cern.rade.services.japc;

import cern.cmw.rda3.common.exception.SecurityException;
import cern.japc.core.AcquiredParameterValue;
import cern.japc.core.Parameter;
import cern.japc.core.ParameterException;
import cern.japc.core.ParameterValueListener;
import cern.japc.core.Selector;
import cern.japc.core.SubscriptionHandle;
import cern.japc.core.ValueHeader;
import cern.japc.core.factory.MapParameterValueFactory;
import cern.japc.core.factory.SimpleParameterValueFactory;
import cern.japc.value.EnumItemSet;
import cern.japc.value.EnumRepresentation;
import cern.japc.value.EnumType;
import cern.japc.value.MapDescriptor;
import cern.japc.value.MapParameterValue;
import cern.japc.value.ParameterValue;
import cern.japc.value.SimpleDescriptor;
import cern.japc.value.SimpleParameterValue;
import cern.japc.value.factory.DomainValueFactory;
import cern.japc.value.spi.value.EnumItemData;
import cern.japc.value.spi.value.EnumTypeRegistry;
import cern.rade.services.codec.cbor.CBORCodec;
import cern.rade.services.codec.labview.LVTypeEncoder;
import cern.rade.services.common.containers.labview.LVArrayDescriptor;
import cern.rade.services.common.containers.labview.LVClusterDescriptor;
import cern.rade.services.common.containers.labview.LVEnumSetDescriptor;
import cern.rade.services.common.containers.labview.LVType;
import cern.rade.services.common.containers.labview.LVTypeDescriptor;
import cern.rade.services.japc.error.ErrorCode;
import cern.rade.services.japc.format.LabVIEWFormat;
import cern.rade.services.japc.parameter.ParameterProvider;
import cern.rade.services.japc.rbac.RbacSession;
import cern.rade.services.japc.rbac.RbacSessionRegistry;
import cern.rade.services.japc.rbac.TestSessions;
import cern.rade.services.japc.rbac.TestSessions.TestSession;
import cern.rade.services.japc.timing.StubTimingGateway;
import cern.rade.services.japc.timing.TimingEvent;
import cern.rade.services.japc.timing.TimingGateway;
import cern.timing.client.TimingValue;
import cern.rade.services.japc.rbac.login.RbacCredentials;
import cern.rade.services.japc.rbac.login.RbacLogin;
import cern.rade.services.japc.security.RbacTokenSupport;
import cern.rbac.client.authentication.AuthenticationException;
import cern.rbac.common.RbaToken;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.cbor.CBORMapper;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.Socket;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The HTTP and WebSocket contract of the whole service: the real application, in process, with a stub device and a
 * stub login, called through the real security chains like a client would.
 */
class ApiContractTest {
    private static final String DATA = "/api/v1/devices/DEV/Prop";
    private static final String LOGIN_HINT = "PUT /rbac/session";
    private static final String LABVIEW = LabVIEWFormat.MEDIA_TYPE;
    private static final String SET_JSON = "{\"@type\":\"map_value\",\"number\":{\"@type\":\"double_value\",\"value\":2.5}}";
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static ConfigurableApplicationContext context;
    private static int port;

    // ---------------------------------------------------------------------------------------------------------------
    // The application under test
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * What replaces the outside world: the device, the RBAC token support and a login scheme "Test".
     */
    @Configuration
    public static class Stubs {
        static final List<Set> SETS = new CopyOnWriteArrayList<>();
        static final Map<String, AtomicInteger> STOPS = new ConcurrentHashMap<>();
        static final Map<String, AtomicInteger> STARTS = new ConcurrentHashMap<>();
        static final StubTimingGateway TIMING = new StubTimingGateway();
        static final int BIG_ARRAY = 20_000;
        static final TestSession SUBSCRIBER = TestSessions.of("rsjapcsubs", "RADE-SERVICES-JAPC-SUBSCRIBER");

        record Set(String name, ParameterValue value) {
        }

        /** The parameters of the devices named FLAGS have an enum set field "flags" whose value is {FAULT, READY}. */
        static final EnumType FLAGS = EnumTypeRegistry.registerEnumTypeIfUnknown("ApiContractFlags", EnumRepresentation.INT,
                java.util.Set.of(new EnumItemData(1, "BUSY"), new EnumItemData(2, "FAULT"), new EnumItemData(4, "READY")));
        static final EnumItemSet FLAGS_VALUE = DomainValueFactory.newEnumItemSet(FLAGS, FLAGS.valueOf("FAULT"), FLAGS.valueOf("READY"));

        private interface Handler {
            Object handle(String method, Object[] args) throws Throwable;
        }

        @Bean
        @Primary
        public ParameterProvider stubParameters() {
            return name -> {
                if (name.startsWith("MISSING/")) {
                    throw new ParameterException(name, "no such device");
                }
                if (name.startsWith("NOPROP/")) {
                    throw new ParameterException(name, "UNKNOWN_PROPERTY: Device 'NOPROP' has no property named 'Prop'");
                }
                if (name.startsWith("BOOM/")) {
                    throw new IllegalStateException("secret internals");
                }
                return parameter(name);
            };
        }

        @Bean
        @Primary
        public TimingGateway stubTimingGateway() {
            return TIMING;
        }

        @Bean
        @Primary
        public RbacSession stubSubscriberSession() {
            return SUBSCRIBER;
        }

        @Bean
        @Primary
        public RbacTokenSupport stubTokenSupport() {
            return new RbacTokenSupport() {
                @Override
                public Collection<? extends GrantedAuthority> authorities(RbaToken token) {
                    return List.of();
                }

                @Override
                public Collection<? extends GrantedAuthority> authorities(RbacSession session) {
                    return session.roles().stream().map(RbacTokenSupport::roleAuthority).map(SimpleGrantedAuthority::new).toList();
                }
            };
        }

        /**
         * {@code Rbac: Test user:ROLE1,ROLE2} logs in without an RBAC server.
         */
        @Bean
        public RbacLogin testLogin() {
            return new RbacLogin() {
                @Override
                public String scheme() {
                    return "Test";
                }

                @Override
                public RbacSession login(RbacCredentials credentials) {
                    String[] parts = credentials.value().split(":", 2);
                    if (parts[1].equals("FAIL")) {
                        throw new AuthenticationException("wrong password");
                    }
                    return TestSessions.of(parts[0], parts[1].split(","));
                }
            };
        }

        private static Object stub(Class<?> type, Handler handler) {
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
                Object result = handler.handle(method.getName(), args == null ? new Object[0] : args);
                return result != null ? result : defaultValue(method);
            });
        }

        private static Object defaultValue(Method method) {
            Class<?> type = method.getReturnType();
            if (type == boolean.class) {
                return false;
            }
            if (type == long.class) {
                return 0L;
            }
            if (type == int.class) {
                return 0;
            }
            return null;
        }

        private static ParameterValue value(String name) {
            if (name.startsWith("EMPTYFLAGS/")) {
                MapParameterValue map = MapParameterValueFactory.newMapParameterValue();
                map.put("flags", SimpleParameterValueFactory.newSimpleParameterValue(new EnumItemSet[0]));
                return map;
            }
            if (name.startsWith("FLAGS/")) {
                SimpleParameterValue flags = SimpleParameterValueFactory.newSimpleParameterValue(FLAGS_VALUE);
                if (name.contains("#")) {
                    return flags;
                }
                MapParameterValue map = MapParameterValueFactory.newMapParameterValue();
                map.put("flags", flags);
                return map;
            }
            if (name.contains("#")) {
                return SimpleParameterValueFactory.newSimpleParameterValue(1.5);
            }
            MapParameterValue map = MapParameterValueFactory.newMapParameterValue();
            map.setDouble("number", 1.5);
            if (name.startsWith("BIG/")) {
                map.setDoubles("array", new double[BIG_ARRAY]);
            }
            return map;
        }

        private static AcquiredParameterValue acquired(String name, Selector selector) {
            ValueHeader header = (ValueHeader) stub(ValueHeader.class, (method, args) -> switch (method) {
                case "getAcqStamp" -> 111L;
                case "getCycleStamp" -> 222L;
                case "getSelector" -> selector;
                default -> null;
            });
            return (AcquiredParameterValue) stub(AcquiredParameterValue.class, (method, args) -> switch (method) {
                case "getValue" -> value(name);
                case "getHeader" -> header;
                case "getParameterName" -> name;
                default -> null;
            });
        }

        private static void denyIfRefused(String name) throws ParameterException {
            if (name.startsWith("REFUSED/")) {
                throw new ParameterException(name, "access denied", new SecurityException("access denied"));
            }
        }

        private static Parameter parameter(String name) {
            return (Parameter) stub(Parameter.class, (method, args) -> switch (method) {
                case "getName" -> name;
                case "getValue" -> {
                    denyIfRefused(name);
                    yield acquired(name, (Selector) args[0]);
                }
                case "setValue" -> {
                    denyIfRefused(name);
                    SETS.add(new Set(name, (ParameterValue) args[1]));
                    yield null;
                }
                case "createSubscription" -> subscription(name, (Selector) args[0], (ParameterValueListener) args[1]);
                case "getValueDescriptor" -> name.startsWith("FLAGS/") || name.startsWith("EMPTYFLAGS/") ? flagsDescriptor(name) : null;
                default -> null;
            });
        }

        private static Object flagsDescriptor(String name) {
            SimpleDescriptor field = (SimpleDescriptor) stub(SimpleDescriptor.class, (method, args) -> method.equals("getEnumType") ? FLAGS : null);
            return name.contains("#") ? field : stub(MapDescriptor.class, (method, args) -> method.equals("get") ? field : null);
        }

        private static SubscriptionHandle subscription(String name, Selector selector, ParameterValueListener listener) {
            boolean[] monitoring = {false};
            return (SubscriptionHandle) stub(SubscriptionHandle.class, (method, args) -> switch (method) {
                case "startMonitoring" -> {
                    if (name.startsWith("DENIED_START/")) {
                        throw new ParameterException(name, "access denied", new SecurityException("access denied"));
                    }
                    STARTS.computeIfAbsent(name, key -> new AtomicInteger()).incrementAndGet();
                    monitoring[0] = true;
                    if (name.startsWith("DENIED_UPDATE/")) {
                        listener.exceptionOccured(name, "access denied", new ParameterException(name, "access denied", new SecurityException("access denied")));
                    } else if (!name.startsWith("SILENT/")) {
                        listener.valueReceived(name, acquired(name, selector));
                    }
                    yield null;
                }
                case "stopMonitoring" -> {
                    monitoring[0] = false;
                    STOPS.computeIfAbsent(name, key -> new AtomicInteger()).incrementAndGet();
                    yield null;
                }
                case "isMonitoring" -> monitoring[0];
                default -> null;
            });
        }
    }

    @BeforeAll
    static void startService() {
        // command-line arguments, because the settings of the active profile (application-prod.yml) beat default properties
        context = new SpringApplicationBuilder(InitialiseService.class, Stubs.class).run(
                "--server.port=0",
                "--management.server.port=0",
                "--service-properties.rbac.required-role=USER",
                "--service-properties.rbac.admin-role=ADMIN",
                "--service-properties.rate-limit.burst=3",
                "--service-properties.rate-limit.requests-per-second-by-user.limited=1",
                "--service-properties.rate-limit.requests-per-second-by-user.limited2=1",
                "--service-properties.rate-limit.requests-per-second-by-user.limited3=1",
                "--service-properties.rbac.subscriber.username=",
                "--service-properties.rbac.subscriber.password=",
                "--service-properties.rbac.subscriber.required=false",
                "--service-properties.rate-limit.subscriptions-per-user=3",
                "--service-properties.subscription.first-update-timeout=2s",
                "--service-properties.subscription.ping-interval=200ms",
                "--service-properties.max-request-body=1KB");
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
    }

    @AfterAll
    static void stopService() {
        if (context != null) {
            context.close();
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * Registers a session of the user, as a login would, and returns the {@code Rbac} header value to use it.
     */
    private static String cached(String user, String... roles) {
        RbacSession session = context.getBean(RbacSessionRegistry.class).register(TestSessions.of(user, roles));
        return "Cached " + session.id();
    }

    /**
     * Like {@link #cached}, but returns the session so that a test can change what RBAC says about it.
     */
    private static TestSession session(String user) {
        TestSession session = TestSessions.of(user, "USER");
        context.getBean(RbacSessionRegistry.class).register(session);
        return session;
    }

    private static String login(RbacSession session) {
        return "Cached " + session.id();
    }

    private static String user(String user) {
        return cached(user, "USER");
    }

    /**
     * One HTTP request of a client.
     */
    private static final class Call {
        private final String method;
        private final String path;
        private String rbac;
        private String accept;
        private String contentType;
        private String descriptor;
        private byte[] body;
        private final Map<String, String> headers = new ConcurrentHashMap<>();

        Call(String method, String path) {
            this.method = method;
            this.path = path;
        }

        Call rbac(String rbac) {
            this.rbac = rbac;
            return this;
        }

        Call header(String name, String value) {
            headers.put(name, value);
            return this;
        }

        Call accept(String accept) {
            this.accept = accept;
            return this;
        }

        Call body(String contentType, byte[] body) {
            this.contentType = contentType;
            this.body = body;
            return this;
        }

        Call json(String body) {
            return body("application/json", body.getBytes(StandardCharsets.UTF_8));
        }

        Call descriptor(String descriptor) {
            this.descriptor = descriptor;
            return this;
        }

        HttpResponse<byte[]> send() throws Exception {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .timeout(Duration.ofSeconds(30))
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
            if (rbac != null) {
                request.header("Rbac", rbac);
            }
            if (accept != null) {
                request.header("Accept", accept);
            }
            if (contentType != null) {
                request.header("Content-Type", contentType);
            }
            if (descriptor != null) {
                request.header(LabVIEWFormat.TYPE_DESCRIPTOR_HEADER, descriptor);
            }
            headers.forEach(request::header);
            return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        }

        String origin() {
            return "rade-japc " + method + " " + path.replaceFirst("\\?.*", "");
        }
    }

    private static Call get(String path) {
        return new Call("GET", path);
    }

    private static Call put(String path) {
        return new Call("PUT", path);
    }

    private static Call delete(String path) {
        return new Call("DELETE", path);
    }

    private static String text(HttpResponse<byte[]> response) {
        return new String(response.body(), StandardCharsets.UTF_8);
    }

    private static JsonObject json(HttpResponse<byte[]> response) {
        return JsonParser.parseString(text(response)).getAsJsonObject();
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse(null);
    }

    private static void assertStatus(int expected, HttpResponse<byte[]> response) {
        assertEquals(expected, response.statusCode(), text(response));
    }

    /**
     * Asserts the JSON error of the service and returns it.
     */
    private static JsonObject assertError(int status, int code, Call call, HttpResponse<byte[]> response) {
        assertStatus(status, response);
        assertTrue(header(response, "Content-Type").startsWith("application/json"), header(response, "Content-Type"));
        JsonObject error = json(response);
        assertTrue(error.get("status").getAsBoolean(), error.toString());
        assertEquals(code, error.get("code").getAsInt(), error.toString());
        assertEquals(nameOf(code), error.get("name").getAsString(), error.toString());
        assertEquals(call.origin(), error.get("source").getAsString());
        assertNotNull(error.get("message"), error.toString());
        return error;
    }

    private static String nameOf(int code) {
        return Arrays.stream(ErrorCode.values()).filter(c -> c.value() == code).findFirst().orElseThrow().name();
    }

    private static JsonObject assertError(int status, int code, Call call) throws Exception {
        return assertError(status, code, call, call.send());
    }

    private static void assertLoginRequired(Call call) throws Exception {
        JsonObject error = assertError(401, 5002, call);
        assertTrue(error.get("message").getAsString().contains(LOGIN_HINT), error.toString());
    }

    private static String descriptorOf(String cluster, String... doubleFields) throws Exception {
        LVTypeDescriptor[] fields = Arrays.stream(doubleFields).map(name -> new LVTypeDescriptor(LVType.DBL, name))
                .toArray(LVTypeDescriptor[]::new);
        return LabVIEWFormat.typeDescriptorToHeader(LVTypeEncoder.encodeTypeDescriptor(new LVClusterDescriptor(cluster, fields)));
    }

    private static byte[] doubleBytes(double value) {
        return ByteBuffer.allocate(8).putDouble(value).array();
    }

    private static Stubs.Set setOn(String name) {
        return Stubs.SETS.stream().filter(set -> set.name().equals(name)).findFirst().orElse(null);
    }

    private static void assertSetNumber(String name, double expected) {
        Stubs.Set set = setOn(name);
        assertNotNull(set, "nothing was set on " + name);
        assertEquals(expected, set.value().castAsMap().getDouble("number"));
    }

    private static void await(String what, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "timed out waiting for " + what);
            Thread.sleep(50);
        }
    }

    private static WebSocket.Builder socket(String rbac, String subprotocol) {
        WebSocket.Builder builder = CLIENT.newWebSocketBuilder();
        if (rbac != null) {
            builder.header("Rbac", rbac);
        }
        if (subprotocol != null) {
            builder.subprotocols(subprotocol);
        }
        return builder;
    }

    private static WebSocket open(String path, String rbac, WebSocket.Listener listener) throws Exception {
        return socket(rbac, "json").buildAsync(URI.create("ws://localhost:" + port + path), listener).get(30, TimeUnit.SECONDS);
    }

    /**
     * The response to a WebSocket handshake that the server refused.
     */
    private static HttpResponse<?> refusedHandshake(String path, String rbac, String subprotocol) throws Exception {
        CompletableFuture<WebSocket> opening = socket(rbac, subprotocol)
                .buildAsync(URI.create("ws://localhost:" + port + path), new WebSocket.Listener() {
                });
        ExecutionException failure = assertThrows(ExecutionException.class, () -> opening.get(30, TimeUnit.SECONDS));
        return assertInstanceOf(WebSocketHandshakeException.class, failure.getCause()).getResponse();
    }

    private static int handshakeStatus(String path, String rbac, String subprotocol) throws Exception {
        return refusedHandshake(path, rbac, subprotocol).statusCode();
    }

    /**
     * The JSON error of a refused handshake, after checking its status.
     */
    private static JsonObject handshakeError(int status, int code, String path, String rbac) throws Exception {
        HttpResponse<?> response = refusedHandshake(path, rbac, "json");
        String body = switch (response.body()) {
            case InputStream stream -> new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            case String string -> string;
            case byte[] bytes -> new String(bytes, StandardCharsets.UTF_8);
            default -> throw new AssertionError("no body in the refusal: " + response.body());
        };
        assertEquals(status, response.statusCode(), body);
        JsonObject error = JsonParser.parseString(body).getAsJsonObject();
        assertEquals(code, error.get("code").getAsInt(), body);
        assertEquals(nameOf(code), error.get("name").getAsString(), body);
        assertEquals("rade-japc GET " + path.replaceFirst("\\?.*", ""), error.get("source").getAsString());
        return error;
    }

    /**
     * The response headers (names in lower case) of a successful LabVIEW WebSocket handshake, which the JDK client does not expose.
     */
    private static Map<String, String> labViewHandshakeHeaders(String path, String rbac, String descriptor) throws Exception {
        try (Socket socket = new Socket("localhost", port)) {
            socket.setSoTimeout(30_000);
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: localhost:" + port + "\r\nConnection: Upgrade\r\nUpgrade: websocket\r\n"
                    + "Sec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Protocol: labview-variant\r\n"
                    + "Rbac: " + rbac + "\r\n" + LabVIEWFormat.TYPE_DESCRIPTOR_HEADER + ": " + descriptor + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            String status = reader.readLine();
            assertTrue(status.contains(" 101 "), status);
            Map<String, String> headers = new HashMap<>();
            for (String line = reader.readLine(); line != null && !line.isEmpty(); line = reader.readLine()) {
                headers.put(line.substring(0, line.indexOf(':')).toLowerCase(Locale.ROOT), line.substring(line.indexOf(':') + 1).trim());
            }
            return headers;
        }
    }

    /**
     * The data of the first frame of a LabVIEW subscription, after the stamps and the selector.
     */
    private static byte[] firstLabViewFrameData(String path, String rbac, String descriptor) throws Exception {
        CompletableFuture<ByteBuffer> first = new CompletableFuture<>();
        WebSocket socket = socket(rbac, "labview-variant").header(LabVIEWFormat.TYPE_DESCRIPTOR_HEADER, descriptor).buildAsync(
                URI.create("ws://localhost:" + port + path), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
                        first.complete(ByteBuffer.allocate(data.remaining()).put(data).flip());
                        webSocket.request(1);
                        return null;
                    }
                }).get(30, TimeUnit.SECONDS);
        try {
            ByteBuffer frame = first.get(30, TimeUnit.SECONDS);
            frame.position(1 + 8 + 8);
            frame.position(frame.position() + 4 + frame.getInt(frame.position()));
            byte[] data = new byte[frame.remaining()];
            frame.get(data);
            return data;
        } finally {
            socket.abort();
        }
    }

    private static String enumSetDescriptor(String property, String field, String... items) throws Exception {
        LVTypeDescriptor enumSet = new LVEnumSetDescriptor(field, items);
        return LabVIEWFormat.typeDescriptorToHeader(property == null ? enumSet : new LVClusterDescriptor(property, new LVTypeDescriptor[]{enumSet}));
    }

    private static String[] enumSetItems(LVTypeDescriptor descriptor) {
        return ((LVEnumSetDescriptor) (descriptor instanceof LVClusterDescriptor cluster ? cluster.getFieldDescriptors()[0] : descriptor)).getItems();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Authentication
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void requestsWithoutLoginAreToldHowToLogIn() throws Exception {
        assertLoginRequired(get(DATA));
        assertLoginRequired(put(DATA).json(SET_JSON));
        assertLoginRequired(get("/rbac/session"));
        assertLoginRequired(get("/admin/api/info"));
        assertEquals(401, handshakeStatus("/ws/v1/devices/DEV/Prop", null, "json"));
    }

    @Test
    void loginErrorsFollowTheAcceptedFormat() throws Exception {
        HttpResponse<byte[]> response = get(DATA).accept(LABVIEW).send();
        assertStatus(401, response);
        assertTrue(header(response, "Content-Type").startsWith(LABVIEW), header(response, "Content-Type"));
        assertNotNull(header(response, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
    }

    @Test
    void invalidRbacHeadersAreRefused() throws Exception {
        String noColon = "Explicit " + Base64.getUrlEncoder().encodeToString("nocolon".getBytes(StandardCharsets.ISO_8859_1));
        for (String rbac : new String[]{"Cached " + UUID.randomUUID(), "Unknown abc", "Cached", "Explicit !!!", noColon}) {
            assertStatus(401, put("/rbac/session").rbac(rbac).send());
        }
    }

    @Test
    void loginSchemesAreOnlyAcceptedWhereClientsLogIn() throws Exception {
        String login = "Test a:USER";
        assertLoginRequired(get(DATA).rbac(login));
        assertLoginRequired(put(DATA).rbac(login).json(SET_JSON));
        assertLoginRequired(get("/rbac/session").rbac(login));
        assertLoginRequired(delete("/rbac/session").rbac(login));
        assertLoginRequired(get("/admin/api/info").rbac(login));
        assertEquals(401, handshakeStatus("/ws/v1/devices/DEV/Prop", login, "json"));
    }

    @Test
    void usersWithoutTheRequiredRoleAreForbidden() throws Exception {
        Call call = get(DATA).rbac(cached("other1", "OTHER"));
        JsonObject error = assertError(403, 5008, call);
        assertEquals("RBAC role USER required", error.get("message").getAsString());
        assertEquals(403, handshakeStatus("/ws/v1/devices/DEV/Prop", cached("other2", "OTHER"), "json"));
    }

    @Test
    void theApiNeedsTheUserRoleAndTheAdminApiTheAdminRole() throws Exception {
        assertStatus(403, get("/admin/api/info").rbac(user("plain1")).send());
        assertStatus(403, get(DATA).rbac(cached("admin2", "ADMIN")).send());
        assertStatus(200, get("/rbac/session").rbac(cached("admin3", "ADMIN")).send());
    }

    @Test
    void everythingElseIsDeniedByDefault() throws Exception {
        assertStatus(403, get("/nope").rbac(user("plain2")).send());
        assertStatus(401, get("/nope").send());
    }

    @Test
    void homePageAndReadinessNeedNoLogin() throws Exception {
        assertStatus(200, get("/").send());
        assertStatus(200, get("/readyz").send());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Login flow
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void loginHandsOutACachedIdThatCanBeUsedAndRevoked() throws Exception {
        HttpResponse<byte[]> login = put("/rbac/session").rbac("Test alice:USER").send();
        assertStatus(204, login);
        assertEquals(0, login.body().length);
        String id = header(login, "Rbac");
        assertTrue(id.matches("^Cached [0-9a-f-]{36}$"), id);
        assertEquals("no-store", header(login, "Cache-Control"));
        assertStatus(200, get(DATA).rbac(id).send());

        HttpResponse<byte[]> again = put("/rbac/session").rbac(id).send();
        assertStatus(204, again);
        assertEquals(id, header(again, "Rbac"));

        HttpResponse<byte[]> info = get("/rbac/session").rbac(id).send();
        assertStatus(200, info);
        JsonObject session = json(info);
        assertEquals("alice", session.get("user").getAsString());
        for (String field : new String[]{"roles", "loginType", "tokenExpiry", "sessionExpiry"}) {
            assertTrue(session.has(field), field + " missing in " + session);
        }
        assertFalse(text(info).contains(id.substring("Cached ".length())), "the secret id must not be returned");

        assertStatus(204, delete("/rbac/session").rbac(id).send());
        assertStatus(401, get(DATA).rbac(id).send());
    }

    @Test
    void loginWithoutTheRequiredRoleIsForbiddenAndLeavesNoSession() throws Exception {
        assertStatus(403, put("/rbac/session").rbac("Test bob:OTHER").send());
        RbacSessionRegistry registry = context.getBean(RbacSessionRegistry.class);
        await("the unissued session to be dropped", () -> registry.sessionsOf("bob").isEmpty());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Data
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void getReturnsTheValueWithItsStamps() throws Exception {
        String rbac = user("reader1");
        for (String path : new String[]{DATA, "/api/devices/DEV/Prop"}) {
            HttpResponse<byte[]> response = get(path).rbac(rbac).send();
            assertStatus(200, response);
            assertTrue(header(response, "Content-Type").startsWith("application/json"), header(response, "Content-Type"));
            assertEquals("111", header(response, "Acq-Stamp"));
            assertEquals("222", header(response, "Cycle-Stamp"));
            assertEquals("", header(response, "Selector"));
            assertNull(header(response, "Rbac"), "data calls must not hand out the cached id");
            assertEquals(1.5, json(response).getAsJsonObject("number").get("value").getAsDouble());
        }
    }

    @Test
    void getCanSelectAFieldOrFields() throws Exception {
        String rbac = user("reader2");
        HttpResponse<byte[]> field = get(DATA + "/number").rbac(rbac).send();
        assertStatus(200, field);
        assertEquals(1.5, json(field).get("value").getAsDouble(), text(field));

        HttpResponse<byte[]> fields = get(DATA + "?fields=number").rbac(rbac).send();
        assertStatus(200, fields);
        assertTrue(json(fields).has("number"), text(fields));

        assertError(400, 5003, get(DATA + "?fields=nope").rbac(rbac));
    }

    @Test
    void getInLabViewFormatReturnsBinaryDataAndItsDescriptor() throws Exception {
        HttpResponse<byte[]> response = get(DATA).rbac(user("reader3")).accept(LABVIEW).send();
        assertStatus(200, response);
        assertTrue(header(response, "Content-Type").startsWith(LABVIEW), header(response, "Content-Type"));
        assertNotNull(header(response, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
        assertEquals(ByteBuffer.wrap(doubleBytes(1.5)), ByteBuffer.wrap(response.body()));
    }

    @Test
    void setWritesTheValueToTheDevice() throws Exception {
        HttpResponse<byte[]> response = put("/api/v1/devices/DEV2/Prop").rbac(user("writer1")).json(SET_JSON).send();
        assertStatus(200, response);
        assertEquals(0, response.body().length);
        assertSetNumber("DEV2/Prop", 2.5);
    }

    @Test
    void setRefusesMalformedOrUnsupportedBodies() throws Exception {
        String rbac = user("writer2");
        assertError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).json("{not json"));
        assertError(415, 5003, put("/api/v1/devices/DEV2/Prop").rbac(rbac).body("text/plain", "hello".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void deviceOnlyRoutesNeedALabViewDescriptor() throws Exception {
        String rbac = user("device1");
        String descriptor = descriptorOf("Prop", "number");
        assertError(404, 5003, get("/api/v1/devices/DEV").rbac(rbac));
        assertStatus(406, get("/api/v1/devices/DEV").rbac(rbac).descriptor(descriptor).accept("application/json").send());
        assertStatus(415, put("/api/v1/devices/DEV").rbac(rbac).descriptor(descriptor).json(SET_JSON).send());
    }

    @Test
    void setInLabViewFormatTakesThePropertyFromThePathOrTheDescriptor() throws Exception {
        String rbac = user("writer3");
        String descriptor = descriptorOf("Prop", "number");
        assertStatus(200, put("/api/v1/devices/LV1/Prop").rbac(rbac).descriptor(descriptor).body(LABVIEW, doubleBytes(3.5)).send());
        assertSetNumber("LV1/Prop", 3.5);
        assertStatus(200, put("/api/v1/devices/LV2").rbac(rbac).descriptor(descriptor).body(LABVIEW, doubleBytes(4.5)).send());
        assertSetNumber("LV2/Prop", 4.5);
    }

    @Test
    void setInLabViewFormatRefusesBadDescriptors() throws Exception {
        String rbac = user("writer4");
        String invalid = Base64.getUrlEncoder().encodeToString(new byte[]{0, 6, 0, 0x50, (byte) 0xFF, (byte) 0xFF});
        assertStatus(400, put("/api/v1/devices/LV3/Prop").rbac(rbac).descriptor(invalid).body(LABVIEW, doubleBytes(1)).send());
        assertStatus(400, put("/api/v1/devices/LV3/Prop").rbac(rbac).descriptor(descriptorOf("Other", "number")).body(LABVIEW, doubleBytes(1)).send());
        assertNull(setOn("LV3/Prop"));
    }

    @Test
    void wildcardSelectorsAreABadRequestForGetAndSet() throws Exception {
        String rbac = user("wildcard2");
        int sets = Stubs.SETS.size();
        for (String selector : new String[]{"CPS.USER.*", "CPS.USER.SFT*", "CPS.USER.LHC1|CPS.USER.LHC2"}) {
            String path = "/api/v1/devices/DEV2/Prop?selector=" + URLEncoder.encode(selector, StandardCharsets.UTF_8);
            assertError(400, 5003, get(path).rbac(rbac));
            assertError(400, 5003, put(path).rbac(rbac).json(SET_JSON));
            assertStatus(400, get(path).rbac(rbac).descriptor(descriptorOf("Prop", "number")).accept(LABVIEW).send());
        }
        assertEquals(sets, Stubs.SETS.size());
        HttpResponse<byte[]> multiplexed = get("/api/v1/devices/DEV/Prop?selector=CPS.USER.SFTPRO1").rbac(rbac).send();
        assertStatus(200, multiplexed);
        assertEquals("CPS.USER.SFTPRO1", header(multiplexed, "Selector"));
    }

    @Test
    void invalidNamesAreABadRequest() throws Exception {
        assertError(400, 5003, get("/api/v1/devices/DEV/Prop%23x").rbac(user("names1")));
    }

    @Test
    void aDeviceErrorNamingAMissingPropertyIsNotFound() throws Exception {
        assertError(404, 5000, get("/api/v1/devices/NOPROP/Prop").rbac(user("errors2")));
    }

    @Test
    void deviceErrorsAreBadGatewayAndInternalErrorsAreHidden() throws Exception {
        String rbac = user("errors1");
        JsonObject error = assertError(502, 5000, get("/api/v1/devices/MISSING/Prop").rbac(rbac));
        assertTrue(error.get("message").getAsString().contains("no such device"), error.toString());

        Call boom = get("/api/v1/devices/BOOM/Prop").rbac(rbac);
        HttpResponse<byte[]> response = boom.send();
        error = assertError(500, 5004, boom, response);
        assertTrue(error.get("message").getAsString().matches("Internal error, id [0-9a-f]{12}"), error.toString());
        assertFalse(text(response).contains("secret"), text(response));
    }

    @Test
    void aDeviceRbacRefusalOfGetAndSetIsAccessDenied() throws Exception {
        String rbac = user("refused2");
        assertError(403, 5006, get("/api/v1/devices/REFUSED/Prop").rbac(rbac));
        assertError(403, 5006, put("/api/v1/devices/REFUSED/Prop").rbac(rbac).json(SET_JSON));
    }

    @Test
    void requestHeadersUpTo32KbReachTheService() throws Exception {
        String rbac = user("headers1");
        assertStatus(200, get(DATA).rbac(rbac).header("X-Padding", "a".repeat(20_000)).send());
        assertStatus(400, get(DATA).rbac(rbac).header("X-Padding", "a".repeat(33_000)).send());
    }

    @Test
    void tooLargeBodiesAreRefused() throws Exception {
        byte[] body = new byte[1025];
        Arrays.fill(body, (byte) ' ');
        assertError(413, 5003, put("/api/v1/devices/DEV2/Big").rbac(user("big1")).body("application/json", body));

        byte[] exact = new byte[1024];
        Arrays.fill(exact, (byte) ' ');
        byte[] json = SET_JSON.getBytes(StandardCharsets.UTF_8);
        System.arraycopy(json, 0, exact, 0, json.length);
        assertStatus(200, put("/api/v1/devices/DEV2/Prop").rbac(user("big1")).body("application/json", exact).send());
    }

    @Test
    void requestsAboveTheRateLimitAreTurnedAway() throws Exception {
        String rbac = user("limited");
        List<HttpResponse<byte[]>> responses = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            responses.add(get(DATA).rbac(rbac).send());
        }
        HttpResponse<byte[]> limited = responses.stream().filter(r -> r.statusCode() == 429).findFirst()
                .orElseThrow(() -> new AssertionError("no 429 in " + responses.stream().map(HttpResponse::statusCode).toList()));
        assertEquals(5005, json(limited).get("code").getAsInt());
        assertNotNull(header(limited, "Retry-After"));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Admin
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void adminApiShowsTheServiceInfo() throws Exception {
        HttpResponse<byte[]> response = get("/admin/api/info").rbac(cached("admin4", "ADMIN")).send();
        assertStatus(200, response);
        assertEquals("USER", json(response).get("requiredRole").getAsString());
        assertEquals("ADMIN", json(response).get("adminRole").getAsString());
        assertNotNull(header(response, "Content-Security-Policy"));
    }

    @Test
    void adminCanListAndRevokeSessionsWithoutSeeingTheirSecrets() throws Exception {
        String admin = cached("admin5", "ADMIN");
        RbacSession victim = context.getBean(RbacSessionRegistry.class).register(TestSessions.of("victim", "USER"));
        String victimLogin = "Cached " + victim.id();
        assertStatus(200, get(DATA).rbac(victimLogin).send());

        HttpResponse<byte[]> list = get("/admin/api/sessions").rbac(admin).send();
        assertStatus(200, list);
        assertTrue(text(list).contains(victim.handle()), text(list));
        assertFalse(text(list).contains(victim.id()), "the secret id must not be listed");

        assertStatus(204, delete("/admin/api/sessions/" + victim.handle()).rbac(admin).send());
        assertStatus(401, get(DATA).rbac(victimLogin).send());
        assertError(404, 5003, delete("/admin/api/sessions/unknown").rbac(admin));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // WebSocket
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void subscriptionSendsTheValueAndStopsWhenTheClientCloses() throws Exception {
        int stopsBefore = Stubs.STOPS.computeIfAbsent("DEV/Prop", key -> new AtomicInteger()).get();
        assertFirstFrameIsData("/ws/v1/devices/DEV/Prop", user("subscriber1"));
        await("the subscription to stop", () -> Stubs.STOPS.get("DEV/Prop").get() > stopsBefore);
    }

    /**
     * Subscribes, checks that the first frame is the stub's data, and closes.
     */
    private static JsonObject assertFirstFrameIsData(String path, String rbac) throws Exception {
        CompletableFuture<String> first = new CompletableFuture<>();
        WebSocket socket = open(path, rbac, new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                first.complete(data.toString());
                webSocket.request(1);
                return null;
            }
        });
        try {
            JsonObject frame = JsonParser.parseString(first.get(30, TimeUnit.SECONDS)).getAsJsonObject();
            assertEquals("data", frame.get("type").getAsString());
            assertEquals(111, frame.get("acqStamp").getAsLong());
            assertEquals(1.5, frame.getAsJsonObject("value").getAsJsonObject("number").get("value").getAsDouble());
            return frame;
        } finally {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "done");
            socket.abort();
        }
    }

    @Test
    void subscriptionsRunUnderTheSubscriberAccountAfterRbacAllowsTheUser() throws Exception {
        TestSession user = session("subscriber3");
        int subscriberTokens = Stubs.SUBSCRIBER.tokenUses();
        assertFirstFrameIsData("/ws/v1/devices/DEV/Prop", login(user));
        assertEquals(1, user.authorizationChecks());
        assertTrue(Stubs.SUBSCRIBER.tokenUses() > subscriberTokens, "the subscription did not run under the subscriber account");
    }

    @Test
    void subscriptionIsRefusedWhenTheUserLacksTheRequiredRole() throws Exception {
        JsonObject error = handshakeError(403, 5008, "/ws/v1/devices/DEV/Prop", cached("norole1", "OTHER"));
        assertEquals("RBAC role USER required", error.get("message").getAsString());
    }

    @Test
    void subscriptionIsRefusedWhenRbacRefusesTheUser() throws Exception {
        TestSession user = session("refused1");
        user.authorize((device, property) -> !device.equals("PROTECTED"));
        int starts = Stubs.STARTS.computeIfAbsent("PROTECTED/Prop", key -> new AtomicInteger()).get();
        JsonObject error = handshakeError(403, 5006, "/ws/v1/devices/PROTECTED/Prop", login(user));
        String message = error.get("message").getAsString();
        assertTrue(message.contains("refused1") && message.contains("PROTECTED/Prop") && message.contains("Monitor"), message);
        assertEquals(starts, Stubs.STARTS.get("PROTECTED/Prop").get(), "nothing may be subscribed for a refused user");
        assertFirstFrameIsData("/ws/v1/devices/DEV/Prop", login(user));
    }

    @Test
    void subscriptionIsRefusedWhenTheDeviceRefusesTheSubscriberAccount() throws Exception {
        for (String device : new String[]{"DENIED_START", "DENIED_UPDATE"}) {
            TestSession user = session("denied-" + device);
            int stops = Stubs.STOPS.computeIfAbsent(device + "/Prop", key -> new AtomicInteger()).get();
            JsonObject error = handshakeError(403, 5007, "/ws/v1/devices/" + device + "/Prop", login(user));
            String message = error.get("message").getAsString();
            assertTrue(message.contains(device + "/Prop") && message.contains("RADE-SERVICES-JAPC-SUBSCRIBER")
                    && message.contains("Monitor"), message);
            assertFalse(message.contains("rsjapcsubs"), "the service account is not named: " + message);
            assertEquals(1, user.authorizationChecks(), "RBAC must be asked about the user first");
            assertEquals(stops + 1, Stubs.STOPS.get(device + "/Prop").get(), "the device subscription must be stopped");
        }
    }

    @Test
    void subscriptionIsRefusedWhenNoFirstUpdateArrives() throws Exception {
        int stops = Stubs.STOPS.computeIfAbsent("SILENT/Prop", key -> new AtomicInteger()).get();
        handshakeError(504, 5000, "/ws/v1/devices/SILENT/Prop", user("silent1"));
        assertEquals(stops + 1, Stubs.STOPS.get("SILENT/Prop").get(), "the device subscription must be stopped");
    }

    /**
     * An open subscription whose first frame has arrived; {@code closed} completes with the close code the server sends.
     */
    private record OpenSubscription(WebSocket socket, CompletableFuture<Integer> closed, CompletableFuture<String> reason,
                                    List<String> frames) {
    }

    private static OpenSubscription subscribe(String path, String rbac) throws Exception {
        CompletableFuture<Integer> closed = new CompletableFuture<>();
        CompletableFuture<String> reason = new CompletableFuture<>();
        CompletableFuture<String> first = new CompletableFuture<>();
        List<String> frames = new CopyOnWriteArrayList<>();
        WebSocket socket = open(path, rbac, new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                frames.add(data.toString());
                first.complete(data.toString());
                webSocket.request(1);
                return null;
            }

            @Override
            public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String closeReason) {
                closed.complete(statusCode);
                reason.complete(closeReason);
                return null;
            }
        });
        first.get(30, TimeUnit.SECONDS);
        return new OpenSubscription(socket, closed, reason, frames);
    }

    @Test
    void openSubscriptionIsClosedWhenTheRenewedTokenIsRefused() throws Exception {
        TestSession user = session("recheck1");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        user.authorize((device, property) -> false);
        Thread.sleep(700);
        assertFalse(subscription.closed().isDone(), "RBAC is only asked again when the token is renewed");
        user.renewToken();
        assertEquals(4006, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void openSubscriptionIsClosedWhenTheSessionEnds() throws Exception {
        TestSession user = session("recheck2");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        user.end();
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void timingSubscriptionIsClosedWhenTheSessionEnds() throws Exception {
        TestSession user = session("recheck3");
        OpenSubscription subscription = subscribe("/ws/v1/timing/domains/CPS/active-users", login(user));
        user.end();
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void timingSubscriptionIsClosedWhenTheRenewedTokenLacksTheRequiredRole() throws Exception {
        TestSession user = session("recheck4");
        OpenSubscription subscription = subscribe("/ws/v1/timing/domains/CPS/active-users", login(user));
        user.roles("OTHER");
        user.renewToken();
        assertEquals(4008, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void openSubscriptionIsClosedWhenTheRenewedTokenLacksTheRequiredRole() throws Exception {
        TestSession user = session("recheck5");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        user.roles("OTHER");
        user.renewToken();
        assertEquals(4008, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void adminSeesHowManyClientsShareASubscription() throws Exception {
        String selector = "?selector=CPS.USER.GROUPED";
        OpenSubscription first = subscribe("/ws/v1/devices/DEV/Prop" + selector, user("group1"));
        OpenSubscription second = subscribe("/ws/v1/devices/DEV/Prop" + selector, user("group2"));
        HttpResponse<byte[]> response = get("/admin/api/subscriptions/groups").rbac(cached("admin6", "ADMIN")).send();
        assertStatus(200, response);
        JsonObject group = JsonParser.parseString(text(response)).getAsJsonArray().asList().stream().map(JsonElement::getAsJsonObject)
                .filter(g -> g.get("selector").getAsString().equals("CPS.USER.GROUPED")).findFirst().orElseThrow();
        assertEquals("DEV/Prop", group.get("parameter").getAsString());
        assertEquals(2, group.get("clients").getAsInt());
        first.socket().abort();
        second.socket().abort();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Timing
    // ---------------------------------------------------------------------------------------------------------------

    private static JsonElement timing(String path) throws Exception {
        HttpResponse<byte[]> response = get(path).rbac(user("timing" + path.hashCode())).send();
        assertStatus(200, response);
        assertTrue(header(response, "Content-Type").startsWith("application/json"), header(response, "Content-Type"));
        return JsonParser.parseString(text(response));
    }

    @Test
    void timingDomainsAndTheirUsersAndFields() throws Exception {
        JsonArray domains = timing("/api/v1/timing/domains").getAsJsonArray();
        assertTrue(domains.asList().stream().anyMatch(d -> d.getAsJsonObject().get("name").getAsString().equals("CPS")), domains.toString());
        assertEquals("[{\"name\":\"LHC1\",\"number\":4},{\"name\":\"SFTPRO1\",\"number\":3}]", timing("/api/v1/timing/domains/CPS/users").toString());
        assertEquals(2, timing("/api/v1/timing/domains/CPS/fields").getAsJsonArray().size());
        JsonObject field = timing("/api/v1/timing/domains/CPS/fields/USER").getAsJsonObject();
        assertEquals("ENUM", field.get("valueType").getAsString());
        assertEquals("LHC1", field.getAsJsonArray("enumItems").get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("INT", timing("/api/v1/timing/domains/CPS/fields/BEAM_ID").getAsJsonObject().get("valueType").getAsString());
    }

    @Test
    void timingValuesCarryTheirCycle() throws Exception {
        HttpResponse<byte[]> activeUsers = get("/api/v1/timing/domains/CPS/active-users").rbac(user("timingcycle")).send();
        assertStatus(200, activeUsers);
        assertEquals("CPS.USER.SFTPRO1", header(activeUsers, "Selector"));
        assertEquals("1000000000", header(activeUsers, "Acq-Stamp"));
        assertEquals("2000000000", header(activeUsers, "Cycle-Stamp"));
        assertEquals("[\"LHC1\",\"SFTPRO1\"]", text(activeUsers));

        JsonObject superCycle = timing("/api/v1/timing/domains/CPS/supercycle").getAsJsonObject();
        assertEquals("CPS", superCycle.get("domain").getAsString());
        assertEquals("SFTPRO1", superCycle.getAsJsonArray("normalCycles").get(0).getAsJsonObject().get("user").getAsString());
        assertEquals("{\"SFTPRO1\":\"CPS_SFTPRO\"}", timing("/api/v1/timing/domains/CPS/lsa-cycles").toString());
    }

    @Test
    void timingXtimsBcdsBeamsAndSelectors() throws Exception {
        JsonObject xtims = timing("/api/v1/timing/domains/CPS/xtims").getAsJsonObject();
        assertEquals("XTIM.PX.SCY-CT", xtims.getAsJsonObject("startCycle").get("device").getAsString());
        assertEquals("Acquisition", xtims.getAsJsonObject("startCycle").get("property").getAsString());
        JsonObject lnaXtims = timing("/api/v1/timing/domains/LNA/xtims").getAsJsonObject();
        assertFalse(lnaXtims.has("startSuperCycle"));
        assertEquals("XTIM.AX.SGS-CT", lnaXtims.getAsJsonObject("startCycle").get("device").getAsString());
        for (String path : new String[]{"/api/v1/timing/bcds/scheduled", "/api/v1/timing/bcds/scheduled?variant=sps-alone"}) {
            JsonObject bcd = timing(path).getAsJsonObject();
            assertEquals(7, bcd.get("id").getAsInt());
            assertEquals(0, bcd.getAsJsonObject("domainOffsets").get("CPS").getAsInt());
            assertEquals("CPS", bcd.getAsJsonObject("superCycles").getAsJsonObject("CPS").get("domain").getAsString());
        }
        assertEquals(1, timing("/api/v1/timing/bcds/loaded?variant=lei-alone").getAsJsonArray().size());
        assertEquals("[\"LHC1\",\"SFTPRO\"]", timing("/api/v1/timing/cycles/5/beams").toString());

        JsonObject concrete = timing("/api/v1/timing/selectors/CPS.USER.SFTPRO1").getAsJsonObject();
        assertTrue(concrete.get("valid").getAsBoolean());
        JsonObject wildcard = timing("/api/v1/timing/selectors/CPS.USER.*").getAsJsonObject();
        assertEquals("[\"CPS.USER.LHC1\",\"CPS.USER.SFTPRO1\"]", wildcard.get("resolved").toString());
        assertFalse(timing("/api/v1/timing/selectors/NOPE").getAsJsonObject().get("valid").getAsBoolean());
    }

    @Test
    void unknownTimingThingsAreNotFoundAndBadVariantsAreBadRequests() throws Exception {
        String rbac = user("timing404");
        assertError(404, 5003, get("/api/v1/timing/domains/XYZ/users").rbac(rbac));
        assertError(404, 5003, get("/api/v1/timing/domains/CPS/fields/NOPE").rbac(rbac));
        assertError(404, 5003, get("/api/v1/timing/cycles/abc/beams").rbac(rbac));
        assertError(400, 5003, get("/api/v1/timing/bcds/scheduled?variant=other").rbac(rbac));
        assertError(404, 5003, get("/api/v1/timing/nothing").rbac(rbac));
    }

    @Test
    void timingIsNotInLabViewAndFollowsTheApiVersionRules() throws Exception {
        String rbac = user("timingjson");
        assertStatus(406, get("/api/v1/timing/domains").rbac(rbac).accept(LABVIEW).send());
        assertStatus(406, get("/api/timing/domains/CPS/active-users").rbac(rbac).accept(LABVIEW).send());
        assertStatus(200, get("/api/timing/domains").rbac(rbac).send());
        assertStatus(406, get("/api/v1/timing/domains").rbac(rbac).accept("text/plain").send());
        assertStatus(200, get("/api/v1/timing/domains").rbac(rbac).accept("application/json").send());
        assertError(404, 5003, get("/api/v2/timing/domains").rbac(rbac));
        assertLoginRequired(get("/api/v1/timing/domains"));
        assertStatus(403, get("/api/v1/timing/domains").rbac(cached("other3", "OTHER")).send());
    }

    @Test
    void timingEventsAreStreamedToEveryClientFromOneSharedListener() throws Exception {
        int added = Stubs.TIMING.added(TimingEvent.ACTIVE_USERS);
        int removed = Stubs.TIMING.removed(TimingEvent.ACTIVE_USERS);
        OpenSubscription first = subscribe("/ws/v1/timing/domains/CPS/active-users", user("timingws1"));
        OpenSubscription second = subscribe("/ws/timing/domains/CPS/active-users", user("timingws2"));
        JsonObject frame = JsonParser.parseString(first.frames().get(0)).getAsJsonObject();
        assertEquals("data", frame.get("type").getAsString());
        assertEquals("CPS.USER.SFTPRO1", frame.get("selector").getAsString());
        assertEquals(1_000_000_000L, frame.get("acqStamp").getAsLong());
        assertEquals("[\"SFTPRO1\"]", frame.get("value").toString());
        assertEquals(1, second.frames().size(), "a client that joins gets the last value");
        assertEquals(added + 1, Stubs.TIMING.added(TimingEvent.ACTIVE_USERS), "one listener for both clients");

        Stubs.TIMING.happen(TimingEvent.ACTIVE_USERS, new TimingValue<>(4000, 3000, 0, "CPS.USER.LHC1", false, Set.of("LHC1")));
        await("both clients to get the new value", () -> first.frames().size() == 2 && second.frames().size() == 2);
        assertEquals("CPS.USER.LHC1", JsonParser.parseString(second.frames().get(1)).getAsJsonObject().get("selector").getAsString());

        first.socket().abort();
        await("the first client to leave", () -> Stubs.TIMING.removed(TimingEvent.ACTIVE_USERS) == removed);
        second.socket().sendClose(WebSocket.NORMAL_CLOSURE, "done");
        await("the listener to be removed with the last client", () -> Stubs.TIMING.removed(TimingEvent.ACTIVE_USERS) == removed + 1);
    }

    @Test
    void timingValuesWithAnExceptionAreSentAsErrorsAndTheClientStaysSubscribed() throws Exception {
        OpenSubscription subscription = subscribe("/ws/v1/timing/domains/CPS/lsa-cycles", user("timingws3"));
        Stubs.TIMING.happen(TimingEvent.LSA_CYCLES, new TimingValue<>(new IllegalStateException("no XTIM")));
        await("the error frame", () -> subscription.frames().size() == 2);
        JsonObject error = JsonParser.parseString(subscription.frames().get(1)).getAsJsonObject();
        assertEquals("error", error.get("type").getAsString());
        assertEquals(5000, error.get("code").getAsInt());
        assertEquals("DEVICE_ERROR", error.get("name").getAsString());
        assertFalse(subscription.closed().isDone());
        subscription.socket().abort();
    }

    @Test
    void timingHandshakesAreRefusedLikeDeviceHandshakes() throws Exception {
        String rbac = user("timingws4");
        assertEquals(404, handshakeStatus("/ws/v1/timing/domains/XYZ/active-users", rbac, "json"));
        assertEquals(404, handshakeStatus("/ws/v1/timing/domains/CPS/nothing", rbac, "json"));
        assertEquals(404, handshakeStatus("/ws/v1/timing/domains/CPS", rbac, "json"));
        assertEquals(404, handshakeStatus("/ws/v2/timing/domains/CPS/active-users", rbac, "json"));
        assertEquals(406, handshakeStatus("/ws/v1/timing/domains/CPS/active-users", rbac, "labview-variant"));
        assertEquals(400, handshakeStatus("/ws/v1/timing/domains/CPS/active-users", rbac, "xml"));
        assertEquals(401, handshakeStatus("/ws/v1/timing/domains/CPS/active-users", null, "json"));
        assertEquals(403, handshakeStatus("/ws/v1/timing/domains/CPS/active-users", cached("other4", "OTHER"), "json"));
    }

    @Test
    void timingSubscriptionsCountTowardsTheUsersSubscriptionLimitAndShowInTheAdminPanel() throws Exception {
        String rbac = user("timingws5");
        OpenSubscription device = subscribe("/ws/v1/devices/DEV/Prop", rbac);
        OpenSubscription timing = subscribe("/ws/v1/timing/domains/CPS/supercycle", rbac);
        OpenSubscription another = subscribe("/ws/v1/devices/DEV/Prop?selector=CPS.USER.LIMIT", rbac);
        assertEquals(429, handshakeStatus("/ws/v1/timing/domains/CPS/active-users", rbac, "json"));
        assertEquals(429, handshakeStatus("/ws/v1/devices/DEV/Prop", rbac, "json"));

        HttpResponse<byte[]> listed = get("/admin/api/subscriptions").rbac(cached("admin7", "ADMIN")).send();
        assertTrue(text(listed).contains("timing/CPS/supercycle"), text(listed));
        device.socket().abort();
        timing.socket().abort();
        another.socket().abort();
    }

    @Test
    void everyDataFrameNamesItsSelector() throws Exception {
        String rbac = user("selector1");
        assertEquals("", assertFirstFrameIsData("/ws/v1/devices/DEV/Prop", rbac).get("selector").getAsString());
        assertEquals("CPS.USER.SFTPRO1", assertFirstFrameIsData("/ws/v1/devices/DEV/Prop?selector=CPS.USER.SFTPRO1", rbac).get("selector").getAsString());
    }

    @Test
    void subscriptionsAcceptWildcardSelectors() throws Exception {
        JsonObject frame = assertFirstFrameIsData("/ws/v1/devices/DEV/Prop?selector=CPS.USER.SFT*%7CCPS.USER.LHC1", user("wildcard1"));
        assertEquals("CPS.USER.SFT*|CPS.USER.LHC1", frame.get("selector").getAsString());
    }

    @Test
    void unversionedUrlsServeTheLatestVersionAndUnknownVersionsAreNotFound() throws Exception {
        String rbac = user("versions1");
        HttpResponse<byte[]> latest = get("/api/devices/DEV/Prop").rbac(rbac).send();
        HttpResponse<byte[]> v1 = get(DATA).rbac(rbac).send();
        assertStatus(200, latest);
        assertStatus(200, v1);
        assertEquals(text(v1), text(latest));
        assertFirstFrameIsData("/ws/devices/DEV/Prop", rbac);

        assertError(404, 5003, get("/api/v2/devices/DEV/Prop").rbac(rbac));
        assertEquals(404, handshakeStatus("/ws/v2/devices/DEV/Prop", rbac, "json"));
    }

    @Test
    void deviceRoutesWithoutTheDevicesSegmentAreNotFound() throws Exception {
        String rbac = user("moved1");
        assertError(404, 5003, get("/api/v1/DEV/Prop").rbac(rbac));
        assertEquals(404, handshakeStatus("/ws/v1/DEV/Prop", rbac, "json"));
    }

    @Test
    void refusedHandshakesReportWhy() throws Exception {
        String rbac = user("subscriber2");
        assertEquals(400, handshakeStatus("/ws/v1/devices/DEV/Prop", rbac, "xml"));
        assertEquals(404, handshakeStatus("/ws/v1/devices/DEV", rbac, "json"));
        assertEquals(502, handshakeStatus("/ws/v1/devices/MISSING/Prop", rbac, "json"));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Docs and deployment
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void swaggerUiServesTheStaticSpecWithoutLogin() throws Exception {
        HttpResponse<byte[]> redirect = get("/docs/rest").send();
        assertEquals(302, redirect.statusCode(), text(redirect));
        HttpResponse<byte[]> page = get(header(redirect, "Location")).send();
        assertStatus(200, page);
        assertTrue(text(page).contains("swagger-ui"), text(page));
        HttpResponse<byte[]> config = get("/v3/api-docs/swagger-config").send();
        assertStatus(200, config);
        assertEquals("/openapi.yaml", json(config).get("url").getAsString());
    }

    @Test
    void actuatorIsOnlyServedOnTheManagementPort() throws Exception {
        for (String path : new String[]{"/actuator/health", "/actuator/health/liveness", "/actuator/info"}) {
            assertNotEquals(200, get(path).rbac(user("actuator1")).send().statusCode(), path + " with a login");
            assertNotEquals(200, get(path).send().statusCode(), path + " without a login");
        }
        int managementPort = Integer.parseInt(context.getEnvironment().getProperty("local.management.port"));
        HttpResponse<byte[]> health = CLIENT.send(HttpRequest.newBuilder(URI.create("http://localhost:" + managementPort + "/actuator/health")).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertStatus(200, health);
        assertEquals("UP", json(health).get("status").getAsString());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Admin: subscriptions and sessions
    // ---------------------------------------------------------------------------------------------------------------

    private static JsonObject subscriptionOf(String user, String selector) throws Exception {
        HttpResponse<byte[]> response = get("/admin/api/subscriptions").rbac(cached("adminlist-" + user, "ADMIN")).send();
        assertStatus(200, response);
        return JsonParser.parseString(text(response)).getAsJsonArray().asList().stream().map(JsonElement::getAsJsonObject)
                .filter(s -> s.get("user").getAsString().equals(user) && s.get("selector").getAsString().equals(selector))
                .findFirst().orElseThrow(() -> new AssertionError("no subscription of " + user + " in " + text(response)));
    }

    @Test
    void adminListsADeviceSubscriptionWithItsFields() throws Exception {
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop?selector=CPS.USER.LISTED", user("listed1"));
        JsonObject info = subscriptionOf("listed1", "CPS.USER.LISTED");
        assertEquals("DEV/Prop", info.get("parameter").getAsString());
        assertEquals("json", info.get("format").getAsString());
        assertFalse(info.get("id").getAsString().isEmpty());
        assertFalse(info.get("address").getAsString().isEmpty());
        assertNotNull(Instant.parse(info.get("openedAt").getAsString()));
        subscription.socket().abort();
    }

    @Test
    void adminClosesOneSubscriptionAndTheUsersOtherOnesStayOpen() throws Exception {
        String rbac = user("closed1");
        OpenSubscription closed = subscribe("/ws/v1/devices/DEV/Prop?selector=CPS.USER.CLOSED", rbac);
        OpenSubscription other = subscribe("/ws/v1/devices/DEV/Prop?selector=CPS.USER.OTHER", rbac);
        String id = subscriptionOf("closed1", "CPS.USER.CLOSED").get("id").getAsString();
        String admin = cached("admin8", "ADMIN");
        assertStatus(204, delete("/admin/api/subscriptions/" + id).rbac(admin).send());
        assertEquals(1000, closed.closed().get(10, TimeUnit.SECONDS));
        assertEquals("Closed by admin", closed.reason().get(10, TimeUnit.SECONDS));
        Thread.sleep(700);
        assertFalse(other.closed().isDone(), "the other subscription of the user must stay open");
        assertError(404, 5003, delete("/admin/api/subscriptions/" + id).rbac(admin));
        assertError(404, 5003, delete("/admin/api/subscriptions/unknown").rbac(admin));
        other.socket().abort();
    }

    @Test
    void logoutClosesTheCallersOpenSubscriptions() throws Exception {
        TestSession user = session("logout1");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        assertStatus(204, delete("/rbac/session").rbac(login(user)).send());
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void adminRevokingASessionClosesItsSubscriptions() throws Exception {
        TestSession user = session("revoked1");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        assertStatus(204, delete("/admin/api/sessions/" + user.handle()).rbac(cached("admin9", "ADMIN")).send());
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void adminRevokingAUsersSessionsEndsThemAllAndClosesTheirSubscriptions() throws Exception {
        TestSession first = session("revoked2");
        TestSession second = session("revoked2");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(first));
        String admin = cached("admin10", "ADMIN");
        assertStatus(204, delete("/admin/api/users/revoked2/sessions").rbac(admin).send());
        assertStatus(401, get(DATA).rbac(login(first)).send());
        assertStatus(401, get(DATA).rbac(login(second)).send());
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
        assertError(404, 5003, delete("/admin/api/users/revoked2/sessions").rbac(admin));
    }

    @Test
    void adminRevokingAllSessionsEndsThemAndClosesTheirSubscriptions() throws Exception {
        // Also revokes the sessions of the other tests: safe because tests run one at a time, each logging in for itself
        TestSession user = session("revoked3");
        String admin = cached("admin11", "ADMIN");
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", login(user));
        assertStatus(204, delete("/admin/api/sessions").rbac(admin).send());
        assertStatus(401, get(DATA).rbac(login(user)).send());
        assertStatus(401, get("/admin/api/info").rbac(admin).send());
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void adminSeesWhoItIsAndWhatClientsRequested() throws Exception {
        String admin = cached("admin12", "ADMIN", "USER");
        HttpResponse<byte[]> me = get("/admin/api/me").rbac(admin).send();
        assertStatus(200, me);
        JsonObject view = json(me);
        assertEquals("admin12", view.get("user").getAsString());
        assertEquals("EXPLICIT", view.get("loginType").getAsString());
        assertEquals(Set.of("ADMIN", "USER"), view.getAsJsonArray("roles").asList().stream().map(JsonElement::getAsString).collect(Collectors.toSet()));

        String reader = user("clients1");
        assertStatus(200, get(DATA).rbac(reader).send());
        assertStatus(200, put("/api/v1/devices/DEV2/Prop").rbac(reader).json(SET_JSON).send());
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", reader);
        HttpResponse<byte[]> clients = get("/admin/api/clients").rbac(admin).send();
        assertStatus(200, clients);
        JsonObject client = JsonParser.parseString(text(clients)).getAsJsonArray().asList().stream().map(JsonElement::getAsJsonObject)
                .filter(c -> c.get("user").getAsString().equals("clients1")).findFirst().orElseThrow();
        JsonObject requests = client.getAsJsonObject("requests");
        assertEquals(1, requests.get("GET").getAsInt());
        assertEquals(1, requests.get("SET").getAsInt());
        assertEquals(1, requests.get("SUBSCRIBE").getAsInt());
        assertEquals(0, client.get("rateLimited").getAsInt());
        subscription.socket().abort();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Limits
    // ---------------------------------------------------------------------------------------------------------------

    private static void assertRetryAfter(HttpResponse<?> response) {
        String retryAfter = response.headers().firstValue("Retry-After").orElse(null);
        assertNotNull(retryAfter, "Retry-After missing");
        assertTrue(Long.parseLong(retryAfter) > 0, retryAfter);
    }

    @Test
    void repeatedFailedLoginsFromOneAddressAreThrottled() throws Exception {
        String address = "10.20.30.40";
        Call failing = put("/rbac/session").rbac("Test mallory:FAIL").header("X-Forwarded-For", address);
        for (int i = 0; i < 10; i++) {
            assertStatus(401, failing.send());
        }
        HttpResponse<byte[]> throttled = failing.send();
        assertError(429, 5005, failing, throttled);
        assertRetryAfter(throttled);
        HttpResponse<byte[]> valid = put("/rbac/session").rbac("Test throttled1:USER").header("X-Forwarded-For", address).send();
        assertStatus(429, valid);
        assertRetryAfter(valid);
        assertStatus(204, put("/rbac/session").rbac("Test throttled2:USER").header("X-Forwarded-For", "10.20.30.41").send());
    }

    @Test
    void handshakesCountAgainstTheRateLimitOfTheUser() throws Exception {
        String rbac = user("limited2");
        List<HttpResponse<?>> responses = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            responses.add(refusedHandshake("/ws/v1/devices/DEV", rbac, "json"));
        }
        List<Integer> statuses = responses.stream().map(HttpResponse::statusCode).toList();
        assertEquals(List.of(404, 404, 404), statuses.subList(0, 3), statuses.toString());
        HttpResponse<?> limited = responses.stream().filter(r -> r.statusCode() == 429).findFirst()
                .orElseThrow(() -> new AssertionError("no 429 in " + statuses));
        assertRetryAfter(limited);
    }

    @Test
    void retryAfterOfARateLimitedRequestIsASecondsCount() throws Exception {
        String rbac = user("limited");
        HttpResponse<byte[]> limited = null;
        for (int i = 0; i < 10 && limited == null; i++) {
            HttpResponse<byte[]> response = get(DATA).rbac(rbac).send();
            limited = response.statusCode() == 429 ? response : null;
        }
        assertNotNull(limited);
        assertRetryAfter(limited);
    }

    @Test
    void loggingInBeyondTheSessionLimitRevokesTheOldestSession() throws Exception {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            ids.add(header(put("/rbac/session").rbac("Test sessions1:USER").send(), "Rbac"));
        }
        assertStatus(401, get(DATA).rbac(ids.get(0)).send());
        for (String id : ids.subList(1, ids.size())) {
            assertStatus(200, get(DATA).rbac(id).send());
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // REST gaps
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void setWritesOneFieldOfTheDevice() throws Exception {
        HttpResponse<byte[]> response = put("/api/v1/devices/FIELD1/Prop/number").rbac(user("field1"))
                .json("{\"@type\":\"double_value\",\"value\":6.5}").send();
        assertStatus(200, response);
        Stubs.Set set = setOn("FIELD1/Prop#number");
        assertNotNull(set, "nothing was set on the field");
        assertEquals(6.5, set.value().castAsSimple().getDouble());
    }

    private static void assertStamps(HttpResponse<?> response, String selector, String acqStamp, String cycleStamp) {
        assertEquals(200, response.statusCode());
        assertEquals(selector, header(response, "Selector"));
        assertEquals(acqStamp, header(response, "Acq-Stamp"));
        assertEquals(cycleStamp, header(response, "Cycle-Stamp"));
    }

    @Test
    void getInLabViewFormatWorksOnTheDeviceWithADescriptor() throws Exception {
        HttpResponse<byte[]> response = get("/api/v1/devices/DEV").rbac(user("device2")).descriptor(descriptorOf("Prop", "number")).accept(LABVIEW).send();
        assertStatus(200, response);
        assertTrue(header(response, "Content-Type").startsWith(LABVIEW), header(response, "Content-Type"));
        assertEquals(ByteBuffer.wrap(doubleBytes(1.5)), ByteBuffer.wrap(response.body()));
        assertStamps(response, "", "111", "222");
    }

    @Test
    void getInLabViewFormatCompletesAnEmptyEnumSetAndReturnsTheCompletedDescriptor() throws Exception {
        String rbac = user("flags1");
        String[] all = {"BUSY", "FAULT", "READY"};

        HttpResponse<byte[]> property = get("/api/v1/devices/FLAGS/Prop").rbac(rbac).descriptor(enumSetDescriptor("Prop", "flags")).accept(LABVIEW).send();
        assertStatus(200, property);
        LVTypeDescriptor completed = LabVIEWFormat.typeDescriptorFromHeader(header(property, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
        assertEquals("Prop", completed.getName());
        assertArrayEquals(all, enumSetItems(completed));
        assertArrayEquals(new byte[]{0, 1, 1}, property.body());

        HttpResponse<byte[]> field = get("/api/v1/devices/FLAGS/Prop/flags").rbac(rbac).descriptor(enumSetDescriptor(null, "flags")).accept(LABVIEW).send();
        assertStatus(200, field);
        completed = LabVIEWFormat.typeDescriptorFromHeader(header(field, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
        assertEquals("flags", completed.getName());
        assertArrayEquals(all, enumSetItems(completed));
        assertArrayEquals(new byte[]{0, 1, 1}, field.body());
    }

    @Test
    void getInLabViewFormatWithoutDescriptorDescribesAnEmptyEnumSetArrayWithAllItems() throws Exception {
        HttpResponse<byte[]> response = get("/api/v1/devices/EMPTYFLAGS/Prop").rbac(user("flags4")).accept(LABVIEW).send();
        assertStatus(200, response);
        LVClusterDescriptor property = (LVClusterDescriptor) LabVIEWFormat.typeDescriptorFromHeader(header(response, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
        LVArrayDescriptor array = (LVArrayDescriptor) property.getFieldDescriptors()[0];
        assertArrayEquals(new String[]{"BUSY", "FAULT", "READY"}, ((LVEnumSetDescriptor) array.getElemDescriptor()).getItems());
    }

    @Test
    void getInLabViewFormatWithoutAnEmptyEnumSetSendsNoDescriptor() throws Exception {
        HttpResponse<byte[]> response = get("/api/v1/devices/FLAGS/Prop").rbac(user("flags2")).descriptor(enumSetDescriptor("Prop", "flags", "READY", "FAULT")).accept(LABVIEW).send();
        assertStatus(200, response);
        assertNull(header(response, LabVIEWFormat.TYPE_DESCRIPTOR_HEADER));
        assertArrayEquals(new byte[]{1, 1}, response.body());
    }

    @Test
    void getInLabViewFormatWithAnEmptyEnumSetOfAParameterWithoutEnumTypeIsABadRequest() throws Exception {
        assertStatus(400, get("/api/v1/devices/DEV/Prop").rbac(user("flags3")).descriptor(enumSetDescriptor("Prop", "flags")).accept(LABVIEW).send());
    }

    @Test
    void getsCarryTheSelectorAndStampsOfTheValue() throws Exception {
        String rbac = user("stamps1");
        String selector = "?selector=CPS.USER.SFTPRO1";
        assertStamps(get(DATA + "/number" + selector).rbac(rbac).send(), "CPS.USER.SFTPRO1", "111", "222");
        assertStamps(get("/api/v1/devices/DEV" + selector).rbac(rbac).descriptor(descriptorOf("Prop", "number")).accept(LABVIEW).send(),
                "CPS.USER.SFTPRO1", "111", "222");
        assertStamps(get(DATA + selector).rbac(rbac).accept(LABVIEW).send(), "CPS.USER.SFTPRO1", "111", "222");
        for (String path : new String[]{"supercycle", "lsa-cycles"}) {
            assertStamps(get("/api/v1/timing/domains/CPS/" + path).rbac(rbac).send(), "CPS.USER.SFTPRO1", "1000000000", "2000000000");
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // WebSocket gaps
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    void labViewSubscriptionsSendBinaryDataFrames() throws Exception {
        CompletableFuture<ByteBuffer> first = new CompletableFuture<>();
        WebSocket socket = socket(user("labview1"), "labview-variant").buildAsync(
                URI.create("ws://localhost:" + port + "/ws/v1/devices/DEV/Prop?selector=CPS.USER.SFTPRO1"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
                        first.complete(ByteBuffer.allocate(data.remaining()).put(data).flip());
                        webSocket.request(1);
                        return null;
                    }
                }).get(30, TimeUnit.SECONDS);
        try {
            ByteBuffer frame = first.get(30, TimeUnit.SECONDS);
            assertEquals(LabVIEWFormat.DATA_MESSAGE, frame.get());
            assertEquals(111L, frame.getLong());
            assertEquals(222L, frame.getLong());
            byte[] selector = new byte[frame.getInt()];
            frame.get(selector);
            assertEquals("CPS.USER.SFTPRO1", new String(selector, StandardCharsets.UTF_8));
            assertEquals(1.5, frame.getDouble());
            assertEquals(0, frame.remaining());
        } finally {
            socket.abort();
        }
    }

    @Test
    void labViewSubscriptionCompletesAnEmptyEnumSetAndReturnsTheCompletedDescriptor() throws Exception {
        String descriptor = enumSetDescriptor("Prop", "flags");

        Map<String, String> headers = labViewHandshakeHeaders("/ws/v1/devices/FLAGS/Prop", user("flagsws1"), descriptor);
        LVTypeDescriptor completed = LabVIEWFormat.typeDescriptorFromHeader(headers.get("lv-type-descriptor"));
        assertEquals("Prop", completed.getName());
        assertArrayEquals(new String[]{"BUSY", "FAULT", "READY"}, enumSetItems(completed));

        assertArrayEquals(new byte[]{0, 1, 1}, firstLabViewFrameData("/ws/v1/devices/FLAGS/Prop", user("flagsws2"), descriptor));
    }

    @Test
    void labViewSubscriptionWithoutAnEmptyEnumSetGetsNoDescriptor() throws Exception {
        String descriptor = enumSetDescriptor("Prop", "flags", "READY", "FAULT");

        assertFalse(labViewHandshakeHeaders("/ws/v1/devices/FLAGS/Prop", user("flagsws3"), descriptor).containsKey("lv-type-descriptor"));

        assertArrayEquals(new byte[]{1, 1}, firstLabViewFrameData("/ws/v1/devices/FLAGS/Prop", user("flagsws4"), descriptor));
    }

    @Test
    void fieldChannelsSendTheFieldValue() throws Exception {
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop/number", user("fieldws1"));
        JsonObject frame = JsonParser.parseString(subscription.frames().get(0)).getAsJsonObject();
        assertEquals("data", frame.get("type").getAsString());
        assertEquals(1.5, frame.getAsJsonObject("value").get("value").getAsDouble(), frame.toString());
        assertNotNull(Stubs.STARTS.get("DEV/Prop#number"));
        subscription.socket().abort();
    }

    @Test
    void startCycleAndAcquisitionReadyChannelsSendTheCycle() throws Exception {
        for (String event : new String[]{"start-cycle", "acquisition-ready"}) {
            OpenSubscription subscription = subscribe("/ws/v1/timing/domains/CPS/" + event, user("timingws-" + event));
            JsonObject frame = JsonParser.parseString(subscription.frames().get(0)).getAsJsonObject();
            assertEquals("data", frame.get("type").getAsString(), frame.toString());
            assertEquals("CPS.USER.SFTPRO1", frame.get("selector").getAsString(), frame.toString());
            subscription.socket().abort();
        }
    }

    @Test
    void clientMessagesAreIgnored() throws Exception {
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", user("smallmessage1"));
        subscription.socket().sendText("hello", true).get(10, TimeUnit.SECONDS);
        Thread.sleep(700);
        assertFalse(subscription.closed().isDone(), "closed with " + subscription.closed().getNow(null));
        subscription.socket().abort();
    }

    @Test
    void valuesFarAboveTheClientMessageLimitAreSentWhole() throws Exception {
        CompletableFuture<String> first = new CompletableFuture<>();
        StringBuilder parts = new StringBuilder();
        WebSocket socket = open("/ws/v1/devices/BIG/Prop", user("bigvalue1"), new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                parts.append(data);
                if (last) {
                    first.complete(parts.toString());
                }
                webSocket.request(1);
                return null;
            }
        });
        try {
            String frame = first.get(30, TimeUnit.SECONDS);
            assertTrue(frame.length() > 64 * 1024, "frame of " + frame.length() + " chars");
            JsonObject value = JsonParser.parseString(frame).getAsJsonObject().getAsJsonObject("value");
            assertEquals(Stubs.BIG_ARRAY, value.getAsJsonObject("array").getAsJsonArray("value").size());
        } finally {
            socket.abort();
        }
    }

    @Test
    void clientMessagesAboveEightKiBCloseTheSubscriptionAsTooBig() throws Exception {
        OpenSubscription subscription = subscribe("/ws/v1/devices/DEV/Prop", user("bigmessage1"));
        subscription.socket().sendText("x".repeat(9000), true).get(10, TimeUnit.SECONDS);
        assertEquals(1009, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void handshakesFromAForeignOriginAreRefused() throws Exception {
        CompletableFuture<WebSocket> opening = socket(user("origin1"), "json").header("Origin", "http://evil.example")
                .buildAsync(URI.create("ws://localhost:" + port + "/ws/v1/devices/DEV/Prop"), new WebSocket.Listener() {
                });
        ExecutionException failure = assertThrows(ExecutionException.class, () -> opening.get(30, TimeUnit.SECONDS));
        assertEquals(403, assertInstanceOf(WebSocketHandshakeException.class, failure.getCause()).getResponse().statusCode());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // CBOR
    // ---------------------------------------------------------------------------------------------------------------

    private static final ObjectMapper CBOR = CBORMapper.builder().build();
    private static final ObjectMapper JSON_TREE = JsonMapper.builder().build();
    private static final String CBOR_TYPE = "application/cbor";
    private static final String PREFER_CBOR = "application/cbor, application/json;q=0.9";
    private static final List<String> ERROR_KEYS = List.of("status", "code", "name", "source", "message");

    private static JsonNode cbor(HttpResponse<byte[]> response) {
        assertTrue(header(response, "Content-Type").startsWith(CBOR_TYPE), header(response, "Content-Type"));
        return CBOR.readTree(response.body());
    }

    private static JsonNode jsonTree(HttpResponse<byte[]> response) {
        assertTrue(header(response, "Content-Type").startsWith("application/json"), header(response, "Content-Type"));
        return JSON_TREE.readTree(response.body());
    }

    private static JsonNode withoutSessionExpiry(JsonNode session) {
        tools.jackson.databind.node.ObjectNode copy = (tools.jackson.databind.node.ObjectNode) session.deepCopy();
        copy.remove("sessionExpiry");
        return copy;
    }

    private static List<String> keys(JsonNode map) {
        return new ArrayList<>(map.propertyNames());
    }

    /**
     * Asserts the CBOR error of the service, which has the keys of the JSON one, and returns it.
     */
    private static JsonNode assertCborError(int status, int code, Call call, HttpResponse<byte[]> response) {
        assertEquals(status, response.statusCode(), Arrays.toString(response.body()));
        return assertCborErrorBody(code, call.origin(), cbor(response));
    }

    private static JsonNode assertCborError(int status, int code, Call call) throws Exception {
        return assertCborError(status, code, call, call.send());
    }

    private static JsonNode assertCborErrorBody(int code, String source, JsonNode error) {
        assertEquals(ERROR_KEYS, keys(error), error.toString());
        assertTrue(error.get("status").asBoolean(), error.toString());
        assertEquals(code, error.get("code").asInt(), error.toString());
        assertEquals(nameOf(code), error.get("name").asString(), error.toString());
        assertEquals(source, error.get("source").asString(), error.toString());
        assertNotNull(error.get("message"), error.toString());
        return error;
    }

    /**
     * The CBOR error of a refused handshake that offered {@code cbor}, after checking its status. A raw socket, because the JDK
     * client hands the body of a refused handshake over as decoded text, which mangles binary.
     */
    private static JsonNode cborHandshakeError(int status, int code, String path, String rbac) throws Exception {
        try (Socket socket = new Socket("localhost", port)) {
            socket.setSoTimeout(30_000);
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: localhost:" + port + "\r\nConnection: Upgrade\r\nUpgrade: websocket\r\n"
                    + "Sec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Protocol: cbor\r\n"
                    + (rbac == null ? "" : "Rbac: " + rbac + "\r\n") + "\r\n").getBytes(StandardCharsets.US_ASCII));
            InputStream in = socket.getInputStream();
            ByteArrayOutputStream head = new ByteArrayOutputStream();
            while (!head.toString(StandardCharsets.ISO_8859_1).endsWith("\r\n\r\n")) {
                int next = in.read();
                assertNotEquals(-1, next, "response ended inside the headers: " + head);
                head.write(next);
            }
            String[] lines = head.toString(StandardCharsets.ISO_8859_1).split("\r\n");
            assertEquals(status, Integer.parseInt(lines[0].split(" ")[1]), lines[0]);
            Map<String, String> headers = new HashMap<>();
            for (int i = 1; i < lines.length && !lines[i].isEmpty(); i++) {
                headers.put(lines[i].substring(0, lines[i].indexOf(':')).toLowerCase(Locale.ROOT), lines[i].substring(lines[i].indexOf(':') + 1).trim());
            }
            assertTrue(headers.get("content-type").startsWith(CBOR_TYPE), headers.toString());
            byte[] body = in.readNBytes(Integer.parseInt(headers.get("content-length")));
            return assertCborErrorBody(code, "rade-japc GET " + path.replaceFirst("\\?.*", ""), CBOR.readTree(body));
        }
    }

    /**
     * An open CBOR subscription whose first frame has arrived; {@code closed} completes with the close code the server sends.
     */
    private record CborSubscription(WebSocket socket, CompletableFuture<Integer> closed, List<JsonNode> frames) {
    }

    private static CborSubscription subscribeCbor(String path, String rbac) throws Exception {
        CompletableFuture<Integer> closed = new CompletableFuture<>();
        CompletableFuture<JsonNode> first = new CompletableFuture<>();
        List<JsonNode> frames = new CopyOnWriteArrayList<>();
        ByteArrayOutputStream pending = new ByteArrayOutputStream();
        WebSocket socket = socket(rbac, null).subprotocols("cbor", "json").buildAsync(URI.create("ws://localhost:" + port + path), new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
                byte[] part = new byte[data.remaining()];
                data.get(part);
                pending.writeBytes(part);
                if (last) {
                    JsonNode frame = CBOR.readTree(pending.toByteArray());
                    pending.reset();
                    frames.add(frame);
                    first.complete(frame);
                }
                webSocket.request(1);
                return null;
            }

            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                first.completeExceptionally(new AssertionError("text frame in a cbor subscription: " + data));
                return null;
            }

            @Override
            public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String closeReason) {
                closed.complete(statusCode);
                return null;
            }
        }).get(30, TimeUnit.SECONDS);
        assertEquals("cbor", socket.getSubprotocol());
        first.get(30, TimeUnit.SECONDS);
        return new CborSubscription(socket, closed, frames);
    }

    @Test
    void cborIsServedWhenItComesFirstInAcceptAndJsonOtherwise() throws Exception {
        String rbac = user("cborneg1");
        HttpResponse<byte[]> asCbor = get(DATA).rbac(rbac).accept(PREFER_CBOR).send();
        assertStatus(200, asCbor);
        assertEquals(JSON_TREE.readTree(get(DATA).rbac(rbac).send().body()), cbor(asCbor));
        assertEquals(1.5, cbor(asCbor).get("number").get("value").asDouble());
        assertStamps(asCbor, "", "111", "222");

        assertEquals(CBOR_TYPE, header(get(DATA).rbac(rbac).accept(CBOR_TYPE).send(), "Content-Type"));
        assertEquals(CBOR_TYPE, header(get(DATA + "/number").rbac(rbac).accept(CBOR_TYPE).send(), "Content-Type"));
        for (String accept : new String[]{null, "*/*", "application/json", "application/json, application/cbor;q=0.9", "application/cbor;q=0.1, application/json"}) {
            Call call = get(DATA).rbac(rbac);
            HttpResponse<byte[]> response = (accept == null ? call : call.accept(accept)).send();
            assertStatus(200, response);
            assertEquals(1.5, jsonTree(response).get("number").get("value").asDouble(), "Accept " + accept);
        }
    }

    @Test
    void cborCarriesPrimitiveArraysAsTypedArrays() throws Exception {
        HttpResponse<byte[]> response = get("/api/v1/devices/BIG/Prop").rbac(user("cborbig1")).accept(CBOR_TYPE).send();
        assertStatus(200, response);
        double[] array = CBORCodec.decode(response.body()).castAsMap().getDoubles("array");
        assertEquals(Stubs.BIG_ARRAY, array.length);
        // far smaller than the 8 bytes per element that JSON would need as text, and not a list of CBOR numbers
        assertTrue(response.body().length < Stubs.BIG_ARRAY * 8 + 200, "" + response.body().length);
    }

    @Test
    void setAcceptsCborBodiesTypedOrPlain() throws Exception {
        String rbac = user("cborset1");
        MapParameterValue typed = MapParameterValueFactory.newMapParameterValue();
        typed.setDouble("number", 2.5);
        typed.setDoubles("array", new double[]{1, 2, 3});
        HttpResponse<byte[]> response = put("/api/v1/devices/CBOR1/Prop").rbac(rbac).body(CBOR_TYPE, CBORCodec.encode(typed)).send();
        assertStatus(200, response);
        assertEquals(0, response.body().length);
        assertSetNumber("CBOR1/Prop", 2.5);
        assertArrayEquals(new double[]{1, 2, 3}, setOn("CBOR1/Prop").value().castAsMap().getDoubles("array"));

        // arrays as plain lists of numbers, as a client without typed arrays sends them
        byte[] plain = CBOR.writeValueAsBytes(JSON_TREE.readTree("{\"@type\":\"map_value\",\"number\":{\"@type\":\"double_value\",\"value\":3.5},"
                + "\"array\":{\"@type\":\"double_array_value\",\"value\":[4.0,5.0]}}"));
        assertStatus(200, put("/api/v1/devices/CBOR2/Prop").rbac(rbac).body(CBOR_TYPE, plain).send());
        assertSetNumber("CBOR2/Prop", 3.5);
        assertArrayEquals(new double[]{4, 5}, setOn("CBOR2/Prop").value().castAsMap().getDoubles("array"));
    }

    @Test
    void errorsFollowAcceptThenTheRequestBodyFormat() throws Exception {
        String rbac = user("cborerr1");
        byte[] notCbor = "{not cbor".getBytes(StandardCharsets.UTF_8);
        assertCborError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).body(CBOR_TYPE, notCbor));
        assertCborError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).accept("*/*").body(CBOR_TYPE, notCbor));
        assertCborError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).accept(PREFER_CBOR).json("{not json"));
        assertError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).accept("application/json").body(CBOR_TYPE, notCbor));
        assertError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).json("{not json"));
    }

    @Test
    void tooLargeCborBodiesAreRefusedInCbor() throws Exception {
        assertCborError(413, 5003, put("/api/v1/devices/DEV2/Big").rbac(user("cborbig2")).body(CBOR_TYPE, new byte[1025]));
    }

    @Test
    void everyErrorCodeThatARequestCanReachIsACborMap() throws Exception {
        String rbac = user("cborerr2");
        assertCborError(404, 5000, get("/api/v1/devices/NOPROP/Prop").rbac(rbac).accept(CBOR_TYPE));
        assertCborError(400, 5001, put("/api/v1/devices/DEV2/Prop").rbac(rbac).accept(CBOR_TYPE).json("{not json"));
        assertCborError(401, 5002, get(DATA).accept(CBOR_TYPE));
        assertCborError(400, 5003, get(DATA + "?fields=nope").rbac(rbac).accept(CBOR_TYPE));
        assertCborError(415, 5003, put("/api/v1/devices/DEV2/Prop").rbac(rbac).accept(CBOR_TYPE).body("text/plain", new byte[]{1}));
        Call boom = get("/api/v1/devices/BOOM/Prop").rbac(rbac).accept(CBOR_TYPE);
        HttpResponse<byte[]> response = boom.send();
        JsonNode error = assertCborError(500, 5004, boom, response);
        assertTrue(error.get("message").asString().matches("Internal error, id [0-9a-f]{12}"), error.toString());
        assertCborError(403, 5006, get("/api/v1/devices/REFUSED/Prop").rbac(rbac).accept(CBOR_TYPE));
        assertCborError(403, 5008, get(DATA).rbac(cached("cborrole1", "OTHER")).accept(CBOR_TYPE));
        assertCborError(502, 5000, get("/api/v1/devices/MISSING/Prop").rbac(rbac).accept(CBOR_TYPE));
    }

    @Test
    void aRateLimitedRequestGetsACborError() throws Exception {
        String rbac = user("limited3");
        for (int i = 0; i < 4; i++) {
            Call call = get(DATA).rbac(rbac).accept(CBOR_TYPE);
            HttpResponse<byte[]> response = call.send();
            if (response.statusCode() == 429) {
                assertCborError(429, 5005, call, response);
                assertRetryAfter(response);
                return;
            }
        }
        throw new AssertionError("no 429");
    }

    @Test
    void refusedHandshakesOfCborClientsGetCborErrors() throws Exception {
        cborHandshakeError(403, 5008, "/ws/v1/devices/DEV/Prop", cached("cborws-norole", "OTHER"));
        cborHandshakeError(401, 5002, "/ws/v1/devices/DEV/Prop", null);
        TestSession refused = session("cborws-refused");
        refused.authorize((device, property) -> !device.equals("PROTECTED"));
        cborHandshakeError(403, 5006, "/ws/v1/devices/PROTECTED/Prop", login(refused));
        cborHandshakeError(403, 5007, "/ws/v1/devices/DENIED_START/Prop", user("cborws-denied"));
        cborHandshakeError(504, 5000, "/ws/v1/devices/SILENT/Prop", user("cborws-silent"));
        cborHandshakeError(404, 5003, "/ws/v1/timing/domains/XYZ/active-users", user("cborws-timing"));
    }

    @Test
    void aDeviceSubscriptionReceivesCborFrames() throws Exception {
        CborSubscription subscription = subscribeCbor("/ws/v1/devices/DEV/Prop?selector=CPS.USER.SFTPRO1", user("cborsub1"));
        try {
            JsonNode frame = subscription.frames().get(0);
            assertEquals(List.of("type", "selector", "acqStamp", "cycleStamp", "value"), keys(frame));
            assertEquals("data", frame.get("type").asString());
            assertEquals("CPS.USER.SFTPRO1", frame.get("selector").asString());
            assertEquals(111, frame.get("acqStamp").asLong());
            assertEquals(222, frame.get("cycleStamp").asLong());
            assertEquals("map_value", frame.get("value").get("@type").asString());
            assertEquals(1.5, frame.get("value").get("number").get("value").asDouble());
        } finally {
            subscription.socket().abort();
        }
    }

    @Test
    void aBigDeviceSubscriptionFrameCarriesATypedArray() throws Exception {
        CborSubscription subscription = subscribeCbor("/ws/v1/devices/BIG/Prop", user("cborsub2"));
        try {
            // the array is one byte string of 8 bytes per element, not a list of numbers
            assertEquals(Stubs.BIG_ARRAY * 8, subscription.frames().get(0).get("value").get("array").get("value").binaryValue().length);
        } finally {
            subscription.socket().abort();
        }
    }

    @Test
    void theFirstSubprotocolOfTheClientThatTheServiceKnowsDecidesTheFrameFormat() throws Exception {
        String rbac = user("cborsub3");
        CompletableFuture<String> text = new CompletableFuture<>();
        WebSocket json = socket(rbac, null).subprotocols("json", "cbor").buildAsync(URI.create("ws://localhost:" + port + "/ws/v1/devices/DEV/Prop"),
                new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        text.complete(data.toString());
                        webSocket.request(1);
                        return null;
                    }
                }).get(30, TimeUnit.SECONDS);
        try {
            assertEquals("json", json.getSubprotocol());
            assertEquals("data", JsonParser.parseString(text.get(30, TimeUnit.SECONDS)).getAsJsonObject().get("type").getAsString());
        } finally {
            json.abort();
        }
        CborSubscription cbor = subscribeCbor("/ws/v1/devices/DEV/Prop", rbac);
        cbor.socket().abort();
        assertEquals(400, handshakeStatus("/ws/v1/devices/DEV/Prop", rbac, "xml"));
    }

    @Test
    void withoutASubprotocolTheFramesAreJsonText() throws Exception {
        CompletableFuture<String> text = new CompletableFuture<>();
        WebSocket socket = socket(user("cborsub4"), null).buildAsync(URI.create("ws://localhost:" + port + "/ws/v1/devices/DEV/Prop"),
                new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        text.complete(data.toString());
                        webSocket.request(1);
                        return null;
                    }
                }).get(30, TimeUnit.SECONDS);
        try {
            assertEquals("data", JsonParser.parseString(text.get(30, TimeUnit.SECONDS)).getAsJsonObject().get("type").getAsString());
        } finally {
            socket.abort();
        }
    }

    @Test
    void cborSubscriptionsAreClosedWithTheCloseCodeOfTheError() throws Exception {
        TestSession ended = session("cborclose1");
        CborSubscription subscription = subscribeCbor("/ws/v1/devices/DEV/Prop", login(ended));
        ended.end();
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));

        TestSession refused = session("cborclose2");
        subscription = subscribeCbor("/ws/v1/devices/DEV/Prop", login(refused));
        refused.authorize((device, property) -> false);
        refused.renewToken();
        assertEquals(4006, subscription.closed().get(10, TimeUnit.SECONDS));

        TestSession noRole = session("cborclose3");
        subscription = subscribeCbor("/ws/v1/devices/DEV/Prop", login(noRole));
        noRole.roles("OTHER");
        noRole.renewToken();
        assertEquals(4008, subscription.closed().get(10, TimeUnit.SECONDS));

        TestSession timingEnded = session("cborclose4");
        subscription = subscribeCbor("/ws/v1/timing/domains/CPS/active-users", login(timingEnded));
        timingEnded.end();
        assertEquals(4002, subscription.closed().get(10, TimeUnit.SECONDS));

        TestSession timingNoRole = session("cborclose5");
        subscription = subscribeCbor("/ws/v1/timing/domains/CPS/active-users", login(timingNoRole));
        timingNoRole.roles("OTHER");
        timingNoRole.renewToken();
        assertEquals(4008, subscription.closed().get(10, TimeUnit.SECONDS));
    }

    @Test
    void timingReadsAreTheSameTreeInCborAndJson() throws Exception {
        String rbac = user("cbortiming1");
        for (String path : new String[]{"domains", "domains/CPS/users", "domains/CPS/fields", "domains/CPS/fields/USER", "domains/CPS/fields/BEAM_ID",
                "domains/CPS/xtims", "domains/LNA/xtims", "domains/CPS/active-users", "domains/CPS/supercycle", "domains/CPS/lsa-cycles",
                "bcds/scheduled", "bcds/scheduled?variant=sps-alone", "bcds/loaded?variant=lei-alone", "cycles/5/beams",
                "selectors/CPS.USER.SFTPRO1", "selectors/CPS.USER.*"}) {
            HttpResponse<byte[]> asJson = get("/api/v1/timing/" + path).rbac(rbac).send();
            HttpResponse<byte[]> asCbor = get("/api/v1/timing/" + path).rbac(rbac).accept(PREFER_CBOR).send();
            assertStatus(200, asJson);
            assertStatus(200, asCbor);
            assertEquals(jsonTree(asJson), cbor(asCbor), path);
        }
        assertStamps(get("/api/v1/timing/domains/CPS/supercycle").rbac(rbac).accept(CBOR_TYPE).send(), "CPS.USER.SFTPRO1", "1000000000", "2000000000");
    }

    @Test
    void timingErrorsAndOtherFormatsFollowTheNegotiation() throws Exception {
        String rbac = user("cbortiming2");
        assertCborError(404, 5003, get("/api/v1/timing/domains/XYZ/users").rbac(rbac).accept(CBOR_TYPE));
        assertCborError(400, 5003, get("/api/v1/timing/bcds/scheduled?variant=other").rbac(rbac).accept(CBOR_TYPE));
        assertCborError(404, 5003, get("/api/v2/timing/domains").rbac(rbac).accept(CBOR_TYPE));
        assertStatus(406, get("/api/v1/timing/domains").rbac(rbac).accept("application/xml").send());
        assertStatus(200, get("/api/v1/timing/domains").rbac(rbac).accept("*/*").send());
        assertEquals("application/json", header(get("/api/v1/timing/domains").rbac(rbac).accept("*/*").send(), "Content-Type").split(";")[0]);
        assertEquals("application/json", header(get("/api/v1/timing/domains").rbac(rbac).send(), "Content-Type").split(";")[0]);
    }

    @Test
    void aTimingSubscriptionReceivesCborFrames() throws Exception {
        CborSubscription subscription = subscribeCbor("/ws/v1/timing/domains/CPS/active-users", user("cbortiming3"));
        JsonNode frame = subscription.frames().get(0);
        assertEquals(List.of("type", "selector", "acqStamp", "cycleStamp", "value"), keys(frame));
        assertEquals("data", frame.get("type").asString());
        assertEquals("CPS.USER.SFTPRO1", frame.get("selector").asString());
        assertEquals(1_000_000_000L, frame.get("acqStamp").asLong());
        assertEquals("[\"SFTPRO1\"]", frame.get("value").toString());

        Stubs.TIMING.happen(TimingEvent.ACTIVE_USERS, new TimingValue<>(4000, 3000, 0, "CPS.USER.LHC1", false, Set.of("LHC1")));
        await("the new value", () -> subscription.frames().size() == 2);
        assertEquals("CPS.USER.LHC1", subscription.frames().get(1).get("selector").asString());
        subscription.socket().abort();
    }

    @Test
    void aTimingExceptionIsACborErrorFrameAndTheClientStaysSubscribed() throws Exception {
        CborSubscription subscription = subscribeCbor("/ws/v1/timing/domains/CPS/lsa-cycles", user("cbortiming4"));
        Stubs.TIMING.happen(TimingEvent.LSA_CYCLES, new TimingValue<>(new IllegalStateException("no XTIM")));
        await("the error frame", () -> subscription.frames().size() == 2);
        JsonNode error = subscription.frames().get(1);
        assertEquals(List.of("type", "status", "code", "name", "source", "message"), keys(error));
        assertEquals("error", error.get("type").asString());
        assertEquals(5000, error.get("code").asInt());
        assertEquals("DEVICE_ERROR", error.get("name").asString());
        assertFalse(subscription.closed().isDone());
        subscription.socket().abort();
    }

    @Test
    void theRbacSessionIsServedInCbor() throws Exception {
        String id = header(put("/rbac/session").rbac("Test cboralice:USER").accept(CBOR_TYPE).send(), "Rbac");
        HttpResponse<byte[]> login = put("/rbac/session").rbac(id).accept(CBOR_TYPE).send();
        assertStatus(204, login);
        assertEquals(0, login.body().length);

        HttpResponse<byte[]> asCbor = get("/rbac/session").rbac(id).accept(PREFER_CBOR).send();
        assertStatus(200, asCbor);
        assertEquals("cboralice", cbor(asCbor).get("user").asString());
        assertTrue(cbor(asCbor).get("tokenExpiry").isString(), "an instant is the same ISO text as in JSON: " + cbor(asCbor));
        // the session expiry slides with every call, so it is the one field that differs between two reads
        assertEquals(withoutSessionExpiry(jsonTree(get("/rbac/session").rbac(id).send())), withoutSessionExpiry(cbor(asCbor)));
        assertEquals(withoutSessionExpiry(jsonTree(get("/rbac/session").rbac(id).accept("*/*").send())), withoutSessionExpiry(cbor(asCbor)));

        assertStatus(204, delete("/rbac/session").rbac(id).accept(CBOR_TYPE).send());
        assertCborError(401, 5002, get("/rbac/session").rbac(id).accept(CBOR_TYPE));
        assertCborError(401, 5002, get("/rbac/session").accept(CBOR_TYPE));
        assertCborError(401, 5002, put("/rbac/session").rbac("Test cboralice:FAIL").accept(CBOR_TYPE));
        assertCborError(403, 5008, put("/rbac/session").rbac("Test cborbob:OTHER").accept(CBOR_TYPE));
    }

    @Test
    void theAdminApiIsServedInCbor() throws Exception {
        String admin = cached("cboradmin1", "ADMIN", "USER");
        String reader = user("cborclients1");
        assertStatus(200, get(DATA).rbac(reader).send());
        CborSubscription subscription = subscribeCbor("/ws/v1/devices/DEV/Prop?selector=CPS.USER.CBORGROUP", reader);
        try {
            for (String path : new String[]{"/admin/api/me", "/admin/api/info", "/admin/api/sessions", "/admin/api/subscriptions",
                    "/admin/api/subscriptions/groups", "/admin/api/clients"}) {
                HttpResponse<byte[]> asCbor = get(path).rbac(admin).accept(PREFER_CBOR).send();
                HttpResponse<byte[]> asJson = get(path).rbac(admin).send();
                assertStatus(200, asCbor);
                assertStatus(200, asJson);
                JsonNode cbor = cbor(asCbor);
                JsonNode json = jsonTree(asJson);
                if (path.endsWith("/info")) {
                    // uptime and counters move between the two calls
                    assertEquals(keys(json), keys(cbor));
                    assertEquals("USER", cbor.get("requiredRole").asString());
                    assertTrue(cbor.get("startedAt").isString(), cbor.toString());
                } else if (path.endsWith("/me")) {
                    assertEquals(json, cbor);
                    assertEquals("cboradmin1", cbor.get("user").asString());
                } else {
                    assertEquals(json.size(), cbor.size(), path);
                    assertTrue(cbor.isArray(), path);
                }
            }
            JsonNode subscriptions = CBOR.readTree(get("/admin/api/subscriptions").rbac(admin).accept(CBOR_TYPE).send().body());
            JsonNode mine = null;
            for (JsonNode candidate : subscriptions) {
                if (candidate.get("user").asString().equals("cborclients1")) {
                    mine = candidate;
                }
            }
            assertNotNull(mine, subscriptions.toString());
            assertEquals("CPS.USER.CBORGROUP", mine.get("selector").asString());
            assertTrue(mine.get("openedAt").isString(), mine.toString());
        } finally {
            subscription.socket().abort();
        }
    }

    @Test
    void adminChangesAnswerInCborAndAdminErrorsAreCbor() throws Exception {
        String admin = cached("cborpowers1", "ADMIN");
        RbacSession victim = context.getBean(RbacSessionRegistry.class).register(TestSessions.of("cborvictim", "USER"));
        assertStatus(204, delete("/admin/api/sessions/" + victim.handle()).rbac(admin).accept(CBOR_TYPE).send());
        assertCborError(404, 5003, delete("/admin/api/sessions/unknown").rbac(admin).accept(CBOR_TYPE));
        assertCborError(404, 5003, delete("/admin/api/users/cbornobody/sessions").rbac(admin).accept(CBOR_TYPE));
        assertCborError(404, 5003, delete("/admin/api/subscriptions/unknown").rbac(admin).accept(CBOR_TYPE));
        assertCborError(401, 5002, get("/admin/api/me").accept(CBOR_TYPE));
        assertCborError(403, 5008, get("/admin/api/me").rbac(user("cbornotadmin")).accept(CBOR_TYPE));
        assertCborError(404, 5003, get("/admin/api/nothing").rbac(admin).accept(CBOR_TYPE));
    }

    @Test
    void theAdminApiAndTheRbacSessionStayJsonWithoutAnAcceptHeader() throws Exception {
        String admin = cached("cbordefault1", "ADMIN", "USER");
        for (String path : new String[]{"/admin/api/me", "/admin/api/info", "/admin/api/sessions", "/rbac/session"}) {
            for (String accept : new String[]{null, "*/*", "application/json"}) {
                Call call = get(path).rbac(admin);
                HttpResponse<byte[]> response = (accept == null ? call : call.accept(accept)).send();
                assertStatus(200, response);
                assertNotNull(jsonTree(response), path);
            }
        }
        assertError(404, 5003, delete("/admin/api/sessions/unknown").rbac(admin));
    }
}
