# Security

The service can set values on accelerator devices. It must never run a device call for someone who is not who they
claim to be, or with more rights than RBAC gives them.

## Model

- **Who can reach it.** The OpenShift route is visible on the CERN intranet only and terminates TLS; plain HTTP is
  redirected. The service itself listens on plain HTTP inside the cluster.
- **Authentication.** RBAC. A client logs in at `PUT /rbac/session` with one of the `Rbac` login schemes and receives
  a cached id; see [ADR 1](adr/0001-rbac-header-and-cached-sessions.md). A client holding its own RBAC token sends it as
  `Rbac: Token` on every request instead, with no session; see [ADR 7](adr/0007-stateless-rbac-tokens.md). The admin panel logs in with CERN SSO and the
  SSO token is exchanged for an RBAC login; setup and the forms involved are in [sso_setup.md](sso_setup.md). The admin
  API also accepts `Rbac: Cached` and `Rbac: Token`, from users with the admin role.
- **Authorisation, twice.** The service requires an RBAC role to use the API (`required-role`) and another for the
  admin API (`admin-role`). The device server applies its own RBAC rules to the user's token, which the service
  forwards with every GET and SET. Device subscriptions run under the service account `rsjapcsubs`, after RBAC has
  allowed the user to subscribe (see [ADR 8](adr/0008-subscriptions-under-one-service-account.md)). Timing reads
  (REST and WebSocket) also run under `rsjapcsubs`, with no per-user RBAC check beyond the required role. The service
  never uses that account for a GET or SET of a device.
- **Default deny.** A path that no matcher in `SecurityConfiguration` names is refused.

## What protects what

| Threat | Protection | Where |
|---|---|---|
| Call without login, or with a login scheme outside the login route | 401 before any controller runs | `RbacHeaderFilter` |
| Missing role | 403 | `SecurityConfiguration` |
| A route reaching a device without a session | Controllers call `RbacAuthentication.required()`, which refuses | `RbacAuthentication` |
| Stolen or leaked cached id | Random UUID, never logged, never returned except by the login response (`Cache-Control: no-store`); admins see a separate `handle`; revocable; dropped after 24 h idle | `RbacSession`, `RbacSessionRegistry` |
| Session pile-up | At most `sessions-per-user` sessions per user; sessions whose id was never handed out are dropped | `RbacSessionRegistry` |
| Password guessing through the service | Failed logins are limited per client address (`login-failures-per-minute`); beyond it every login from the address gets 429 | `RateLimiter`, `RbacHeaderFilter` |
| Forged or expired `Rbac: Token` | Signature checked against the RBAC environment's keys before the token is cached; cache entries end at the token's end time; failures count toward the same per-address limit as logins | `TokenValidationCache`, `RbacGateway`, `RbacHeaderFilter` |
| Flooding by one user | Token bucket per RBAC user on GET and PUT under `/api/**` and on WebSocket handshakes, limit on open subscriptions per user, 429. `/rbac/session` and `/admin/api` have no per-user bucket, only the login-failure limit per address | `RateLimiter`, `RequestInterceptor` |
| Flooding by one address | Router limits per IP | `deploy/route.yaml` |
| Oversized request | Bodies above `max-request-body` (64 MiB by default) are refused with 413; headers above 32 KB never arrive (the OpenShift router already refuses those above about 24 KB); WebSocket messages from clients are ignored, and one above 8 KiB closes the connection with 1009 | `Format.readBody`, `SubscriptionWebSocketConfigurator` |
| Malformed LabVIEW data or descriptor | Lengths are checked against the available data before allocating; any decoding failure is a 400 | rade-codec |
| JSON deserialisation attacks | Values are decoded by type name (`@type`) to JAPC value types only; no class names from the client | rade-codec `JSONCodec` |
| Parameter name injection | Device, property and field may not contain `/`, `#` or control characters | `ParameterAddress` |
| Information leak in errors | Internal errors (5004) return a fixed message and a random error id; the cause is only logged, next to that id | `ErrorCode.message`, `ErrorLog` |
| Log forging | Line breaks in messages are escaped by the log pattern | `log4j2-*.yml` |
| Cross-site request forgery | API: no cookies, credentials are a custom header a browser cannot send cross-site. Admin panel: CSRF token on state-changing requests | `SecurityConfiguration` |
| Cross-site WebSocket hijacking | Authentication by header, which browsers cannot set on a WebSocket; Spring rejects foreign `Origin` | `SubscriptionWebSocketConfigurator` |
| Script injection in the admin panel | DOM text nodes only, no `innerHTML`; Content-Security-Policy `default-src 'self'` | `admin.js`, `SecurityConfiguration` |
| Session cookie theft (admin panel) | `HttpOnly`, `Secure`, `SameSite=Lax` | `application-sso.yml` |

## Secrets

| Secret | Where it lives | Rotation |
|---|---|---|
| SSO client id and secret | OpenShift secret `rade-services-japc-admin-sso`, read as environment variables | CERN Application Portal, then update the secret and restart |
| MONIT tenant credentials | OpenShift secret `monit-tenant` | With MONIT support |
| Subscriber account (`rsjapcsubs`) username and password | OpenShift secret `rade-services-japc-subscriber`, read as environment variables; the password is not logged | Change the password, update the secret and restart (see [operations.md](operations.md)) |
| User passwords, Kerberos tickets, OAuth tokens | In transit in the `Rbac` header of the login request only; never stored or logged | n/a |
| RBAC tokens sent with `Rbac: Token` | In transit on every request; in memory in `TokenValidationCache` (keyed by SHA-256) until they expire; never logged | Client obtains a new one |
| RBAC master and application tokens | In memory, inside `RbacSession` | Lost on restart |
| Cached session ids | In memory and at the client | Revoke in the admin panel |

Nothing secret is in the repository or the image. Keep it that way: configuration files reference environment
variables.

## Known limitations

Accepted limitations; each is a client-visible change that needs agreement with client owners before it is closed.

1. **A removed role takes up to one token lifetime to end an open subscription.** The required role and RBAC are checked
   again when the user's token is renewed (12 h by default, see [ADR 7](adr/0007-stateless-rbac-tokens.md)). A revoked or expired session, or an
   expired `Token`, closes the subscription, device or timing, within one ping interval. An admin can close subscriptions
   at any time.
2. **Sessions are lost on restart.** Clients must log in again on 401.
3. **RBAC tokens presented with `Token` are not bound to the sender's address** by this service. A leaked `Token`
   works from anywhere until it expires, and the service cannot revoke it: it keeps no session for it.
4. **The login throttle is per address.** Clients behind one shared address share one allowance, and one of them
   failing repeatedly (a wrong password, an expired `Token`) blocks logins and `Token` requests (not calls with a
   cached id) for all of them for up to a minute.

## When you change code

- Read the checklist in [adding-an-endpoint.md](adding-an-endpoint.md).
- Never log the `Rbac` header, a session id, a password or a token. `RbacCredentials.toString` hides the value on
  purpose.
- Never widen `PUBLIC_PATHS` to a path that returns device data or session information.
- Keep the login route the only place that accepts login schemes (`Explicit`, `Kerberos`, `Oauth`). Elsewhere only
  `Cached` and `Token` are accepted, and `Token` must keep going through `TokenValidationCache`.
- A dependency upgrade that touches Spring Security, Tomcat, Jackson or the RBAC client needs the full test suite,
  including `EndpointTest` against a deployed review app.

## Reporting a problem

Contact the service's support line (README) and CERN Computer Security (`computer.security@cern.ch`). Revoke all
sessions in the admin panel if a cached id may have leaked.
