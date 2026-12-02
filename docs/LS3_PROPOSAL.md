# japc-new LS3 proposal

Nov 30, 2026

On the LS3 baseline (JAPC 9, from 1 Dec 2026) japc-new runs every subscription under one service account, serves LSA and InCA devices through its existing routes, accepts wildcard selectors on subscriptions, exposes the timing system through `timing-client`, and moves device routes under `/devices`.

## Shared subscriptions

Every subscription runs as the service account `rsjapcsubs`. JAPC already shares subscriptions to the same parameter and selector, and the first one's token is the one that sticks, so today an unauthenticated client can receive data that an authenticated client subscribed to. Running all of them under one account makes this explicit. Before a user joins, the service asks RBAC whether that user's own token may subscribe to that device and property.

| Item | Value |
| --- | --- |
| Service account | `rsjapcsubs` (CERN service account, password in an OpenShift secret) |
| Role, held only by `rsjapcsubs` | `RADE-SERVICES-JAPC-SUBSCRIBER` |
| What device owners grant that role | `monitor` only, never `set` or `get`, in their RBAC access rules |
| Used for | Subscriptions and the timing API (REST reads and listeners); GET and PUT keep running as the user (`RbacSession.runAs`) |

Most subscriptions are not RBAC protected, so only protected device classes need the new rule.

**Flow for each subscription request (WebSocket handshake):**

1. The user is logged in and holds `RADE-SERVICES-JAPC-USER` (checked today by `SecurityConfiguration`).
2. The service calls `AuthorizationClient.isAuthorized(AuthorizationRequest)` with the user's token, the device, the property, operation `SUBSCRIBE` (`monitor`) and checking policy `LENIENT`. This API is in rbac-client 10.11.1 and 11.0.0-SNAPSHOT (versions at the time of the proposal).
3. If it returns false, the handshake is refused with 403 and error 5006 (`SUBSCRIBE_DENIED`) and nothing is subscribed.
4. If true, the handshake creates the client's own `SubscriptionService`, as today, but starts it under `rsjapcsubs` instead of the user. JAPC joins it to a running subscription for the same parameter and selector, or starts one.
5. Each client keeps its own `SubscriptionService` and queue, as today.

**Why `LENIENT`:** per the CMW "Checking policies" page, LENIENT checks only protected device/properties and needs no token for the rest; STRICT also requires a token for every access and always checks Set. Users always have a token, so for a subscription both give the same answer; LENIENT is the one that matches injector FECs.

**Keeping it correct over time:**

- Cache each `isAuthorized` answer for the token's lifetime (`CacheableAuthorizationClient`), keyed on user, device, property.
- Re-check when a user's token is renewed and close their WebSocket if the answer is now false. `tokenLifetime` (default 12h) bounds how long a removed role keeps working.
- Log user, parameter, selector and the check result for every join. Devices only ever see `rsjapcsubs`, so this log is the only record of who received the data.
- Rules on device classes must be on the role alone. A rule that also restricts location or application would refuse `rsjapcsubs`, whose token comes from the pod.
- If a protected device has no rule for the role, the subscription is refused with 403 and error 5007 and the user sees it. There is no fallback to the user's own token, so there is one code path.
- The per-user subscription limit counts each client's `SubscriptionService`, so it already covers shared subscriptions.

**Code changes:**

- An `RbacSession` for `rsjapcsubs` with login and renewal in `RbacGateway`.
- `SubscriptionHandshakeInterceptor`: the `isAuthorized` check before creating the `SubscriptionService`, then pass the `rsjapcsubs` session instead of `RbacAuthentication.required()`.
- Admin subscriptions view: join and leave counts per device, property, field and selector, grouped from the existing per-client subscriptions. No new registry.

## Wildcard selectors

Subscriptions accept wildcard selectors, resolved by JAPC to the matching timing users.

- Dependency (versions at the time of the proposal): `cern.japc:japc-svc-timing:3.0.0-SNAPSHOT`, which holds `TimingWildcardSelectorResolver` and brings `cern.timing:timing-client:2.0.0-SNAPSHOT`. JAPC 9's `ParameterFactory` loads the resolver by class name.
- Enable with the JAPC property `japc.default.wildcard.subscription.on=true`, so every parameter is wrapped in `WildcardParameterDecorator`. Selectors without a wildcard pass through unchanged.
- Syntax, from the resolver: `*` in the last part (`CPS.USER.*`, `CPS.USER.SFT*`), and `|` to list several (`CPS.USER.LHC1|CPS.USER.LHC2`). Each part must match `[A-Z]{3}\.[A-Z0-9_]{2,}\.[A-Z0-9_*]+`.
- The wildcard is resolved once, when the subscription starts. A user added to the domain later is not picked up until the client resubscribes.
- The first value sent at handshake is the first update from any of the resolved users.
- `isAuthorized` is checked once per device and property; RBAC rules do not depend on the selector.
- GET and PUT with a wildcard selector return 400 `BAD_REQUEST`. Clients loop over concrete selectors themselves.

