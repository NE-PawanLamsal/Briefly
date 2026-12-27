## 1. Architecture

### 1.1 Architecture Style
The backend follows a **microservice architecture**. The Flutter app talks only to the **API Gateway**. The gateway routes each request to the responsible service. Each service owns one task and, where needed, its own database schema. The **Analysis Orchestrator** inside the Document Service coordinates the steps of a letter analysis (AI → deadline → location).

### 1.2 Services
| Service | Type | Responsibility | Data |
|---------|------|---------------|------|
| **API Gateway** | Gateway | Single entry point, routing, simple token authentication, CORS | – |
| **Document Service** | Microservice (orchestrator) | Receives letters, coordinates the analysis flow, stores letters and results, manages status (open/done), history | `documents` DB |
| **AI Analysis Service** | Microservice | The only service that talks to Gemini. Builds prompts, requests structured JSON, validates the response, caching, mock mode, 429 handling | `analysis_cache` DB |
| **Deadline Service** | Microservice | Stores deadlines, generates `.ics` files, (optional) reminders | `deadlines` DB |
| **Location Service** | Microservice | Finds the office through Nominatim and Overpass, returns address, coordinates and opening hours, caches results | `locations` cache |

### 1.3 System Architecture Diagram
![Alt text](diagrams/architecture.png)

### 1.4 Analysis Flow (Sequence)

![Alt text](diagrams/sequence.png)

### 1.5 Core Endpoints
This table is the single source of truth for endpoint names. The sequence diagram (`diagrams/sequence.puml`), the timeline and the code must use exactly these paths. `/api/**` paths are public and routed by the API Gateway. `/internal/**` paths are only called service-to-service and are **not** routed by the gateway.

| Service | Method | Endpoint | Description |
|---------|--------|----------|-------------|
| Document | POST | `/api/documents` | Submit a new letter (text, optional image) and start the analysis |
| Document | GET | `/api/documents` | List all letters of the user |
| Document | GET | `/api/documents/{id}` | Get one letter with its analysis |
| Document | PATCH | `/api/documents/{id}/status` | Mark as open/done |
| AI Analysis | POST | `/internal/analyse` | Analyse letter text and return validated JSON |
| Deadline | POST | `/api/deadlines` | Create a deadline |
| Deadline | GET | `/api/deadlines/{id}/ics` | Download the calendar file |
| Location | GET | `/api/offices?query=...&city=...` | Find an office with address and opening hours |

**`POST /api/documents`**
- Request: `{"text": "<letter text>"}`, not blank, at most 20,000 characters. The optional image follows with FR-10.
- Response: HTTP 201 with the combined result, called a *letter* below: `id`, `status` (`OPEN` or `DONE`), `createdAt`, `text`, `analysis` (the JSON of §1.6), `deadline` and `office`.
- `deadline` has `id` (for the calendar file), `title` and `date`. The orchestrator creates it with `POST /api/deadlines` if `analysis.deadline` is a date. Otherwise it is `null`.
- `office` has `name`, `address`, `latitude`, `longitude` and `openingHours`. The orchestrator searches it with `analysis.officeSearchQuery`. It is `null` if there is no search query or no matching office.
- If the Deadline or Location Service fails, the letter is still stored and that part is `null`. The app can tell: `analysis.deadline` or `analysis.officeSearchQuery` is set, but `deadline` or `office` is `null`. Such an `office` means "not found or not available right now". The search is not repeated later for a stored letter, but the app can call `GET /api/offices` or `POST /api/deadlines` itself.
- The letter is stored only after the analysis succeeded. A failed analysis stores nothing and returns 429, 502, 503 or 504 with the meaning below, in the same error format.

**`GET /api/documents`**
- Response: HTTP 200 with a list of all letters, the newest first (`[]` if there are none).

**`GET /api/documents/{id}`**
- Response: HTTP 200 with the letter. An unknown `id` returns 404.

**`PATCH /api/documents/{id}/status`**
- Request: `{"status": "DONE"}` or `{"status": "OPEN"}`. Any other value returns 400, an unknown `id` 404.
- Response: HTTP 200 with the changed letter.

