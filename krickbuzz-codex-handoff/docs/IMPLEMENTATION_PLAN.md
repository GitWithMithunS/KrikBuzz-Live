# Krickbuzz Live — Implementation Plan

This is the staged delivery plan. Complete one phase at a time. Each phase has an approval gate. Do not skip ahead.

## Product acceptance summary

Build a mobile-first live cricket match centre with:
- Live scoreboard and ball-by-ball feed.
- A continuously running simulator for match ID `demo`, at least one delivery every three seconds.
- T20 and ODI format support initially; Test is deferred by the project owner.
- Persisted, sequenced ball events.
- WebSocket fan-out and complete reconnect replay.
- Predictions for next-over run buckets and a scored leaderboard.
- Match-specific realtime chat, rate limiting and AI moderation.
- AI commentary for every delivery without blocking the live feed.
- Match Q&A grounded in stored data.
- Admin-only manual simulation trigger.
- Responsive accessible UI with loading, empty and error states.

## Phase 0 — Repository audit and handover baseline

**Goal:** Understand the actual working tree before changing it.

Tasks:
- Inspect root folder, `frontend/`, `backend/`, `pom.xml`, `package.json`, lockfiles, Vite config, Tailwind config/CSS, application properties and Git status.
- Verify the actual Spring Boot and Springdoc versions.
- Verify Maven Wrapper, Java 21, Node/npm and frontend build.
- Confirm whether Vite proxy routes `/api` and `/ws` to backend.
- Identify incomplete, duplicate, generated or unexpected files.
- Check `.gitignore` and ensure secrets/build artifacts are excluded.
- Confirm package/group naming `com.krickbuzz` and propose one consistent convention.
- Create/refresh README and this documentation only after reporting the audit.

Acceptance:
- Both projects build in their current state, or exact blockers are documented.
- No application feature code is added in this phase.
- User approves the architecture and any required baseline changes.

## Phase 1 — Requirements, contracts and architecture

**Goal:** Resolve high-impact ambiguity before feature implementation.

Tasks:
- Document domain modules and module ownership for the modular monolith.
- Design entity relationships and database constraints.
- Define API request/response DTOs, status codes and error format for every required endpoint.
- Define JWT claims, token expiry/refresh policy (if any), signup role assignment and secure ADMIN bootstrap.
- Define WebSocket authentication and authorization, message format, heartbeat, disconnect handling and replay/live handoff.
- Define delivery event schema, sequence scope, legal-ball semantics and over numbering.
- Define cricket simulator lifecycle for T20 and ODI; defer Test.
- Define prediction lock timing, over completion semantics, scoring and leaderboard tie-breaking.
- Define chat moderation timeout/failure behavior and rate-limit semantics.
- Define AI provider selection/configuration, timeouts, retry strategy, commentary persistence and fallback behavior.
- Define deployment assumptions and environment-variable names.
- Record decisions in `docs/DECISIONS.md`.

Critical questions to surface to the user:
1. What should happen when the demo simulator finishes a T20/ODI/Test match: create a new match lifecycle under the same `demo` ID, reset innings, or another documented loop strategy?
2. What precise Test-match model is in scope for the demo (two innings per team, follow-on, declaration, draw/tie rules), or should the simulator use a simplified but explicitly documented Test format?
3. How should the first ADMIN account be provisioned securely (environment-configured bootstrap account or another explicit method)?
4. Which AI provider/API key is available, and what should happen when the provider is unavailable? Never block live scoring.
5. What exact ball event fields and error response schema should be exposed where the assignment leaves them unspecified?

Acceptance:
- User approves the documented contract and the critical decisions.
- No substantial feature implementation begins before approval.

## Phase 2 — Backend foundation

**Goal:** A runnable backend with persistence, health endpoint, API docs and security foundation.

