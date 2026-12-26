# Briefly – Project Overview

> *German official letters, explained briefly: understand them, meet the deadline, find the office.*

This file covers the use case, solution approach, tech stack, external APIs and risks. Functional and non-functional requirements are in [`requirements.md`](requirements.md), and the plan is in [`timeline.md`](timeline.md).


---

## 1. Use Case and Problem

### 1.1 The Problem
People who move to Germany receive many official letters (*Behördenbriefe*) from authorities such as the tax office (Finanzamt), the foreigners' office (Ausländerbehörde), the citizens' office (Bürgeramt), health insurers (Krankenkasse), the job centre, or the broadcasting fee service (Rundfunkbeitrag).

These letters are hard to deal with because:

- They are written in formal, bureaucratic German (*Amtsdeutsch*). This is difficult even for people who speak everyday German well.
- The important information (deadline, amount to pay, required action, required documents) is often buried in long paragraphs and legal references.
- Missing a deadline can have real consequences, such as late fees, reminders (*Mahnungen*), lost appointments or problems with a residence permit.
- Even after understanding the letter, people still need to find *where* to go: which office, which address, and when it is open.

General-purpose translation tools translate the words but do not answer the questions that matter: *What do I have to do, by when, and where?*

### 1.2 Target Group
- **Primary:** International students in Germany (e.g. master's students at German universities).
- **Secondary:** Newly arrived international workers, expats and their families.
- **Characteristics:** Use smartphones every day, have basic to intermediate German skills, and are unfamiliar with German administrative processes.

### 1.3 Use Case
> A user receives an official letter, takes a photo of it with the app and immediately gets a plain-English explanation: who sent it, what it is about, what they must do, the deadline, any amount to pay and which documents they need. The deadline can be added to their calendar with one tap. The app also shows the responsible office on a map with its address and opening hours.

### 1.4 User Stories
| ID | As a… | I want to… | So that… |
|----|-------|-----------|----------|
| US-01 | user | photograph an official letter | I don't have to type anything |
| US-02 | user | get a simple English summary of the letter | I understand what it is about |
| US-03 | user | see the deadline, amount and required action clearly | I know exactly what to do and by when |
| US-04 | user | add the deadline to my calendar | I don't miss it |
| US-05 | user | see the responsible office on a map with opening hours | I know where to go and when |
| US-06 | user | see a list of all my scanned letters and their status (open/done) | I keep track of my paperwork |
| US-07 | user | mark a letter as done | my open tasks stay up to date |

---

## 2. Solution Approach

### 2.1 Overview
The solution combines **on-device text recognition (OCR)**, **AI-based document analysis (Gemini)** and **map data (OpenStreetMap)** in a microservice-based backend.

### 2.2 Main Flow
1. **Capture:** The user takes a photo of the letter in the Flutter app.
2. **On-device OCR:** Google ML Kit text recognition extracts the text directly on the phone. It is free, works offline and the photo does not have to leave the device.
3. **Upload:** The app sends the extracted text (and optionally a downscaled image) to the backend through the API Gateway.
4. **AI analysis:** The AI Analysis Service sends the text to Gemini and asks for a **structured JSON response** (sender, letter type, summary, required action, deadline, amount, required documents).
5. **Validation:** The response is checked against a fixed schema. If it is invalid, the service retries or returns a clear fallback ("analysis incomplete").
6. **Storage:** The Document Service stores the letter, the extracted data and its status.
7. **Deadline:** The Deadline Service saves the deadline and can generate an `.ics` calendar file.
8. **Location:** The Location Service looks up the sending office through OpenStreetMap (address, coordinates, opening hours).
9. **Result:** The app shows a result screen with the summary, a deadline card, an "Add to calendar" button and a map of the office.


## 3. Tech Stack

All versions are pinned. Versions were checked against Maven Central, pub.dev, Docker Hub and the Gemini API models page on **25.12.2026**. Do not upgrade during the project unless a security fix requires it; if you do, change this table first.

| Layer | Technology | Pinned version | Purpose |
|-------|-----------|----------------|---------|
| Mobile app | **Flutter** (Dart) | Flutter **3.50.4** (stable) · Dart **3.14.4** | Cross-platform app for Android/iOS |
| On-device OCR | **Google ML Kit Text Recognition** (`google_mlkit_text_recognition`) | **1.0.3** | Free, offline text extraction |
| Camera / gallery | `image_picker` | **1.2.4** | Taking or picking the letter photo |
| Maps in app | **flutter_map** + `latlong2`, OpenStreetMap tiles | flutter_map **8.4.0** · latlong2 **0.10.1** | Showing the office location |
| HTTP client (app) | `http` | **1.7.0** | Calls to the API Gateway |
| Backend language | **Java** (Eclipse Temurin) | **21** LTS · runtime image `eclipse-temurin:21.0.13_9-jre-alpine` · build image `eclipse-temurin:21.0.13_9-jdk-alpine` | All microservices in one language |
| Backend framework | **Spring Boot** | **4.2.1** | Base of all services |
| Spring Cloud | Release train (BOM `spring-cloud-dependencies`) | **2026.0.1** ("Paddington") | Manages the versions of Gateway and OpenFeign |
| API Gateway | **Spring Cloud Gateway** | via Spring Cloud **2026.0.1** | Single entry point, routing, token check |
| Service-to-service calls | **OpenFeign** / **WebClient** | via Spring Cloud **2026.0.1** / Spring Boot **4.2.1** | REST communication between services |
| Resilience | **Resilience4j** (`resilience4j-spring-boot4`) | **2.4.0** | Retry, circuit breaker, rate limiting for external APIs |
| Validation | **Jakarta Bean Validation** (`spring-boot-starter-validation`) | via Spring Boot **4.2.1** | Validating AI output and request data |
| API documentation | **springdoc-openapi** (`springdoc-openapi-starter-webmvc-ui`) | **3.3.1** | OpenAPI documentation per service (Swagger UI) |
| AI SDK | **Google Gen AI Java SDK** (`com.google.genai:google-genai`) | **2.12.0** | Calling Gemini |
| AI model | **Gemini 3.6 Flash**, fallback **Gemini 3.5 Flash-Lite** | model IDs **`gemini-3.6-flash`** and **`gemini-3.5-flash-lite`** (both stable, not an alias such as `gemini-flash-latest`; changed on 26.12.2026) | Letter analysis with structured JSON output |
| Database | **PostgreSQL** + **Spring Data JPA** | image `postgres:18.7-alpine` · JDBC driver `org.postgresql:postgresql` **42.7.15** | Storing letters, results and deadlines |
| Calendar export | **iCal4j** (`org.mnode.ical4j:ical4j`) | **4.5.2** | Calendar files |
| Containerisation | **Docker** + **Docker Compose** | Compose file format v2 (`docker compose`) | Running all services locally |
| Build | **Maven** multi-module | Maven Wrapper (version fixed in `.mvn/wrapper`) | Building the backend |
| Development tools | **Claude Code**, IntelliJ IDEA / VS Code, Android Studio | – | AI-assisted development (course requirement) |
| Version control | **Git** + GitHub/GitLab | – | Code repository (deliverable) |

The Gemini model IDs are configured in one place (`GEMINI_MODEL` and `GEMINI_FALLBACK_MODEL` in `.env`). The AI Analysis Service starts with the main model and switches to the fallback after two HTTP 429 or 503 answers in a row, until it is restarted. The evaluation script does the same.

---

## 4. External APIs

| API | Purpose | Endpoint(s) used | Access / Cost | Notes |
|-----|---------|------------------|---------------|-------|
| **Google Gemini API** (`gemini-3.6-flash`, fallback `gemini-3.5-flash-lite`) | Analyses the letter text and returns structured JSON (summary, deadline, amount, action) | `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` | Free tier with an API key from Google AI Studio | Limits apply per project and are listed in AI Studio. The models are pinned in section 3 (no preview models, no `-latest` aliases). On the free tier, inputs may be used by Google to improve its products → test data only. |
| **OpenStreetMap Nominatim** | Turns the office name/address into coordinates and a full address | `GET https://nominatim.openstreetmap.org/search?q=...&format=json` | Free, no key | Usage policy: max. 1 request/second, a valid User-Agent header is required, results should be cached. |
| **OpenStreetMap Overpass API** | Finds offices near a location and reads their `opening_hours` tags | `POST https://overpass-api.de/api/interpreter` (Overpass QL) | Free, no key | Fair-use limits on public servers. Opening hours are not available for every office → app must handle missing data. |
| **OpenStreetMap Tile Server** | Map background in the app | `https://tile.openstreetmap.org/{z}/{x}/{y}.png` | Free, no key | Tile usage policy applies (attribution, no heavy use). |

**On-device component (not a web API):** Google ML Kit Text Recognition runs inside the Flutter app and needs no API key or network connection.

---

## 5. Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|-----------|
| Gemini free-tier limits reached | Analysis temporarily unavailable | On-device OCR (text only), caching, mock mode during development, retry with backoff (Resilience4j), clear user message |
| AI returns wrong or invalid data (hallucination) | User gets misleading information | Strict JSON schema, Bean Validation, confidence score, "not legal advice" disclaimer, original text always visible |
| **Known limitation:** the fallback model `gemini-3.5-flash-lite` is less accurate (9 of 10 sample letters pass) | After a switch, a city tax letter can get the wrong letter type and office search, and a summary can contain a small mistake. Deadlines and amounts were correct for all 10 letters | Accepted for now. A later prompt version fixes it (milestone 6.1). Details: [`prompts/letter-analysis-v1/README.md`](prompts/letter-analysis-v1/README.md) |
| Poor photo / OCR quality | Analysis fails | Image quality hints in the camera screen, image fallback to Gemini |
| Office not found or no opening hours in OSM | Missing location info | Show the address only, or a "search on map" fallback |
| Too much infrastructure for one developer | Delays | Start with the MVP (FR-01 to FR-09), add the "should" and "could" features later |
| Personal data in letters | Privacy concerns | Photos stay on the device, only sample letters in demos, no real personal data in the repository |

---