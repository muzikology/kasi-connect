# API conventions

## Paths
Every `@RestController` under `za.co.kasiconnect` is served beneath `/api/v1`; controllers declare only the rest of the path.

## Success responses
The resource itself, with no envelope. Lists are paged:

```json
{ "items": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }
```

Query with `page` (from 0), `size` (default 20, maximum 50) and `sort`. Return `PageResponse.from(page, mapper::toDto)`, never a JPA entity or Spring `Page`. Endpoints must restrict which properties can be sorted on.

Location lookup is an explicit `POST /geocoding/search` with a JSON `query` body (3–120 characters). It is proxied and cached server-side; do not put address searches in query strings or logs. The public Nominatim endpoint is pilot-only: comply with its identifying User-Agent, attribution, caching and one-request-per-second application limit, do not implement autocomplete, and do not send private/confidential home addresses. Keep one backend replica while using the public service and move to a provider with an appropriate service agreement as usage grows.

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
Everything is denied unless explicitly permitted (`SecurityConfig`). Send `Authorization: Bearer <accessToken>`.

| Paths under `/api/v1` | Who |
|---|---|
| `/auth/**`, `/categories`, `/areas`, `/legal`, `/search/**`, `GET /businesses/{id}`, `/photos/{id}`, `POST /geocoding/search`, `POST /businesses/{id}/reports` | Anyone |
| `/me/**`, `/my/**` | Signed in |
| `/agent/**` | Agents |
| `/admin/**` | Admins who have passed the second factor |

Unpublished photos are only returned to the owner, assisting agent or an admin. The full list of endpoints is in Swagger UI outside production.
