# Phase 1 contract — approved baseline

This document records the approved implementation baseline. It does not claim these APIs or tables exist yet. Initial simulator scope is T20 and ODI; Test is deferred.

## Module boundaries

`auth` owns users, roles and tokens. `match` owns matches, innings, deliveries, scoring and persisted sequence numbers. `prediction` owns submissions and outcomes; `leaderboard` reads awarded outcomes. `chat` owns messages, rate limits and moderation orchestration. `ai` owns provider adapters, asynchronous commentary, grounded phrasing and moderation. `common` owns security configuration and shared error handling. Modules call public application services or consume after-commit events; they do not access each other's repositories.

## Data model and constraints

- `users`: UUID primary key, unique normalized email, password hash, display name, role `FAN` or `ADMIN`, created timestamp.
- `matches`: stable public ID (`demo` initially), current cycle number, format `T20` or `ODI`, teams, lifecycle status, current innings, timestamps. Historical cycles are retained if the cycle strategy is approved.
- `innings`: match ID and cycle, innings number (1 or 2), batting/bowling teams, totals, wickets, legal ball count, target and status. Unique `(match_id, cycle, innings_number)`.
- `deliveries`: match ID, cycle, integer `seq`, innings number, zero-based `over`, ball number derived from legal balls, batter runs, wide/no-ball/bye/leg-bye/penalty extras, total runs, legal-delivery flag, wicket flag and kind, score snapshot, timestamp. Unique `(match_id, seq)` and `(match_id, cycle, innings_number, delivery_index)`. Sequence never resets across cycles of `demo`.
- `predictions`: user, match, cycle, innings, over, bucket, submitted time, points. Unique `(user_id, match_id, cycle, innings_number, over)`.
- `chat_messages`: user, match, cycle, text, moderation state, created time. Only accepted messages are persisted for fan display.
- `ball_commentary`: delivery ID unique, state, text, provider, updated time. Uniqueness prevents duplicate commentary from retries.
- `players`: stable player ID within a match cycle, team, display name (`Player 1`, `Player 2`, etc. until named rosters exist), batting position and bowling eligibility. Unique `(match_id, cycle, team, display_name)`.
- `player_match_summaries`: one row per player per completed cycle, with batting runs, balls faced, fours, sixes, dismissal, bowling legal balls, runs conceded, wickets, wides, no-balls, catches and run-outs. Unique `(match_id, cycle, player_id)`. The stored summary is derived from persisted deliveries, not AI output.

Use Flyway migrations and `ddl-auto=validate`. Database constraints back service checks. No JPA entity is exposed directly as an API response.

## Cricket and demo lifecycle

T20 has at most 20 overs per innings; ODI at most 50. Each has two innings. An innings ends on ten wickets, its over limit, or a successful chase; the match completes after the second innings. Wides and no-balls add extras without consuming a legal delivery. Byes and leg-byes consume a legal delivery unless combined with a no-ball. Runs, extras, wickets and legal-ball count are separate fields. Super overs, rain rules and DLS are out of the initial simulator. A tie is reported as a tie. Delivery cadence is at least one persisted ball every three seconds while a demo match is live. After completion, `demo` starts a new cycle while preserving prior cycles. Its integer `seq` never resets, so reconnect replay remains unambiguous across cycles.

Every generated delivery identifies striker, non-striker, bowler and any dismissed or fielding player. The engine updates player statistics from the same authoritative delivery in the match transaction. Bowling overs are derived from legal balls; batting balls faced exclude wides; bowling runs conceded exclude byes and leg-byes. Wickets are credited to the bowler only for applicable dismissal types. At match completion, persist a final result and per-player summary before starting the next cycle. Preserve the underlying deliveries so a summary can be recalculated or audited. A failed summary write must not silently mark a cycle complete.

## REST contract proposal

All JSON uses camelCase. Success bodies always retain the required fields below. Public reads: health, match list, balls and leaderboard. Signup/login are unauthenticated. Predictions, chat and ask require FAN or ADMIN. Simulation requires ADMIN.

