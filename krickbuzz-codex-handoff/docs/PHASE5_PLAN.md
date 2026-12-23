# Phase 5 — predictions and leaderboard

## Scope and files

- Add `backend/src/main/resources/db/migration/V4__predictions.sql` for a unique user/match/cycle/innings/over prediction, status, actual bucket, points, and settlement time.
- Add feature-local `prediction/entity`, `repository`, `domain`, `dto`, `service`, `controller`, and `exception` classes. JPA owns prediction persistence; Flyway owns its table.
- Expose match prediction windows and authoritative over outcomes through `match/service/MatchService`, backed by the match module's own repository. Prediction code does not access match repositories.
- Add an after-commit over-finished signal and a periodic settlement retry. Add `leaderboard/service`, `controller`, and `dto`; it reads awarded outcomes through the prediction service and names through the auth service.
- Add pure scoring/ranking tests and MySQL-backed endpoint, settlement, and concurrent-submission tests.

## Rules

- A submitted target is in the current cycle, innings 1 or 2, and an over within the format's limit. Any over with a persisted first delivery is locked, including when that first delivery is illegal.
- Submission and match-state locking share one transaction. A database unique constraint protects one prediction per fan and target.
- An over scores after six legal balls or an innings ending mid-over. Unplayed future overs become `VOID` with no points. Settlements are idempotent.
- Leaderboard points accumulate over all preserved cycles of the stable match ID. Rank by points descending, then earliest time the final positive total was reached, then user ID. For zero points, use first submission time.
- Match commits publish only an after-commit hint. Settlement runs off the match thread and scans pending rows periodically to recover missed hints.

## Acceptance and limits

The suite must cover bucket boundaries and all nine bucket comparisons, authenticated and invalid submissions, duplicate and concurrent submissions, first-ball locking, over completion, mid-over termination, idempotent settlement, and deterministic ranking. No chat, AI, frontend, or Phase 6 code is in scope. The settlement worker is single-instance and eventually consistent; MySQL predictions and match deliveries remain authoritative after restart.
