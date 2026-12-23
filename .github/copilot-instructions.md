# KasiConnect: Copilot standing instructions

KasiConnect is a South African business discovery and marketplace platform for informal traders, township and home-based businesses and small enterprises. It pilots in Gauteng.

Read `docs/spec.md` before planning. Work only on the phase task you are given (`docs/phase-N.md`). Do not build later-phase features.

## Stack
- Backend: Java 25 LTS, Spring Boot 4.2.x (latest stable patch), Maven, Spring MVC, Security, Data JPA, Bean Validation, Flyway, PostgreSQL with PostGIS, springdoc OpenAPI, Actuator
- Tests: JUnit 6 (managed by Spring Boot), Mockito, Testcontainers
- Mobile: Flutter, Riverpod, GoRouter, Dio
- Admin: React and TypeScript

## Architecture
- Modular monolith organised by business domain. No microservices.
- Controller, service, repository, entity, DTO and mapper layers. Never expose JPA entities.
- Centralised error handling and one consistent API response format.
- External providers (SMS, maps, storage, push) sit behind interfaces.
- Let Spring Boot manage dependency versions. Document any override.
- Flutter is feature-first with a repository layer.

## Rules
1. Inspect the repository first and reuse what exists.
2. Propose a plan and wait for approval before writing code.
3. Build one module at a time. Compile and test before moving on.
4. Do not overwrite working code without understanding it.
5. No placeholder business logic, unfinished methods or hardcoded credentials in production code. Never present a mock as production-ready.
6. Do not add technologies without stating why.
7. Schema changes go through Flyway only.
8. Never log OTPs, tokens or unnecessary personal information.
9. Report files changed, test results and anything left undone. Update the docs.
