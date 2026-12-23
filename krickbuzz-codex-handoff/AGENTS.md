# Krickbuzz Live — Agent Instructions

## 1. Project purpose

Krickbuzz Live is a mobile-first, real-time cricket match centre. Fans can follow live scores and ball-by-ball commentary, make over-run predictions, view a leaderboard, chat with other fans, and ask an AI assistant questions grounded in stored match data.

The initial live demo match has the required ID `demo`. A simulator drives it continuously, generating at least one delivery every three seconds.

## 2. Current technology baseline

Treat the repository's actual `pom.xml`, `package.json`, lockfiles, and source files as authoritative. The currently reported setup is:

### Backend
- Java 21
- Spring Boot 4.2.1
- Maven Wrapper
- Spring MVC (`spring-boot-starter-webmvc`)
- Spring Security
- Spring Data JPA
- MySQL Connector/J
- Native Spring WebSocket
- Jakarta Validation
- Actuator
- Lombok
- SLF4J API with Spring Boot's default Logback implementation
- Springdoc OpenAPI 3.x; Spring Boot 4.2.x currently uses Springdoc 3.2.x–3.3.x. The intended dependency is `springdoc-openapi-starter-webmvc-ui:3.3.0`, subject to build verification.

### Frontend
- React 19
- JavaScript (ES modules), not TypeScript
- Vite 8
- Tailwind CSS 4
- npm

Do not migrate JavaScript to TypeScript, replace Vite, or introduce a frontend framework without explicit approval.

## 3. Architecture decision

Use a **modular monolith**: one Spring Boot application, one deployable backend, and one MySQL database initially.

Organize backend code by business domain, not only by technical layer. Expected modules:
- `auth`
- `match`
- `prediction`
- `leaderboard`
- `chat`
- `ai`
- `common` (cross-cutting configuration, security support, exception handling)

Each module owns its business rules and persistence operations. Avoid direct access to another module's repositories. Prefer public application services and well-defined domain events for cross-module communication.

Do not introduce microservices, API Gateway, Kafka, Redis, distributed transactions, or multiple databases in the initial implementation. Redis may be considered later for the optional two-instance WebSocket scale-out requirement.

## 4. Non-negotiable business and engineering invariants

1. The cricket engine and persisted match events are authoritative. The frontend and LLM never determine official scores.
2. Persist a delivery before broadcasting it.
3. Every match has monotonically increasing integer delivery sequence numbers.
4. `GET /api/matches/{id}/balls?since=N` returns every persisted ball with `seq > N`, in ascending sequence order.
5. WebSocket replay must deliver all missed events in order before the client transitions to live delivery. Design and test the replay/live handoff for races and duplicates.
6. WebSocket ball messages must include `type: "ball"` and an increasing integer `seq`.
7. Legal-ball counting is separate from total runs. Wides and no-balls do not increment legal deliveries. Model batter runs, extras, total runs, legal delivery, and wicket separately.
8. Overs are represented consistently. Document whether `over` in the external contract is zero-based or one-based and keep it consistent across REST, WebSocket, prediction and UI.
9. Prediction locking, uniqueness and scoring are enforced server-side and transactionally. Never trust frontend calculations.
10. One prediction per fan per match/innings/over. A prediction locks when that over starts.
11. Prediction score: exact bucket = 10 points; adjacent bucket = 3 points; otherwise = 0.
12. Chat is moderated before persistence and broadcast. Rejected abusive content returns HTTP 422. Enforce at most five messages per user in any ten-second rate-limit window.
13. AI commentary is asynchronous and never blocks the live feed. It is generated from the delivery data only, not invented match context.
14. Ask-the-match answers must be grounded in stored match data/statistics. If the data cannot answer, say so; never invent a statistic.
15. AI provider integration must sit behind an interface so the provider can be changed without rewriting domain modules.
16. Enforce FAN and ADMIN authorization on the backend. Hiding frontend controls is not authorization.
17. Never log passwords, JWTs, API keys, or other secrets.
18. Do not commit `.env`, credentials, private keys, or local database passwords.

## 5. Required external API contract

Implement and preserve these paths and semantics. Do not rename them for stylistic reasons.

- `GET /api/health` -> exactly at least `{ "status": "ok" }`
- `POST /api/auth/signup` with `{ "email", "password", "name" }` -> `{ "token": "...", "user": {...} }`
- `POST /api/auth/login` with `{ "email", "password" }` -> `{ "token": "...", "user": {...} }`
- Bearer-token authentication for protected endpoints.
- `GET /api/matches`
- `GET /api/matches/{id}/balls?since={seq}` -> `{ "balls": [...] }`, all balls after `seq`, ordered ascending.
- WebSocket endpoint `/ws?matchId={id}&since={seq}`. Every ball event is JSON with `type: "ball"` and increasing integer `seq`.
- `POST /api/matches/{id}/predictions` with `{ "innings", "over", "bucket" }`; allowed buckets are exactly `0-5`, `6-10`, `11+`.
- `GET /api/matches/{id}/leaderboard`
- `POST /api/matches/{id}/chat` with `{ "text" }`
- `POST /api/matches/{id}/ask` with `{ "question" }` -> `{ "answer": "..." }`
- `POST /api/matches/{id}/simulate` is ADMIN-only.

Preserve response field names and status semantics. Document any unspecified response fields and error shapes before relying on them.

## 6. Cricket format support

The current approved demo scope is:
- T20
- ODI

