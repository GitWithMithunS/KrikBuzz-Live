# Krickbuzz Live — Progress

Update this file at the end of every approved task/phase.

## Profile settings and wicket push

Added Profile → Settings with saved switches for background wicket push, in-app wicket notices and the draggable Ask companion. The frontend service worker displays wicket notifications when the page is backgrounded or closed and returns the fan to the match centre on tap. A manifest and icon support installation. The old in-page browser notification path was removed to avoid duplicate notices. The live scorecard also marks the two active batters and current bowler with small green dots.

Backend Flyway V8 stores account-owned push subscriptions and a match delivery cursor. The new push module exposes a public VAPID configuration read and authenticated subscribe/remove operations, validates trusted browser push hosts, and encrypts notifications using Web Push. A background worker scans committed balls after match events and periodically after restart; it never delays simulation or WebSocket publication. No VAPID keys are stored in the repository. Push remains unavailable until the operator supplies the three `PUSH_VAPID_*` values. End-to-end delivery to a real browser push service still needs deployment validation.

Verification: `./mvnw.cmd -q test` passed 59 backend tests across 21 suites against local MySQL, including the new subscription security, cursor, VAPID encryption and wicket scan tests. `npm test` passed 18 frontend tests; `npm run lint`, `npm run build`, and `git diff --check` passed. A real push service/browser delivery was not exercised because no operator VAPID keys are configured in this run.

## Interactive companion and wicket alerts

The cricket-ball companion now remains visible on every match-centre tab. It blinks, waves on tap, looks curious while a question is focused, thinks during an Ask request, reacts to success or error, and celebrates a new wicket. It still moves by pointer or arrow keys and honours reduced-motion settings. Tapping it from another tab opens and focuses Ask the Match.

Fresh committed wicket balls now produce a dismissible in-app alert; initial history does not. The alert can be muted locally, and an explicit button requests optional browser notification permission for alerts while the page is open. No backend, API, service worker or push implementation changed. Frontend tests passed 13/13, lint passed, and the production build passed. The 390px mobile app showed the alert controls and floating mascot. A real wicket, touch hardware, a live AI response and device notification permission were not exercised in this UI check.

## Ask the Match companion

Added an original cricket-ball mascot to the Ask panel. It can be dragged with touch or mouse, moved with arrow keys, and tapped to focus the question field. Its position is saved locally and clamped to the visible window. It animates while an answer is pending and briefly celebrates or reacts to an error when the request completes; the answer remains in the existing accessible answer box. Reduced-motion preferences disable its animations. No backend or API behavior changed. Frontend tests passed 10/10, lint passed, and the production build passed. The running app was inspected at 390px mobile and 1280px desktop widths; the mascot stayed within the viewport, a pointer drag moved it, and tapping it brought the Ask field into view. Touch hardware and a live AI response were not exercised in that inspection.

## Bounded fan chat

The fan chat message list has a fixed desktop height and a smaller mobile height, with its own vertical scrollbar. The input remains below the list. New messages scroll into view while the fan is near the bottom; scrolling up to read older messages pauses that behavior. The rendered panel was checked at desktop and 390px mobile widths. Frontend tests passed 10/10, lint and production build passed.

## Header profile layout

The signed-in profile is now an aligned header control with a full-name dropdown, account role and Sign out. The header stays visible while scrolling. On narrow screens, the control shows the avatar and chevron while the full name remains in the dropdown. The menu closes on an outside click or Escape. The revised signed-in desktop layout was inspected in the running Chrome app. Frontend tests passed 10/10; lint and production build passed.

## Dismissal detail and scorecard alignment

Live and archived batting rows now describe each dismissal from its stored wicket delivery and cycle roster, naming the bowler and fielder when recorded. The scorecard response adds nullable `dismissal:{kind,bowler,fielder}` to each player. The current simulator produces bowled and caught wickets; missing participants are never guessed. Numeric table headers and values now share right alignment, including archived batting and bowling tables. `MatchIntegrationTest` and `MatchViewsTest` passed 6/6; frontend tests passed 10/10, lint and build passed. The running app was checked for named live and archived dismissals and matching computed column alignment.

## Scorecard and mobile layout update

