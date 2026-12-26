# Briefly – Project Timeline and Milestones

## 1. Planning Principles
- **Realistic capacity:** about **12–15 hours per week** next to other courses and a part-time job. Around Christmas and New Year, capacity is **reduced to ~50%**, and 24–26.12 and 31.12–01.01 are days off.
- **Build a thin path end-to-end first:** one letter should travel the full path (App → Gateway → Services → Gemini → back) as early as possible. Features are added after that, not before.
- **Every check-in is a hard deadline.** The slides are due on the **Sunday before** each check-in, so each milestone must be finished by **Saturday**, not Tuesday.
- **Each check-in topic gets its own milestone** finished just before that check-in, so the live demo always shows something new and working.
- **Buffers are planned, not hoped for:** two explicit buffer windows absorb delays (see section 4).
- **Milestone IDs match the prompt-log files:** core ID → `docs/milestones/M<core>.md`; sub-IDs (e.g. 2.1) are logged inside that file (`M2.md`), never in a file of their own.

**A milestone ID is closed when:**
1. Every point of its definition of done is answered with "yes" and the measured result (for example "10 of 10") is in the hand-over. A point that was not checked counts as "no".
2. For code: all automated tests pass, and `architecture.md` matches the code.
3. Open points are either solved or moved to a named later milestone ID.

Definitions that name sample letters use the 10 letters in `docs/samples/`. A course date counts as done when the slides are uploaded or the presentation was given, including its live part.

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

**Milestone is done when:** at least 5 sample letters are correctly turned into JSON by Gemini, and Check-In I is presented. **Closed on 26.12.2026.**

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 1.0 | 10.12 | Idea selection and requirements document | `project-overview.md`, `requirements.md` and this timeline exist. Every milestone ID has a date, an activity and a definition of done that can be answered with yes or no. Every FR and NFR has a place in section 6. **Closed.** |
| 1.1 | 11.12 – 12.12 | Create **8–10 sample letters** (fictional, no real personal data) across types: tax, broadcasting fee, health insurer, foreigners' office, city office | At least 8 fictional letters covering all 5 sender types are in `docs/samples/`, each as PDF, typed text and expected JSON. None contains real personal data. **Closed.** |
| 1.2 | 12.12 | Prompt prototype in Google AI Studio: letter text → JSON (schema from `architecture/architecture.md` §1.6–1.7) | The JSON is correct for at least 5 sample letters (`check_prompt.py` passes and the text was read by hand); prompt and schema are saved in `docs/prompts/`. **Closed.** |
| 1.3 | 12.12 – 13.12 | **Check-In I slides** (2–3 content slides): problem, target group, use case, APIs | 2–3 content slides cover the problem, target group, use case and APIs; uploaded on **Sun 13.12**. **Closed.** |
| 1.4 | 14.12 | Repository setup: folder structure, `.gitignore`, `.env.example`, `docs/documentation-rules.md`, `Context.md` / `CLAUDE.md` for Claude Code | Repo pushed with all listed files; Git ignores `.env`; first log entry in `M1.md`. **Closed.** |
| – | **15.12** | **Check-In I** · *Live part:* AI Studio turning a sample letter into JSON | Presented. **Closed.** |

### M2 – Backend Foundation and First End-to-End Path · 16.12 – 23.12.2026
**Goal:** All services run in Docker, and **one letter can travel from Postman through the gateway to Gemini and back.**

**Milestone is done when:** 10 of 10 sample letters are stored with their analysis through the gateway in mock mode, and at least 1 in real mode.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 2.0 | 16.12 – 17.12 | Multi-module Spring Boot project: gateway + 4 service skeletons, PostgreSQL, Docker Compose, health endpoints, Swagger UI per service | `docker compose up` starts all 6 containers; all 5 `/actuator/health` return UP; Swagger UI opens for all 4 services |
| 2.1 | 18.12 – 20.12 | AI Analysis Service: Gemini call with JSON schema, response DTO, **mock mode** (switch via config) | `POST /internal/analyse` returns the expected JSON for 10 of 10 sample letters in mock mode and a valid, correct answer for at least 1 letter in real mode; an answer that breaks a schema rule is rejected (tests) |
| 2.2 | 21.12 – 23.12 | Document Service: store letters (JPA), call AI service via OpenFeign, gateway routing | `POST /api/documents` via gateway returns HTTP 201 and stores the letter + analysis in the DB for 10 of 10 sample letters in mock mode (`tools/smoke-test/check_backend.py` passes) |
| – | 18.12 / 22.12 | Register for and (optionally) attend consultation 1 | Attended: questions and answers are in the developer diary. Not attended: noted there as skipped |

