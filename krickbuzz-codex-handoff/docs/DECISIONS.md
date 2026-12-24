# Krickbuzz Live — Architecture Decision Log

Record important decisions here. New decisions should include date, status, context, decision, alternatives and consequences.

## Confirmed baseline

### D-001 — Modular monolith
- Status: Accepted
- Decision: One Spring Boot application organized into domain modules.
- Reason: Lower operational complexity while preserving clear boundaries and future extraction options.

### D-002 — Frontend language
- Status: Accepted
- Decision: React with JavaScript (ES modules), Vite and Tailwind CSS 4.
- Reason: User is comfortable with React and JavaScript. Do not migrate to TypeScript without approval.

### D-003 — Backend stack
- Status: Existing setup; verify build
- Decision: Java 21, Spring Boot 4.2.1, Maven, Spring MVC, Spring Security, Spring Data JPA, MySQL, WebSocket, Validation, Actuator and Lombok.
- Note: Verify all dependencies compile together. Springdoc must be 3.x for Spring Boot 4; intended version is 3.3.0.

### D-004 — Logging
- Status: Accepted
- Decision: Use SLF4J API with Spring Boot's default Logback implementation. No separate SLF4J dependency is needed when provided transitively by the Spring Boot starters.

### D-005 — Match event authority
- Status: Accepted
- Decision: Persisted match deliveries and the cricket engine are the source of truth. Persist before broadcast. AI and frontend cannot set official score.

### D-006 — AI isolation
- Status: Accepted
- Decision: Provider-independent interface; AI commentary runs asynchronously and must not block the live feed. Ask-the-match must be grounded in stored data.

### D-007 — One Git repository
- Status: Accepted
- Decision: Keep frontend, backend and docs in one repository.
- Note: The project owner will initialize Git after a few phases; no repository exists yet.

### D-013 — Java package and dependency management
- Status: Accepted
- Decision: Use `com.krickbuzz` as the Maven group and Java package. Keep Spring Boot's parent for managed dependency versions; manage Springdoc's version centrally in the backend POM.
- Reason: The parent does not manage every third-party dependency, and the package must align with the project name.

### D-014 — Demo formats
- Status: Accepted
- Decision: Implement T20 and ODI first. Defer Test format.

### D-015 — AI providers and outages
- Status: Accepted
- Decision: Gemini is primary and Groq is fallback. Use Spring AI behind a provider interface, configurable models, one retry for transient failures, and a circuit breaker per provider. Commentary uses a deterministic template if both fail. Match answers use database-derived facts and a deterministic answer if providers fail. Moderation rejects uncertain content with HTTP 503; no unmoderated message is published.
- Note: Provider keys come only from environment variables. Values are never stored in this repository.

### D-016 — Local MySQL startup
- Status: Accepted
- Context: The project owner has local MySQL and requested database-backed startup.
- Decision: Default to `db-local`, with credentials in a Git-ignored local properties file. Retain `db` for environment-supplied settings. The local JDBC URL creates the `krickbuzz` database if absent.
- Consequence: MySQL must be running for local startup and context tests. The temporary `nodb` profile has been removed.

### D-017 — Historical match and player summaries
- Status: Accepted
- Decision: Preserve every completed `demo` cycle and expose its result and per-player batting, bowling and fielding summary. Placeholder player names are acceptable until roster names are provided. Derive and persist summaries from authoritative deliveries, and use them to answer questions about elapsed matches.
- Consequence: Deliveries must identify participating players and remain available for audit. AI must never calculate official player totals.

### D-018 — Demo format rotation
- Status: Accepted
- Decision: Start `demo` with T20 and alternate T20 and ODI for subsequent completed cycles. Preserve prior cycles and keep sequence numbers increasing across them.

### D-019 — Phase 3 persistence and publication boundary
- Status: Implemented and verified locally
- Decision: Use one transactional MySQL sequence row for `demo`, store each delivery and its score/player updates in the same transaction, and publish a `BallCommitted` application event after commit. The simulator runs every two seconds by default and resumes from stored state after restart.
- Consequence: In-memory events are single-instance hints for later WebSocket delivery; MySQL history remains authoritative. A failed transaction cannot publish its ball through the after-commit hook.

### D-020 — Phase 4 WebSocket handoff
- Status: Implemented and verified locally
- Decision: Keep the public `/ws` stream read-only. Register before high-water lookup, replay from MySQL in bounded batches, and use a single serialized worker plus a one-slot wakeup per connection for committed events. Disconnect slow clients; reconnects use the last applied sequence. Use 30-second idle pings and a ten-second pong timeout.
- Consequence: Match commits only signal workers and never write sockets. Fan-out is limited to one backend instance; MySQL remains the source for complete replay after a disconnect or crash.