The account menu now sits in the header profile, with Sign out inside it. Live and completed scorecards show backend-calculated batting average (runs per dismissal), bowling average (runs conceded per credited wicket), and innings current run rate (runs per six legal balls). The ball feed shows the cumulative innings run rate at each displayed over snapshot. Undefined averages display as `—`. Completed match history separates batting, bowling and fielding statistics. Mobile tabs fit without page-wide horizontal scrolling; the archive list has its own bounded scroll area so a selected summary is reachable. Match view tests passed 6/6; frontend tests passed 9/9, lint and production build passed. Mobile widths were inspected in the running app.

## Email verification diagnosis

Signup mail delivery now checks the effective `spring.mail.host`, so the configured Brevo default works without an explicit `SMTP_HOST` in the IntelliJ run configuration. Verification failures log only a reason category, never the token. The reported rejected link was from an earlier signup request: a second request had replaced its single-use token, and the newest link verified successfully. `AuthIntegrationTest` passed all five tests after a clean Maven rebuild. A live SMTP delivery and link click were confirmed by the project owner.

## Phase 9 quality and deployment preparation (in progress)

The full backend suite passed on local MySQL: 50 tests, zero failures, errors or skips (16 current-run Surefire reports; an older opt-in live AI report is excluded). The existing 50-client WebSocket integration test delivered a committed ball to every client and measured 134 ms from the simulation call to the last client in this local run; it also verified ordered reconnect replay. Frontend `npm test` passed nine tests, `npm run lint` passed, and `npm run build` passed. The backend packaged successfully with `./mvnw.cmd -q '-Dmaven.test.skip=true' package`. In a separate process restart check using `krickbuzz_phase9_test`, the temporary backend was stopped and started on port 18080. The sequence observed before shutdown was 8; after restart, REST returned balls beginning at 9 and a new WebSocket client replayed `seq=9`, `type=ball`. Both temporary processes were stopped after the check. AI commentary was disabled and no provider calls were made.

Added multi-stage backend and frontend Dockerfiles, an Nginx SPA and `/api`/`/ws` proxy configuration, a local MySQL/backend/frontend Compose stack, an ignored environment example, a Vercel SPA rewrite, a runnable root README, and `docs/DEPLOYMENT.md`. `docker compose config --quiet` passed with temporary test values, and `frontend/vercel.json` parsed as JSON. Docker Desktop's daemon was unavailable, so image builds and Compose startup are unverified. Vercel is the preferred frontend host; the owner is deciding whether the continuously running backend should use an always-on host or Vercel's beta container runtime, which scales idle instances down. Hosted MySQL and SMTP must also be supplied for a public demo. No deployment was attempted. The temporary 10-second simulator cadence and disabled AI commentary remain unchanged while AI rate limits are resolved.

## Deferred AI issues for the next development session

The owner will commit the current working tree before further development. Keep these issues visible and address them after that commit:

- A live Ask request returned HTTP 429 from both providers even with AI commentary disabled: Gemini `RESOURCE_EXHAUSTED` and Groq `rate_limit_exceeded`. The application cannot restore natural Ask answers or general chat moderation until provider capacity is available. Check each account's actual request, token and daily usage before changing routing or model settings. The local 30-second circuit cooldown does not reset provider quotas.
- Continuous per-ball AI commentary exceeds the reported limits of 30 Gemini requests/minute and 10 Groq requests/minute, and may also exhaust daily quotas. Preserve the documented demo ball cadence while planning a configurable background AI request budget, with deterministic commentary for balls beyond that budget and capacity reserved for Ask and moderation. Do not assume slowing balls to five seconds fixes this: it still produces 12 balls/minute, and AI commentary was disabled during the reproduced 429s.
- An earlier Groq Ask tool request returned HTTP 400 (`BadRequestException`) before the 429s. Its provider error code and tool-call cause are still unverified. Re-run the opt-in live match-tool smoke test only after quota is available; use safe status/code logs, not API keys or response bodies, for diagnosis.
- Ask answers currently pass through model prose without mechanical fact verification, as requested by the owner. Evaluate live grounding, off-topic refusal, and prediction wording before claiming reliability. Chat must continue to reject uncertain messages with HTTP 503 during provider outages; the exact harmless-greeting fallback is intentionally narrow.
- The prior backend audit found incomplete catch-all HTTP exception handling and missing diagnostics in some WebSocket and mail failure paths. Complete that logging/exception review as a separate bounded task.
- **Before submitting to the portal:** Review the current temporary `MATCH_SIMULATOR_PERIOD_MS` default of 10,000 ms against the documented requirement of at least one ball every three seconds. Put an AI commentary request budget in place before restoring a compliant cadence and enabling commentary; verify the actual startup configuration and provider usage so accidentally enabling commentary cannot drain request or token quotas. If the budget is not ready, keep commentary disabled and document that limitation rather than silently claiming the AI commentary requirement is met. Update the contract and run a cadence check for the final chosen setup.

