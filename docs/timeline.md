# Briefly – Project Timeline and Milestones

## 1. Planning Principles
- **Realistic capacity:** about **12–15 hours per week** next to other courses and a part-time job. Around Christmas and New Year, capacity is **reduced to ~50%**, and 24–26.12 and 31.12–01.01 are days off.
- **Build a thin path end-to-end first:** one letter should travel the full path (App → Gateway → Services → Gemini → back) as early as possible. Features are added after that, not before.
- **Every check-in is a hard deadline.** The slides are due on the **Sunday before** each check-in, so each milestone must be finished by **Saturday**, not Tuesday.
- **Each check-in topic gets its own milestone** finished just before that check-in, so the live demo always shows something new and working.
- **Buffers are planned, not hoped for:** two explicit buffer windows absorb delays (see section 4).
- **Milestone IDs match the prompt-log files:** core ID → `docs/milestones/M<core>.md`; sub-IDs (e.g. 2.1) are logged inside that file (`M2.md`), never in a file of their own.

## 2. Fixed Course Dates
| Date | Day | Event | What has to be ready |
|------|-----|-------|----------------------|
| 13.12.2026 | Sun | Slides deadline Check-In I | Slides uploaded |
| **15.12.2026** | Tue | **Check-In I** | Description, use case, target group, APIs + live part |
| 18.12.2026 | Fri | Registration deadline consultation 1 | – |
| 22.12.2026 | Tue | Consultation 1 (optional) | Architecture questions |
| 03.01.2027 | Sun | Slides deadline Check-In II | Slides uploaded |
| **05.01.2027** | Tue | **Check-In II** (remote) | Architecture + API orchestration + live part |
| 08.01.2027 | Fri | Registration deadline consultation 2 | – |
| 12.01.2027 | Tue | Consultation 2 (optional) | App + validation questions |
| 17.01.2027 | Sun | Slides deadline Check-In III | Slides uploaded |
| **19.01.2027** | Tue | **Check-In III** | API validation + error handling + live part |
| 22.01.2027 | Fri | Registration deadline consultation 3 | – |
| 26.01.2027 | Tue | Consultation 3 (optional) | Feedback on the full app |
| 31.01.2027 | Sun | Slides deadline Check-In IV | Slides uploaded |
| **02.02.2027** | Tue | **Check-In IV** | Prompting, context engineering, API/LLM reflection + live part |
| **16.02.2027** | Tue | **Final submission** | Code, documentation, prompt logs |
| **02.03.2027** | Tue | **Final presentation** | Presentation + demo |

## 3. Milestones in Detail

### M1 – Concept, AI Feasibility and Check-In I · 10.12 – 15.12.2026
**Goal:** The idea is defined, and Gemini is *proven* to work on real-looking letters before any code is written.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 1.0 | 10.12 | Idea selection and requirements document | This document exists |
| 1.1 | 11.12 – 12.12 | Create **8–10 sample letters** (fictional, no real personal data) across types: tax, broadcasting fee, health insurer, foreigners' office, city office | Sample letters as PDF/images + typed text in `docs/samples/` |
| 1.2 | 12.12 | Prompt prototype in Google AI Studio: letter text → JSON (schema from `architecture/architecture.md` §1.6–1.7) | JSON comes back correctly for at least 5 of the samples; prompt saved |
| 1.3 | 12.12 – 13.12 | **Check-In I slides** (2–3 content slides): problem, target group, use case, APIs | Slides uploaded on **Sun 13.12** |
| 1.4 | 14.12 | Repository setup: folder structure, `.gitignore`, `.env.example`, `docs/documentation-rules.md`, `Context.md` / `CLAUDE.md` for Claude Code | Repo pushed; first log entry in `M1.md` |
| – | **15.12** | **Check-In I** · *Live part:* AI Studio turning a sample letter into JSON | Presented |