### D-021 — Match module layering
- Status: Superseded by D-022
- Decision: Keep HTTP routing in `MatchController`, match transactions and cricket decisions in `MatchService`, and SQL plus database read projections in `MatchRepository` within the match module.
- Consequence: Match writes still run inside the service transaction; D-022 replaces the JDBC repository with JPA.

### D-022 — JPA and feature-local package standard
- Status: Implemented and verified locally
- Decision: Use Spring Data JPA for match and auth persistence. Keep one entity per class in each module's `entity` package, repositories in `repository`, API types in `dto`, and controllers, services, domain rules, configuration, and WebSocket adapters in feature-local packages where needed. Flyway owns schema changes.
- Consequence: The match JDBC facade has been replaced by JPA entities, Spring Data repositories, and a repository coordinator. API and WebSocket payloads remain mapped outside entities; no database migration was required.

### D-023 — Phase 5 prediction settlement and ranking
- Status: Implemented and verified locally
- Decision: Serialize prediction submissions with the match-state row lock, enforce one user/target in MySQL, and settle only from match-owned over outcomes. A completed over awards exact or adjacent points; future overs that never begin become `VOID`. Queue after-commit settlement off the match thread and rescan pending rows periodically. Rank points across all `demo` cycles, then by earliest time reaching the final total, then user ID.
- Consequence: Leaderboard reads are public and may briefly lag an over-ending ball while settlement runs. Stored predictions and deliveries allow reconciliation after a missed in-memory event or process restart. Prediction and leaderboard modules use public match/auth application services, not another module's repositories.

### D-024 — Phase 6 chat delivery and rate limit
- Status: Implemented for owner review
- Decision: Accept chat writes only through authenticated REST after AI moderation. Publish accepted messages through a separate public read-only `/ws/chat` socket with per-room sequence replay from MySQL. Serialize each user's accepted submissions with an account row lock and each room's sequence with a room row lock. Apply a rolling ten-second limit of five accepted messages per user across matches.
- Consequence: Chat does not alter the ball stream contract. A reconnect can replay persisted accepted messages; rejected or uncertain messages never enter storage or the stream. Delivery is single-instance and a slow chat socket lacks the match stream's watchdog policy.

### D-025 — Phase 7 AI boundaries and retrieval
- Status: Implemented and verified locally for owner review
- Decision: Use separate system-role instructions and data-only user messages for each AI capability. Server-side match scope, database-derived answers and output validation enforce factual boundaries. Retrieve structured current and historical facts from MySQL; do not add vector RAG for the initial demo.
- Consequence: Off-topic and unsupported questions are refused without an AI call. A provider can improve phrasing but cannot establish scores, results or player totals. Prompt-injection attempts are tested with fake providers.

### D-026 — Opt-in live AI connectivity checks
- Status: Implemented for owner review
- Decision: Keep Gemini and Groq network checks in `LiveAiProviderSmokeIT`, outside the default Maven test selection. Each test calls one provider directly through the application's adapter builder and requires only that provider's environment key.
- Consequence: Routine and CI tests remain deterministic and key-free. A developer can verify live credentials and model access explicitly from an environment that exposes the keys.

### D-027 — Gemini default model
- Status: Accepted by owner
- Decision: Default Gemini to `gemini-3.5-flash-lite` in both application configuration and the opt-in live check, while retaining the `GEMINI_MODEL` environment override.
- Consequence: The owner's saved IntelliJ configurations need no model variable. Their key passed a live check with this model; the former `gemini-2.5-flash` default returned HTTP 404.

## Decisions requiring user approval

### D-008 — Demo match lifecycle across formats
- Status: Accepted
- Decision: After a T20 or ODI match ends, start a new cycle under the stable `demo` route. Preserve completed cycles and continue the per-match delivery sequence without resetting it.

### D-009 — Test match simulation scope
- Status: Deferred by D-014
- Decision: Do not design or implement Test for the initial demo.

### D-010 — ADMIN bootstrap
- Status: Accepted
- Decision: Create the first ADMIN manually in MySQL outside the application. Signup creates FAN accounts only. Store a password hash, never plaintext; document the exact insertion procedure after the user schema exists.

### D-011 — AI provider and outage behavior
- Status: Accepted by D-015
- Decision: Gemini primary, Groq fallback, deterministic commentary, grounded answers and fail-safe moderation.

### D-012 — External event and error schemas
- Status: Accepted
- Decision: Use the fields, zero-based external over numbering, public read-only match WebSocket and error response shape in `docs/CONTRACT.md`.
