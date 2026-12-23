# Phase 1: Foundation

## Before coding
Inspect the workspace, report what exists and what is missing, propose a plan and wait for approval.

## Tasks
1. Set up a repository layout with `backend/`, `mobile/`, `admin/` (README only) and `docs/`.
2. Create the Spring Boot backend with Maven and the Maven wrapper.
3. Add Docker Compose for local PostgreSQL with PostGIS.
4. Configure Flyway with a first migration enabling `postgis` and `pg_trgm`.
5. Add dev, test, staging and production profiles. Secrets come from environment variables; provide `.env.example`.
6. Define the API conventions: `/api/v1` prefix, error format, validation errors, pagination.
7. Add Actuator health checks and OpenAPI (not publicly exposed in production).
8. Create the Flutter skeleton: folders, theme, GoRouter, Dio client, Riverpod, externalised strings, placeholder screens.
9. Add a GitHub Actions workflow that builds, analyses and tests both apps.

Placeholder screens are allowed in this phase only. No authentication or business features.

## Done when
- [x] A clean clone starts locally by following the README
- [x] Flyway runs on an empty database and both extensions exist
- [x] The health endpoint reports UP
- [x] Testcontainers tests verify the database setup and error format
- [x] `./mvnw verify`, `flutter analyze` and `flutter test` pass
- [ ] CI passes (not yet run: needs a GitHub remote)
- [x] No secrets are committed
