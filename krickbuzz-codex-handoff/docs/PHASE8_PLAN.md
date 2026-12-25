# Frontend integration plan

The owner approved continuing after the backend AI work. The current frontend is a Vite starter page; the backend supplies the documented match, history, auth, prediction, leaderboard, chat, commentary and Ask APIs. The documented ADMIN simulate route is absent.

1. Add a small API client and session state in `frontend/src/services/`, with an environment-configurable base URL and no bundled credentials.
2. Add a reusable sequence-based WebSocket hook in `frontend/src/hooks/` for ball, commentary and chat replay. Reconnect with the last applied cursor, bounded jittered backoff, and duplicate rejection. Load persisted balls and commentary through their REST endpoints before connecting; chat replays through its WebSocket endpoint.
3. Replace the starter page with a responsive match centre: live score and feeds, auth, prediction form, leaderboard, moderated chat, grounded Ask, and completed-cycle player summaries. Show loading, empty, error and reconnect states. Render all server text as React text.
4. Add the missing ADMIN simulate POST to the existing match controller, using its current service and security rule.
5. Verify sequence helpers with focused tests, run frontend lint/build and backend tests, and update project documentation.

Risk: the backend has no paginated ball-history endpoint, so the initial REST fetch can grow over many demo cycles. The UI will cap rendered events while retaining the latest sequence. The realtime streams and their in-memory hints are single-instance, as documented in the architecture.

Acceptance: all listed journeys are reachable, reconnect requests only events after the last applied sequence, no duplicate events render, the mobile layout works at narrow widths, and the configured builds/tests pass.

## Verification

The implementation passed frontend lint, six focused tests and a production build, plus 44 backend tests. Browser checks at mobile and desktop widths confirmed the public score/feed and signed-in signup, prediction, chat, Ask, session restore and leaderboard flows against a separate `krickbuzz_phase8_test` schema. REST and all three socket paths worked through Vite. Completed-cycle summary and ADMIN controls have backend tests but were not exercised with a browser login during this check. The unbounded initial ball-history response remains a later pagination concern.
