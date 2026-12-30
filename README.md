# KasiConnect

Business discovery and marketplace platform for South African informal traders, township and home-based businesses and small enterprises.

| Folder | Contents |
|---|---|
| `backend/` | Spring Boot API (modular monolith) |
| `mobile/` | Flutter app for Android and iOS |
| `admin/` | Admin portal (React and TypeScript) |
| `docs/` | Specification and phase tasks |

## Prerequisites
- JDK 25, with `JAVA_HOME` pointing to it
- Docker with Compose, running
- Flutter 3.50.4
- Node.js 24, for the admin portal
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

The API address defaults to `http://10.0.2.2:8081/api/v1` (the host machine, seen from the Android emulator). Override it with `--dart-define=API_BASE_URL=...`; a real phone needs your computer's network address. Release builds require an `https` address.

Minimum OS versions: **Android 7.0 (API 24)** and **iOS 15.0**.

For Android internal testing on Google Play, follow the [Android testing release guide](docs/android-testing.md).

## Sign in during development
No SMS is sent. Codes are written to `backend/target/dev-sms-outbox.txt`:

```powershell
Get-Content backend\target\dev-sms-outbox.txt -Tail 1
```

## Demo data
Made-up businesses, for local development only:

```powershell
Get-Content scripts\demo-data.sql -Raw | docker compose exec -T db psql -U kasiconnect -d kasiconnect
```

## Run the admin portal
Set `ADMIN_PHONE` in `.env`, restart the backend, then:

```powershell
cd admin
npm install
npm run dev
```

Open <http://localhost:5174> and sign in with that number. The first sign-in asks you to add a key to an authenticator app. In production, serve `admin/dist` and `/api` from the same origin over HTTPS.

## Test
```powershell
cd backend
.\mvnw.cmd verify        # needs Docker

cd ..\mobile
flutter analyze
flutter test

cd ..\admin
npm run build
npm test
```

## Configuration
| Profile | Database settings | API docs |
|---|---|---|
| `dev` | `.env`, with local defaults | On |
| `test` | Testcontainers | On |
| `staging` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | On and public; restrict network access |
| `prod` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Off |

Always set `SPRING_PROFILES_ACTIVE` in a deployment. Secrets come from environment variables and are never committed; see `.env.example` for the full list. Staging and production refuse to start without a secret, an SMS provider and photo storage. Do not let a proxy or server log query strings, which can contain a searcher's location.

See [API conventions](docs/api-conventions.md) and [MVP decisions](docs/decisions.md).
