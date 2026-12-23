# Krickbuzz Live

A mobile-first real-time cricket match centre with live scores, ball-by-ball feed, predictions, leaderboard, fan chat and AI features.

## Repository structure

- `frontend/` — React, JavaScript, Vite and Tailwind CSS.
- `backend/` — Java 21 and Spring Boot modular monolith.
- `krickbuzz-codex-handoff/docs/` — Architecture, implementation plan, decisions and progress.
- `krickbuzz-codex-handoff/AGENTS.md` — Instructions for coding agents.

## Current development baseline

See `krickbuzz-codex-handoff/AGENTS.md` and `krickbuzz-codex-handoff/docs/DECISIONS.md`. Verify actual versions from `frontend/package.json` and `backend/pom.xml`.

## Local development

### Backend (Windows PowerShell)

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The default `db-local` profile connects to local MySQL. For another MySQL server, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in your environment and start with `-Dspring-boot.run.profiles=db`.

For the local MySQL settings supplied by the project owner, start MySQL on port 3306, then run `./mvnw.cmd spring-boot:run` from `backend/`. `application-db-local.properties` is ignored by Git and contains the local credentials. The JDBC URL creates the `krickbuzz` database if it does not exist and the MySQL account has permission. Do not copy that local file into a commit.

### Frontend

```powershell
cd frontend
npm install
npm run dev
```

Vite proxies `/api` and `/ws` to the backend on `localhost:8080` during local development.

The public read-only match stream is `ws://localhost:8080/ws?matchId=demo&since=0`. On reconnect, send the highest ball `seq` already applied; the server replays every later persisted ball before continuing live delivery. Invalid handshake parameters return 400, an unknown match returns 404, and client text writes close the socket. The server sends idle pings after 30 seconds and expects a pong within ten seconds. `MATCH_WEBSOCKET_BATCH_SIZE`, `MATCH_WEBSOCKET_SEND_TIMEOUT_MS`, `MATCH_WEBSOCKET_HEARTBEAT_MS`, and `MATCH_WEBSOCKET_PONG_TIMEOUT_MS` can override local defaults.

The project uses the Spring Boot parent for its managed dependency versions. Springdoc is managed separately in `backend/pom.xml` because it is not covered by that parent.

Set a random `JWT_SECRET` of at least 32 bytes in the backend environment before starting the app. The backend does not provide a built-in JWT secret. Signup creates FAN accounts; see `docs/ADMIN_PROVISIONING.md` under this handoff directory for the manual ADMIN procedure. Flyway creates the user table on startup.

The `demo` simulator is enabled by default and configured to attempt a delivery every two seconds. It starts an ODI cycle after T20 completion and continues alternating while preserving completed cycles. Set `MATCH_SIMULATOR_ENABLED=false` to pause it locally; `MATCH_SIMULATOR_PERIOD_MS` configures the cadence. Flyway V2 creates the match tables, V3 adds history details, and V4 creates predictions. JPA validates the Flyway schema at startup. Read the live state at `/api/matches`, all persisted balls at `/api/matches/demo/balls?since=0`, and completed cycles at `/api/matches/demo/cycles` and `/api/matches/demo/cycles/{cycle}/summary`.

Authenticated fans can submit `{ "innings": 1, "over": 2, "bucket": "6-10" }` to `POST /api/matches/demo/predictions` with a bearer token before that zero-based over begins. `GET /api/matches/demo/leaderboard` is public. A prediction locks on the over's first ball, scores after the over completes, and may briefly await asynchronous settlement. `prediction.reconcile.period-ms` defaults to 10000 milliseconds for recovery scans.

The backend suite passed 33 tests across 13 suites against local MySQL. Integration tests use separate `krickbuzz_phase3_test`, `krickbuzz_phase4_test`, and `krickbuzz_phase5_test` schemas and do not clear them on normal runs. Run `./mvnw.cmd test` from `backend/` after starting MySQL. A local check measured 23 consecutive persisted ball intervals of 2.0 seconds each; a restart continued the stored sequence from 29 to 30. The service stores its sequence and cycle state in MySQL.

## Configuration and secrets

Use environment variables or ignored local configuration files for database credentials, JWT secrets and AI provider keys. Never commit real secrets. Provide safe `.env.example` or documented placeholders only.

## Project workflow

Follow `AGENTS.md` and `docs/IMPLEMENTATION_PLAN.md`. Work one approved phase at a time. Update `docs/PROGRESS.md` and `docs/DECISIONS.md` after each phase.
