# Phase 1 contract — approved baseline

This document records the approved implementation baseline. Backend AI and frontend integration are implemented for the initial demo. Initial simulator scope is T20 and ODI; Test is deferred.

## Module boundaries

`auth` owns users, roles and tokens. `match` owns matches, innings, deliveries, scoring and persisted sequence numbers. `prediction` owns submissions and outcomes; `leaderboard` reads awarded outcomes. `chat` owns messages, rate limits and moderation orchestration. `ai` owns provider adapters, asynchronous commentary, grounded phrasing and moderation. `common` owns security configuration and shared error handling. Modules call public application services or consume after-commit events; they do not access each other's repositories.

## Data model and constraints

- `users`: UUID primary key, unique normalized email, password hash, display name, role `FAN` or `ADMIN`, created timestamp.
- `pending_signups`: normalized email, password hash, display name, SHA-256 hash of a random single-use verification token, creation and 30-minute expiry timestamps. A pending row is not an account and cannot log in.
- `matches`: stable public ID (`demo` initially), current cycle number, format `T20` or `ODI`, teams, lifecycle status, current innings, timestamps. Historical cycles are retained if the cycle strategy is approved.
- `innings`: match ID and cycle, innings number (1 or 2), batting/bowling teams, totals, wickets, legal ball count, target and status. Unique `(match_id, cycle, innings_number)`.
- `deliveries`: match ID, cycle, integer `seq`, innings number, zero-based `over`, ball number derived from legal balls, batter runs, wide/no-ball/bye/leg-bye/penalty extras, total runs, legal-delivery flag, wicket flag and kind, score snapshot, timestamp. Unique `(match_id, seq)` and `(match_id, cycle, innings_number, delivery_index)`. Sequence never resets across cycles of `demo`.
- `predictions`: user, match, cycle, innings, over, bucket, submitted time, points. Unique `(user_id, match_id, cycle, innings_number, over)`.
- `chat_messages`: user, match, cycle, text, moderation state, created time. Only accepted messages are persisted for fan display.
- `ball_commentary`: delivery ID unique, state, text, provider, updated time. Uniqueness prevents duplicate commentary from retries.
- `players`: stable player ID within a match cycle, team, display name (`Player 1`, `Player 2`, etc. until named rosters exist), batting position and bowling eligibility. Unique `(match_id, cycle, team, display_name)`.
- `player_match_summaries`: one row per player per cycle, initialized with the roster and updated transactionally with each persisted delivery. At completion it is the final batting, bowling and fielding summary. Unique `(match_id, cycle, player_id)`. AI never supplies these values.

Use Flyway migrations and `ddl-auto=validate`. Database constraints back service checks. No JPA entity is exposed directly as an API response.

## Cricket and demo lifecycle

T20 has at most 20 overs per innings; ODI at most 50. Each has two innings. An innings ends on ten wickets, its over limit, or a successful chase; the match completes after the second innings. Wides and no-balls add extras without consuming a legal delivery. Byes and leg-byes consume a legal delivery unless combined with a no-ball. Runs, extras, wickets and legal-ball count are separate fields. Super overs, rain rules and DLS are out of the initial simulator. A tie is reported as a tie. Delivery cadence is at least one persisted ball every three seconds while a demo match is live. After completion, `demo` starts a new cycle while preserving prior cycles. Its integer `seq` never resets, so reconnect replay remains unambiguous across cycles.

Every generated delivery identifies striker, non-striker, bowler and any dismissed or fielding player. The engine updates player statistics from the same authoritative delivery in the match transaction. Bowling overs are derived from legal balls; batting balls faced exclude wides; bowling runs conceded exclude byes and leg-byes. Wickets are credited to the bowler only for applicable dismissal types. At match completion, persist a final result and per-player summary before starting the next cycle. Preserve the underlying deliveries so a summary can be recalculated or audited. A failed summary write must not silently mark a cycle complete.

## REST contract proposal

All JSON uses camelCase. Success bodies always retain the required fields below. Public reads: health, match list, balls and leaderboard. Signup, verification and login are unauthenticated. Predictions, chat and ask require FAN or ADMIN. Simulation requires ADMIN.