Tasks:
- Configure application profiles and environment-based MySQL settings.
- Add Flyway migrations and establish schema ownership.
- Implement exact `GET /api/health` contract.
- Configure Springdoc/OpenAPI and Swagger UI.
- Configure global exception handling and validation response format.
- Configure SLF4J logging; never log secrets.
- Implement signup/login, BCrypt password hashing, JWT issuance/validation.
- Enforce FAN and ADMIN roles server-side.
- Implement safe ADMIN bootstrap.
- Add CORS/security rules and WebSocket authentication foundation.
- Add integration tests.

Acceptance:
- Backend starts from a clean database using documented commands.
- Health endpoint returns the required payload.
- Signup/login contract works.
- Protected routes reject missing/invalid tokens.
- FAN cannot invoke ADMIN-only simulation.
- Swagger UI and OpenAPI JSON are reachable.
- Tests pass.

## Phase 3 — Cricket domain and simulator

**Goal:** A correct persisted cricket event engine.

Tasks:
- Model matches, innings and deliveries with explicit format and lifecycle.
- Implement scoring as a deterministic, independently testable domain component.
- Track batter runs, extras, total runs, wickets and legal deliveries separately.
- Handle wides, no-balls, byes/leg-byes and wicket legality correctly.
- Maintain overs using legal deliveries only.
- Generate realistic demo deliveries and monotonically increasing per-match sequence numbers.
- Persist before publishing any event.
- Start the `demo` simulator automatically and ensure at least one delivery every three seconds.
- Support T20 and ODI according to Phase 1 approved rules; defer Test.
- Implement match list and ball history endpoints.
- Preserve completed `demo` cycles and persist each cycle's result and per-player batting, bowling and fielding summaries derived from deliveries.
- Expose completed-cycle list and summary endpoints so earlier match data remains available after the next cycle begins.

Acceptance:
- Scoring unit tests cover normal, boundary, extra, wicket and over-transition cases.
- Persisted sequence is unique and increasing.
- Restart behavior is documented and does not silently corrupt sequence/state.
- Ball history endpoint returns all events after `since` in order.
- Simulator meets the required cadence.
- Completed-cycle player totals reconcile with persisted deliveries; historical summaries remain available across the next cycle and application restart.

## Phase 4 — Realtime WebSocket and replay

**Goal:** Reliable live fan-out and reconnect recovery.

Tasks:
- Implement `/ws?matchId={id}&since={seq}`.
- Authenticate/authorize connections as required by approved contract.
- Broadcast each persisted ball with `type: "ball"` and integer `seq`.
- Design race-free replay/live handoff: subscribe/buffer and establish a consistent replay boundary, then drain buffered events in order before live mode.
- Handle duplicate tolerance and reconnecting clients.
- Keep per-client queues bounded and define slow-consumer behavior.
- Add observability for connected clients, send failures and latency.
- Test multiple clients and 50 concurrent clients.

Acceptance:
- No missed events across replay/live transition in automated race tests.
- Events are ordered by sequence.
- 50-client test receives every ball.
- Measure and report end-to-end fan-out latency; target under one second.
- No claim of 100,000-fan scale without load-test evidence.

## Phase 5 — Predictions and leaderboard

**Goal:** Enforce prediction rules and produce correct scores.

Tasks:
- Implement allowed buckets exactly: `0-5`, `6-10`, `11+`.
- Allow one prediction per user per match/innings/over.
- Lock prediction submission when the target over starts.
- Score only after the over is complete.
- Award 10 for exact bucket, 3 for adjacent bucket, otherwise 0.
- Enforce uniqueness and transaction boundaries in the database/service.
- Publish or expose updated leaderboard.
- Define deterministic tie-breaking.

Acceptance:
- Tests cover early/late submissions, duplicate predictions, over completion, all score combinations and concurrent submissions.
- Leaderboard totals match persisted prediction outcomes.

## Phase 6 — Fan chat

**Goal:** Safe, persistent, realtime match chat.