### Holiday window · 24.12 – 26.12.2026 → **off**

### M3 – Remaining Services and Orchestration · 27.12.2026 – 03.01.2027
**Goal:** The full backend orchestration works and the Check-In II story is ready. (Reduced capacity: holidays.)

**Milestone is done when:** 10 of 10 sample letters return the combined result with one request, all 7 public endpoints work through the gateway, and Check-In II is presented.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 3.0 | 27.12 – 29.12 | Location Service: Nominatim geocoding + Overpass opening hours, 1 req/s throttle, User-Agent header, DB cache, gateway route | Through the gateway, `GET /api/offices?query=Finanzamt Hildesheim` returns address, coordinates and (if in OSM) opening hours. Each of the 5 office names in the sample letters returns the right office or a clear "not found", never a wrong office. Tests show at most 1 Nominatim request per second, the User-Agent header, and 0 external requests for a repeated query |
| 3.1 | 29.12 – 30.12 | Deadline Service: store deadlines, `.ics` download, gateway route | Through the gateway, the `.ics` file for a sample letter opens in Google Calendar or Outlook with the right title and date; an unknown ID returns HTTP 404 |
| – | 31.12 – 01.01 | **off** | – |
| 3.2 | 02.01 | Orchestration in the Document Service: AI → Deadline → Location, combined response; the remaining letter endpoints (list, read one, change status); Postman collection | One request returns analysis, deadline and office for 10 of 10 sample letters in mock mode. A letter without a deadline (02) or office (03) returns `null` for that part, not an error. Listing letters, reading one and changing its status work through the gateway. The committed Postman collection has a working request for each of the 7 public endpoints |
| 3.3 | 02.01 – 03.01 | **Check-In II slides:** architecture diagram, orchestration flow (sequence diagram) | The slides show the architecture diagram and the sequence diagram, both matching the code; uploaded on **Sun 03.01** |
| – | **05.01** | **Check-In II** (remote) · *Live part:* Postman request through the gateway, then Swagger UI + logs showing the service calls | Presented |

### M4 – Flutter App (MVP) · 05.01 – 13.01.2027
**Goal:** A real user flow on the phone: photo → result screen → map → calendar.

**Milestone is done when:** FR-01 to FR-09 are 9 of 9 passed on a real phone.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 4.0 | 05.01 – 07.01 | Flutter project, navigation, camera/gallery, **ML Kit OCR** | On a real phone, a photo can be taken and picked from the gallery. For at least 4 of 5 photographed sample letters, the recognised text contains the deadline and amount exactly as printed |
| 4.1 | 07.01 – 09.01 | API client to the gateway, loading states, result screen (summary, action, deadline, amount, documents) | On a real phone with the backend in mock mode, 5 of 5 photographed sample letters reach the result screen with all five parts filled as expected. A loading state is visible, a missing value is shown as "not found", and the "not legal advice" note is on every result (NFR-08) |
| 4.2 | 10.01 – 13.01 | Office map (flutter_map), "Add to calendar" (`.ics`), letter history with open/done status | Each of FR-01 to FR-09 is checked once on a real phone and marked as passed in the hand-over (9 of 9) |
| – | 08.01 / 12.01 | Register for and (optionally) attend consultation 2 | Attended: questions and answers are in the developer diary. Not attended: noted there as skipped |

### M5 – API Validation and Error Handling · 11.01 – 17.01.2027
**Goal:** The system behaves well when things go wrong. *(Runs partly in parallel with 4.2: backend in the morning, app in the evening.)*

