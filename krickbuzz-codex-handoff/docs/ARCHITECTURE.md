# Krickbuzz Live — Architecture

## Initial architecture: modular monolith

One Spring Boot application and one MySQL database. Modules are separated by business capability and communicate through application services or domain events.

```text
React + Vite (mobile-first)
        |
        | REST / native WebSocket
        v
Spring Boot modular monolith
  |-- auth
  |-- match (simulator, scoring, balls, match WS)
  |-- prediction
  |-- leaderboard
  |-- chat (chat WS, rate limit, moderation orchestration)
  |-- ai (provider adapter, commentary, Q&A, moderation)
  |-- common (config, security, exceptions)
        |
        v
      MySQL
```

The frontend keeps HTTP calls in `src/services/api.js`, tab-scoped auth in `src/services/session.js`, and ordered WebSocket replay in `src/hooks/useReplayStream.js`. Match cards, live scorecard figures and leaderboard entries are read from the backend; the browser never computes official cricket totals or prediction points. `useLiveScorecard` refreshes a persisted cycle snapshot on new balls and on a five-second timer. REST snapshots seed ball and commentary cursors, while chat starts directly from its WebSocket replay. The hook reconnects with the last applied cursor and bounds the number of events rendered.

## Module ownership

### Auth
Owns users, pending email verification, password hashes, roles, signup/login and token issuance/validation. SMTP delivery is an auth service adapter; an unverified request never becomes a user account.

### Match
Owns match metadata, formats, innings, delivery simulation, cricket scoring, sequence assignment, persisted balls, ball history and live match event publication. It is the authoritative owner of match state.

Phase 3 stores the public `demo` identity in `match_state`, each T20/ODI run in `match_cycles`, innings and deliveries in separate tables, and player totals in `player_match_summaries`. `MatchService.tick()` locks the match-state row and commits delivery, score, roster statistics, and sequence together. An after-commit `BallCommitted` event is the later realtime handoff point. The application event is in memory, so a process crash between commit and later fan-out cannot guarantee live delivery; REST history is the recovery source.

Within `match`, `controller/MatchController` handles HTTP routing, `service/MatchService` owns the transaction and cricket lifecycle decisions, `domain` owns pure scoring and stat-credit rules, `entity` maps each existing match table in a separate class, `repository` holds Spring Data JPA interfaces and persistence coordination, `dto` maps stored data to the established public fields, and `websocket` owns replay and fan-out. Spring Data repositories participate in the service-level transaction. Flyway remains the schema authority; JPA does not create or update tables.

The same feature-local layout applies to existing modules: `auth` has `controller`, `service`, `entity`, `repository`, and individually defined request/response records in `dto`; `ai` has `config`, `provider`, `service`, and `exception`; `common` has `config`, `controller`, `dto`, and `exception`. Future modules should create only the packages they need.

### Prediction
Owns predictions, submission validation, lock rules and prediction outcomes. It reacts to match/over lifecycle events and does not modify match scoring.

Phase 5 stores each fan's target in `predictions`, unique by user, match, cycle, innings and zero-based over. Submission calls the public match service inside its own transaction to lock the same `match_state` row as simulation, then checks whether the target over has any committed delivery. JPA persists `OPEN`, `SCORED`, or `VOID` outcomes. A committed over-ending ball queues settlement off the match thread; a periodic scan retries pending rows after a missed hint or process restart. The settlement transaction locks pending predictions and derives over runs from match-owned persisted deliveries. Future overs that never begin are voided when the innings or cycle completes.

### Leaderboard
Owns ranking queries/projections and presentation of user points. Prediction outcomes are the source for awarded points.

Phase 5 exposes a public match-wide leaderboard across preserved cycles. The leaderboard service reads awarded totals through `PredictionService` and display names through `AuthService`, without using another module's repository. Ordering is points descending, earliest time reaching the final total, then user ID.

### Chat
Owns chat messages, room membership/authorization, rate limiting, moderation orchestration and chat WebSocket delivery.

### AI
Owns provider abstraction and provider-specific integrations. It offers commentary, grounded answer phrasing and moderation capabilities. It does not own match facts or scoring.

Capability-specific system messages remain separate from untrusted fan text. Ask the Match gives the model request-scoped, read-only Spring AI tools backed by public match service methods. The model selects the tool and writes the answer; MySQL remains the authority for match data, but natural-language claims are not mechanically verified. Commentary uses a durable discovery cursor and one job per committed delivery; bounded workers generate results asynchronously and publish a separate completion-order WebSocket stream. A completion cursor is distinct from the ball sequence because providers can finish out of order. MySQL is the authority for both replay and player statistics; no vector store is needed for these structured facts.

### Common
Contains cross-cutting configuration and infrastructure. Avoid turning `common` into a dumping ground for business logic.

## Event flow: a delivery

1. Simulator requests the next delivery from the cricket domain engine.
2. Match application service validates and applies it.
3. Persist delivery and update required match state transactionally.
4. After commit, publish the event for live delivery and downstream module processing.
5. Broadcast the ball event promptly.
6. Trigger AI commentary asynchronously.
7. Notify prediction processing of over lifecycle changes/completion.

Important: if an in-memory event is used initially, document its failure limitations. For durable downstream processing, consider a transactional outbox. Do not claim at-least-once delivery without implementing and testing it.

## WebSocket replay/live handoff

Phase 4 registers a connection in `MatchStreamHub` before reading the match's high-water sequence. A dedicated virtual-thread worker sends MySQL deliveries through that sequence in batches, ordered by `seq`. Committed events only place a wakeup into a one-slot queue; the worker then reads all deliveries after its last sent sequence. A commit that races the initial replay either appears in its database range or leaves a wakeup for the next range. Repeated wakeups cannot duplicate a ball because the worker advances `lastSentSeq` only after sending. The worker checks for sequence gaps and closes the connection if replay is inconsistent.

Each connection has one writer. Slow sends are isolated from the match transaction, monitored by a two-second watchdog, and disconnected so clients can replay from MySQL. Idle ping/pong checks detect dead connections. `match.websocket.connections`, `match.websocket.send.failures`, `match.websocket.slow.consumers`, and `match.websocket.delivery.latency` are Micrometer meters. This in-memory notification path is single-instance only and does not guarantee delivery across a process crash; persisted history supports reconnect recovery.

## Scaling path

Start with one backend instance. If multiple instances are needed, extract the WebSocket fan-out coordination using Redis Pub/Sub or another broker. Persisted MySQL events remain the replay source. Do not introduce Redis until a real multi-instance need or G1 implementation is approved.