Tasks:
- Implement authenticated match-specific chat.
- Enforce five messages per user per rolling ten-second window (or the exact approved window algorithm).
- Validate message size and input.
- Call AI moderation before storing or broadcasting.
- Return HTTP 422 for blocked abuse.
- Persist accepted messages and broadcast them.
- Add safe rendering and rate-limit/moderation tests.

Acceptance:
- Unauthorized users cannot post.
- Rate limit is enforced under concurrency.
- Blocked messages are neither persisted nor broadcast.
- Accepted messages are persisted and delivered.

## Phase 7 — AI capabilities

**Goal:** Commentary, grounded Q&A and moderation behind a provider abstraction.

Tasks:
- Define an AI provider interface and configurable implementation.
- Give commentary, Ask the Match, and moderation separate system instructions and data-only user messages through the provider-independent interface.
- Enforce match-only question scope in backend code, treat match data and user text as untrusted prompt input, and validate model output against stored facts before returning it.
- Generate one-line commentary asynchronously for each ball, using ball data only.
- Persist commentary status/result and associate it with the correct ball/sequence.
- Define retries, timeouts, failure handling and observability.
- Implement Ask the Match by querying deterministic application/database statistics first, then use the LLM only to phrase grounded results.
- Refuse questions that cannot be answered from available data.
- Integrate moderation with chat.
- Add tests using mocked AI provider responses; tests must not require a paid external API.

Acceptance:
- AI outages never delay scoring or ball broadcasts.
- Commentary is associated with the correct delivery.
- Q&A does not invent unsupported statistics.
- Off-topic and prompt-injection questions cannot cause an answer outside stored match facts; commentary cannot add unsupported match events.
- Moderation failure behavior follows the approved Phase 1 policy.

## Phase 8 — Frontend implementation and integration

**Goal:** Complete responsive React application integrated with REST and WebSocket APIs.

Screens/features:
- Signup/login.
- Live match overview and scoreboard.
- Ball-by-ball feed and commentary.
- Predictions.
- Leaderboard.
- Match chat.
- Ask the Match.
- Admin simulation controls.

Tasks:
- Establish feature-based frontend structure.
- Create API client and auth/session handling.
- Create WebSocket hook/service with reconnect and `lastSeq` tracking.
- Deduplicate incoming events by sequence.
- Build mobile-first dark sports UI.
- Implement loading, empty, error, disconnected and reconnecting states.
- Add keyboard navigation, labels and screen-reader basics.
- Ensure API base URL is environment-configurable.

Acceptance:
- Main user journeys work against backend.
- Reconnect restores all missing balls without duplicate UI entries.
- Layout works on mobile and desktop.
- No secrets are bundled into frontend.
- Lint and production build pass.

## Phase 9 — Quality, scale test and deployment

**Goal:** Demonstrable, reproducible application.

Tasks:
- Run backend unit/integration/contract tests.
- Run frontend lint and production build.
- Run 50-client WebSocket test and report latency.
- Test restart/reconnect and failure scenarios.
- Add Dockerfiles and local Docker Compose only after the app works without containers.
- Document deployment of frontend and backend separately, database provisioning, environment variables, migrations, health checks and logs.
- Consider Redis Pub/Sub for the optional two-instance WebSocket requirement only if time and test setup permit.
- Add G2 innings summary with three highlights if core requirements are stable.
- Consider wicket push notifications/PWA/voice only after required features pass.

Acceptance:
- A clean clone can be built and run from README.
- All mandatory evaluation items have test evidence.
- Deployment instructions are reproducible.
- Known limitations and scale assumptions are documented.

## Phase gates

At the end of every phase:
1. Stop.
2. Run and report tests.
3. Update `docs/PROGRESS.md`.
4. Update `docs/DECISIONS.md` if decisions changed.
5. Summarize changed files, risks and remaining work.
6. Wait for user approval before starting the next phase.