### M2 – Backend Foundation and First End-to-End Path · 16.12 – 23.12.2026
**Goal:** All services run in Docker, and **one letter can travel from Postman through the gateway to Gemini and back.**

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 2.0 | 16.12 – 17.12 | Multi-module Spring Boot project: gateway + 4 service skeletons, PostgreSQL, Docker Compose, health endpoints, Swagger UI per service | `docker compose up` starts everything; all `/actuator/health` return UP |
| 2.1 | 18.12 – 20.12 | AI Analysis Service: Gemini call with JSON schema, response DTO, **mock mode** (switch via config) | `POST /internal/analyse` returns structured JSON for a sample letter, both in mock and real mode |
| 2.2 | 21.12 – 23.12 | Document Service: store letters (JPA), call AI service via OpenFeign, gateway routing | `POST /api/documents` via gateway stores the letter + analysis in the DB |
| – | 18.12 / 22.12 | Register for and (optionally) attend consultation 1 | Architecture feedback noted |

### Holiday window · 24.12 – 26.12.2026 → **off**

### M3 – Remaining Services and Orchestration · 27.12.2026 – 03.01.2027
**Goal:** The full backend orchestration works and the Check-In II story is ready. (Reduced capacity: holidays.)

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 3.0 | 27.12 – 29.12 | Location Service: Nominatim geocoding + Overpass opening hours, 1 req/s throttle, User-Agent header, DB cache | `GET /api/offices?query=Finanzamt Hildesheim` returns address, coordinates and (if available) opening hours |
| 3.1 | 29.12 – 30.12 | Deadline Service: store deadlines, `.ics` download | The `.ics` file opens correctly in Google Calendar / Outlook |
| – | 31.12 – 01.01 | **off** | – |
| 3.2 | 02.01 | Orchestration in the Document Service: AI → Deadline → Location, combined response; Postman collection | One request returns the full result; Postman collection committed |
| 3.3 | 02.01 – 03.01 | **Check-In II slides:** architecture diagram, orchestration flow (sequence diagram) | Slides uploaded on **Sun 03.01** |
| – | **05.01** | **Check-In II** (remote) · *Live part:* Postman request through the gateway, then Swagger UI + logs showing the service calls | Presented |

### M4 – Flutter App (MVP) · 05.01 – 13.01.2027
**Goal:** A real user flow on the phone: photo → result screen → map → calendar.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 4.0 | 05.01 – 07.01 | Flutter project, navigation, camera/gallery, **ML Kit OCR** | The app shows recognised text from a photographed sample letter |
| 4.1 | 07.01 – 09.01 | API client to the gateway, loading states, result screen (summary, action, deadline, amount, documents) | Photo → result screen works on a real phone |
| 4.2 | 10.01 – 13.01 | Office map (flutter_map), "Add to calendar" (`.ics`), letter history with open/done status | FR-01 to FR-09 (MVP) are fulfilled |
| – | 08.01 / 12.01 | Register for and (optionally) attend consultation 2 | Feedback noted |

### M5 – API Validation and Error Handling · 11.01 – 17.01.2027
**Goal:** The system behaves well when things go wrong. *(Runs partly in parallel with 4.2: backend in the morning, app in the evening.)*

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 5.0 | 11.01 – 13.01 | Validate Gemini output with Bean Validation; retry once on invalid JSON; confidence threshold | Invalid AI responses never reach the database |
| 5.1 | 13.01 – 15.01 | **Resilience4j:** retry with backoff for HTTP 429, circuit breaker + timeouts for Gemini, Nominatim and Overpass; global exception handler with a uniform error format | Simulated failures (wrong key, offline API, 429) produce clean error responses |
| 5.2 | 14.01 – 15.01 | Error and empty states in the app (no network, analysis failed, office not found) | No crash or blank screen in any tested failure case |
| 5.3 | 15.01 – 16.01 | Input validation on all public endpoints + basic integration tests | Tests pass; validation errors return HTTP 400 with clear messages |
| 5.4 | 16.01 – 17.01 | **Check-In III slides** | Slides uploaded on **Sun 17.01** |
| – | **19.01** | **Check-In III** · *Live part:* break things on purpose (mock 429, invalid JSON, API offline) and show how the system reacts | Presented · **MVP feature freeze** |

