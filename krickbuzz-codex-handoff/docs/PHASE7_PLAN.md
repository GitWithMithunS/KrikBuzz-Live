# Phase 7 — AI capabilities

## Verified scope

The original Phase 7 plan requires asynchronous commentary, persisted status/result, grounded Ask the Match, refusal when data cannot answer, moderation integration, provider fallback, and fake-provider tests. It did not explicitly require system-role prompts, off-topic scope checks, injection-resistant input separation, or commentary output checks. Those are now Phase 7 acceptance criteria in `IMPLEMENTATION_PLAN.md`.

## Implementation order

1. Replace the provider's single concatenated string with a provider-independent request containing distinct system and user messages. Keep Gemini primary, Groq fallback, retries, circuits, timeouts and metrics. Make each capability's instructions explicit, concise and testable.
2. Query stored match and cycle facts through the match application service. Resolve supported score, result and player-stat questions deterministically before invoking a model. Refuse out-of-scope or unsupported questions without a provider call. A model may phrase only validated database-derived answers.
3. Generate commentary from a bounded delivery fact object after ball commit. Persist one result per `(match_id, seq)`, use a deterministic fallback, and publish a separate commentary event without delaying ball simulation or the ball WebSocket.
4. Keep chat moderation fail closed. Treat the submitted text as data, accept only strict model classifications, and apply deterministic violation checks regardless of provider health.
5. Test boundary prompts, injection attempts, off-topic refusal, grounded current and historical answers, one commentary per ball, provider outages and asynchronous delivery with fake or mocked providers. Run the full backend suite without real API keys.

## Retrieval decision

Use targeted MySQL queries and compact match summaries for T20/ODI facts. These records are structured and authoritative. Chunking all previous matches into a vector store would add embeddings, retrieval error and cost without improving exact numeric answers. Revisit RAG only for a large narrative archive; filter by match and cycle in SQL first, then retrieve bounded text passages. Never use vector search to calculate scores or player totals.
