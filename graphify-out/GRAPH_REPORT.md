# Graph Report - japc-new  (2026-12-03)

## Corpus Check
- 183 files · ~70,880 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 15 file(s) not represented in the graph (top: (none) 5, .properties 2, .css 2)

## Summary
- 2635 nodes · 6801 edges · 165 communities (111 shown, 54 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 670 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4b3e2649`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SubscriptionManager
- ErrorCode.java
- TimingViews
- EndpointTest
- operations.md
- Python Subscription Tests
- RbacCredentials
- Kubernetes Deployment
- schemas
- Log4j Config (A)
- SecurityConfiguration.java
- Log4j Config (B)
- cern.japc.value.ParameterValue
- RateLimiter
- sendLabviewDescriptor
- SubscriptionHandshakeInterceptor.java
- ClientRequests
- Message Payload Schema
- channels
- x-close-codes
- TimingConnection
- RbacHeaderFilter.java
- org.springframework.http.MediaType
- OpenShift Route (A)
- OpenShift Route (B)
- SubscriptionWebSocketHandler
- WebSocket Channel Bindings
- SubscriptionProperties
- GitLab CI Pipeline
- org.springframework.http.HttpHeaders
- org.junit.jupiter.api.Test
- RbacProperties
- TokenValidationCache
- Prod Config
- admin.js
- AsyncAPI Components
- test_production
- OTLP Export Config
- ParameterAddress
- Configuration reference
- SubscriptionService
- labviewError
- Monitoring links
- LoginType
- AdminService.java
- RbacSessionRegistry
- RbacSession
- Deploy Environments
- Smoke Tests & CI Rules
- CI Test Job
- .callAs
- .select
- jakarta.servlet.http.HttpServletRequest
- build_war
- Stubs
- OAuth2 Client Registration
- publish_war
- Debug Config
- .log
- TimingViews.java
- Server & SSL Config
- .stripWebSocketBase
- timingData
- Override
- ParameterProvider
- Payload Fields
- x-frame-layout
- SubscriptionInfo
- PaaS CI Defaults
- .get
- Spring Profiles
- Tracing & OTLP Logging
- .set
- jsonData
- ParameterEndpoint.java
- targets
- CI Tool Variables
- Format.java
- Health Probes
- CLAUDE.md
- RecordingLogger
- Decision
- TimingListeners
- RbacOidcUserService.java
- Deployed Test Job
- swagger-ui
- Redocly Lint
- Actuator Exposure
- Metrics Export
- JSONFormat
- jakarta.servlet.http.HttpServletResponse
- RADE JAPC service
- RepeatedTracesTest
- ErrorLogTest.java
- RbacLoginService
- cern.accsoft.commons.domain.CernTimingDomain
- .of
- RbacAuthentication.java
- MONIT tenant rade
- 8. Every subscription runs under one service account
- ErrorCode
- RbacSession
- RADE JAPC service home page
- Fields
- jsonData
- org.springframework.context.annotation.Configuration
- StubTimingGateway
- TimingEvent
- 4. One error model for REST and WebSocket
- LabVIEWConverterTest
- adding-an-endpoint.md
- cern.rade.services.japc.rbac.RbacSession
- BcdVariant
- .write
- Update
- Operation
- TimingEncoder
- value
- CapturingChain
- .rejectionIsLoggedWithTheClientAddressAndNotAnsweredWithIt
- TimingGatewayTest
- RbacGateway
- $ref
- cern.japc.value.ParameterValue
- variables
- CERN SSO for the admin panel
- RbacHeaderFilterTest
- RbacAuthentication
- RADE JAPC admin page
- jsonError
- selector
- SubscriberProperties
- service
- Remote probe (down alert)
- subprotocol
- Forms to fill in
- 7. `Rbac: Token` is stateless
- errorCode
- ParameterServiceTest
- fields
- LvTypeDescriptor
- .negotiate
- LvTypeDescriptorOptional
- 1. RBAC login through the `Rbac` header and cached sessions
- properties
- 5. State in memory, one replica
- cern.rbac.common.MasterToken
- $ref
- sendProperty
- sendTimingAcquisitionReady
- sendTimingActiveUsers
- sendTimingLsaCycles
- sendTimingSupercycle
- operations

## God Nodes (most connected - your core abstractions)
1. `ApiContractTest` - 117 edges
2. `RbacSession` - 109 edges
3. `ErrorCode` - 57 edges
4. `RbacProperties` - 52 edges
5. `Format` - 48 edges
6. `RbacGateway` - 47 edges
7. `RbacSessionRegistry` - 45 edges
8. `EndpointTest` - 34 edges
9. `RbacSessionFactory` - 32 edges
10. `LoginType` - 31 edges

## Surprising Connections (you probably didn't know these)
- `Observing` --references--> `ErrorHandler`  [INFERRED]
  docs/operations.md → src/main/java/cern/rade/services/japc/format/ErrorHandler.java
- `Tests` --references--> `EndpointTest`  [INFERRED]
  docs/configuration.md → src/test/java/cern/rade/services/japc/EndpointTest.java
- `Not required for SSO itself` --references--> `InactiveSessionFilter`  [INFERRED]
  docs/sso_setup.md → src/main/java/cern/rade/services/japc/security/InactiveSessionFilter.java
- `Subscriptions: `service-properties.subscription` (`SubscriptionProperties`)` --references--> `SubscriptionProperties`  [INFERRED]
  docs/configuration.md → src/main/java/cern/rade/services/japc/subscription/SubscriptionProperties.java
- `Subscriber account: `service-properties.rbac.subscriber` (`SubscriberProperties`)` --references--> `SubscriberProperties`  [INFERRED]
  docs/configuration.md → src/main/java/cern/rade/services/japc/rbac/SubscriberProperties.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **MONIT observability pipeline (OTLP export, data sources, alert rules)** — deploy_monit_readme_otlp_export, deploy_monit_readme_monit_tenant_rade, deploy_monit_readme_ds_monit_metrics, deploy_monit_readme_ds_monit_logs, deploy_monit_readme_alert_rules, deploy_monit_readme_snow_alert_routing [EXTRACTED 0.95]
- **Admin panel tabs** — src_main_resources_web_admin_index_service_info_tab, src_main_resources_web_admin_index_rbac_sessions_tab, src_main_resources_web_admin_index_subscriptions_tab, src_main_resources_web_admin_index_clients_tab [EXTRACTED 1.00]

## Communities (165 total, 54 thin omitted)

### Community 1 - "ErrorCode.java"
Cohesion: 0.08
Nodes (3): ErrorLog, ErrorHandler, SessionAttributes

### Community 2 - "TimingViews"
Cohesion: 0.13
Nodes (10): TimingViews, Bcd, Beam, BeamCycle, Cycle, Data, Device, Domain (+2 more)

### Community 3 - "EndpointTest"
Cohesion: 0.15
Nodes (8): Health, Observing, Operations, Recurring maintenance, Release, Runbook, Where it runs, EndpointTest

### Community 5 - "Python Subscription Tests"
Cohesion: 0.08
Nodes (13): describe_rejection(), field_value(), load_rbac_header(), main(), receive_data(), rest(), rest_get(), Result (+5 more)

### Community 6 - "RbacCredentials"
Cohesion: 0.11
Nodes (8): Known limitations, Model, Reporting a problem, Secrets, Security, What protects what, When you change code, RbacCredentialsTest

### Community 7 - "Kubernetes Deployment"
Cohesion: 0.06
Nodes (35): env, image, livenessProbe, name, ports, readinessProbe, resources, startupProbe (+27 more)

### Community 8 - "schemas"
Cohesion: 0.22
Nodes (9): description, format, type, schemas, description, format, type, acqStamp (+1 more)

### Community 9 - "Log4j Config (A)"
Cohesion: 0.06
Nodes (33): ref, Console, OpenTelemetry, RollingFile, Configuration, Appenders, Loggers, properties (+25 more)

### Community 10 - "SecurityConfiguration.java"
Cohesion: 0.13
Nodes (4): RbacHeaders, LocalRbacTokenSupport, RbacTokenSupport, SecurityConfiguration

### Community 11 - "Log4j Config (B)"
Cohesion: 0.07
Nodes (30): ref, Console, RollingFile, Configuration, Appenders, Loggers, properties, status (+22 more)

### Community 13 - "RateLimiter"
Cohesion: 0.12
Nodes (4): Rate limits: `service-properties.rate-limit` (`RateLimitProperties`), RateLimiter, RateLimitProperties, StatsConfiguration

### Community 14 - "sendLabviewDescriptor"
Cohesion: 0.40
Nodes (5): sendLabviewDescriptor, action, channel, security, summary

### Community 15 - "SubscriptionHandshakeInterceptor.java"
Cohesion: 0.11
Nodes (9): ApiPaths, SubscriptionHandshakeInterceptor, Client, RequestInterceptor, RequestMetrics, OpenSubscriptions, SubscriptionHandshake, TimingEncoders (+1 more)

### Community 17 - "Message Payload Schema"
Cohesion: 0.09
Nodes (27): $ref, $ref, $ref, payload, payload, type, description, enum (+19 more)

### Community 19 - "channels"
Cohesion: 0.09
Nodes (22): asyncapi, channels, timingAcquisitionReady, timingLsaCycles, timingSupercycle, $ref, domain, address (+14 more)

### Community 20 - "x-close-codes"
Cohesion: 0.08
Nodes (24): info, description, title, version, x-close-codes, x-first-update-timeout-ms, x-idle-timeout-ms, x-ping-interval-ms (+16 more)

### Community 25 - "OpenShift Route (A)"
Cohesion: 0.09
Nodes (21): haproxy.router.openshift.io/rate-limit-connections, haproxy.router.openshift.io/rate-limit-connections.concurrent-tcp, haproxy.router.openshift.io/rate-limit-connections.rate-http, router.cern.ch/network-visibility, apiVersion, kind, app, metadata (+13 more)

### Community 26 - "OpenShift Route (B)"
Cohesion: 0.10
Nodes (20): haproxy.router.openshift.io/rate-limit-connections, haproxy.router.openshift.io/rate-limit-connections.concurrent-tcp, haproxy.router.openshift.io/rate-limit-connections.rate-http, router.cern.ch/network-visibility, apiVersion, kind, app, metadata (+12 more)

### Community 28 - "WebSocket Channel Bindings"
Cohesion: 0.23
Nodes (14): labviewDescriptor, withFields, withoutFields, channelBindings, required, type, ws, type (+6 more)

### Community 29 - "SubscriptionProperties"
Cohesion: 0.14
Nodes (4): SubscriptionWebSocketConfigurator, SubscriptionProperties, TimingWebSocketConfigurator, SubscriptionPropertiesTest

### Community 30 - "GitLab CI Pipeline"
Cohesion: 0.11
Nodes (19): build_docs, image, script, stage, tags, variables, build_image, image (+11 more)

### Community 32 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (9): ApiContractTest, Call, WebSocket.Listener, OpenSubscription, WebSocket.Listener, FormatConfigurationTest, SubscriptionAccessTest, TestSession (+1 more)

### Community 33 - "RbacProperties"
Cohesion: 0.11
Nodes (11): RbacGateway, ExplicitLogin, KerberosLogin, MasterTokenLogin, OauthLogin, TokenLogin, RbacConfiguration, RbacProperties (+3 more)

### Community 35 - "Prod Config"
Cohesion: 0.11
Nodes (17): cern.cmw.directory.http.client.impl.feign.FeignDecoder, cern.cmw.rda3.impl.client.subscription.SubscriptionControllerImpl, cern.cmw.rda3.impl.transport.client.ClientDispatcher, cern.cmw.rda3.impl.transport.zeromq.ZMQAdapter, com.netflix.config.sources.URLConfigurationSource, org.springframework.boot.autoconfigure, logging, config (+9 more)

### Community 36 - "admin.js"
Cohesion: 0.25
Nodes (19): act(), button(), collapsedUsers, csrfToken(), duration(), element(), loadClients(), loadInfo() (+11 more)

### Community 37 - "AsyncAPI Components"
Cohesion: 0.12
Nodes (19): parameters, description, examples, $ref, description, examples, parameters, $ref (+11 more)

### Community 38 - "test_production"
Cohesion: 0.22
Nodes (10): test_production, extends, rules, script, stage, variables, variables, APP_URL (+2 more)

### Community 39 - "OTLP Export Config"
Cohesion: 0.12
Nodes (17): enabled, headers, otlp, step, url, Authorization, export, management (+9 more)

### Community 41 - "Configuration reference"
Cohesion: 0.20
Nodes (10): Configuration reference, Environment variables, Fixed limits, Profiles, RBAC: `service-properties.rbac` (`RbacProperties`), Requests: `service-properties`, Server, Subscriber account: `service-properties.rbac.subscriber` (`SubscriberProperties`) (+2 more)

### Community 44 - "labviewError"
Cohesion: 0.11
Nodes (19): $ref, field, labviewDescriptor, address, bindings, messages, title, address (+11 more)

### Community 45 - "Monitoring links"
Cohesion: 0.25
Nodes (8): Alerts, Dashboards, Help, Logs, Metrics, Monitoring links, Probe, Service and cluster

### Community 46 - "LoginType"
Cohesion: 0.17
Nodes (7): LoginType, EXPLICIT, KERBEROS, OAUTH, TOKEN, FixedLogin, RbacSessionEndpointTest

### Community 47 - "AdminService.java"
Cohesion: 0.12
Nodes (4): AdminEndpoint, AdminService, SessionView, SubscriptionGroupView

### Community 48 - "RbacSessionRegistry"
Cohesion: 0.13
Nodes (3): RbacSessionRegistry, RbacLoginServiceTest, RbacSessionRegistryTest

### Community 49 - "RbacSession"
Cohesion: 0.08
Nodes (8): RbacSession, Action, Authorizer, MasterLogin, TokenRenewer, VoidAction, SessionInfoView, RbacSessionTest

### Community 50 - "Deploy Environments"
Cohesion: 0.11
Nodes (21): deploy_production, environment, extends, resource_group, rules, script, deploy_review, environment (+13 more)

### Community 51 - "Smoke Tests & CI Rules"
Cohesion: 0.14
Nodes (14): action, smoke_production, extends, rules, script, stage, variables, stop_review (+6 more)

### Community 52 - "CI Test Job"
Cohesion: 0.18
Nodes (11): alias, command, entrypoint, name, test_war, after_script, extends, needs (+3 more)

### Community 56 - "build_war"
Cohesion: 0.12
Nodes (16): name, paths, reports, when, artifacts, build_war, artifacts, extends (+8 more)

### Community 57 - "Stubs"
Cohesion: 0.06
Nodes (10): WebSocket.Listener, WebSocket.Listener, Stubs, Handler, Set, RbacTokenSupport, RbacLogin, WebSocket.Listener (+2 more)

### Community 58 - "OAuth2 Client Registration"
Cohesion: 0.11
Nodes (18): client-id, client-secret, issuer-uri, scope, provider, registration, same-site, secure (+10 more)

### Community 59 - "publish_war"
Cohesion: 0.24
Nodes (11): needs, artifacts, job, publish_war, extends, needs, rules, script (+3 more)

### Community 60 - "Debug Config"
Cohesion: 0.29
Nodes (6): logging, config, admin-role, required-role, service-properties, rbac

### Community 62 - "TimingViews.java"
Cohesion: 0.19
Nodes (3): Field, Item, User

### Community 63 - "Server & SSL Config"
Cohesion: 0.17
Nodes (12): server, yaml, server, forward-headers-strategy, max-http-request-header-size, mime-mappings, port, servlet (+4 more)

### Community 64 - ".stripWebSocketBase"
Cohesion: 0.18
Nodes (7): API paths, japc-new LS3 proposal, LSA and InCA, Open questions and risks, Shared subscriptions, ApiPathsTest, RequestMetricsTest

### Community 65 - "timingData"
Cohesion: 0.15
Nodes (13): timingActiveUsers, timingData, address, description, messages, parameters, title, contentType (+5 more)

### Community 67 - "ParameterProvider"
Cohesion: 0.13
Nodes (11): A GET or SET request, A subscription, Architecture, External dependencies, Login, Packages, State, Two filter chains (+3 more)

### Community 68 - "Payload Fields"
Cohesion: 0.20
Nodes (10): payload, acqStamp, code, cycleStamp, message, name, selector, source (+2 more)

### Community 69 - "x-frame-layout"
Cohesion: 0.17
Nodes (13): contentType, description, name, payload, $ref, title, payload, labviewData (+5 more)

### Community 70 - "SubscriptionInfo"
Cohesion: 0.12
Nodes (5): ServiceInfoView, SubscriptionInfo, SubscriptionRegistry, OpenSubscriptionsTest, SubscriptionRegistry

### Community 71 - "PaaS CI Defaults"
Cohesion: 0.25
Nodes (8): .paas, before_script, image, stage, tags, variables, PROJECT, SERVER

### Community 72 - ".get"
Cohesion: 0.18
Nodes (10): 2. Service method, 3. Controller method, 5. Tests, 6. Specification and documentation, Adding an API version, Before you start, Checklist, How to add an endpoint (+2 more)

### Community 73 - "Spring Profiles"
Cohesion: 0.17
Nodes (11): name, org.springframework.web.servlet.PageNotFound, logging, level, active, add-mappings, spring, application (+3 more)

### Community 74 - "Tracing & OTLP Logging"
Cohesion: 0.29
Nodes (8): otlp, export, management, logging, otlp, tracing, enabled, export

### Community 76 - "jsonData"
Cohesion: 0.22
Nodes (9): components, messages, securitySchemes, description, in, name, type, x-rbac-schemes (+1 more)

### Community 78 - "targets"
Cohesion: 0.17
Nodes (12): certificate_expiration, days, targets, monit_shared, snow_assignment_level, snow_auto_closing, snow_functional_element, snow_watchlist (+4 more)

### Community 79 - "CI Tool Variables"
Cohesion: 0.29
Nodes (7): variables, ASYNCAPI_CLI, ASYNCAPI_HTML_TEMPLATE, CMW_TOOLS_IMAGE, PROD_APP_NAME, REDOCLY_CLI, WAR_NAME

### Community 81 - "Health Probes"
Cohesion: 0.29
Nodes (7): health, readiness, group, probes, endpoint, enabled, additional-path

### Community 82 - "CLAUDE.md"
Cohesion: 0.50
Nodes (3): graphify, How to work in this repository, Jira

### Community 84 - "Decision"
Cohesion: 0.40
Nodes (4): 3. Stateless singleton services, constructor injection, typed configuration, Consequences, Context, Decision

### Community 85 - "TimingListeners"
Cohesion: 0.24
Nodes (3): TimingListeners, Feed, Key

### Community 87 - "Deployed Test Job"
Cohesion: 0.29
Nodes (7): optional, test_deployed, extends, needs, rules, script, stage

### Community 88 - "swagger-ui"
Cohesion: 0.20
Nodes (10): enabled, springdoc, api-docs, paths-to-exclude, swagger-ui, enabled, path, show-common-extensions (+2 more)

### Community 90 - "Redocly Lint"
Cohesion: 0.50
Nodes (3): extends, rules, info-license

### Community 91 - "Actuator Exposure"
Cohesion: 0.50
Nodes (4): web, include, endpoints, exposure

### Community 92 - "Metrics Export"
Cohesion: 0.50
Nodes (4): base-time-unit, enabled, export, metrics

### Community 93 - "JSONFormat"
Cohesion: 0.18
Nodes (4): Wildcard selectors, JSONFormat, DataFrameTest, JSONErrorTest

### Community 95 - "RADE JAPC service"
Cohesion: 0.33
Nodes (6): Documentation, Quick start, RADE JAPC service, Rules for changes, Support, Where things are

### Community 98 - "RepeatedTracesTest"
Cohesion: 0.30
Nodes (3): RepeatedTraces, Seen, RepeatedTracesTest

### Community 100 - "RbacLoginService"
Cohesion: 0.16
Nodes (3): CachedLogin, RbacLogin, RbacLoginService

### Community 102 - ".of"
Cohesion: 0.21
Nodes (3): 4. A new error, ErrorCodeTest, SubscriptionServiceTest

### Community 104 - "MONIT tenant rade"
Cohesion: 0.19
Nodes (15): Grafana alert rules (app not reporting, CPU, heap, rate limited, dropped updates, errors, pod restart), Data source: MONIT logs (OpenSearch), Data source: MONIT metrics, Data source: PaaS metrics, Grafana organization ticket, JAPC Grafana dashboard (deploy/grafana/japc-dashboard.json), JAPC service metrics (japc_*), MONIT Grafana (monit-grafana.cern.ch) (+7 more)

### Community 105 - "8. Every subscription runs under one service account"
Cohesion: 0.50
Nodes (4): 8. Every subscription runs under one service account, Consequences, Context, Decision

### Community 106 - "ErrorCode"
Cohesion: 0.10
Nodes (16): 2. JSON and LabVIEW as interchangeable formats, Consequences, Context, Decision, ErrorCode, ACCESS_DENIED, BAD_REQUEST, CODEC_ERROR (+8 more)

### Community 107 - "RbacSession"
Cohesion: 0.13
Nodes (4): MeView, RefusedException, RbacSession, TestSessions

### Community 108 - "RADE JAPC service home page"
Cohesion: 0.14
Nodes (15): Alert contact point monit-alarms, Alert routing to SNOW LabVIEW Support, RADE JAPC API docs landing page, asyncapi.yaml (AsyncAPI 3.1), openapi.yaml (OpenAPI 3.1), REST API (GET and SET), WebSocket API (subscriptions), RADE JAPC service home page (+7 more)

### Community 110 - "jsonData"
Cohesion: 0.18
Nodes (11): property, contentType, description, examples, name, $ref, title, jsonData (+3 more)

### Community 113 - "TimingEvent"
Cohesion: 0.18
Nodes (6): TimingEvent, ACQUISITION_READY, ACTIVE_USERS, LSA_CYCLES, START_CYCLE, SUPERCYCLE

### Community 114 - "4. One error model for REST and WebSocket"
Cohesion: 0.40
Nodes (4): 4. One error model for REST and WebSocket, Consequences, Context, Decision

### Community 116 - "adding-an-endpoint.md"
Cohesion: 0.40
Nodes (4): 6. API versions in the path, unversioned prefix means latest, Consequences, Context, Decision

### Community 118 - "BcdVariant"
Cohesion: 0.33
Nodes (4): BcdVariant, DEFAULT, LEI_ALONE, SPS_ALONE

### Community 122 - "Operation"
Cohesion: 0.33
Nodes (5): 1. Route, Operation, GET, SET, SUBSCRIBE

### Community 123 - "TimingEncoder"
Cohesion: 0.33
Nodes (3): Timing, TimingEncoder, Selector

### Community 125 - "value"
Cohesion: 0.40
Nodes (5): value, description, properties, required, type

### Community 131 - "$ref"
Cohesion: 0.67
Nodes (3): $ref, security, security

### Community 133 - "variables"
Cohesion: 0.23
Nodes (12): .deploy, environment, extends, variables, script, variables, url, CPU_LIMIT (+4 more)

### Community 135 - "CERN SSO for the admin panel"
Cohesion: 0.15
Nodes (12): CERN SSO for the admin panel, Checking it, Configuration, Dependencies (`build.gradle.kts`), How it works, Minimum code, Not required for SSO itself, References (+4 more)

### Community 139 - "RADE JAPC admin page"
Cohesion: 0.18
Nodes (11): RADE JAPC admin page, admin.css, Clients tab (requests per RBAC user), common.css, RBAC sessions tab (cached logins, revoke), Service info tab, Subscriptions tab, Admin panel (/admin) (+3 more)

### Community 142 - "jsonError"
Cohesion: 0.15
Nodes (13): timingStartCycle, contentType, description, examples, name, $ref, title, jsonError (+5 more)

### Community 144 - "selector"
Cohesion: 0.33
Nodes (7): fields, selector, properties, selector, description, examples, type

### Community 146 - "service"
Cohesion: 0.20
Nodes (10): default, description, servers, service, description, host, pathname, protocol (+2 more)

### Community 147 - "Remote probe (down alert)"
Cohesion: 0.40
Nodes (4): http_ipv4, monit-remote-probes repository, Remote probe (down alert), Status indicator (/readyz)

### Community 149 - "subprotocol"
Cohesion: 0.40
Nodes (5): subprotocol, default, description, enum, type

### Community 150 - "Forms to fill in"
Cohesion: 0.29
Nodes (7): 1. Application Portal: add the application, 2. Application Portal: CERN SSO Registration (OIDC), 3. Application Portal: token exchange permission for RBAC, 4. Application Portal: roles (optional), 5. OpenShift: secret with the client id and secret, 6. Access for a new admin (Groups Portal), Forms to fill in

### Community 151 - "7. `Rbac: Token` is stateless"
Cohesion: 0.50
Nodes (4): 7. `Rbac: Token` is stateless, Consequences, Context, Decision

### Community 153 - "errorCode"
Cohesion: 0.50
Nodes (4): description, enum, type, errorCode

### Community 154 - "ParameterServiceTest"
Cohesion: 0.35
Nodes (3): ParameterServiceTest, Call, StubParameter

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

### Community 163 - "5. State in memory, one replica"
Cohesion: 0.50
Nodes (4): 5. State in memory, one replica, Consequences, Context, Decision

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

## Knowledge Gaps
- **38 isolated node(s):** `ACCESS_DENIED`, `BAD_REQUEST`, `CODEC_ERROR`, `DEVICE_ERROR`, `INTERNAL_ERROR` (+33 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 664 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **54 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `RbacSession` connect `RbacSession` to `ErrorCode.java`, `RbacHeaderFilterTest.java`, `RbacHeaderFilterTest`, `SecurityConfiguration.java`, `RbacAuthentication`, `SubscriptionHandshakeInterceptor.java`, `map`, `list`, `org.junit.jupiter.api.Test`, `RbacProperties`, `cern.rbac.common.MasterToken`, `ParameterAddress`, `LoginType`, `AdminService.java`, `RbacSessionRegistry`, `.callAs`, `.stripWebSocketBase`, `Override`, `.set`, `ParameterEndpoint.java`, `RbacOidcUserService.java`, `RbacLoginService`, `cern.accsoft.commons.domain.CernTimingDomain`, `RbacAuthentication.java`, `RbacSession`, `CapturingChain`?**
  _High betweenness centrality (0.066) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `ApiContractTest` (e.g. with `5. Tests` and `API paths`) actually correct?**
  _`ApiContractTest` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ACCESS_DENIED`, `BAD_REQUEST`, `CODEC_ERROR` to the rest of the system?**
  _38 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SubscriptionManager` be split into smaller, more focused modules?**
  _Cohesion score 0.1476923076923077 - nodes in this community are weakly interconnected._
- **Why does `ApiContractTest` connect `org.junit.jupiter.api.Test` to `.stripWebSocketBase`, `.get`, `ApiContractTest.java`, `Stubs`, `RADE JAPC service`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `RbacProperties` (e.g. with `Decision` and `RBAC: `service-properties.rbac` (`RbacProperties`)`) actually correct?**
  _`RbacProperties` has 6 INFERRED edges - model-reasoned connections that need verification._
- **Should `ErrorCode.java` be split into smaller, more focused modules?**
  _Cohesion score 0.08055152394775036 - nodes in this community are weakly interconnected._