**Selector in every data frame.** One WebSocket now carries updates for many users, so each data frame says which one. This applies to every subscription, wildcard or not, so the layout is fixed. For a non-multiplexed parameter the selector is an empty string.

| Format | Data frame |
| --- | --- |
| JSON | `{"type":"data","selector":"CPS.USER.SFTPRO1","acqStamp":…,"cycleStamp":…,"value":…}` |
| LabVIEW (binary) | `[type U8][acqStamp I64][cycleStamp I64][selector: I32 byte count + UTF-8][data]`, all big-endian |

The LabVIEW selector is a standard LabVIEW flattened string, the same encoding the error frame already uses for its message. The client reads it with *Unflatten From String* (type: string) at byte offset 17, and feeds that node's *rest of string* output to the existing data decoding.

**Code changes:** the dependency and JAPC property; `selector` from the value header in `JSONFormat.dataFrame` and `LabVIEWFormat.dataFrame`; a 400 for wildcard selectors in `ParameterEndpoint`; `docs/asyncapi.yml`, the README and the LabVIEW client updated for the new frame.

## LSA and InCA

LSA and InCA devices need no new route: from 1 Dec, GET, PUT and subscriptions on them go through the same `/devices/{device}/{property}[/{field}]` routes as FESA devices.

**Why it works:** JAPC 9 looks each device up in CCDB, reads its server and the creator class configured for that server, and builds the matching parameter. The client never names a protocol or service.

| Device server | Example device | JAPC creator (CCDB) | Library in japc-new (version at the time of the proposal) |
| --- | --- | --- | --- |
| FESA server | `PR.BMEAS-B-DS` | RDA3 | `japc-ext-cmwrda3` 9.0.1-SNAPSHOT |
| `virtual_ps` (LSA) | `PR.dP_P_BGI/MomentumSpread` | `RemoteParameterCreator`, REST `http://PS-INCA-SERVER.cern.ch:8495/japc` + JMS `jms-psinca-pro1:61650` | `japc-ext-remote` 9.0.1-SNAPSHOT |
| `inca_ps` (InCA) | `T08.BLM101/Acquisition` | `IncaExtParameterCreator` | `japc-ext-inca` 17.0.0-SNAPSHOT |

**Already done on branch `ls3-baseline`:** JAPC 9.0.1-SNAPSHOT, `japc-ext-remote` 9.0.1-SNAPSHOT (no longer depends on Spring remoting) and `japc-ext-inca` 17.0.0-SNAPSHOT were dependencies at the time of the proposal; the build and its 151 tests passed. All LS3 dependencies were snapshots until their releases.

**What was tested (27 Nov, from cwe-513-vml301, read-only):**

- LSA GET by plain name `PR.dP_P_BGI/MomentumSpread` at `CPS.USER.ZERO`: returned a `DiscreteFunctionList`.
- LSA subscription: started and the JMS topic was subscribed, but no update arrived in 15 s.
- InCA GET: fails today, because the LS3 client asks the pre-LS3 InCA server for `/inca/parameters/{name}/parameter-descriptor`, which it does not have yet.

**Sets:** PUT to LSA and InCA parameters stays open to users, as for FESA devices. These are trims of machine settings. The user's token reaches the remote service through the RBAC Feign interceptor (`RbaTokenLookup` reads the holder japc-new already fills); this is read from the bytecode, not yet tested with a set.

**Network:** the pod is on a TN-trusted network, so it reaches the InCA server and the JMS broker.

## Timing

japc-new exposes the whole of `timing-client` (pulled in by `japc-svc-timing`, above) so GPN clients get the timing system without TN access. `timing-client` is read-only: it has no write methods. It reads the `XTIM.*` timing devices over RDA3, and calls the timing REST API only for the beams of a cycle.

The timing REST API (`timing.cern.ch:7000`) is not proxied. What it has and `timing-client` lacks (the list of all cycles in a domain, cycle attributes, BCD and beam lookup by id, `info`) is not offered.

**Routes, all GET or subscribe, under `/api/v1/timing` and `/ws/v1/timing`:**

