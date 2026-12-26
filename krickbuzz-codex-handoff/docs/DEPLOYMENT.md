# Deployment and operations

## Shape and hosting choice

Run one Spring Boot backend instance and one durable MySQL database. Keep the Vite frontend separate. The frontend can deploy to Vercel with project root `frontend/`, framework preset Vite, build command `npm run build`, and output directory `dist`. `frontend/vercel.json` supplies an SPA rewrite so direct page reloads work. Set the Vercel build variable `VITE_API_BASE_URL` to the public HTTPS origin of the backend; the frontend derives `wss:` URLs from it. Vite variables are public in the browser bundle, so never put secrets there. [Vercel's Vite guide](https://vercel.com/docs/frameworks/frontend/vite)

For a continuously advancing match, place the Spring Boot service on a host that keeps one process running. The backend Dockerfile can be used on a container host, but no platform-specific deployment has been selected yet. Vercel's Container Runtime is a beta alternative for an HTTP backend; idle containers scale down, so the in-process simulator will pause. Its Hobby Functions also have a 300-second maximum duration, including WebSocket connections. Use it only if those pauses and connection limits are acceptable. [Vercel container runtime](https://vercel.com/docs/functions/runtimes/container) [Vercel function durations](https://vercel.com/docs/functions/configuring-functions/duration) [Vercel WebSocket limits](https://vercel.com/docs/functions/websockets)

The current WebSocket notification hubs are in memory and intended for one backend instance. Running multiple replicas without shared notification transport may delay live events on clients connected to another replica; persisted REST history and reconnect replay remain authoritative. A hosted MySQL instance must be reachable from the backend. A local `127.0.0.1` database URL cannot serve a remote deployment.

## Backend environment

Select `SPRING_PROFILES_ACTIVE=db` to read `application-db.properties`. Configure these values in the backend host's private environment, not in Git or Vercel's frontend project:

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Hosted MySQL JDBC connection. Use the database provider's required TLS parameters. |
| `JWT_SECRET` | Private signing secret, at least 32 bytes. Keep it stable across restarts. |
| `FRONTEND_ORIGIN` | Exact public frontend origin, such as `https://your-project.vercel.app`, with no trailing slash. Used for CORS and WebSocket origins. |
| `EMAIL_VERIFICATION_BASE_URL` | Public frontend URL ending in `/` for verification links. |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` | Mail sender for new fan verification. Optional `SMTP_AUTH` and `SMTP_STARTTLS` control mail transport. |
| `GEMINI_API_KEY`, `GROQ_API_KEY` | Server-side AI provider credentials. |
| `GEMINI_MODEL`, `GROQ_MODEL`, `AI_PRIMARY_PROVIDER`, `AI_FALLBACK_ENABLED` | Optional provider/model selection. |
| `AI_COMMENTARY_ENABLED`, `MATCH_SIMULATOR_PERIOD_MS` | Current quota-protection defaults are `false` and `10000`. Review the required cadence and AI budget before final submission. |
| `PUSH_VAPID_PUBLIC_KEY`, `PUSH_VAPID_PRIVATE_KEY`, `PUSH_VAPID_SUBJECT` | Optional Web Push key pair and a `mailto:` contact. Keep the private key stable and server-only. Without all three, Settings shows push as unavailable. |

The container listens on port 8080 by default. Set `SERVER_PORT` if the host requires another port. Flyway applies versioned migrations at startup; JPA validates the mapped schema. Do not edit an applied migration or run two first-time migration instances simultaneously. Provide a hosted database and verify its backup and retention settings before a public demo.

## Release check

1. Run the README test, lint, and build commands with local MySQL. The live AI smoke suite is opt-in and can consume provider quota.
2. Deploy the backend with one replica, private variables, and a reachable hosted MySQL database. Check `GET /api/health` returns `{"status":"ok"}` and inspect Flyway startup logs.
3. Deploy `frontend/` on Vercel with `VITE_API_BASE_URL` set to the backend HTTPS origin. Set `FRONTEND_ORIGIN` and `EMAIL_VERIFICATION_BASE_URL` on the backend to the final frontend URL, then restart the backend.
4. In a browser, confirm the score updates, `/ws` reconnects after a brief network disconnect, historical cycles load, and SMTP verification arrives. Check Ask and chat with live providers only when quota is available.
5. Sign in, open Profile → Settings, enable background wicket notifications, then put the tab in the background and verify a new wicket arrives. Test an installed Home Screen app separately on iPhone. Keep the backend awake; a stopped server cannot emit push requests.
6. Monitor backend logs, `/actuator/health`, `match.websocket.*` metrics, `push.wicket.delivery` counters, AI failure/latency metrics, database health, and provider quota dashboards. Avoid logging credentials or user chat text.

Generate a one-time VAPID pair locally from `backend/` with `./mvnw.cmd -q -DskipTests exec:java '-Dexec.mainClass=com.krickbuzz.backend.push.service.PushKeyGenerator'`. Copy the two printed values directly into the backend's private environment, set `PUSH_VAPID_SUBJECT=mailto:<contact-address>`, and restart. Do not paste the private key in chat or commit it. A browser subscription is tied to this key pair; replacing it requires fans to opt in again. The frontend serves `/sw.js` and `/manifest.webmanifest` from its own HTTPS origin. `localhost` is usable for development; a public deployment needs HTTPS. On iPhone/iPad, web push requires adding the web app to the Home Screen.

Local Compose uses `compose.yaml` and `.env.example`. Start with `docker compose up --build -d`; check `docker compose ps` and `docker compose logs backend`. The frontend container proxies `/api` and `/ws` to the backend and serves the SPA on port 5173. MySQL data lives in the Compose named volume and survives `docker compose down`. Docker validation requires a running Docker daemon; a successful local Maven/Vite build alone does not verify the images.

## Known release limits

- The current 10-second delivery cadence is below the documented three-second requirement. AI commentary is disabled by default because current Gemini and Groq accounts returned HTTP 429. Add an AI request budget, then verify a compliant cadence and safe provider use before portal submission.
- A single backend process owns the simulator and WebSocket wakeups. Multiple instances require coordination; a sleeping or stopped process does not advance the match.
- Provider-outage chat moderation intentionally rejects uncertain messages with HTTP 503. Ask may return a database-derived fallback instead of natural model prose.
- Public uptime for a full month depends on the chosen backend and MySQL hosts, their free-tier limits, and an available mail sender. Deployment has not yet been performed.
