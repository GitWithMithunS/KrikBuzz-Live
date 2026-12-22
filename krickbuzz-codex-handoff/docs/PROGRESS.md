# Krickbuzz Live — Progress

Update this file at the end of every approved task/phase.

## Current status

- [x] Initial frontend project created (React + JavaScript + Vite + Tailwind CSS 4; verify actual working tree).
- [x] Initial backend project created (Java 21 + Spring Boot 4.2.1; verify actual working tree).
- [x] Repository audit completed.
- [x] API and architecture decisions approved.
- [x] Backend foundation.
- [ ] Cricket engine and simulator.
- [ ] WebSocket replay/live delivery.
- [ ] Predictions and leaderboard.
- [ ] Chat.
- [ ] AI capabilities.
- [ ] Frontend integration.
- [ ] Testing and deployment.

## Current phase

Phase 2 — Backend foundation completed; awaiting phase-gate review.

## Last completed task

Backend foundation: user migration, health, auth and JWT security.

## Known items to verify
- Complete the match, prediction, chat and realtime modules in their approved phases.
- Verify runtime startup with the operator-supplied `JWT_SECRET`; the automated suite uses a test-only value.

## Phase 2 report

The approved Phase 1 contract now includes completed-cycle player summaries and historical match questions. Phase 2 added Flyway V1 users schema, FAN signup/login with BCrypt, HS256 bearer JWTs, backend FAN/ADMIN route rules, exact health response, CORS, common errors and public OpenAPI. ADMIN creation remains a manual MySQL operation documented in `docs/ADMIN_PROVISIONING.md`. `JWT_SECRET` must be supplied at runtime; tests use a test-only value. `./mvnw.cmd -q test` passed all 11 tests against local MySQL. A `spring-boot:run` check started Tomcat on port 8080 with a test-only JWT secret and was then stopped. Match, prediction, chat, WebSocket and player-summary features remain unimplemented.

## Phase 1 draft

`docs/CONTRACT.md` records the approved module boundaries, T20/ODI lifecycle, database constraints, REST/WebSocket contracts, auth, predictions, chat, AI integration and completed-cycle player summaries. The project owner approved preserving `demo` cycles and manually inserting the first ADMIN in MySQL.

## Latest task report

Phase 0 cleanup approved. Maven group/package aligned to `com.krickbuzz`, Springdoc 3.3.0 managed centrally, Vite development proxies configured, and a root `.gitignore` added. Git initialization is deferred by the project owner. `npm run lint` and `npm run build` passed. `./mvnw.cmd test` could not start: the wrapper first attempted to write outside the workspace; with `MAVEN_USER_HOME` redirected to the temporary directory, it could not resolve `repo.maven.apache.org`. Backend build and tests remain unverified.

## AI integration task

The AI provider layer, fallback router, asynchronous commentary service, grounded-answer interface, moderation service, and fake-provider tests have been added. Match persistence, a database statistics source, chat publication, and HTTP endpoints do not exist yet, so the three AI capabilities are not wired end to end. In particular, duplicate commentary prevention and moderation-before-publication must be implemented at those future service boundaries. Provider-level connection timeout remains unverified; the configured response timeout is ten seconds. Maven compiled the new source and all six AI tests passed. The full test run had one error in the pre-existing context-load test because no datasource is configured.

## Startup configuration fix

The backend now defaults to `db-local`; the temporary `nodb` profile has been removed. The ignored local properties file contains the project owner's MySQL connection settings and requests creation of `krickbuzz` if absent. The separate `db` profile reads `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for other environments. `./mvnw.cmd -q test` passed all seven tests against local MySQL. A separate `./mvnw.cmd -q spring-boot:run` check connected to MySQL 8.0.46, reported `krickbuzz` as the active schema, and started Tomcat on port 8080; the verification process was then stopped.