**Milestone is done when:** every simulated failure returns a clear error with 0 crashes and 0 invalid rows in the database, and Check-In III is presented.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 5.0 | 11.01 – 13.01 | Validate Gemini output with Bean Validation; retry once on invalid JSON; confidence threshold | Tests show that 100% of the invalid answer cases (at least one per rule in `architecture.md` §1.6–1.7) store 0 rows, that invalid JSON is retried exactly once, and that `confidence` below 0.5 leads to the "please check the original letter" warning |
| 5.1 | 13.01 – 15.01 | **Resilience4j:** retry with backoff for HTTP 429, circuit breaker + timeouts for Gemini, Nominatim and Overpass; global exception handler with a uniform error format | Simulated failures for each external API (offline, timeout, HTTP 429, and a wrong key for Gemini) and one stopped backend service all return the uniform error format with the right status, with 0 crashes and no request above the time limits (NFR-02) |
| 5.2 | 14.01 – 15.01 | Error and empty states in the app (no network, analysis failed, office not found) | All 3 cases (no network, analysis failed, office not found) show a clear message and a way to continue on a real phone; 0 crashes and 0 blank screens |
| 5.3 | 15.01 – 16.01 | Input validation on all public endpoints, simple token check and CORS in the gateway + basic integration tests | Every public endpoint has at least one test with valid and one with invalid input; invalid input returns HTTP 400 naming the field; a request without a valid token returns HTTP 401; all backend tests pass with 0 failures |
| 5.4 | 16.01 – 17.01 | **Check-In III slides** | The slides cover API validation and error handling with at least one real error response; uploaded on **Sun 17.01** |
| – | **19.01** | **Check-In III** · *Live part:* break things on purpose (mock 429, invalid JSON, API offline) and show how the system reacts | Presented · **MVP feature freeze** |

### M6 – Prompt Engineering and AI Quality · 20.01 – 31.01.2027
**Goal:** Measurable AI quality and the story for Check-In IV.

**Milestone is done when:** deadline and amount are correct for 10 of 10 sample letters, the other fields for at least 9 of 10, and Check-In IV is presented.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 6.0 | 20.01 – 22.01 | **Evaluation set:** expected values (deadline, amount, sender, type) for every sample letter + a small evaluation script | One command compares all 10 sample letters. A table shows the baseline per field (deadline, amount, sender, type, office) as "x of 10" for the main and the fallback model, plus the median response time |
| 6.1 | 22.01 – 26.01 | Prompt iterations: system instruction, few-shot examples, date rules (e.g. "within 4 weeks of receipt"), compare text-only vs. image fallback (FR-10) | At least 2 prompt versions are measured on the same 10 letters and models. Target for the best version: deadline and amount 10 of 10, every other field at least 9 of 10, 0 invented deadlines, letter 10 correct with the fallback model, median response time under 10 s (NFR-05). Text and image input are compared on at least 3 letters (FR-10). A missed target is written down with its reason |
| 6.2 | 26.01 – 28.01 | Caching by text hash (FR-11); log token usage and requests per day | Sending the same letter twice causes exactly 1 Gemini request (test); the log shows tokens per request and requests per day, and the daily count stays within the free tier (NFR-01) |
| 6.3 | 28.01 – 29.01 | Write down prompting strategies and context-engineering notes (how Claude Code was guided: `CLAUDE.md`, rules, context files) | Notes are saved in `docs/` and describe the prompt versions with their results, and the use of `CLAUDE.md`, rules and context files, each with one real example |
| 6.4 | 30.01 – 31.01 | **Check-In IV slides** | The slides show the accuracy table of 6.1 and one before/after example of a prompt change; uploaded on **Sun 31.01** |
| – | 22.01 / 26.01 | Register for and (optionally) attend consultation 3 | Attended: questions and answers are in the developer diary. Not attended: noted there as skipped |
| – | **02.02** | **Check-In IV** · *Live part:* compare prompt versions on the same letter + show the accuracy table | Presented |

### M7 – Polish and Bonus Features · 03.02 – 09.02.2027
**Goal:** Better grades for "Polish" and "Bonus". **Only start this if M1–M6 are complete.**

**Milestone is done when:** the polished app and the demo video pass their checks; the bonus feature (7.1) may be cut (section 4).

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 7.0 | 03.02 – 05.02 | UI/UX polish: consistent design, app icon, onboarding screen, "not legal advice" disclaimer | Every screen uses the same theme; the app has its own icon and an onboarding screen; the disclaimer is on every result. One person outside the project gets from photo to result without help |
| 7.1 | 05.02 – 07.02 | **One** bonus feature: follow-up questions (FR-13) **or** multi-language summary (FR-15) | The feature works 3 times in a row with sample letters on a real phone, has at least 1 automated test, and also works in mock mode |
| 7.2 | 07.02 – 09.02 | **Demo video** (2–3 min): full flow from a letter to the calendar entry | The video is 2–3 min long, shows photo, result, map and calendar entry with a sample letter, and opens from the README link without a login |