Current local configuration has `AI_COMMENTARY_ENABLED=false`, a 10-second simulator default and a 10-second commentary scan default. These are temporary quota-protection settings; Phase 9 preparation did not change them. The owner committed the earlier work before Phase 9 began.

## AI outage investigation

The owner reproduced Ask the Match's database fallback and chat moderation 503 with AI commentary disabled. The old log showed Gemini failures only as `RuntimeException`, a Groq `BadRequestException` on one Ask request, and later Groq `RateLimitException` failures. `hi` was accepted, `hi idiot` was rejected, and `hey guys` received moderation-unavailable. Provider exceptions now classify nested SDK HTTP statuses and safe error codes, and router logs include purpose and exception class chain without logging prompts or secrets. Immediate retries on 429 were removed, and circuit failures now count once per provider request. A fresh operator-run Ask request confirmed both providers returned HTTP 429: Gemini `RESOURCE_EXHAUSTED`, Groq `rate_limit_exceeded`. This confirms current provider rate/quota limits are the immediate reason for Ask fallback and chat 503. The exact reason for the earlier Groq HTTP 400 remains unknown. The exact safe-greeting fallback now includes `hi` and `hey guys`; uncertain messages still fail with 503. The opt-in live smoke test reports the same safe diagnostics. Provider account quotas and reset times must be checked in the provider dashboards; tests without keys cannot determine them. `mvnw.cmd -q test` passed: 50 tests, zero failures or errors.

## Ask the Match tool-calling revision

The owner approved request-scoped Spring AI match tools in place of the phrase-matching and fact-placeholder answer path. `AskService` now validates the route match and optional explicit cycle, then lets Gemini or Groq choose read-only `MatchQuestionTools` methods. The tools expose current or historical innings, completed-cycle lookup, player totals and recent deliveries from `MatchService`; no arbitrary SQL or write tools are available. The model's final answer is returned without JSON parsing or prose substitution. Provider outages still return a labeled recorded score or result. Spring AI tool calls are capped at six total and two per tool. The earlier `AskFactCatalog`, `AskGuardrails` and structured-output router path were removed. Mocked tests include a full Spring AI tool-call round trip; the opt-in live test now checks one real tool round trip per provider. `mvnw.cmd -q test` passed against local MySQL. Live model behavior and grounding still require an operator-run evaluation with application keys; direct model prose is not mechanically verified against tool results.

## Match-centre fixes after frontend integration

Reworked Ask the Match after owner review. `AskService` now selects the cycle and blocks explicit code requests; `AskFactCatalog` exposes canonical stored statements; `AskGuardrails` validates a structured AI answer and substitutes approved fact references. Gemini invalid output now falls through to Groq before the recorded-snapshot fallback. The model composes the answer and labels it as fact, analysis, prediction, partial or out of scope. A small topic check is used only for outage fallback. The hand-written score/player answer branches and winner forecast were removed. Mocked-provider tests cover invalid statistics, unknown references, provider fallback, code refusal and historical-cycle selection. The full backend suite passed, followed by focused AI and integration tests after the final fallback adjustment.

Ask the Match now reads a fresh selected-cycle snapshot for every question, including current innings, leading player figures and up to 12 recent deliveries. Exact scores and player totals remain backend-derived. The model can append a short natural insight rather than only echoing a database sentence; output with new digits or unsupported topics is discarded. Open match-analysis questions receive context, live forecasts are explicitly tentative, and match-related questions about missing data receive a partial answer. Coding and unrelated requests remain out of scope. The frontend now explains this behavior in the Ask panel. Focused AI boundary and integration tests cover the new paths. The full backend Maven test command, frontend lint, build and nine frontend tests passed after this change.

