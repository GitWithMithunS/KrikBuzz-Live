# AI integration status

Spring AI 2.1.1 supplies Gemini and Groq (via its OpenAI-compatible chat model). Keys are read from `GEMINI_API_KEY` and `GROQ_API_KEY`; never put actual values in project files. Models default to `gemini-2.5-flash` and `openai/gpt-oss-120b`, controlled by `GEMINI_MODEL` and `GROQ_MODEL`. `AI_FALLBACK_ENABLED` defaults to true.

`AiRouter` tries Gemini, then Groq. It retries a transient provider failure once and maintains separate circuit states. Provider latency, failures and fallback counts are recorded through Micrometer. The Google client and Groq model currently request a ten-second response timeout. The requested three-second connect timeout has not been verified at the underlying transport level.

`AiServices.commentary` runs on a virtual-thread executor and returns a deterministic delivery-based line if both providers fail. It requires a future match event listener and persistence integration to ensure one commentary per persisted delivery.

`AiServices.ask` takes authoritative match statistics and a database-derived answer from the future match module. It accepts model output only when it exactly matches the database-derived answer; this prevents added unsupported claims. The match database query does not exist yet.

`AiServices.moderate` accepts only an explicit ALLOW response. A definite local violation is rejected when providers fail; other uncertain messages raise `AiUnavailableException`, mapped to HTTP 503. A future chat service must call this before storing or broadcasting a message.

Tests use fake providers only. No API keys are needed for tests. The six focused AI tests passed. The full Maven test run compiled the source and ran seven tests; the pre-existing context-load test failed because no datasource is configured.
