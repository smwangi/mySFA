# API error catalog

Every error response is `application/problem+json` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)):

```json
{
  "type": "urn:mysfa:problem:validation-failed",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/api/v1/industries",
  "code": "validation-failed",
  "errors": { "name": "size must be between 0 and 100" }
}
```

Clients should switch on **`code`**, which never changes meaning once published. `detail` is
human-readable and may change.

| `code` | Status | When | Extra members |
|---|---|---|---|
| `malformed-request` | 400 | Body is not valid JSON, has an unknown property, or a parameter is invalid (e.g. a bad cursor) | |
| `validation-failed` | 400 | One or more fields break a constraint | `errors`: field → message |
| `unauthenticated` | 401 | Missing, expired or invalid access token, or the user's mySFA account is deactivated (also sends `WWW-Authenticate`) | |
| `forbidden` | 403 | The caller's roles and group permissions do not allow the operation | |
| `not-found` | 404 | No such resource, or it is outside the caller's data scope | |
| `method-not-allowed` | 405 | HTTP method not supported on this path | |
| `unsupported-media-type` | 415 | Wrong `Content-Type` | |
| `conflict` | 409 | The request conflicts with existing data, e.g. a code that is already taken | |
| `idempotency-key-in-use` | 409 | A request with the same `Idempotency-Key` is still being processed: retry later | |
| `precondition-failed` | 412 | `If-Match` does not match the current ETag: re-fetch and retry | |
| `idempotency-key-reused` | 422 | The `Idempotency-Key` was already used for a different request | |
| `business-rule-violated` | 422 | The request is valid but breaks a business rule | `rule`: the rule's code |
| `precondition-required` | 428 | The update needs an `If-Match` header | |
| `rate-limited` | 429 | Too many requests (also sends `Retry-After`) | |
| `internal-error` | 500 | Unexpected server error | |
| `service-unavailable` | 503 | A dependency (e.g. the AI model) is unavailable | |

## Conventions that produce these errors

- **Unknown JSON properties are rejected** (`malformed-request`). This catches typos and
  attempts to set server-managed fields.
- **Updates and deletes need `If-Match`** with the ETag from the last read
  (`precondition-required`, then `precondition-failed` if stale). `If-Match: *` skips the check.
- **`PATCH` takes JSON Merge Patch** (`application/merge-patch+json`). Patching a field that
  cannot change, such as `code`, is `malformed-request`; the patched result is validated like a
  request body (`validation-failed`).
- **`POST` accepts `Idempotency-Key`.** Retrying with the same key and body replays the first
  response (`Idempotent-Replayed: true`) instead of repeating the operation. Keys are kept for
  24 hours.
