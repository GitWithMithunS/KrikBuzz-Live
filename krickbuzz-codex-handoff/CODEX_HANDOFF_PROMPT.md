# First Codex task — Krickbuzz Live repository handover

Use **Plan Mode** for this first task.

Read `AGENTS.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/ARCHITECTURE.md`, `docs/DECISIONS.md` and `docs/PROGRESS.md`.

## Strict instruction: audit only

Do not implement application features yet. Do not perform broad refactors. Do not overwrite files. Do not install or upgrade dependencies unless I approve the plan.

First inspect the actual current repository and Git working tree, including any manual edits. The saved files on disk are authoritative. Preserve all uncommitted changes. Never use destructive Git commands.

## Report

1. Actual folder tree (omit generated folders such as `node_modules` and `target`).
2. Actual frontend/backend versions and dependencies from the project files.
3. Whether the backend Maven build and frontend lint/build pass; run safe verification commands if appropriate.
4. Whether Springdoc is compatible with the current Spring Boot version and whether its version is explicitly declared.
5. Whether logging is already provided and whether Lombok annotation processing is configured.
6. Whether Tailwind v4 and Vite plugin are configured correctly.
7. Whether Vite proxies `/api` and WebSocket `/ws` correctly.
8. Whether `.gitignore`, README and environment configuration are safe and sufficient.
9. Naming inconsistencies, especially Maven group ID versus Java package.
10. Any other setup blockers.

## Plan proposal

Propose a minimal Phase 0 cleanup plan and list exact files that would change. Separate mandatory fixes from optional improvements. Do not apply changes yet.

Then review Phase 1 and list the unresolved product/architecture decisions that need my input. In particular:
- T20/ODI/Test simulator lifecycle and match reset behavior.
- Scope of Test match rules.
- Secure initial ADMIN provisioning.
- AI provider availability and provider-outage behavior.
- Ball event fields, over numbering and error response conventions.

Ask concise, specific questions only for decisions that truly block the design. Do not ask me to repeat information already in the repository or this handoff.

Wait for my approval before editing files or implementing features.

## Working style for all later tasks

- Use Plan Mode for every substantial phase.
- Work only on the approved phase/task.
- Re-read files and `git diff` before changes so my direct edits are incorporated.
- I may edit code manually in VS Code or IntelliJ between turns. Always treat the saved workspace as source of truth.
- If a manual edit conflicts with your plan, explain and ask; do not silently overwrite it.
- After approval, implement in small steps, run tests, report exact results, and update progress/decision docs.
- Stop at each phase gate and wait for approval before moving on.