| Path | Request | Success | Error conditions |
| --- | --- | --- | --- |
| `GET /api/health` | none | `200 {"status":"ok"}` | none |
| `POST /api/auth/signup` | `email,password,name` | `201 {"token":string,"user":{"id":string,"email":string,"name":string,"role":"FAN"}}` | 400 validation, 409 duplicate email |
| `POST /api/auth/login` | `email,password` | `200 {"token":string,"user":...}` | 401 invalid credentials |
| `GET /api/matches` | none | `200 {"matches":[{"id":string,"cycle":integer,"format":"T20"|"ODI","status":string,"teams":[string,string],"innings":integer,"score":{"runs":integer,"wickets":integer,"legalBalls":integer,"overs":string}}]}` | none |
| `GET /api/matches/{id}/balls?since=N` | nonnegative integer `since`, default 0 | `200 {"balls":[...],"lastSeq":integer}`; every persisted `seq>N` ascending | 400 bad `since`, 404 match |
| `GET /api/matches/{id}/cycles` | none | `200 {"cycles":[{"cycle":integer,"format":string,"status":string,"result":string|null,"completedAt":string|null}]}` ordered newest first | 404 match |
| `GET /api/matches/{id}/cycles/{cycle}/summary` | none | `200 {"matchId":string,"cycle":integer,"format":string,"result":string,"teams":[...],"players":[...]}` from persisted statistics | 404 unknown cycle, 409 cycle not complete |
| `POST /api/matches/{id}/predictions` | `innings,over,bucket` | `201 {"prediction":{"id":string,"innings":integer,"over":integer,"bucket":string,"status":"OPEN"}}` | 400 invalid input, 401 auth, 404 match, 409 duplicate/locked |
| `GET /api/matches/{id}/leaderboard` | none | `200 {"entries":[{"userId":string,"name":string,"points":integer,"rank":integer}]}` | 404 match |
| `POST /api/matches/{id}/chat` | `text` | `201 {"message":{"id":string,"text":string,"createdAt":string,"user":...}}` | 401 auth, 404 match, 422 moderated, 429 rate limit, 503 moderation uncertain |
| `POST /api/matches/{id}/ask` | `question`, optional `cycle` (defaults to current) | `200 {"answer":string}`; historical questions use stored cycle statistics and summaries | 400 invalid, 401 auth, 404 match/cycle, 503 if no grounded answer and providers unavailable |
| `POST /api/matches/{id}/simulate` | none | `202 {"accepted":true}` | 401/403 auth, 404 match, 409 inactive match |

Proposed error shape: `{"error":{"code":string,"message":string,"details":object|null},"timestamp":ISO-8601}`. Do not include secrets or stack traces. Existing AI exception handler has a different temporary shape and must be aligned when common exception handling is implemented.

## Ball event proposal

External `over` is zero-based. `ball` is 1–6 for legal deliveries within the over; an illegal delivery repeats the pending legal-ball number. `innings` is one-based. `seq` is a positive integer, monotonic for the match ID across cycles. REST balls and WebSocket ball events share fields: `type:"ball"`, `matchId`, `cycle`, `seq`, `innings`, `over`, `ball`, `batterRuns`, `extras:{wide,noBall,bye,legBye,penalty}`, `totalRuns`, `legalDelivery`, `wicket`, `score:{runs,wickets,legalBalls,overs}`, `occurredAt`. `score.overs` is display text such as `4.2`, derived from `legalBalls`; it is never a decimal number. Commentary is a separate later event `{type:"commentary",matchId,seq,text,source}` keyed by `seq`; it cannot delay the ball event.

## Realtime and security proposal

`/ws?matchId={id}&since={seq}` is public and read-only for live ball events. Predictions and chat writes remain protected REST calls. Subscribe in buffering mode before reading a persisted high-water sequence; replay `(since, highWater]`, drain buffered committed events in order with duplicate filtering, then atomically enter live mode. Bound each connection queue; disconnect slow consumers so they reconnect and replay from MySQL. A client ignores any `seq<=lastAppliedSeq`. Heartbeat and reconnect backoff are specified during Phase 4. The in-memory fan-out is single-instance only; MySQL is the replay authority.

## Auth, predictions, chat and AI proposals

- Signup always creates a FAN. JWT uses a stable user ID subject, role claim, issue/expiry times, short expiry and server-side signature verification. No refresh endpoint initially. The first ADMIN is inserted manually in MySQL outside the application, using a password hash and the approved user schema. There is no public ADMIN signup path.
- Prediction target is a future over; it locks at the first delivery of that over. Score only after the over completes, including innings termination mid-over. Buckets are exactly `0-5`, `6-10`, `11+`; exact awards 10, adjacent 3, otherwise 0. Rank by points descending, then earliest time reaching that score, then user ID.
- Chat limit is a rolling ten-second window per user: reject the sixth accepted submission in the window with 429. Moderate before persistence and broadcast. Rejected abuse returns 422; provider outage with uncertain safety returns 503. A definite deterministic violation remains rejected.
- Gemini is primary, Groq fallback. One retry per provider for transient errors, with separate circuit breakers. Commentary is queued after delivery commit and is unique per delivery; deterministic fallback records its source. Ask the Match obtains facts from match services, including completed-cycle player summaries, and never accepts invented statistics. If a previous match or statistic is unavailable, it says so. AI tests use fake providers.
- Local deployment uses one Spring Boot instance and MySQL. Secrets remain environment supplied or in the ignored local properties file. No broker or distributed transaction is assumed.
