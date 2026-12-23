# API conventions

## Paths
Every `@RestController` under `za.co.kasiconnect` is served beneath `/api/v1`; controllers declare only the rest of the path.

## Success responses
The resource itself, with no envelope. Lists are paged:

```json
{ "items": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }
```

Query with `page` (from 0), `size` (default 20, maximum 50) and `sort`. Return `PageResponse.from(page, mapper::toDto)`, never a JPA entity or Spring `Page`. Endpoints must restrict which properties can be sorted on.

## Errors
Problem Details (RFC 9457), `Content-Type: application/problem+json`:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "The request is not valid.",
  "instance": "/api/v1/example",
  "code": "VALIDATION_FAILED",
  "traceId": "0b6f6c1e-4f0a-4a6b-9d0e-2f6f1f0a9c11",
  "errors": [{ "field": "name", "message": "must not be blank" }]
}
```

- Clients branch on `code`, not on `title` or `detail`.
- `errors` appears only on validation failures.
- `traceId` matches the `X-Request-Id` response header and the server log.
- Throw `ApiException(status, code, message)` for expected failures. Its message reaches the client, so keep it free of internal or personal data.
- Unexpected failures return `INTERNAL_ERROR` without details.

## Access
Everything is denied unless explicitly permitted. Only health (and API docs where enabled) is open until authentication arrives in Phase 2.
