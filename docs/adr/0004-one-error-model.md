# 4. One error model for REST and WebSocket

Status: accepted

## Context

LabVIEW clients feed errors into an error cluster (status, code, source). They need a stable numeric code and a useful
text; operators need the HTTP status to mean the same thing on every route.

## Decision

- Eight service codes, `ErrorCode` 5000 to 5007 (JAPC, codec, RBAC, bad request, internal, rate limited, subscribe denied, subscriber denied).
- `ErrorCode.of(exception)` and `ErrorCode.httpStatus(exception)` are the only mapping from exceptions to codes and
  statuses. Controllers and services throw; nothing catches to build a response by hand.
- The body is the same structure in every format: status, code, source (`rade-japc <METHOD> <path>`), message.
- On a WebSocket, device errors are error frames and the subscription continues; fatal errors close the connection
  with close code `4000 + (code - 5000)`.
- The message of a device, codec, RBAC or request error is passed on: it is what the user needs to fix the request.
  The message of an internal error (5004) is replaced by a fixed text with a random error id, `Internal error, id <id>`;
  the cause is only in the log, next to the same id. The id is part of the message, not a field or header, so the formats
  do not change.
- Every error is counted (`japc.errors`) and logged once, where it is answered. Internal errors are an ERROR with the stack
  trace, but a failure that repeats is traced once per 10 minutes. 429 is DEBUG, other client errors INFO, and
  failures with a known cause (502, 504) a WARN line without trace. See [operations.md](../operations.md).

## Consequences

- A new failure needs at most one line in `ErrorCode`, and one row in the `Error` table of `docs/openapi.yml`.
- Messages from JAPC and RBAC reach clients verbatim. They come from CERN middleware, not from this service's
  internals, and are needed for diagnosis.