| Route | `timing-client` call |
| --- | --- |
| `GET /api/v1/timing/domains` | `CernTimingDomain` values |
| `GET /api/v1/timing/domains/{domain}/users` | `getUsers`, with each user's number (`getUserNumber`) |
| `GET /api/v1/timing/domains/{domain}/fields` | `getFieldDescriptors`: name, value type, enum items |
| `GET /api/v1/timing/domains/{domain}/fields/{field}` | `getFieldDescriptor`; 404 if `fieldExists` is false |
| `GET /api/v1/timing/domains/{domain}/active-users` | `getActiveUsersValue` |
| `GET /api/v1/timing/domains/{domain}/supercycle` | `getSuperCycleValue`: normal, spare and all cycles, duration |
| `GET /api/v1/timing/domains/{domain}/lsa-cycles` | `getUserToLsaCycleMappingValue` |
| `GET /api/v1/timing/domains/{domain}/xtims` | `Xtims`: device and property for start supercycle, start cycle, end cycle, start basic period |
| `GET /api/v1/timing/bcds/scheduled[?variant=sps-alone\|lei-alone]` | `getScheduledBcd`, `getScheduledSpsAloneBcd`, `getScheduledLeiAloneBcd` |
| `GET /api/v1/timing/bcds/loaded[?variant=sps-alone\|lei-alone]` | `getLoadedBcds`, `getLoadedSpsAloneBcds`, `getLoadedLeiAloneBcds` |
| `GET /api/v1/timing/cycles/{id}/beams` | `getBeamNamesByCycleId` |
| `GET /api/v1/timing/selectors/{selector}` | `isValidTimingSelector`, and the users a wildcard resolves to |
| `WS /ws/v1/timing/domains/{domain}/start-cycle` | `addStartCycleListener` (`PlayedCycle`) |
| `WS /ws/v1/timing/domains/{domain}/acquisition-ready` | `addAcquisitionReadyListener` (`PlayedCycle`) |
| `WS /ws/v1/timing/domains/{domain}/active-users` | `addActiveUsersListener` |
| `WS /ws/v1/timing/domains/{domain}/supercycle` | `addStartSuperCycleListener` |
| `WS /ws/v1/timing/domains/{domain}/lsa-cycles` | `addLsaCycleMappingListener` |

The unversioned `/api/timing` and `/ws/timing` follow the same rule as the rest of the API: they serve the latest version.

End-cycle and start-basic-period events have no listener in `timing-client`. Clients subscribe to the devices that `/xtims` names through `/ws/v1/devices/...`.

**Responses:**

- A BCD includes its beams, their cycles with field values, and its supercycle per domain.
- Events backed by a `TimingValue` also carry its `cycleStamp`, `acqStamp` and cycle name, which goes in `selector` as on device frames; REST routes return the value as the body and these three in the `Cycle-Stamp`, `Acq-Stamp` and `Selector` headers, as device GET does. A `TimingValue` that holds an exception is returned as an error.
- WebSocket frames: `{"type":"data","selector":…,"acqStamp":…,"cycleStamp":…,"value":…}`, the same envelope as device frames.

**Formats:** JSON only for now. Encoding goes through one `TimingEncoder` interface per format, chosen by content negotiation (REST) or subprotocol (WebSocket), like `Formats` for devices. JSON is the only implementation; a LabVIEW encoder can be added later without touching the controllers. A LabVIEW request to a timing route gets 406 until then.

**Live events:** `timing-client` listeners run on its own RDA3 `ClientService`, not through JAPC, so JAPC does not share them. japc-new keeps one listener per domain and event, fans each value out to every connected client, and removes the listener when the last client leaves. Each client keeps its own queue, as for devices.

**Access:** same `RADE-SERVICES-JAPC-USER` check and rate limiter as the rest of the API. Timing WebSockets count toward the per-user subscription limit.

**Code:** a `timing/` package with one REST controller, one WebSocket handler with the shared listeners, the `TimingEncoder` interface and its JSON implementation; `docs/openapi.yml`, `docs/asyncapi.yml` and the README.

## API paths

Device routes move under `/devices`, next to `/timing`. Nobody uses the service yet, so the move happens now, with no deprecated aliases.