Added a live scorecard on the match tab, above the ball-by-ball feed. `GET /api/matches/{id}/cycles/{cycle}/scorecard` returns the current stored innings and player totals, including an unfinished cycle; the original completed-only summary endpoint remains in place. The browser refreshes the scorecard on new balls and every five seconds, and fans can switch between innings. Batting rows include runs, balls, boundaries and strike rate; bowling rows include overs, runs, wickets and economy. The match integration test verifies the scorecard agrees with persisted player totals. No database schema changes were needed for this view.

Improved the commentary system prompt to request varied live-cricket narration, with recorded runs/extras/wickets remaining authoritative. Provider outages and invalid model output now use varied outcome-based templates instead of raw delivery fields. Existing stored raw template rows are displayed as outcome-based lines by the frontend without changing the database. The live feed groups deliveries by cycle, innings and over and shows runs, wickets and score snapshots for each shown over. Gemini and Groq each passed the opt-in moderation smoke check in the JUnit environment; the backend now logs safe provider-presence and failure categories to diagnose application-run 503 responses without exposing keys or chat text. During a provider outage, a small exact set of harmless chat greetings and reactions is allowed by deterministic checks; uncertain messages still receive 503.

FAN signup now creates a pending registration via Flyway V7 and sends a single-use 30-minute verification link through optional environment-configured SMTP. The account and JWT are created only after the link is confirmed. Signup returns HTTP 202; verification returns the normal auth response. SMTP is not yet configured in the shared shell, so a real inbox delivery was not exercised. Tests use a mocked sender. Frontend lint, tests and build pass; the backend full suite passed after these changes. Existing prior work and match data were preserved.

## Current status

- [x] Initial frontend project created (React + JavaScript + Vite + Tailwind CSS 4; verify actual working tree).
- [x] Initial backend project created (Java 21 + Spring Boot 4.2.1; verify actual working tree).
- [x] Repository audit completed.
- [x] API and architecture decisions approved.
- [x] Backend foundation.
- [x] Cricket engine and simulator (21 tests passed on local MySQL; cadence and restart checked).
- [x] WebSocket replay/live delivery.
- [x] Predictions and leaderboard.
- [x] Chat.
- [x] AI capabilities.
- [x] Frontend integration (implemented and locally verified; awaiting owner review).
- [ ] Testing and deployment.

## Current phase

Phase 9 quality and deployment preparation is in progress. Local builds, tests, WebSocket scale/replay, and restart checks passed. Container runtime and public deployment still need validation after backend hosting and hosted MySQL are selected.

## Last completed task

Phase 9 local quality checks and deployment packaging; see the section at the top of this file.

## Phase 8 implementation

Replaced the starter page with a responsive dark match centre. Feature panels cover signup/login, the backend's live score and ball feed, asynchronous commentary, future-over predictions, server-ranked leaderboard, moderated fan chat, grounded Ask the Match, and completed-cycle player summaries. The ADMIN control calls the documented simulation endpoint, which was added to the existing match controller with the existing ADMIN security rule. API URLs can use `VITE_API_BASE_URL`; the default Vite proxy serves `/api` and `/ws`. Tokens stay in tab-scoped session storage. React renders chat and AI text as text, without HTML insertion.

`useReplayStream` seeds balls and commentary from REST, replays chat through its socket, reconnects with the last applied sequence, discards duplicates, and caps displayed events. The backend accepts both standard local Vite origins by default; setting `FRONTEND_ORIGIN` still restricts a deployed instance to the configured origin. A missing match card no longer crashes the prediction panel when the backend is starting. See `docs/PHASE8_PLAN.md` and `frontend/README.md`.

`npm run lint`, `npm run test` (6 tests), and `npm run build` passed. `./mvnw.cmd -q test` passed 44 backend tests across 16 suites with no failures or errors. Browser verification at mobile and desktop widths showed the public match page; local Vite proxy served health and match REST reads and all three WebSocket handshakes. A separate `krickbuzz_phase8_test` MySQL schema was used for signed-in browser checks: signup, future-over prediction, grounded score answer, accepted moderated chat, session restoration and chat replay after reload, and leaderboard settlement all worked. The main `krickbuzz` database was not used for these writes. Temporary backend and Vite servers were stopped after verification.