**`POST /api/deadlines`**
- Request: `title` (required, at most 200 characters), `date` (required, `YYYY-MM-DD`, may be in the past) and `description` (optional, at most 5,000 characters).
- Response: HTTP 201 with `id`, `title`, `date` and `description`. Invalid input returns 400.

**`GET /api/deadlines/{id}/ics`**
- Response: a `text/calendar` file (RFC 5545) with one all-day event. An unknown `id` returns 404.
- Every deadline keeps its own calendar ID (`UID`), so calendar apps can recognise the same event when the file is imported again.

**`GET /api/offices`**
- Request: `query` (required, at most 200 characters) and `city` (optional; added to the search if `query` does not contain it).
- Response: HTTP 200 with `name`, `address`, `latitude`, `longitude` and `openingHours` (OpenStreetMap format such as `Mo-Fr 08:00-12:00`, or `null` if unknown).
- HTTP 404 means "no matching office". A result counts only if it is an office or public building, its name contains the first search word, and all other words are in its name or address. If several places fit equally well (for example "Finanzamt Berlin"), the answer is also 404, because a wrong office is worse than none.
- Steps: cache, Nominatim (address and coordinates), Overpass (opening hours of the same name within 150 m). If only Overpass fails, the office is returned without opening hours.
- The cache keeps every result, also "not found", for 30 days. Errors are not cached. Nominatim gets at most one request per second.
- Errors use the same format as below: 400, 429, 502, 503 or 504.

**`POST /internal/analyse`**
- Request: `{"text": "<letter text>"}`, not blank, at most 20,000 characters. Response: the JSON of §1.6.
- Errors use Spring's standard `ProblemDetail` JSON (`application/problem+json` with `status`, `title`, `detail`):

| Status | Meaning |
|--------|---------|
| 400 | The text is missing, blank or too long |
| 429 | The Gemini limit is reached, for the fallback model too |
| 502 | Gemini rejected the request, or its answer broke a rule of §1.6–1.7 |
| 503 | Gemini is overloaded (the fallback model too) or cannot be reached |
| 504 | Gemini did not answer within 60 seconds |

- `AI_MODE=mock` (default) returns the saved answer of the matching sample letter from `docs/samples/`. Any other text gets `sender` = `"Unknown"` and `confidence` = 0. `AI_MODE=gemini` calls Gemini with the prompt from `docs/prompts/`. Answers from both modes pass the same checks.
- **Fallback model:** the service starts with `GEMINI_MODEL`. An HTTP 429 or 503 is retried immediately. After two of them in a row, also across two letters, the service uses `GEMINI_FALLBACK_MODEL` until it is restarted. A successful answer sets the count back to zero. All tries for one letter share the 60 seconds.

### 1.6 AI Output Schema
The AI Analysis Service requests and validates this structure:

| Field | Type | Required | Example |
|-------|------|----------|---------|
| `sender` | string | yes | "Finanzamt Hildesheim" |
| `letterType` | enum | yes | `TAX`, `RESIDENCE`, `INSURANCE`, `BROADCAST_FEE`, `OTHER` |
| `summary` | string | yes | "The tax office asks you to submit missing documents." |
| `requiredAction` | string | yes | "Send a copy of your rental contract." |
| `deadline` | date (ISO 8601, `YYYY-MM-DD`) or `null` | yes (nullable) | "2027-01-14" |
| `deadlineText` | string or `null` | yes (nullable) | "innerhalb eines Monats nach Bekanntgabe" |
| `amount` | number (EUR) or `null` | yes (nullable) | 55.08 |
| `requiredDocuments` | list of strings | yes (may be empty) | ["Rental contract", "Passport copy"] |
| `officeSearchQuery` | string or `null` | yes (nullable) | "Finanzamt Hildesheim" |
| `confidence` | number 0–1 | yes | 0.86 |

Every field is always present in the response. A missing value is `null` (or `[]` for `requiredDocuments`) and never an omitted key, an empty string or a placeholder like `"N/A"`.