| Use | Today | Proposed |
| --- | --- | --- |
| Device GET / PUT (FESA, LSA, InCA) | `/api/v1/{device}/{property}[/{field}]` | `/api/v1/devices/{device}/{property}[/{field}]` |
| Device GET / PUT, whole device | `/api/v1/{device}` | `/api/v1/devices/{device}` |
| Subscribe | `/ws/v1/{device}/{property}[/{field}]` | `/ws/v1/devices/{device}/{property}[/{field}]` |
| Timing | none | `/api/v1/timing/...`, `/ws/v1/timing/...` (see Timing) |
| RBAC session | `/rbac/session` | unchanged |
| Admin | `/admin/api/...` | unchanged |

The unversioned `/api` and `/ws` prefixes keep serving the latest version, today v1; when a v2 exists they serve v2.

**Code:**

- `ApiPaths`: add `DEVICES = "/devices"` in front of `DEVICE`, and `TIMING = "/timing"`. Drop the `(?!v[0-9]+$)` exclusion from `DEVICE`: with the fixed `devices` segment a version can no longer be read as a device name.
- WebSocket handlers are registered like REST controllers: one handler per resource, each with its own list of versioned and unversioned prefixes, so Spring does the routing.

  ```java
  registry.addHandler(deviceHandler, WS + DEVICES + "/**", WS_V1 + DEVICES + "/**")
          .addInterceptors(subscriptionHandshakeInterceptor);
  registry.addHandler(timingHandler, WS + TIMING + "/**", WS_V1 + TIMING + "/**")
          .addInterceptors(timingHandshakeInterceptor);
  ```

  This replaces the single handler on `/ws/**`. A path that matches no registration, such as `/ws/v2/devices/X` while there is no v2, gets 404 from Spring.
- `stripWebSocketBase` only removes the prefix that matched (`/ws/v1/devices`, `/ws/devices`, and the same for timing) and returns the rest. It no longer decides versions or resources, so its `/v[0-9]+` check goes.
- Security and stats match `/api/**` and `/ws/**` and need no change.

**Adding v2 later:** add `API_V2` and `WS_V2` to `ApiPaths`. Controllers and WebSocket registrations that change in v2 list `{API, API_V2}` or `{WS, WS_V2}`, and their v1 versions keep only `API_V1` or `WS_V1`. Those that do not change list all three prefixes. Nothing else in the routing changes.
- Update `ApiContractTest`, `ApiPathsTest`, `RbacHeaderFilterTest`, `RequestMetricsTest`, `docs/openapi.yml`, `docs/asyncapi.yml`, the README and `rbac_shared_subscription_test.py`.

**LabVIEW client:** add `devices/` to the REST and WebSocket base URLs, and read the selector in data frames (see Wildcard selectors). `Rbac` headers, selector and field parameters stay the same.

## Open questions and risks

- [ ] **Account name length:** `rsjapcsubs` is 10 characters; confirm CERN accepts it for a service account before requesting it.
- [ ] **Device owner rules:** every protected device class, including LSA and InCA virtual classes, needs a `monitor` rule for `RADE-SERVICES-JAPC-SUBSCRIBER`. Who asks the owners, and in which order?
- [ ] **Wildcard property side effects:** confirm that with `japc.default.wildcard.subscription.on=true`, non-wildcard subscriptions, GET and PUT behave as before.
- [x] **timing-client token:** its own RDA3 `ClientService` reads XTIM devices. On STRICT (LHC) FECs every access needs a token. Decided: timing-client, REST reads and listeners alike, runs under the `rsjapcsubs` session, or without a token when no account is configured. Still to test: one LHC domain, once deployed.
- [ ] **LSA subscriptions:** no update arrived in 15 s on `PR.dP_P_BGI/MomentumSpread`. Retest once the LSA servers run the LS3 baseline.
- [ ] **InCA:** retest GET and subscribe on `T08.BLM101/Acquisition` once PS-INCA-SERVER runs the LS3 baseline.
- [ ] **Remote error messages:** JAPC 9 fails to decode errors from pre-LS3 remote servers (`parameterName should not be null`), so users see "Error de-serializing the ErrorDto". Report to the JAPC team (japc-ext-remote).
- [ ] **Sets through LSA and InCA:** confirm with one harmless test trim that the user's own token reaches the remote service.

- **Timing API writes are unauthenticated:** on 27 Nov a `PUT /api/v1/cycles/-999999` with a malformed JSON body, sent without credentials from a TN host, reached the API's JSON parser (HTTP 400) with no 401, 403 or `WWW-Authenticate`; the OpenAPI spec declares no security scheme. Nothing was written. japc-new does not proxy this API, but raise it with the timing team before this document circulates; the only protection appears to be network access.
- **Baseline dates:** "from 1 Dec" assumes the PS LSA and InCA servers move to the LS3 baseline then; the schedule does not give per-server dates.