| Path | Request | Success | Error conditions |
| --- | --- | --- | --- |
| `GET /api/health` | none | `200 {"status":"ok"}` | none |
| `POST /api/auth/signup` | `email,password,name` | `202 {"message":string}`; sends a 30-minute verification link, no account or JWT yet | 400 validation, 409 duplicate email, 429 repeat request within 60 seconds, 503 SMTP unavailable |
| `POST /api/auth/verify-email` | `token` | `200 {"token":string,"user":{"id":string,"email":string,"name":string,"role":"FAN"}}` | 400 invalid, expired or used link; 409 duplicate email |
| `POST /api/auth/login` | `email,password` | `200 {"token":string,"user":...}` | 401 invalid credentials |
| `GET /api/matches` | none | `200 {"matches":[{"id":string,"cycle":integer,"format":"T20"|"ODI","status":string,"teams":[string,string],"innings":integer,"score":{"runs":integer,"wickets":integer,"legalBalls":integer,"overs":string}}]}` | none |
| `GET /api/matches/{id}/balls?since=N` | nonnegative integer `since`, default 0 | `200 {"balls":[...],"lastSeq":integer}`; every persisted `seq>N` ascending | 400 bad `since`, 404 match |
| `GET /api/matches/{id}/cycles` | none | `200 {"cycles":[{"cycle":integer,"format":string,"status":string,"result":string|null,"completedAt":string|null}]}` ordered newest first | 404 match |
| `GET /api/matches/{id}/cycles/{cycle}/summary` | none | `200 {"matchId":string,"cycle":integer,"format":string,"result":string,"teams":[...],"innings":[...],"players":[...]}` from persisted statistics | 404 unknown cycle, 409 cycle not complete |
| `GET /api/matches/{id}/cycles/{cycle}/scorecard` | none | `200 {"matchId":string,"cycle":integer,"format":string,"status":string,"result":string,"teams":[...],"innings":[...],"players":[...]}` from persisted statistics, including an active cycle | 404 unknown match or cycle |
| `POST /api/matches/{id}/predictions` | `innings,over,bucket` | `201 {"prediction":{"id":string,"innings":integer,"over":integer,"bucket":string,"status":"OPEN"}}` | 400 invalid input, 401 auth, 404 match, 409 duplicate/locked |
| `GET /api/matches/{id}/leaderboard` | none | `200 {"entries":[{"userId":string,"name":string,"points":integer,"rank":integer}]}` | 404 match |
| `POST /api/matches/{id}/chat` | `text` | `201 {"message":{"id":string,"text":string,"createdAt":string,"user":...}}` | 401 auth, 404 match, 422 moderated, 429 rate limit, 503 moderation uncertain |
| `POST /api/matches/{id}/ask` | `question`, optional `cycle` (defaults to current) | `200 {"answer":string}`; historical questions use stored cycle statistics and summaries | 400 invalid, 401 auth, 404 match/cycle, 503 if no grounded answer and providers unavailable |
| `GET /api/matches/{id}/commentary?since=N` | nonnegative completion cursor `since`, default 0 | `200 {"commentary":[...],"lastEventSeq":integer}`; up to 256 completed lines after `since` | 400 invalid, 404 match |
| `POST /api/matches/{id}/simulate` | none | `202 {"accepted":true}` | 401/403 auth, 404 match, 409 inactive match |

Proposed error shape: `{"error":{"code":string,"message":string,"details":object|null},"timestamp":ISO-8601}`. Do not include secrets or stack traces. Existing AI exception handler has a different temporary shape and must be aligned when common exception handling is implemented.

## Ball event proposal

External `over` is zero-based. `ball` is 1–6 for legal deliveries within the over; an illegal delivery repeats the pending legal-ball number. `innings` is one-based. `seq` is a positive integer, monotonic for the match ID across cycles. REST balls and WebSocket ball events share fields: `type:"ball"`, `matchId`, `cycle`, `seq`, `innings`, `deliveryIndex`, `strikerId`, `nonStrikerId`, `bowlerId`, nullable `fielderId`, `over`, `ball`, `batterRuns`, `extras:{wide,noBall,bye,legBye,penalty}`, `totalRuns`, `legalDelivery`, `wicket`, nullable `wicketKind`, `score:{runs,wickets,legalBalls,overs}`, `occurredAt`. `score.overs` is display text such as `4.2`, derived from `legalBalls`; it is never a decimal number. Commentary is a separate later event `{type:"commentary",matchId,seq,text,source}` keyed by `seq`; it cannot delay the ball event.

The live scorecard reads the same committed innings and `player_match_summaries` rows as completed history. Player entries include batting runs, balls faced, fours, sixes, dismissal status, bowling legal balls, runs conceded, wickets, wides, no-balls, catches and run-outs, plus backend-formatted `strikeRate`, `bowlingOvers` and `economy`. The frontend refreshes on new ball sequences and every five seconds during socket gaps. A live result is an empty string until completion; the completed-only `/summary` contract remains unchanged.

## Realtime and security contract

Phase 7 sends commentary on a separate public read-only `/ws/commentary?matchId={id}&since={eventSeq}` socket. `since` is a nonnegative **completion** cursor, independent of the delivery `seq`, so a slow provider cannot cause a late line to be skipped. Frames are `{type:"commentary",matchId,seq,eventSeq,text,source}` where `seq` identifies the authoritative ball and `source` is `AI` or `TEMPLATE`. Both query parameters are required; invalid values receive 400 and unknown matches receive 404 at handshake. Client text frames close with code 1008. Reconnect with the last applied `eventSeq`; the REST commentary endpoint provides the same ordered catch-up. Ball events remain on `/ws` and are never held for commentary.

