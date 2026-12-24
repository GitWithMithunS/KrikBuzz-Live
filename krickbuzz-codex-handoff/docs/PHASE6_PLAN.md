# Phase 6 — Fan chat

The approved scope is authenticated match chat, moderation, persistence, realtime delivery and rate limiting. The REST path and status codes follow `docs/CONTRACT.md`. The separate `/ws/chat` path carries accepted messages only and replays from a persisted room sequence. The ball `/ws` route remains unchanged.

The chat module owns `chat_room_state` and `chat_messages` in Flyway V5, JPA entities/repositories, moderation orchestration, rate enforcement and WebSocket delivery. Auth supplies a public author view under a user row lock; match supplies existence and current cycle. No module reads another module's repository. The existing AI provider service decides moderation before the chat transaction. The writer checks the five-per-ten-seconds limit and saves under locks, then emits an after-commit wakeup.

Acceptance checks: unauthenticated POST is 401; unknown match is 404; invalid text is 400; abuse is 422 without storage; uncertain moderation is 503 without storage; a sixth accepted message is 429 even under concurrent requests; accepted messages return 201 and reach the socket in sequence. Mocked AI tests use a dedicated `krickbuzz_phase6_test` schema. Frontend safe text rendering is deferred to the frontend phase.
