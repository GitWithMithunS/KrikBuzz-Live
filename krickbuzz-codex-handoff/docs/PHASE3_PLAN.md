# Phase 3 implementation plan — complete

## Scope and acceptance

Implement the T20/ODI cricket domain, persistent `demo` simulator, REST match history and completed-cycle player summaries. One backend instance and MySQL remain authoritative. Phase 4 WebSocket delivery, predictions, chat and frontend work are outside this phase.

The first `demo` cycle is T20; completed cycles alternate T20, ODI, T20, and so on. Every completed cycle remains queryable. The integer ball sequence increases across all cycles of `demo` and never resets. No Test-match logic is included.

## Files to add or change

1. Add `backend/src/main/resources/db/migration/V2__match_domain.sql`: match identity/cycle, innings, delivery, player roster and player-summary tables; foreign keys, unique `(match_id, seq)` and unique cycle/player constraints. Keep Flyway as schema owner and Hibernate validation enabled.
2. Add `backend/src/main/java/com/krickbuzz/backend/match/` with DTOs, persistence models/repositories, a pure scoring component, transactional match service, deterministic simulator, scheduling configuration and thin REST controller. No other module reads match repositories directly.
3. Update `backend/src/main/resources/application.properties` with simulator cadence/configuration only. Add a test override that disables the scheduler during integration tests.
4. Add `backend/src/test/java/com/krickbuzz/backend/match/` unit and integration tests.
5. Update `krickbuzz-codex-handoff/docs/CONTRACT.md`, `ARCHITECTURE.md`, `DECISIONS.md`, `PROGRESS.md` and the handoff `README.md` only where implementation details or run instructions require it.

## Implementation order

1. Create schema and test migration/validation from the current V1 database and a clean database.
2. Implement deterministic scoring independent of Spring: batter runs, wide/no-ball/bye/leg-bye extras, wickets, legal balls, strike and over transitions. Use zero-based external `over` and a display string for overs.
3. Implement transactional delivery processing. Lock the match sequence row, calculate the next state, persist the delivery and score/player updates, commit, then emit an after-commit match event. Do not broadcast uncommitted data.
4. Implement T20 (20 overs) and ODI (50 overs) two-innings lifecycles, chase completion, all-out, tie/result, and persisted next-cycle creation. Use placeholder rosters with stable player IDs. Reconstruct the active cycle from MySQL on restart.
5. Derive and persist per-player batting, bowling and fielding summaries from authoritative deliveries when a cycle completes. Keep the deliveries for audit and historical queries.
6. Add `GET /api/matches`, `GET /api/matches/{id}/balls?since=N`, `GET /api/matches/{id}/cycles` and `GET /api/matches/{id}/cycles/{cycle}/summary` as documented. The ball endpoint must return every persisted event after `since`, ordered by `seq`, with no page truncation.
7. Start the `demo` simulator automatically. Target one committed delivery every two seconds so it meets the required maximum three-second interval under normal local operation. Measure actual cadence rather than assuming it.

## Tests and evidence

- Pure scoring tests: ordinary runs, boundaries, wides, no-balls, byes, leg-byes, wickets, legal-ball count, over and strike transitions.
- Transaction/integration tests: unique increasing sequence, ordered `since` replay across cycles, persisted-before-event ordering, all-out, chase, over limit and tie handling, cycle alternation, restart recovery and historical summaries reconciling with delivery rows.
- REST contract tests for paths, payloads, zero-based over numbering, missing match/cycle errors and full ball history.
- Timed simulator test or controlled local measurement showing delivery intervals of at most three seconds. Report measured conditions and limits.

## Risks and boundaries

- Simulator output is deterministic demo data, not a full cricket-law engine. Only approved T20/ODI rules are modeled; no DLS, super overs or Test format.
- The schema must prevent sequence reuse across restarts and cycle changes. A transaction failure must not publish a ball or mark a cycle complete without its summaries.
- AI commentary may consume after-commit events later, but Phase 3 must keep provider calls off the scoring path. WebSocket replay/live handoff is Phase 4.
- Existing users and migrations must be preserved. No reset, clean or destructive database command is permitted.

## Exit gate

Run the full Maven suite, report test counts and the measured simulator cadence, document remaining limitations, then stop for Phase 4 approval.

## Verification status

The pure scoring and innings-rule tests passed in the sandbox. The project owner reports that the full local MySQL-backed suite passes: 21 tests, zero failures. A local backend run validated all three migrations. Twenty-three consecutive persisted ball intervals measured exactly 2.0 seconds, with none above 3 seconds. After a backend restart, the next observed sequence was 30 after a prior sample ending at 29, with cycle 1 preserved. The temporary process was stopped. This measures a single local instance under light load; it is not a latency or scale guarantee. The Phase 3 exit gate is met; stop for Phase 4 approval.

The owner reported a V2 checksum mismatch after an intermediate migration was applied locally. V2 has been restored to its applied checksum (`-623325491`); later additions moved to V3. The full suite now passes on the owner's MySQL instance after a local schema reset.

The first V3 attempt was recorded as failed on MySQL. V3 now checks for partially applied columns and constraints, then backfills before enforcing uniqueness. An unquoted reserved alias in the backfill was changed to `delivery_ordinal`. The owner reset the local schemas and reran the full suite successfully.
