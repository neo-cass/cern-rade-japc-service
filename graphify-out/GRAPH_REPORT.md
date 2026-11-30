# Graph Report - japc-new  (2026-11-30)

## Corpus Check
- 171 files · ~63,639 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 15 file(s) not represented in the graph (top: (none) 5, .properties 2, .css 2)

## Summary
- 2508 nodes · 5960 edges · 172 communities (106 shown, 66 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 573 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `930e1827`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- LocalRbacTokenSupport.java
- cern.japc.value.ParameterValue
- TimingViews
- EndpointTest
- operations.md
- Python Subscription Tests
- RequestMetrics
- Kubernetes Deployment
- schemas
- Log4j Config (A)
- SecurityConfiguration.java
- Log4j Config (B)
- RbacSession
- sendLabviewDescriptor
- RbacSession
- Message Payload Schema
- RbacCredentials
- channels
- x-close-codes
- SubscriptionManager
- Forms to fill in
- RateLimiter
- org.springframework.http.MediaType
- OpenShift Route (A)
- OpenShift Route (B)
- .negotiate
- WebSocket Channel Bindings
- ErrorCode.java
- GitLab CI Pipeline
- org.springframework.http.HttpHeaders
- org.junit.jupiter.api.Test
- org.springframework.context.annotation.Bean
- TokenValidationCache
- Prod Config
- admin.js
- AsyncAPI Components
- org.springframework.web.socket.WebSocketMessage
- OTLP Export Config
- ParameterAddress
- cern.timing.client.TimingValue
- SubscriptionService
- Stubs
- labviewError
- Monitoring links
- RbacSessionRegistry
- RbacOidcUserService.java
- Deploy Environments
- Smoke Tests & CI Rules
- CI Test Job
- SubscriptionWebSocketHandler
- Format
- LabVIEWConverterTest
- build_war
- Production Deploy
- OAuth2 Client Registration
- Publish WAR
- Debug Config
- JSONFormat
- RbacHeaderFilterTest
- Server & SSL Config
- SubscriptionProperties
- Override
- Payload Fields
- x-frame-layout
- ParameterEndpoint.java
- PaaS CI Defaults
- RbacGateway.java
- Spring Profiles
- Tracing & OTLP Logging
- CERN SSO for the admin panel
- jsonData
- RbacHeaderFilterTest.java
- targets
- CI Tool Variables
- Health Probes
- CLAUDE.md
- jsonData
- jakarta.servlet.http.HttpServletRequest
- Springdoc Config
- Deployed Test Job
- Swagger UI Config
- Redocly Lint
- Actuator Exposure
- Metrics Export
- cern.rbac.common.RbaToken
- How to add an endpoint
- RADE JAPC service
- value
- .of
- RbacSession
- cern.accsoft.commons.domain.CernTimingDomain
- org.slf4j.Logger
- ParameterServiceTest
- 5. State in memory, one replica
- 8. Every subscription runs under one service account
- cern.rade.services.japc.format.Format
- cern.rade.services.japc.rbac.RbacSessionRegistry
- japc-new LS3 proposal
- AdminEndpoint.java
- StubTimingGateway
- 4. One error model for REST and WebSocket
- adding-an-endpoint.md
- SubscriptionInfo
- RbacSessionRegistry
- jsonError
- selector
- Security
- service
- subprotocol
- timingData
- errorCode
- org.springframework.context.annotation.Configuration
- fields
- LvTypeDescriptor
- LvTypeDescriptorOptional
- 1. RBAC login through the `Rbac` header and cached sessions
- properties
- ParameterEndpoint.java
- BcdVariant
- $ref
- sendProperty
- sendTimingAcquisitionReady
- sendTimingActiveUsers
- sendTimingLsaCycles
- sendTimingSupercycle
- operations
- $ref

## God Nodes (most connected - your core abstractions)
1. `ApiContractTest` - 81 edges
2. `RbacSession` - 75 edges
3. `RbacProperties` - 37 edges
4. `EndpointTest` - 34 edges
5. `TimingConnection` - 29 edges
6. `RbacHeaderFilterTest` - 29 edges
7. `RbacGateway` - 29 edges
8. `LoginType` - 27 edges
9. `StubTimingGateway` - 26 edges
10. `SubscriptionService` - 26 edges

## Surprising Connections (you probably didn't know these)
- `Tests` --references--> `EndpointTest`  [INFERRED]
  docs/configuration.md → src/test/java/cern/rade/services/japc/EndpointTest.java
- `Timing` --references--> `TimingEncoder`  [INFERRED]
  docs/LS3_PROPOSAL.md → src/main/java/cern/rade/services/japc/timing/TimingEncoder.java
- `Not required for SSO itself` --references--> `InactiveSessionFilter`  [INFERRED]
  docs/sso_setup.md → src/main/java/cern/rade/services/japc/security/InactiveSessionFilter.java
- `Subscriber account: `service-properties.rbac.subscriber` (`SubscriberProperties`)` --references--> `SubscriberProperties`  [INFERRED]
  docs/configuration.md → src/main/java/cern/rade/services/japc/rbac/SubscriberProperties.java
- `5. Tests` --references--> `ApiContractTest`  [INFERRED]
  docs/adding-an-endpoint.md → src/test/java/cern/rade/services/japc/ApiContractTest.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **MONIT observability pipeline (OTLP export, data sources, alert rules)** — deploy_monit_readme_otlp_export, deploy_monit_readme_monit_tenant_rade, deploy_monit_readme_ds_monit_metrics, deploy_monit_readme_ds_monit_logs, deploy_monit_readme_alert_rules, deploy_monit_readme_snow_alert_routing [EXTRACTED 0.95]
- **Admin panel tabs** — src_main_resources_web_admin_index_service_info_tab, src_main_resources_web_admin_index_rbac_sessions_tab, src_main_resources_web_admin_index_subscriptions_tab, src_main_resources_web_admin_index_clients_tab [EXTRACTED 1.00]

## Communities (172 total, 66 thin omitted)

### Community 1 - "cern.japc.value.ParameterValue"
Cohesion: 0.19
Nodes (5): LabVIEWBody, LabVIEWValue, NamedValue, Set, LabVIEWBodyTest

### Community 2 - "TimingViews"
Cohesion: 0.11
Nodes (14): TimingViews, Bcd, Beam, BeamCycle, Cycle, Data, Device, Domain (+6 more)

### Community 3 - "EndpointTest"
Cohesion: 0.15
Nodes (8): Health, Observing, Operations, Recurring maintenance, Release, Runbook, Where it runs, EndpointTest

### Community 4 - "operations.md"
Cohesion: 0.25
Nodes (5): MONIT setup checklist, 7. `Rbac: Token` is stateless, Consequences, Context, Decision

### Community 5 - "Python Subscription Tests"
Cohesion: 0.08
Nodes (13): describe_rejection(), field_value(), load_rbac_header(), main(), receive_data(), rest(), rest_get(), Result (+5 more)

### Community 6 - "RequestMetrics"
Cohesion: 0.15
Nodes (9): API paths, Client, ClientRequests, Operation, GET, SET, SUBSCRIBE, RequestMetrics (+1 more)

### Community 7 - "Kubernetes Deployment"
Cohesion: 0.06
Nodes (35): env, image, livenessProbe, name, ports, readinessProbe, resources, startupProbe (+27 more)

### Community 8 - "schemas"
Cohesion: 0.22
Nodes (9): description, format, type, schemas, description, format, type, acqStamp (+1 more)

### Community 9 - "Log4j Config (A)"
Cohesion: 0.06
Nodes (33): ref, Console, OpenTelemetry, RollingFile, Configuration, Appenders, Loggers, properties (+25 more)

### Community 11 - "Log4j Config (B)"
Cohesion: 0.07
Nodes (30): ref, Console, RollingFile, Configuration, Appenders, Loggers, properties, status (+22 more)

### Community 13 - "RbacSession"
Cohesion: 0.11
Nodes (12): Shared subscriptions, MeView, SessionView, LoginType, EXPLICIT, KERBEROS, OAUTH, TOKEN (+4 more)

### Community 14 - "sendLabviewDescriptor"
Cohesion: 0.40
Nodes (5): sendLabviewDescriptor, action, channel, security, summary

### Community 16 - "RbacSession"
Cohesion: 0.13
Nodes (4): RbacAuthentication, RbacOidcUser, RbacTokenSupport, CapturingChain

### Community 17 - "Message Payload Schema"
Cohesion: 0.10
Nodes (23): $ref, $ref, $ref, payload, payload, type, properties, required (+15 more)

### Community 18 - "RbacCredentials"
Cohesion: 0.10
Nodes (4): When you change code, ExplicitLogin, RbacCredentials, RbacCredentialsTest

### Community 19 - "channels"
Cohesion: 0.09
Nodes (23): asyncapi, channels, timingAcquisitionReady, timingActiveUsers, timingLsaCycles, $ref, domain, address (+15 more)

### Community 20 - "x-close-codes"
Cohesion: 0.10
Nodes (20): info, description, title, version, x-close-codes, x-first-update-timeout-ms, x-idle-timeout-ms, x-ping-interval-ms (+12 more)

### Community 22 - "Forms to fill in"
Cohesion: 0.29
Nodes (7): 1. Application Portal: add the application, 2. Application Portal: CERN SSO Registration (OIDC), 3. Application Portal: token exchange permission for RBAC, 4. Application Portal: roles (optional), 5. OpenShift: secret with the client id and secret, 6. Access for a new admin (Groups Portal), Forms to fill in

### Community 23 - "RateLimiter"
Cohesion: 0.14
Nodes (4): RateLimitedException, RateLimiter, RequestInterceptor, RateLimiterTest

### Community 25 - "OpenShift Route (A)"
Cohesion: 0.09
Nodes (21): haproxy.router.openshift.io/rate-limit-connections, haproxy.router.openshift.io/rate-limit-connections.concurrent-tcp, haproxy.router.openshift.io/rate-limit-connections.rate-http, router.cern.ch/network-visibility, apiVersion, kind, app, metadata (+13 more)

### Community 26 - "OpenShift Route (B)"
Cohesion: 0.10
Nodes (20): haproxy.router.openshift.io/rate-limit-connections, haproxy.router.openshift.io/rate-limit-connections.concurrent-tcp, haproxy.router.openshift.io/rate-limit-connections.rate-http, router.cern.ch/network-visibility, apiVersion, kind, app, metadata (+12 more)

### Community 28 - "WebSocket Channel Bindings"
Cohesion: 0.23
Nodes (14): labviewDescriptor, withFields, withoutFields, channelBindings, required, type, ws, type (+6 more)

### Community 30 - "GitLab CI Pipeline"
Cohesion: 0.11
Nodes (19): build_docs, image, script, stage, tags, variables, build_image, image (+11 more)

### Community 32 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (14): Fields, ApiContractTest, WebSocket.Listener, Call, WebSocket.Listener, OpenSubscription, RbacLogin, WebSocket.Listener (+6 more)

### Community 33 - "org.springframework.context.annotation.Bean"
Cohesion: 0.11
Nodes (7): KerberosLogin, MasterTokenLogin, OauthLogin, RbacConfiguration, RbacProperties, RbacSessionFactory, RbacPropertiesTest

### Community 34 - "TokenValidationCache"
Cohesion: 0.15
Nodes (4): TokenLogin, TokenValidationCache, MutableClock, TokenValidationCacheTest

### Community 35 - "Prod Config"
Cohesion: 0.11
Nodes (17): cern.cmw.directory.http.client.impl.feign.FeignDecoder, cern.cmw.rda3.impl.client.subscription.SubscriptionControllerImpl, cern.cmw.rda3.impl.transport.client.ClientDispatcher, cern.cmw.rda3.impl.transport.zeromq.ZMQAdapter, com.netflix.config.sources.URLConfigurationSource, org.springframework.boot.autoconfigure, logging, config (+9 more)

### Community 36 - "admin.js"
Cohesion: 0.05
Nodes (60): Grafana alert rules (app not reporting, CPU, heap, rate limited, dropped updates, errors, pod restart), Alert contact point monit-alarms, Data source: MONIT logs (OpenSearch), Data source: MONIT metrics, Data source: PaaS metrics, Grafana organization ticket, JAPC Grafana dashboard (deploy/grafana/japc-dashboard.json), JAPC service metrics (japc_*) (+52 more)

### Community 37 - "AsyncAPI Components"
Cohesion: 0.12
Nodes (19): parameters, description, examples, $ref, description, examples, parameters, $ref (+11 more)

### Community 39 - "OTLP Export Config"
Cohesion: 0.12
Nodes (17): enabled, headers, otlp, step, url, Authorization, export, management (+9 more)

### Community 40 - "ParameterAddress"
Cohesion: 0.19
Nodes (3): ParameterAddress, ValueSource, ParameterAddressTest

### Community 41 - "cern.timing.client.TimingValue"
Cohesion: 0.20
Nodes (3): TimingListeners, Feed, Key

### Community 42 - "SubscriptionService"
Cohesion: 0.11
Nodes (3): SubscriptionService, Latest, Update

### Community 44 - "labviewError"
Cohesion: 0.11
Nodes (19): $ref, field, labviewDescriptor, address, bindings, messages, title, contentType (+11 more)

### Community 45 - "Monitoring links"
Cohesion: 0.25
Nodes (8): Alerts, Dashboards, Help, Logs, Metrics, Monitoring links, Probe, Service and cluster

### Community 49 - "RbacOidcUserService.java"
Cohesion: 0.15
Nodes (3): ClientContext, RbacTokenSupport, RbacOidcUserService

### Community 50 - "Deploy Environments"
Cohesion: 0.11
Nodes (21): deploy_production, environment, extends, resource_group, rules, script, deploy_review, environment (+13 more)

### Community 51 - "Smoke Tests & CI Rules"
Cohesion: 0.14
Nodes (14): action, smoke_production, extends, rules, script, stage, variables, stop_review (+6 more)

### Community 52 - "CI Test Job"
Cohesion: 0.13
Nodes (15): alias, command, entrypoint, name, test_war, after_script, extends, needs (+7 more)

### Community 54 - "Format"
Cohesion: 0.23
Nodes (5): 2. JSON and LabVIEW as interchangeable formats, Consequences, Context, Decision, Format

### Community 56 - "build_war"
Cohesion: 0.12
Nodes (16): name, paths, reports, when, artifacts, build_war, artifacts, extends (+8 more)

### Community 57 - "Production Deploy"
Cohesion: 0.25
Nodes (8): .deploy, environment, extends, variables, script, variables, url, IMAGE_TAG

### Community 58 - "OAuth2 Client Registration"
Cohesion: 0.11
Nodes (18): client-id, client-secret, issuer-uri, scope, provider, registration, same-site, secure (+10 more)

### Community 59 - "Publish WAR"
Cohesion: 0.24
Nodes (10): needs, artifacts, job, publish_war, extends, needs, rules, script (+2 more)

### Community 60 - "Debug Config"
Cohesion: 0.29
Nodes (6): logging, config, admin-role, required-role, service-properties, rbac

### Community 61 - "JSONFormat"
Cohesion: 0.22
Nodes (3): Wildcard selectors, JSONFormat, DataFrameTest

### Community 63 - "Server & SSL Config"
Cohesion: 0.18
Nodes (11): server, yaml, server, forward-headers-strategy, mime-mappings, port, servlet, ssl (+3 more)

### Community 64 - "SubscriptionProperties"
Cohesion: 0.05
Nodes (29): 3. Stateless singleton services, constructor injection, typed configuration, Consequences, Context, Decision, A subscription, Architecture, External dependencies, Login (+21 more)

### Community 65 - "Override"
Cohesion: 0.16
Nodes (3): FailingLogin, FixedLogin, ServletOutputStream

### Community 68 - "Payload Fields"
Cohesion: 0.22
Nodes (9): payload, acqStamp, code, cycleStamp, message, selector, source, status (+1 more)

### Community 69 - "x-frame-layout"
Cohesion: 0.17
Nodes (13): payload, contentType, description, name, payload, $ref, title, labviewError (+5 more)

### Community 71 - "PaaS CI Defaults"
Cohesion: 0.25
Nodes (8): .paas, before_script, image, stage, tags, variables, PROJECT, SERVER

### Community 73 - "Spring Profiles"
Cohesion: 0.25
Nodes (8): name, active, add-mappings, spring, application, profiles, web, resources

### Community 74 - "Tracing & OTLP Logging"
Cohesion: 0.29
Nodes (8): otlp, export, management, logging, otlp, tracing, enabled, export

### Community 75 - "CERN SSO for the admin panel"
Cohesion: 0.15
Nodes (12): CERN SSO for the admin panel, Checking it, Configuration, Dependencies (`build.gradle.kts`), How it works, Minimum code, Not required for SSO itself, References (+4 more)

### Community 76 - "jsonData"
Cohesion: 0.22
Nodes (9): components, messages, securitySchemes, description, in, name, type, x-rbac-schemes (+1 more)

### Community 78 - "targets"
Cohesion: 0.12
Nodes (16): certificate_expiration, days, http_ipv4, targets, monit_shared, snow_assignment_level, snow_auto_closing, snow_functional_element (+8 more)

### Community 79 - "CI Tool Variables"
Cohesion: 0.29
Nodes (7): variables, ASYNCAPI_CLI, ASYNCAPI_HTML_TEMPLATE, CMW_TOOLS_IMAGE, PROD_APP_NAME, REDOCLY_CLI, WAR_NAME

### Community 81 - "Health Probes"
Cohesion: 0.29
Nodes (7): health, readiness, group, probes, endpoint, enabled, additional-path

### Community 84 - "jsonData"
Cohesion: 0.18
Nodes (11): property, contentType, description, examples, name, $ref, title, jsonData (+3 more)

### Community 86 - "Springdoc Config"
Cohesion: 0.33
Nodes (5): org.springframework.web.servlet.PageNotFound, logging, level, springdoc, paths-to-exclude

### Community 87 - "Deployed Test Job"
Cohesion: 0.29
Nodes (7): optional, test_deployed, extends, needs, rules, script, stage

### Community 88 - "Swagger UI Config"
Cohesion: 0.40
Nodes (5): swagger-ui, path, show-common-extensions, show-extensions, url

### Community 90 - "Redocly Lint"
Cohesion: 0.50
Nodes (3): extends, rules, info-license

### Community 91 - "Actuator Exposure"
Cohesion: 0.50
Nodes (4): web, include, endpoints, exposure

### Community 92 - "Metrics Export"
Cohesion: 0.50
Nodes (4): base-time-unit, enabled, export, metrics

### Community 93 - "cern.rbac.common.RbaToken"
Cohesion: 0.14
Nodes (4): Authorizer, MasterLogin, TokenRenewer, RbacSessionTest

### Community 94 - "How to add an endpoint"
Cohesion: 0.20
Nodes (10): 1. Route, 2. Service method, 3. Controller method, 5. Tests, 6. Specification and documentation, Adding an API version, Before you start, Checklist (+2 more)

### Community 95 - "RADE JAPC service"
Cohesion: 0.33
Nodes (6): Documentation, Quick start, RADE JAPC service, Rules for changes, Support, Where things are

### Community 98 - "value"
Cohesion: 0.40
Nodes (5): value, description, properties, required, type

### Community 99 - ".of"
Cohesion: 0.11
Nodes (11): 4. A new error, ErrorCode, BAD_REQUEST, CODEC_ERROR, INTERNAL_ERROR, JAPC_ERROR, RATE_LIMITED, RBAC_ERROR (+3 more)

### Community 100 - "RbacSession"
Cohesion: 0.13
Nodes (4): RbacLogin, RbacLoginServiceTest, RbacLogin, RbacSession

### Community 102 - "org.slf4j.Logger"
Cohesion: 0.08
Nodes (7): A GET or SET request, AdminService, ErrorHandler, OpenSubscriptions, SubscriptionHandshake, SubscriptionHandshakeInterceptor, TimingHandshakeInterceptor

### Community 103 - "ParameterServiceTest"
Cohesion: 0.32
Nodes (3): ParameterServiceTest, Call, StubParameter

### Community 104 - "5. State in memory, one replica"
Cohesion: 0.40
Nodes (4): 5. State in memory, one replica, Consequences, Context, Decision

### Community 105 - "8. Every subscription runs under one service account"
Cohesion: 0.50
Nodes (4): 8. Every subscription runs under one service account, Consequences, Context, Decision

### Community 107 - "cern.rade.services.japc.rbac.RbacSessionRegistry"
Cohesion: 0.24
Nodes (3): RbacLoginService, InactiveSessionFilter, RbacHeaderFilter

### Community 108 - "japc-new LS3 proposal"
Cohesion: 0.40
Nodes (4): japc-new LS3 proposal, LSA and InCA, Open questions and risks, Timing

### Community 109 - "AdminEndpoint.java"
Cohesion: 0.10
Nodes (3): AdminEndpoint, SubscriptionGroupView, RbacSessionEndpoint

### Community 112 - "StubTimingGateway"
Cohesion: 0.13
Nodes (7): TimingEvent, ACQUISITION_READY, ACTIVE_USERS, LSA_CYCLES, START_CYCLE, SUPERCYCLE, StubTimingGateway

### Community 114 - "4. One error model for REST and WebSocket"
Cohesion: 0.40
Nodes (4): 4. One error model for REST and WebSocket, Consequences, Context, Decision

### Community 116 - "adding-an-endpoint.md"
Cohesion: 0.33
Nodes (4): 6. API versions in the path, unversioned prefix means latest, Consequences, Context, Decision

### Community 117 - "SubscriptionInfo"
Cohesion: 0.15
Nodes (4): SubscriptionInfo, SubscriptionRegistry, OpenSubscriptionsTest, SubscriptionRegistry

### Community 118 - "RbacSessionRegistry"
Cohesion: 0.15
Nodes (3): CachedLogin, RbacHeaders, RbacSessionRegistry

### Community 142 - "jsonError"
Cohesion: 0.17
Nodes (12): timingSupercycle, contentType, description, examples, name, $ref, title, jsonError (+4 more)

### Community 144 - "selector"
Cohesion: 0.33
Nodes (7): fields, selector, properties, selector, description, examples, type

### Community 145 - "Security"
Cohesion: 0.33
Nodes (6): Known limitations, Model, Reporting a problem, Secrets, Security, What protects what

### Community 146 - "service"
Cohesion: 0.20
Nodes (10): default, description, servers, service, description, host, pathname, protocol (+2 more)

### Community 149 - "subprotocol"
Cohesion: 0.40
Nodes (5): subprotocol, default, description, enum, type

### Community 150 - "timingData"
Cohesion: 0.15
Nodes (13): timingStartCycle, timingData, contentType, description, examples, name, $ref, title (+5 more)

### Community 153 - "errorCode"
Cohesion: 0.50
Nodes (4): description, enum, type, errorCode

### Community 154 - "org.springframework.context.annotation.Configuration"
Cohesion: 0.07
Nodes (5): FormatConfiguration, StatsConfiguration, SubscriptionWebSocketConfigurator, TimingWebSocketConfigurator, WebConfiguration

### Community 155 - "fields"
Cohesion: 0.50
Nodes (4): description, examples, type, fields

### Community 156 - "LvTypeDescriptor"
Cohesion: 0.50
Nodes (4): description, format, type, LvTypeDescriptor

### Community 159 - "LvTypeDescriptorOptional"
Cohesion: 0.50
Nodes (4): description, format, type, LvTypeDescriptorOptional

### Community 160 - "1. RBAC login through the `Rbac` header and cached sessions"
Cohesion: 0.50
Nodes (4): 1. RBAC login through the `Rbac` header and cached sessions, Consequences, Context, Decision

### Community 161 - "properties"
Cohesion: 0.67
Nodes (3): properties, Lv-Type-Descriptor, Sec-WebSocket-Protocol

### Community 168 - "BcdVariant"
Cohesion: 0.40
Nodes (4): BcdVariant, DEFAULT, LEI_ALONE, SPS_ALONE

### Community 173 - "$ref"
Cohesion: 0.29
Nodes (7): $ref, sendTimingStartCycle, channel, action, channel, security, summary

### Community 178 - "sendProperty"
Cohesion: 0.40
Nodes (5): sendProperty, action, channel, security, summary

### Community 179 - "sendTimingAcquisitionReady"
Cohesion: 0.40
Nodes (5): sendTimingAcquisitionReady, action, channel, security, summary

### Community 180 - "sendTimingActiveUsers"
Cohesion: 0.40
Nodes (5): sendTimingActiveUsers, action, channel, security, summary

### Community 181 - "sendTimingLsaCycles"
Cohesion: 0.40
Nodes (5): sendTimingLsaCycles, action, channel, security, summary

### Community 182 - "sendTimingSupercycle"
Cohesion: 0.40
Nodes (5): sendTimingSupercycle, action, channel, security, summary

### Community 183 - "operations"
Cohesion: 0.50
Nodes (4): operations, sendField, action, summary

### Community 185 - "$ref"
Cohesion: 0.67
Nodes (3): $ref, security, security

## Knowledge Gaps
- **34 isolated node(s):** `EXPLICIT`, `KERBEROS`, `OAUTH`, `TOKEN`, `DEFAULT` (+29 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 684 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **66 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Remote probe (down alert)` connect `targets` to `operations.md`, `admin.js`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `ApiContractTest` (e.g. with `5. Tests` and `API paths`) actually correct?**
  _`ApiContractTest` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `EXPLICIT`, `KERBEROS`, `OAUTH` to the rest of the system?**
  _34 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TimingViews` be split into smaller, more focused modules?**
  _Cohesion score 0.1053763440860215 - nodes in this community are weakly interconnected._
- **Why does `MONIT setup checklist` connect `operations.md` to `targets`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `RbacProperties` (e.g. with `Decision` and `RBAC: `service-properties.rbac` (`RbacProperties`)`) actually correct?**
  _`RbacProperties` has 6 INFERRED edges - model-reasoned connections that need verification._
- **Should `EndpointTest` be split into smaller, more focused modules?**
  _Cohesion score 0.14714714714714713 - nodes in this community are weakly interconnected._