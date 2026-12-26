# Krickbuzz Live frontend

React 19, JavaScript, Vite 8 and Tailwind CSS 4. The match centre uses the Spring Boot backend for all official scores, predictions, chat and match answers.

## Run locally

Start MySQL and the backend first. The backend needs its configured datasource and `JWT_SECRET`; Gemini and Groq keys are needed for live AI features. From `frontend/`:

```powershell
npm ci
npm run dev
```

Open the Vite URL, normally `http://localhost:5173/`. Vite proxies `/api` and `/ws` to `localhost:8080`. The backend accepts both `localhost:5173` and `127.0.0.1:5173` as local development origins. Set `FRONTEND_ORIGIN` on the backend for a different deployed origin.

For a separate backend origin or prefix, set `VITE_API_BASE_URL` before building the frontend. It must be an HTTP(S) origin or path prefix, for example `http://localhost:8080`; WebSocket URLs are derived from it. Do not put credentials or API keys in any `VITE_` variable because Vite bundles those values for the browser.

```powershell
npm run lint
npm run test
npm run build
```

The live ball and commentary streams load their persisted REST history before opening WebSockets. Chat replays through its public WebSocket stream. Each stream reconnects with its last applied sequence and discards duplicate frames. The browser keeps a bounded recent display; the backend retains the authoritative history.

The live tab also shows a scorecard from `GET /api/matches/{id}/cycles/{cycle}/scorecard`. It refreshes when a committed ball arrives and every five seconds during quiet periods. Select an innings to view its batting and bowling figures; completed match records remain available in History.

Ask the Match reads the selected cycle at the time each question is sent. It can explain the current match or give a clearly labeled tentative prediction; ask again after new deliveries for an updated view. Exact scores, results and player totals come from MySQL. If providers are unavailable, the backend returns its grounded answer without a model insight.

The floating Match Buddy can be dragged on touch screens or with a mouse, moved with arrow keys, and tapped to open the Ask panel. It reacts to questions and fresh wickets. Profile → Settings controls its visibility and both kinds of wicket alert. In-app alerts use the live ball stream; background push uses a service worker, browser permission, and the backend's stored subscription. Initial match history does not trigger in-app alerts. Background push needs an internet connection and server VAPID keys; on iPhone/iPad, install the site to the Home Screen before enabling it. See [deployment notes](../krickbuzz-codex-handoff/docs/DEPLOYMENT.md).

New fans receive a verification link before an account is created. Configure `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, and `SMTP_FROM` in the backend run environment; `EMAIL_VERIFICATION_BASE_URL` should be the public frontend URL (defaults to `http://localhost:5173/`). Keep these server-side variables out of Vite and Git. The link opens the frontend with a one-use token in the URL fragment; the browser exchanges it for a session and removes the fragment. If SMTP is not configured or cannot send, signup returns HTTP 503 and no account is created.

## Deploy the frontend

For Vercel, select `frontend/` as the project root and Vite as the framework. Set `VITE_API_BASE_URL` to the public HTTPS origin of the backend before building. The `vercel.json` rewrite keeps SPA routes working on refresh. Configure the backend's `FRONTEND_ORIGIN` to the exact Vercel site origin. See [deployment notes](../krickbuzz-codex-handoff/docs/DEPLOYMENT.md) for backend, database, SMTP and current hosting limits.
