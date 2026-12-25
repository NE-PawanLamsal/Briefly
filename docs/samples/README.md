# Sample Letters

Fictional test letters with no real personal data, plus the JSON that the AI Analysis Service is expected to return for each one. The evaluation script (M6, task 6.0) uses these pairs.

Every letter exists twice in `letters/`: as typed text (`.txt`, the input for the AI Analysis Service) and as a printable PDF with the same content (`.pdf`, for photographing with the app in M4). The `.txt` file is the source; the PDF was printed from it. All names, addresses and numbers are invented, and every IBAN is the invalid placeholder `DE00 0000 0000 0000 0000 00`.

| Letter (`.txt` + `.pdf`) | Expected output | What it tests |
|--------|-----------------|---------------|
| [`letter-01-finanzamt-unterlagen.txt`](letters/letter-01-finanzamt-unterlagen.txt) · [PDF](letters/letter-01-finanzamt-unterlagen.pdf) | [`letter-01-finanzamt-unterlagen.json`](expected/letter-01-finanzamt-unterlagen.json) | TAX: explicit deadline date, two required documents, no amount (a possible consequence is mentioned but nothing has to be paid), personal identifiers left out of the summary |
| [`letter-02-finanzamt-steuerbescheid.txt`](letters/letter-02-finanzamt-steuerbescheid.txt) · [PDF](letters/letter-02-finanzamt-steuerbescheid.pdf) | [`letter-02-finanzamt-steuerbescheid.json`](expected/letter-02-finanzamt-steuerbescheid.json) | TAX: refund (Erstattung) → `amount` = `null`; only information, so "No action required."; the Einspruch period is not the deadline → `deadline` and `deadlineText` = `null` |
| [`letter-03-beitragsservice-anmeldung.txt`](letters/letter-03-beitragsservice-anmeldung.txt) · [PDF](letters/letter-03-beitragsservice-anmeldung.pdf) | [`letter-03-beitragsservice-anmeldung.json`](expected/letter-03-beitragsservice-anmeldung.json) | BROADCAST_FEE: first payment with explicit date and amount; no public counter → `officeSearchQuery` = `null` |
| [`letter-04-beitragsservice-festsetzung.txt`](letters/letter-04-beitragsservice-festsetzung.txt) · [PDF](letters/letter-04-beitragsservice-festsetzung.pdf) | [`letter-04-beitragsservice-festsetzung.json`](expected/letter-04-beitragsservice-festsetzung.json) | BROADCAST_FEE: itemised costs (fee + Säumniszuschlag) → `amount` = total; payment date is the deadline, not the Widerspruch period |
| [`letter-05-krankenkasse-ratenzahlung.txt`](letters/letter-05-krankenkasse-ratenzahlung.txt) · [PDF](letters/letter-05-krankenkasse-ratenzahlung.pdf) | [`letter-05-krankenkasse-ratenzahlung.json`](expected/letter-05-krankenkasse-ratenzahlung.json) | INSURANCE: instalments → `amount` and `deadline` of the next instalment, schedule in `summary` |
| [`letter-06-krankenkasse-immatrikulation.txt`](letters/letter-06-krankenkasse-immatrikulation.txt) · [PDF](letters/letter-06-krankenkasse-immatrikulation.pdf) | [`letter-06-krankenkasse-immatrikulation.json`](expected/letter-06-krankenkasse-immatrikulation.json) | INSURANCE: relative deadline ("innerhalb von vier Wochen") → `deadline` = `null`, wording in `deadlineText`; two required documents |
| [`letter-07-auslaenderbehoerde-termin.txt`](letters/letter-07-auslaenderbehoerde-termin.txt) · [PDF](letters/letter-07-auslaenderbehoerde-termin.pdf) | [`letter-07-auslaenderbehoerde-termin.json`](expected/letter-07-auslaenderbehoerde-termin.json) | RESIDENCE: appointment date counts as the deadline; fee paid at the appointment; six documents to bring |
| [`letter-08-auslaenderbehoerde-anhoerung.txt`](letters/letter-08-auslaenderbehoerde-anhoerung.txt) · [PDF](letters/letter-08-auslaenderbehoerde-anhoerung.pdf) | [`letter-08-auslaenderbehoerde-anhoerung.json`](expected/letter-08-auslaenderbehoerde-anhoerung.json) | RESIDENCE: Anhörung; several dates (permit expiry vs. response date) → earliest date that needs an action; amounts for information only → `amount` = `null`; date of birth left out of the summary |
| [`letter-09-buergeramt-anmeldung.txt`](letters/letter-09-buergeramt-anmeldung.txt) · [PDF](letters/letter-09-buergeramt-anmeldung.pdf) | [`letter-09-buergeramt-anmeldung.json`](expected/letter-09-buergeramt-anmeldung.json) | OTHER (city office): possible fine "bis zu 1.000,00 €" is not an amount due → `amount` = `null`; explicit date; two documents to bring |
| [`letter-10-stadt-zweitwohnungsteuer.txt`](letters/letter-10-stadt-zweitwohnungsteuer.txt) · [PDF](letters/letter-10-stadt-zweitwohnungsteuer.pdf) | [`letter-10-stadt-zweitwohnungsteuer.json`](expected/letter-10-stadt-zweitwohnungsteuer.json) | OTHER: a tax from the city, not the Finanzamt → not `TAX`; relative payment deadline with an amount; Kassenzeichen and IBAN left out of the summary |

## Naming
`letter-NN-<sender>-<topic>.<txt|pdf|jpg>` in `letters/`, with the expected JSON under the same name in `expected/`.

## Conventions in the expected JSON
- `sender` is the first line of the letterhead, exactly as printed (e.g. "Stadt Hildesheim – Bürgeramt").
- `officeSearchQuery` is `"<office name> <city>"` built from the letterhead (e.g. "AOK Servicecenter Hildesheim").
- Amounts in `summary` are written as "118.16 EUR".

## How the output is compared
| Field | Comparison |
|-------|-----------|
| `sender`, `letterType`, `deadline`, `amount`, `officeSearchQuery` | Exact match (`amount` to 2 decimal places) |
| `requiredDocuments` | Same number of items, and each expected document is covered |
| `deadlineText` | Contains the same date or period |
| `summary`, `requiredAction` | Checked by hand for meaning, not wording |
| `confidence` | Not compared; it only has to be between 0 and 1 |

The rules behind the expected values are in [`../architecture/architecture.md`](../architecture/architecture.md) §1.6–1.7.
