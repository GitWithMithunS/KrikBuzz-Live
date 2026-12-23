# Phase 4 plan — completed

Approved by the project owner after Phase 3 completion. Scope is the public, read-only `/ws?matchId={id}&since={seq}` match ball stream. Prediction, chat, AI and frontend work remain in later phases.

## Implementation

1. Add bounded, ordered ball-range reads and a high-water lookup to the match service. Keep MySQL as replay authority and preserve the existing REST payload.
2. Register each WebSocket client before reading the high-water sequence. Replay persisted balls up to that boundary in sequence order; buffer committed-event wakeups during replay. Then fetch every later persisted ball by sequence. Duplicate wakeups are harmless because each client tracks its last sent sequence.
3. Give each client one serialized send worker and one coalesced, bounded wakeup slot. A slow or failed send closes that client, which can reconnect using its last applied sequence. The commit listener only signals workers; it never reads MySQL or sends frames on the simulator thread.
4. Validate `matchId` and nonnegative `since` during handshake, permit the approved frontend origin, reject client text writes, and add ping/pong liveness handling.
5. Record connection count, send failures, and live delivery latency with Micrometer. Document the single-instance limit and reconnect contract.

## Files

- `backend/src/main/java/com/krickbuzz/backend/match/service/MatchService.java` for range/high-water reads (moved during the later JPA/package refactor).
- New WebSocket configuration, handshake and stream classes in the `match` module.
- `backend/src/main/resources/application.properties` for bounded stream settings.
- Match WebSocket unit/integration tests under `backend/src/test/java/com/krickbuzz/backend/match/`.
- `docs/CONTRACT.md`, `docs/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/PROGRESS.md` and README for implemented behavior and evidence.

## Acceptance and risks

- Tests prove replay before live, no gap or duplicate under a commit at the handoff, ordered reconnect replay, invalid handshake handling, and read-only behavior.
- A 50-client test verifies each client receives a committed ball. Measure commit-to-delivery latency; target under one second on local MySQL.
- Clients with failed or slow sends are disconnected; they recover from the database using `since`. In-memory fan-out is intentionally single-instance. A crash may delay live notification, but history survives for replay.
- Run the full backend suite and report exact results. Stop at the Phase 4 gate before predictions.

## Completion evidence

The full `./mvnw.cmd -q test` suite passed 27 tests across nine suites with zero failures or errors on local MySQL. A race test committed during initial replay and observed ordered `[1,2,3]` exactly once. Integration tests used 50 concurrent WebSocket clients, verified replay on reconnect, rejected invalid handshakes and closed a client text writer with code 1008. Unit tests verified slow-send and missing-pong closure. The full run measured 107 ms from commit call to the last received event; a later focused three-test run after an invalid-parameter guard passed and measured 125 ms. In-memory fan-out remains single-instance and these local measurements are not a load-test claim.
