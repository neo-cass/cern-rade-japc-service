# 8. Every subscription runs under one service account

Status: accepted

## Context

JAPC shares one subscription between all clients of the same parameter and selector, and the token of the first
subscriber is the one that sticks. A client without RBAC could therefore receive data that another client's token had
subscribed to.

## Decision

- Every subscription starts under the session of the service account (`service-properties.rbac.subscriber`, a CERN
  service account whose password is in an OpenShift secret). It logs in with its password at startup and is renewed
  like any other session, by `RbacGateway` and `RbacSession`. GET and PUT keep running as the user.
- The timing API (REST reads and WebSocket listeners, `TimingGateway`) runs under the same account: the XTIM devices that
  timing-client reads need a token on LHC front-ends.
- Before a client joins, `SubscriptionAccess` asks RBAC whether the user's own token may subscribe to the device and
  property (`RbacGateway.isAuthorized`, operation `SUBSCRIBE`, checking policy `LENIENT`). If not, the handshake is
  refused with 403 and error 5006 and nothing is subscribed. If the device then refuses the service account, the
  handshake is refused with 403 and error 5007 naming the device, the property and the role the access rule must allow, and the subscription is stopped. There is no fallback to the user's token.
- The RBAC client caches each answer per token, device and property for the token lifetime. See
  [ADR 7](0007-stateless-rbac-tokens.md) for the checks while the subscription is open.
- Each join and re-check logs user, parameter, selector and result: devices only see the service account, so this log is
  the record of who received the data.
- Without a configured account (local development, tests) subscriptions start without a token.
- Device owners grant the account's role the Monitor operation only, on the role alone: a rule that also restricts location or
  application would refuse the pod.

## Consequences

- A property whose access rules restrict Monitor ("Is Monitor" in CCDE) needs an access rule allowing
  `RADE-SERVICES-JAPC-SUBSCRIBER` the Monitor operation, then regenerated and reloaded access maps; without it the
  subscription is refused with 403 and error 5007.
- When the user's token is renewed, `UserAccess` checks that it still carries the required role (device and timing
  subscriptions) and `SubscriptionAccess` that RBAC still lets the user subscribe (device subscriptions), so a removed
  role is noticed at most one token lifetime later (4002 for the role, 4006 for the device).
- The account's master token is requested for the RBAC maximum, 365 days. When it expires the session logs in again with
  the account's password, so a long-running pod needs no restart. It stops working only if the password changes and the
  secret is not updated; device subscriptions and timing reads and listeners are then refused with 500 and error 5004
  (`SubscriberLogin`). A user's own failed login stays 401.