### 1.7 Schema Edge-Case Rules
The prompt and the Bean Validation layer both follow these rules. German terms are explained in [`../glossary.md`](../glossary.md).

**Language**
- `summary`, `requiredAction` and `requiredDocuments` are written in plain English.
- `sender` and `officeSearchQuery` keep the original German name exactly as printed (e.g. "Finanzamt Hildesheim", not "Tax Office Hildesheim"), because the Location Service searches OSM with them.
- Personal identifiers (Steuer-ID, Steuernummer, IBAN, Aktenzeichen, date of birth) are never copied into `summary` or `requiredAction`.

**`deadline` / `deadlineText`**
- `deadline` is set only if the letter states an explicit calendar date (e.g. "bis zum 14.01.2027" → `"2027-01-14"`). German dates `DD.MM.YYYY` are converted to ISO `YYYY-MM-DD`.
- A relative deadline ("innerhalb von 4 Wochen", "binnen eines Monats nach Bekanntgabe") is **not** calculated by the model: `deadline` = `null` and the original wording goes into `deadlineText`. The backend may calculate it later from a known letter date. The model never guesses a date.
- If there is an explicit date, `deadlineText` holds the original wording around it (e.g. "bis zum 14.01.2027").
- If there are several deadlines, use the **earliest one that requires an action from the user**. Mention the others in `summary`.
- The appeal period in the *Rechtsbehelfsbelehrung* (Einspruch/Widerspruch) is **not** the deadline, unless filing an objection is the only action the letter asks for.
- An appointment date (*Termin*) at an office counts as the deadline.
- A date in the past is still returned as written; the app flags it as overdue.
- No deadline at all → `deadline` = `null`, `deadlineText` = `null`.
- The backend enforces the "never guess" rule: if `deadline` is not a date printed in the letter text, the whole answer is rejected.

**`amount`**
- The total the user must **pay**, in EUR, as a number with a dot as the decimal separator ("1.234,56 €" → `1234.56`).
- If the letter itemises costs (e.g. tax + Säumniszuschlag), use the total due, not a single line.
- Instalments (*Raten*): the amount of the next instalment due, and the schedule in `summary`.
- A refund (*Erstattung*, *Guthaben*), an amount already paid, or an amount for information only → `null`. Mention it in `summary`.
- A currency other than EUR → `null`.

**`letterType`**
| Sender / topic | `letterType` |
|---|---|
| Finanzamt, Bundeszentralamt für Steuern | `TAX` |
| Ausländerbehörde, residence permit, visa | `RESIDENCE` |
| Krankenkasse, Pflegekasse, other insurers | `INSURANCE` |
| ARD ZDF Deutschlandradio Beitragsservice (Rundfunkbeitrag) | `BROADCAST_FEE` |
| Bürgeramt, Jobcenter, university, landlord, anything else | `OTHER` |

- A reminder (*Mahnung*) or enforcement notice (*Vollstreckungsankündigung*) keeps the type of the original debt (an unpaid Rundfunkbeitrag reminder is `BROADCAST_FEE`).

**`requiredAction`**
- Always a non-empty imperative sentence. For a letter that only informs: `"No action required."`
- If there are several actions, list them in order in one string ("1. … 2. …").

**`requiredDocuments`**
- Only documents the user must **send or bring**. Documents the letter merely mentions are excluded.
- None → `[]`.

**`officeSearchQuery`**
- `"<office name> <city>"` taken from the letterhead or the return address.
- `null` if the sender has no public counter (e.g. ARD ZDF Deutschlandradio Beitragsservice), or if no office or city can be read.

**`sender`**
- The issuing authority from the letterhead, not the name of the clerk.
- Unreadable → `"Unknown"`, and `confidence` ≤ 0.3.

**`confidence` and unusable input**
- `confidence` < 0.5 → the app shows a "please check the original letter" warning (threshold used in M5, task 5.0).
- Input that is not an official letter, too short or unreadable OCR → `letterType` = `OTHER`, `summary` explains the problem, all optional fields `null`/`[]`, `confidence` ≤ 0.2.
- A letter not written in German is still analysed, with the same rules.

---