### M6 – Prompt Engineering and AI Quality · 20.01 – 31.01.2027
**Goal:** Measurable AI quality and the story for Check-In IV.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 6.0 | 20.01 – 22.01 | **Evaluation set:** expected values (deadline, amount, sender, type) for every sample letter + a small evaluation script | Baseline accuracy measured (e.g. "deadline correct in 7/10") |
| 6.1 | 22.01 – 26.01 | Prompt iterations: system instruction, few-shot examples, date rules (e.g. "within 4 weeks of receipt"), compare text-only vs. image fallback (FR-10) | Accuracy improved and documented for each prompt version |
| 6.2 | 26.01 – 28.01 | Caching by text hash (FR-11); log token usage and requests per day | The same letter is never sent to Gemini twice |
| 6.3 | 28.01 – 29.01 | Write down prompting strategies and context-engineering notes (how Claude Code was guided: `CLAUDE.md`, rules, context files) | Notes ready for documentation section 4 |
| 6.4 | 30.01 – 31.01 | **Check-In IV slides** | Slides uploaded on **Sun 31.01** |
| – | 22.01 / 26.01 | Register for and (optionally) attend consultation 3 | Feedback on the full app noted |
| – | **02.02** | **Check-In IV** · *Live part:* compare prompt versions on the same letter + show the accuracy table | Presented |

### M7 – Polish and Bonus Features · 03.02 – 09.02.2027
**Goal:** Better grades for "Polish" and "Bonus". **Only start this if M1–M6 are complete.**

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 7.0 | 03.02 – 05.02 | UI/UX polish: consistent design, app icon, onboarding screen, "not legal advice" disclaimer | The app looks finished on a real device |
| 7.1 | 05.02 – 07.02 | **One** bonus feature: follow-up questions (FR-13) **or** multi-language summary (FR-15) | Feature works in the demo |
| 7.2 | 07.02 – 09.02 | **Demo video** (2–3 min): full flow from a letter to the calendar entry | Video recorded and linked in the README |

### M8 – Documentation and Final Submission · 06.02 – 16.02.2027
**Goal:** A complete and correct submission (documentation counts for **40%** of the grade).

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 8.0 | 06.02 – 10.02 | Fill in the documentation template: description, architecture diagram, API overview, developer diary (3.1), reflection (4), lessons learned (5), future work (6), self-evaluation (7) | All template sections filled; diagram matches the code |
| 8.1 | 10.02 – 11.02 | Check prompt logs: one file per core milestone, correct IDs, code replaced by `##CODE##` | `docs/milestones/M1.md` – `M8.md` complete and linked in section 3.2 |
| 8.2 | 11.02 – 12.02 | README: setup in under 5 commands, `.env.example`, Postman collection, screenshots | A clean clone can be started using the README alone |
| 8.3 | **13.02** | **Code freeze** + final test run on a clean machine/clone | Everything runs; no secrets in the repository |
| – | 14.02 – 15.02 | **Buffer** | – |
| – | **16.02** | **Final submission** | Submitted |

### M9 – Final Presentation · 17.02 – 02.03.2027
| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 9.0 | 17.02 – 23.02 | Final slides using the course template (no "AI slop" slides) | Draft slides ready |
| 9.1 | 24.02 – 28.02 | Rehearse twice with a timer; prepare a backup (demo video + screenshots) in case the live demo fails | Talk fits the time limit |
| – | **02.03** | **Final presentation** | Presented |

## 4. Buffers and Fallback Plan
| Buffer | When | Use it for |
|--------|------|-----------|
| Buffer A | 31.12 – 04.01 (partly) | Catching up on M3 if the holidays take more time than planned |
| Buffer B | 14.02 – 15.02 | Last fixes before submission |
| Built-in | M7 is optional | If anything is late, **M7 is shortened first**. M5, M6 and M8 are never cut. |

**If you fall behind,** cut in this order: bonus feature (7.1) → reminders (FR-12) → image fallback (FR-10) → letter history (FR-09, keep only the latest letter). Never cut: the gateway, orchestration, validation, error handling or the documentation.

## 5. Weekly Routine
- **Every session:** work with Claude Code and log the session in the core milestone file `M<core>.md` (e.g. work on 3.2 → `M3.md`).
- **Every Saturday:** update the developer diary table (template 3.1): date, activity, result, issues.
- **Every Sunday before a check-in:** upload the slides.