Test is deferred by the project owner. Do not implement Test during the initial demo work.

Do not silently implement T20-only assumptions. Before implementing the simulator, explicitly plan T20 and ODI innings/over/lifecycle rules. Surface unresolved decisions to the user in Plan Mode before coding.

## 7. Coding style

### Backend
- Use constructor injection.
- Use Spring Data JPA as the standard persistence approach. Keep one mapped entity per Java file under each domain's `entity` package, Spring Data interfaces and persistence coordination under `repository`, and API request/response types under `dto`. Place controllers, services, domain rules, and WebSocket adapters in their matching feature-local packages when they exist.
- Keep Flyway as the schema authority. Do not expose entities as API responses or put cricket business rules in repositories.
- Give each hand-written method a short, plain-language comment describing its job. Keep comments current when behavior changes.
- Keep controllers thin; business logic belongs in application/domain services.
- Use DTOs for API input/output; do not expose JPA entities directly.
- Validate requests with Jakarta Validation.
- Use centralized exception handling and consistent error responses.
- Use `@Transactional` at appropriate application-service boundaries.
- Use SLF4J parameterized logging (`log.info("...", value)`).
- Avoid logging every ball at INFO level.
- Keep domain logic testable without Spring where practical.
- Add database migrations for schema changes. Do not rely on Hibernate `ddl-auto=update` as the production schema-management strategy.

### Frontend
- Use functional React components and hooks.
- Keep API access in service modules, not scattered across components.
- Keep WebSocket lifecycle/reconnection logic in a dedicated hook/service.
- Separate reusable components, pages, layouts and feature-specific code.
- Include loading, empty, error, and reconnecting states.
- Build mobile-first and provide keyboard and screen-reader basics.
- Render user chat text safely; do not use unsafe HTML injection.
- Do not add dependencies without explaining why they are needed.

## 8. Testing expectations

Write tests as features are implemented, not only at the end.

Critical tests include:
- Signup/login, password hashing, token validation and role authorization.
- Exact health response.
- Scoring rules for legal deliveries, wides, no-balls, byes/leg-byes, wickets and over transitions.
- Sequence uniqueness and ordering.
- Replay/live handoff with no missing events and client-side duplicate tolerance.
- Prediction lock boundary, one-prediction uniqueness, scoring and leaderboard updates.
- Chat rate limiting and moderation rejection (422).
- AI grounding and refusal when data is insufficient.
- Contract tests for required endpoint paths and payloads.
- Multi-client WebSocket test (at least 50 concurrent clients) and delivery latency measurement.

Do not claim a requirement is complete because code compiles. Report the test evidence.

## 9. Working protocol for Codex and other coding agents

### Before every substantial task
1. Read this file and relevant files under `docs/`.
2. Inspect the current repository and Git status.
3. Read the current implementation, including changes made manually since the previous agent task.
4. Summarize what exists, what is incomplete, and what the proposed task will change.
5. In Plan Mode, create a bounded plan with files, tests, risks and acceptance criteria.
6. Ask the user about critical or ambiguous product/architecture decisions.
7. Wait for explicit approval before implementing a substantial plan.

### Respecting manual edits
- The user may edit files directly in VS Code or IntelliJ between agent turns.
- The saved working-tree files are the source of truth, not the agent's previous conversation or stale plan.
- Re-read relevant files before editing. Inspect `git diff` and `git status`.
- Preserve user changes, including uncommitted changes.
- Never run destructive commands such as `git reset --hard`, `git clean -fd`, or overwrite files wholesale unless the user explicitly approves.
- Do not revert or "clean up" manual changes just because they differ from earlier agent output.
- If a manual edit conflicts with the current plan, explain the conflict and ask how to proceed.
- The agent cannot reliably see unsaved editor buffers. Remind the user to save files before asking the agent to inspect them.

### Scope control
- Work on one approved phase or small task at a time.
- Do not implement future phases opportunistically.
- Do not invent credentials, API keys, production URLs, or secrets.
- Do not add unrelated refactors.
- Do not silently change the required API contract.
- If requirements conflict, stop and ask instead of guessing.

### Workspace and tool boundary
- Broad computer or filesystem access does not expand this project's scope. Edit only files needed for Krickbuzz Live, primarily under `D:\Mithun S\Company Assessments\AccioJobs Ai Hackathon\Krikbuzz Live`. Do not change other projects or unrelated files in the parent directory.
- Prefer tools and integrations already available for this project, including the repository's Maven/npm tooling and connected application tools where relevant.
- Use shell or command execution only for Krickbuzz Live work, such as inspecting its files, running its builds and tests, and checking its local development services. Do not use `cmd`, PowerShell, or other command runners for unrelated work.
- If a required edit is outside the project directory, explain the exact file and reason before making the change.

### At the end of each task
1. Run relevant tests/build/lint commands.
2. Report changed files and important decisions.
3. Report exact commands and whether they passed.
4. List known limitations and deferred work.
5. Update `docs/PROGRESS.md`, `docs/DECISIONS.md`, and relevant technical docs.
6. Do not claim tests passed if they were not run.
7. Do not commit unless the user asks or explicitly approves a phase-boundary commit.

## 10. Git and handoff discipline

- Keep frontend and backend in one Git repository.
- Use focused commits at approved milestones.
- Never include secrets, build outputs, `node_modules`, or `target`.
- Keep README instructions runnable on Windows PowerShell as well as documenting equivalent commands where useful.
- Keep progress and decisions in repository files so another agent can resume without chat history.
