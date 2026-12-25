# Briefly – Requirements

## 1. Functional Requirements

**Must have (MVP)**
| ID | Requirement |
|----|-------------|
| FR-01 | The app can capture a photo of a letter using the phone camera or pick an image from the gallery. |
| FR-02 | The app extracts text from the photo on the device (OCR). |
| FR-03 | The backend analyses the text with Gemini and returns structured data: sender, letter type, plain-English summary, required action, deadline, amount and required documents. |
| FR-04 | The AI output is validated against a defined JSON schema before it is stored or shown. |
| FR-05 | The app displays the analysis result in a clear, structured way. |
| FR-06 | The user can export the deadline as an `.ics` calendar event. |
| FR-07 | The backend finds the responsible office via OpenStreetMap and returns its address, coordinates and opening hours (when available). |
| FR-08 | The app shows the office on a map. |
| FR-09 | The user can see a history of scanned letters and mark letters as done. |

**Should have**
| ID | Requirement |
|----|-------------|
| FR-10 | If the OCR text quality is poor, a downscaled image is sent to Gemini instead (image fallback). |
| FR-11 | Results are cached (hash of the text) so the same letter is never analysed twice. |
| FR-12 | Reminder notifications before a deadline. |

**Could have (bonus)**
| ID | Requirement |
|----|-------------|
| FR-13 | The user can ask follow-up questions about a letter ("What happens if I pay late?"). |
| FR-14 | A draft reply letter in German. |
| FR-15 | Multi-language summaries (e.g. English, Hindi, Nepali, Arabic). |
| FR-16 | Demo video of the full flow. |

## 2. Non-Functional Requirements
| ID | Category | Requirement |
|----|----------|-------------|
| NFR-01 | Cost | All external services are used within their free tiers. |
| NFR-02 | Reliability | Rate-limit errors (HTTP 429) from Gemini are handled with retries and clear messages, never with a crash. |
| NFR-03 | Privacy | Photos stay on the device by default. Only extracted text is sent. Only test/sample letters are used during development and demos. |
| NFR-04 | Security | API keys are stored in environment variables and never committed to the repository. |
| NFR-05 | Performance | A typical analysis returns in under ~10 seconds. |
| NFR-06 | Maintainability | Each service has one clear responsibility, its own API documentation (OpenAPI) and can be deployed independently. |
| NFR-07 | Development | A mock mode in the AI service returns saved sample responses, so development does not use up the Gemini quota. |
| NFR-08 | Usability | Clear, simple UI and language. Every result clearly shows a disclaimer that it is not legal advice. |

---