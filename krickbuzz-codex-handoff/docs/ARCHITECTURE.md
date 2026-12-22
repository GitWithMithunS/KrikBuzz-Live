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

## Module ownership

### Auth
Owns users, password hashes, roles, signup/login and token issuance/validation.

### Match
Owns match metadata, formats, innings, delivery simulation, cricket scoring, sequence assignment, persisted balls, ball history and live match event publication. It is the authoritative owner of match state.

### Prediction
Owns predictions, submission validation, lock rules and prediction outcomes. It reacts to match/over lifecycle events and does not modify match scoring.

### Leaderboard
Owns ranking queries/projections and presentation of user points. Prediction outcomes are the source for awarded points.

### Chat
Owns chat messages, room membership/authorization, rate limiting, moderation orchestration and chat WebSocket delivery.

### AI
Owns provider abstraction and provider-specific integrations. It offers commentary, grounded answer phrasing and moderation capabilities. It does not own match facts or scoring.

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

The handoff must prevent a gap between history replay and live subscription.

The implementation plan must choose and test a concrete algorithm. One viable shape:
- Register the connection as a subscriber in buffering mode before establishing the replay boundary.
- Capture a consistent high-water sequence for the match.
- Read persisted events `(clientSince, highWater]` in ascending order and send them.
- Drain buffered events with sequence greater than highWater in ascending order, deduplicating by sequence.
- Atomically transition to live mode, ensuring events arriving during the drain are not lost.
- Bound buffers and define slow-client behavior.
- Client also tracks last applied sequence and ignores duplicates.

This is a design outline, not permission to skip proving the concurrency behavior. The agent must validate the exact algorithm against races and transaction timing.

## Scaling path

Start with one backend instance. If multiple instances are needed, extract the WebSocket fan-out coordination using Redis Pub/Sub or another broker. Persisted MySQL events remain the replay source. Do not introduce Redis until a real multi-instance need or G1 implementation is approved.
