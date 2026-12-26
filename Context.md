# Briefly – Project Context for the AI Assistant

**Briefly** is a mobile app that explains German official letters in plain English: what the letter is about, what to do, the deadline, the amount, and where the responsible office is. The project name is **Briefly**; do not use any other name in code, docs or commit messages.

## Mandatory rules
- Every interaction is logged in `docs/milestones/M<core>.md` by the script `.claude/hooks/ticket.cjs`, following [`docs/documentation-rules.md`](docs/documentation-rules.md). Do not write log entries yourself.
- Never commit secrets. API keys live in `.env` (see `.env.example`).
- Use only the fictional letters in `docs/samples/`; never real personal data.

## Sources of truth
| Topic | File |
|-------|------|
| Use case, tech stack with **pinned versions**, external APIs, risks | [`docs/project-overview.md`](docs/project-overview.md) |
| Functional / non-functional requirements (FR-xx, NFR-xx) | [`docs/requirements.md`](docs/requirements.md) |
| Milestones, IDs and dates | [`docs/timeline.md`](docs/timeline.md) |
| Services, **endpoint names**, AI output schema and its edge-case rules | [`docs/architecture/architecture.md`](docs/architecture/architecture.md) |
| Prompt log rules | [`docs/documentation-rules.md`](docs/documentation-rules.md) |
| German terms | [`docs/glossary.md`](docs/glossary.md) |
| Sample letters and expected JSON | [`docs/samples/`](docs/samples/README.md) |

## Key constraints
- Gemini model IDs: **`gemini-3.6-flash`** (main) and **`gemini-3.5-flash-lite`** (fallback after two HTTP 429 or 503 in a row). Both are pinned and read from `GEMINI_MODEL` and `GEMINI_FALLBACK_MODEL`, never hard-coded elsewhere.
- Backend: Java 21, Spring Boot 4.2.1, Spring Cloud 2026.0.1. App: Flutter 3.50.4. Do not change versions without updating `docs/project-overview.md` first.
- Endpoint paths must match `architecture.md` §1.5 exactly. If code and docs disagree, ask the developer instead of guessing.
