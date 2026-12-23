# KasiConnect

Business discovery and marketplace platform for South African informal traders, township and home-based businesses and small enterprises.

| Folder | Contents |
|---|---|
| `backend/` | Spring Boot API (modular monolith) |
| `mobile/` | Flutter app for Android and iOS |
| `admin/` | Admin portal (not started) |
| `docs/` | Specification and phase tasks |

## Prerequisites
- JDK 25, with `JAVA_HOME` pointing to it
- Docker with Compose, running
- Flutter 3.50.4
- For Android: Android SDK with licences accepted (`flutter doctor --android-licenses`)

Maven is not needed; use the included wrapper.

## Run the backend
From the repository root:

1. Copy `.env.example` to `.env` and set `DB_PASSWORD` to any local password.
2. Start the database: `docker compose up -d --wait`
3. Start the API:

   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

   On macOS or Linux: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`

- Health: <http://localhost:8081/actuator/health>
- API docs: <http://localhost:8081/swagger-ui.html>

The database listens on `127.0.0.1:5433` and the API on `8081`, avoiding the usual PostgreSQL and web server ports. Change `DB_PORT` or `SERVER_PORT` in `.env` if needed. PostgreSQL sets the password only when the volume is first created.

## Run the mobile app
```powershell
cd mobile
flutter pub get
flutter run
```

The API address defaults to `http://10.0.2.2:8081/api/v1` (the host machine, seen from the Android emulator). Override it with `--dart-define=API_BASE_URL=...`. Release builds require an `https` address. Phase 1 screens make no API calls.

Minimum OS versions: **Android 7.0 (API 24)** and **iOS 15.0**.

## Test
```powershell
cd backend
.\mvnw.cmd verify        # needs Docker

cd ..\mobile
flutter analyze
flutter test
```

## Configuration
| Profile | Database settings | API docs |
|---|---|---|
| `dev` | `.env`, with local defaults | On |
| `test` | Testcontainers | On |
| `staging` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | On, with no authentication yet |
| `prod` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Off |

Always set `SPRING_PROFILES_ACTIVE` in a deployment. Secrets come from environment variables and are never committed.

See [docs/api-conventions.md](docs/api-conventions.md) for API rules.
