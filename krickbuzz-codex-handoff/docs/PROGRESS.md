# Krickbuzz Live — Progress

Update this file at the end of every approved task/phase.

## Current status

- [x] Initial frontend project created (React + JavaScript + Vite + Tailwind CSS 4; verify actual working tree).
- [x] Initial backend project created (Java 21 + Spring Boot 4.2.1; verify actual working tree).
- [x] Repository audit completed.
- [x] API and architecture decisions approved.
- [x] Backend foundation.
- [x] Cricket engine and simulator (21 tests passed on local MySQL; cadence and restart checked).
- [x] WebSocket replay/live delivery.
- [x] Predictions and leaderboard.
- [ ] Chat.
- [ ] AI capabilities.
- [ ] Frontend integration.
- [ ] Testing and deployment.

## Current phase

Phase 5 predictions and leaderboard complete; awaiting review before Phase 6.

## Last completed task

Phase 5 prediction submission, settlement, and leaderboard.

## Phase 5 implementation

Added Flyway V4 `predictions` with a database unique constraint, a JPA entity/repository, validated request and response DTOs, authenticated prediction POST, and public leaderboard GET. Submission locks the same match-state row as simulation and rejects a target after its first persisted ball. Exact, adjacent, and distant buckets award 10, 3, and 0 points after six legal balls or an innings ending mid-over. Unplayed future overs become `VOID`. An after-commit match event queues settlement off the simulation thread, and a periodic scan retries unscored predictions after missed events or restart. The leaderboard totals all preserved cycles, using public prediction and auth services for outcomes and names. Folder layout follows the accepted feature-local JPA convention; short method comments were added. See `docs/PHASE5_PLAN.md`.

`spring.jpa.hibernate.ddl-auto=validate` now checks entity mappings against Flyway-managed tables at startup. `./mvnw.cmd -q test` passed 33 tests across 13 suites with zero failures or errors against local MySQL after this change. New tests cover all bucket combinations, authenticated and invalid submissions, first-ball locking, a concurrent duplicate race, async and idempotent settlement, completed and unplayed overs, leaderboard totals and tie order. The Phase 5 integration suite uses `krickbuzz_phase5_test` and does not clear that schema on normal runs. The settlement worker is single-instance and eventual; a ten-second periodic scan recovers missed in-memory hints. No Phase 6 code was started.

## Match layering refactor

Initially extracted all match SQL and delivery/cycle/player row mapping from `MatchService` into a package-private `MatchRepository`. That intermediate JDBC implementation was subsequently replaced by the JPA refactor below. The controller remains an HTTP adapter, while the service keeps scoring, cycle and innings decisions, transaction ownership, response assembly and after-commit event publication. Existing endpoints, WebSocket service methods, and schema are unchanged.

## JPA and package layout refactor

At the owner's request, match persistence now uses six JPA entity classes, six Spring Data repository interfaces, and a JPA-backed repository coordinator. Composite keys match the existing Flyway schema; the match-state row still uses pessimistic locking, and delivery timestamps still come from MySQL. Match output mapping lives in `match/dto`; the WebSocket and REST payload fields are unchanged. Auth's entity and repository moved to their own packages and its request/response records are separate DTO files. Existing auth, match, AI, and common classes were organized into feature-local controller, service, domain, provider, configuration, exception, and WebSocket packages as applicable. Short purpose comments were added to methods across these modules. No migration or dependency change was needed; Phase 5 has not started.

The final `./mvnw.cmd -q test` run passed 27 tests across nine suites with zero failures or errors against local MySQL. It includes the 50-client WebSocket integration test (204 ms from commit call to final client in that run). `git diff --check` passed. The test suite retains a few direct JDBC queries as independent assertions over persisted rows; application match persistence uses JPA.

A subsequent focused `./mvnw.cmd -q '-Dtest=MatchIntegrationTest' test` run passed all three match integration tests after adding an assertion that a completed cycle's timestamp is close to the current time.

## Phase 4 implementation

Added public read-only `/ws?matchId={id}&since={seq}` with HTTP handshake validation, ordered MySQL replay, one bounded wakeup and serialized worker per client, slow-client disconnect, ping/pong liveness, and Micrometer connection/failure/latency meters. A client commit racing replay is covered by a unit test; real WebSocket tests cover invalid handshakes, read-only close, reconnect replay, and delivery to 50 concurrent clients. `./mvnw.cmd -q test` passed 27 tests across nine suites with zero failures or errors against local MySQL. That full run measured 107 ms from the commit call to delivery at the final client, below the one-second local target. A subsequent focused three-test run after a handshake null-parameter guard passed and measured 125 ms. These local measurements are not a scale guarantee. Frontend reconnect backoff is specified in `docs/CONTRACT.md` for Phase 8. No Phase 5 code was started.

## Phase 3 implementation

The project owner approved `docs/PHASE3_PLAN.md`. Flyway V2, pure scoring and innings rules, a transactional `demo` match service, a two-second scheduler, match/ball/cycle/summary REST reads and unit/integration tests were added. The first cycle is T20, then ODI, alternating after completed cycles; sequence numbers and old cycles remain in MySQL. Every cycle has 22 placeholder players and stored batting, bowling and fielding totals. The service publishes `BallCommitted` only after the transaction commits. WebSocket delivery remains Phase 4.

`mvn.cmd -o -q -Daether.syncContext.named.factory=rwlock-local -Dtest=ScoringTest,InningsRulesTest test` passed in the sandbox: 7 tests, zero failures. The project owner later ran the full suite against local MySQL and reported 21 tests passed after resetting the local project schemas. The integration test uses a separate `krickbuzz_phase3_test` schema and does not clear it on normal runs. A direct local run of the backend validated all three Flyway migrations and measured 23 consecutive persisted delivery intervals: minimum, maximum and average were all 2.0 seconds, with zero intervals above 3 seconds. The run used the default two-second scheduler on one local Spring Boot instance. After stopping and restarting that instance, REST history returned new sequence 30 after the prior sample ended at 29, still in cycle 1. The temporary backend was stopped after verification.

The owner then reported that the auth integration and context-load tests failed at Flyway validation: V2 had been applied with checksum `-623325491`, but subsequent edits changed that file. V2 has been restored to the exact applied checksum, verified with Flyway's line-normalized CRC32 algorithm. The later `fielder_id`, innings target/delivery count and delivery-index constraints now live in V3. A V2 checksum mismatch alone did not require Flyway repair or a database reset.

The next local run revealed a different Flyway failure: V3 was recorded as failed (`installed_rank=3`, `version=3`, `success=0`). MySQL can retain earlier DDL statements from a failed migration. V3 was made resumable: it checks for each new column/constraint before adding it and backfills counts and indexes. The owner chose to reset both local project schemas, which removed failed migration history and demo data.

Fresh runs initially still failed V3, causing context, auth and match integration tests to fail before their assertions. Static review found `row_number` used as an unquoted alias in V3; it is reserved in MySQL 8. The alias is now `delivery_ordinal`. The owner reported that all three match integration tests passed after resetting `krickbuzz_phase3_test`, then all 21 tests passed after resetting the main `krickbuzz` schema. The `match.simulator.enabled=false` test override only pauses scheduled simulation and was not the cause of the Flyway failures.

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