Ask the Match exposes read-only, request-scoped match tools to Spring AI. Without `cycle`, the model can retrieve the current cycle, a recent completed cycle, or a numbered historical cycle according to the fan's question; an explicit `cycle` limits all reads to that cycle. Tool results are fresh database statistics, including innings, player totals and up to 12 recent deliveries when requested. The model writes the answer directly, with prompts to refuse unrelated or coding requests, identify missing details and label forecasts as analysis rather than results. The backend does not rewrite the model's answer or mechanically verify its numerical claims. If both providers fail, the endpoint returns a clearly labeled recorded score or result for the selected cycle when available. Model output can still be wrong and requires live evaluation.

`/ws?matchId={id}&since={seq}` is public and read-only for live ball events. Both query parameters are required; `since` is a nonnegative integer. The handshake returns HTTP 400 for invalid parameters and 404 for an unknown match. A client text message closes the connection with WebSocket code 1008. Predictions and chat writes remain protected REST calls.

`/ws/chat?matchId={id}&since={seq}` is a separate, public, read-only chat stream. Both parameters are required; `since` is a nonnegative room message sequence. The handshake returns 400 for invalid parameters and 404 for an unknown match. Each persisted accepted message after `since` is sent in ascending room sequence as `{"type":"chat","message":{"id":string,"matchId":string,"cycle":integer,"seq":integer,"text":string,"createdAt":string,"user":{"id":string,"name":string}}}`. Clients should store the last applied chat `seq` and reconnect with it. Posting remains authenticated at `POST /api/matches/{id}/chat`; sending a WebSocket text frame closes the chat socket with code 1008. The server sends chat text as JSON data; frontend rendering must treat it as text, not HTML.

The server registers a client before reading a persisted high-water sequence. It replays `(since, highWater]` from MySQL in batches of 256, ordered by `seq`, while after-commit notifications occupy one coalesced wakeup slot. After replay, each wakeup fetches every later committed ball by sequence. The client worker is the only writer to its socket; it checks for gaps and ignores duplicate wakeups. A failed or slow send closes that connection with code 1011. The configured send threshold is two seconds; a watchdog requests closure if a send is still in progress beyond it. Socket behavior during a blocked transport write is container dependent. MySQL remains the replay authority.

The server pings an idle connection after 30 seconds and closes it if no pong arrives within ten more seconds. The frontend should reconnect with its last applied `seq`, ignore any `seq<=lastAppliedSeq`, and use jittered exponential backoff starting near 500 ms and capped near 30 seconds. The in-memory fan-out is single-instance only. A process crash can interrupt live notification, but a reconnect replays persisted balls.

## Auth, predictions, chat and AI proposals

- Signup creates a pending FAN registration and emails a single-use link. Only verification creates a FAN and issues a JWT. The token is random, stored only as a hash, expires after 30 minutes and is consumed on use. A second signup for the same pending email is rate limited for 60 seconds, then replaces the old link. JWT uses a stable user ID subject, role claim, issue/expiry times, short expiry and server-side signature verification. No refresh endpoint initially. The first ADMIN is inserted manually in MySQL outside the application, using a password hash and the approved user schema. There is no public ADMIN signup path.
- Prediction target is a future over; it locks at the first delivery of that over. Score only after the over completes, including innings termination mid-over. Buckets are exactly `0-5`, `6-10`, `11+`; exact awards 10, adjacent 3, otherwise 0. Rank by points descending, then earliest time reaching that score, then user ID.
- A target can be in the live innings or the future second innings of the current cycle, within the format's over limit. A started over is locked even if its first delivery was a wide or no-ball. A target that never begins before its innings ends becomes `VOID` and awards no points. Points and leaderboard entries accumulate across all preserved cycles of `demo`; a zero-point tie uses first submission time, then user ID. Settlement is asynchronous after match commit and retried from stored outcomes.
- Chat limit is a rolling ten-second window per user: reject the sixth accepted submission in the window with 429. Moderate before persistence and broadcast. Rejected abuse returns 422; provider outage with uncertain safety returns 503. A definite deterministic violation remains rejected; a narrow exact allowlist of harmless greetings and cricket reactions can be accepted during an outage.
- Gemini is primary, Groq fallback. One retry per provider for transient errors, with separate circuit breakers. Commentary is queued after delivery commit and is unique per delivery; deterministic fallback records its source. Ask the Match obtains fresh live or historical facts from match services, including completed-cycle player summaries and recent deliveries, and never accepts invented official statistics. Tentative forecasts are labeled as analysis, not match results. AI tests use fake providers.
- Local deployment uses one Spring Boot instance and MySQL. Secrets remain environment supplied or in the ignored local properties file. No broker or distributed transaction is assumed.