Limits: the initial ball-history REST request is not paginated and can grow across many preserved cycles. The browser check did not exercise a completed-cycle summary or an ADMIN account; the backend has integration coverage for summary persistence and ADMIN simulation. Reconnect cursor and duplicate helpers have focused tests, but browser network-disconnect behavior was not manually exercised. The WebSocket deployment remains single-instance as documented earlier.

## Phase 7 implementation

Verified the original Phase 7 plan: it already required grounded answers and refusal of unsupported questions, but did not explicitly mention system-role messages, off-topic checks, prompt-injection handling or commentary output validation. Added these criteria and a bounded Phase 7 plan. Spring AI now receives separate capability-specific system instructions and user/data messages through a provider-independent request. Ask the Match selects current, explicitly numbered or latest completed cycles from MySQL, derives supported results, scores and player totals before a provider call, and refuses unrelated or unsupported questions. Model output is accepted only when it exactly matches the deterministic database answer. Commentary uses Flyway V6 jobs, a durable ball discovery cursor, four bounded asynchronous workers, deterministic provider-outage templates, completion-order REST/WebSocket replay, and one stored result per ball. Chat moderation applies definite local checks before asking a provider and remains fail closed. Gemini and Groq now configure the requested three-second connection and ten-second response timeouts; SDK retries are disabled so the shared router owns the one transient retry. `docs/AI_INTEGRATION.md` and `docs/CONTRACT.md` describe the endpoints and limits.

`./mvnw.cmd -q test` passed 42 tests across 16 suites with zero failures or errors on local MySQL. New tests verify Spring AI message roles, injected model output rejection, off-topic refusal, historical player and previous-match answers, commentary persistence, provider-outage templates and WebSocket replay. Existing integration tests disable background AI work even when developer keys are present; the Phase 7 integration suite uses a mocked router and its own `krickbuzz_phase7_test` schema. No real provider calls or API keys are needed. A live provider/network timeout test was not run. Commentary output checks are conservative heuristics; they cannot prove every possible natural-language claim. Both new streams remain single-instance and need slow-client send timeout/heartbeat hardening before deployment.

An opt-in `LiveAiProviderSmokeIT` checks Gemini and Groq independently through the production adapter builders. The owner corrected the saved IntelliJ application variable to `GEMINI_API_KEY` and added keys to a saved JUnit configuration. A live Maven run using the saved JUnit values (in process memory only) passed Groq; Gemini returned HTTP 404 with the former default `gemini-2.5-flash`. A second Gemini run and a subsequent two-provider live run with `GEMINI_MODEL=gemini-3.5-flash-lite` overridden passed (2/2). At the owner's request, the application and opt-in test defaults now use that passing model, so no IntelliJ model variable is needed. After the default change, `./mvnw.cmd -q '-Dtest=LiveAiProviderSmokeIT' test` passed 2/2 using the saved keys without a model override, and `./mvnw.cmd -q test` passed 42 tests across 16 suites with zero failures, errors or skips. The test never prints key values or model responses; `.idea/workspace.xml` is ignored by Git.

## Phase 6 implementation

Added Flyway V5 chat tables, feature-local JPA entities and repositories, validated authenticated chat POST, and a separate public read-only `/ws/chat` stream with MySQL-backed ordered replay. The existing AI service moderates before storage. A rejected message returns 422; uncertain moderation returns 503; the sixth accepted message in a rolling ten-second window returns 429. The per-user row lock serializes concurrent submissions, and a per-room row lock assigns committed message sequences. An after-commit event wakes socket readers; a two-second database poll recovers missed in-memory notifications. Chat messages are persisted only with `ACCEPTED` moderation state. The Phase 6 integration test uses a mocked AI service and the `krickbuzz_phase6_test` schema. Frontend safe rendering remains Phase 8 work. The chat socket is single-instance; a slow transport write can tie up that client's virtual worker, so its send timeout and heartbeat policy should be hardened before deployment.

`./mvnw.cmd -q test` passed 35 tests across 14 suites with zero failures or errors against local MySQL. The chat integration suite covers authentication, invalid input, missing match, 422 and 503 without persistence, accepted live delivery, and a concurrent eight-request rate-limit race. A subsequent targeted run also checks reconnect replay. No real AI provider keys are needed for these tests.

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