### M8 – Documentation and Final Submission · 06.02 – 16.02.2027
**Goal:** A complete and correct submission (documentation counts for **40%** of the grade).

**Milestone is done when:** a clean clone runs from the README alone with 0 failing tests and 0 secrets, and the project is submitted by 16.02.2027.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 8.0 | 06.02 – 10.02 | Fill in the documentation template: description, architecture diagram, API overview, developer diary (3.1), reflection (4), lessons learned (5), future work (6), self-evaluation (7) | Template sections 1–7 have no empty field or placeholder; the diagrams show the same services and endpoints as the code |
| 8.1 | 10.02 – 11.02 | Check prompt logs: one file per core milestone, correct IDs, code replaced by `##CODE##` | `docs/milestones/M1.md` – `M8.md` exist, every entry has a valid ID from this timeline and contains no code, and all 8 files are linked in section 3.2 |
| 8.2 | 11.02 – 12.02 | README: setup in under 5 commands, `.env.example`, Postman collection, screenshots | A clean clone starts with the README alone in fewer than 5 commands and passes the smoke test; the README links the Postman collection and has at least 3 screenshots |
| 8.3 | **13.02** | **Code freeze** + final test run on a clean machine/clone | On a clean clone, all tests and the smoke test pass with 0 failures; a search of the whole Git history finds 0 keys or passwords; the final commit is tagged |
| – | 14.02 – 15.02 | **Buffer** | – |
| – | **16.02** | **Final submission** | Submitted |

### M9 – Final Presentation · 17.02 – 02.03.2027

**Milestone is done when:** 2 timed rehearsals are within the limit, and the final presentation is given on 02.03.2027.

| ID | Dates | Activity | Definition of done |
|----|-------|----------|-------------------|
| 9.0 | 17.02 – 23.02 | Final slides using the course template (no "AI slop" slides) | The slides use the course template and cover the problem, architecture, AI results, lessons learned and demo; every number in them is found in the documentation |
| 9.1 | 24.02 – 28.02 | Rehearse twice with a timer; prepare a backup (demo video + screenshots) in case the live demo fails | 2 timed rehearsals stay within the time limit set by the course; the demo video and screenshots open offline |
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

## 6. Requirement Coverage
Every requirement of [`requirements.md`](requirements.md) belongs to the milestone that proves it.

| Requirement | Proven in |
|-------------|-----------|
| FR-01, FR-02 (photo, text recognition) | 4.0 |
| FR-03 (analysis with Gemini) | 2.1, 2.2 |
| FR-04 (validated AI output) | 2.1, 5.0 |
| FR-05 (result screen) | 4.1 |
| FR-06 (`.ics` export) | 3.1, 4.2 |
| FR-07 (office search) | 3.0 |
| FR-08 (office map) | 4.2 |
| FR-09 (history, open/done) | 3.2 (endpoints), 4.2 (app) |
| FR-10 (image fallback) | 6.1 (comparison; built into the app only if the image gives better results) |
| FR-11 (cache) | 6.2 |
| FR-12 (reminders) | Not scheduled. Only if M7 has time left; second in the cut order of section 4 |
| FR-13 or FR-15 (follow-up questions or languages) | 7.1 (one of them) |
| FR-14 (draft reply) | Not planned |
| FR-16 (demo video) | 7.2 |
| NFR-01 (free tiers) | 6.2 |
| NFR-02 (HTTP 429) | 2.1 (fallback model), 5.1 |
| NFR-03 (privacy) | 1.1 (sample letters), 4.0 (photo stays on the phone) |
| NFR-04 (no secrets) | 1.4, 8.3 |
| NFR-05 (about 10 seconds) | 6.0 (measured), 6.1 (target) |
| NFR-06 (separate services with OpenAPI) | 2.0 |
| NFR-07 (mock mode) | 2.1 |
| NFR-08 (simple UI, disclaimer) | 4.1, 7.0 |
