# 4. One error model for REST and WebSocket

Status: accepted

## Context

LabVIEW clients feed errors into an error cluster (status, code, source). They need a stable numeric code and a useful
text; operators need the HTTP status to mean the same thing on every route.

## Decision

- Ten service codes, `ErrorCode` 5000 to 5009, one meaning each: device error, codec error, unauthenticated, bad request, internal error, rate limited, access denied (RBAC refuses the user on the device or property), subscriber denied (the device refuses the service account), role missing, RBAC unavailable. See the API descriptions for the table.
- `ErrorCode.of(exception)` and `ErrorCode.httpStatus(exception)` are the only mapping from exceptions to codes and
  statuses. Controllers and services throw; nothing catches to build a response by hand.
- The body is the same structure in every format: status, code, source (`rade-japc <METHOD> <path>`), message. The JSON body and error frame also carry `name`, the constant name of the code (for example `ROLE_MISSING`), right after `code`.
- On a WebSocket, device errors are error frames and the subscription continues; fatal errors close the connection
  with close code `4000 + (code - 5000)`.
- The message of a device, codec, RBAC or request error is passed on: it is what the user needs to fix the request.
  The message of an internal error (5004) is replaced by a fixed text with a random error id, `Internal error, id <id>`;
  the cause is only in the log, next to the same id. The id is part of the message, not a field or header, so the formats
  do not change.
- Every error is counted (`japc.errors`) and logged once, where it is answered. Internal errors are an ERROR with the stack
  trace, but a failure that repeats is traced once per 10 minutes; so is 503 (RBAC unreachable). 429 is DEBUG, other client errors INFO, and
  failures with a known cause (502, 504) a WARN line without trace. See [operations.md](../operations.md).

## Consequences

- A new failure needs at most one line in `ErrorCode`, and one row in the `Error` table of `docs/openapi.yml`.
- Messages from JAPC and RBAC reach clients verbatim. They come from CERN middleware, not from this service's
  internals, and are needed for diagnosis.
