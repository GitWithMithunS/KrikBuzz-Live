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

The project uses the Spring Boot parent for its managed dependency versions. Springdoc is managed separately in `backend/pom.xml` because it is not covered by that parent.

Set a random `JWT_SECRET` of at least 32 bytes in the backend environment before starting the app. The backend does not provide a built-in JWT secret. Signup creates FAN accounts; see `docs/ADMIN_PROVISIONING.md` under this handoff directory for the manual ADMIN procedure. Flyway creates the user table on startup.

Git has not been initialized yet; the project owner plans to create the repository after a few phases.

## Configuration and secrets

Use environment variables or ignored local configuration files for database credentials, JWT secrets and AI provider keys. Never commit real secrets. Provide safe `.env.example` or documented placeholders only.

## Project workflow

Follow `AGENTS.md` and `docs/IMPLEMENTATION_PLAN.md`. Work one approved phase at a time. Update `docs/PROGRESS.md` and `docs/DECISIONS.md` after each phase.
