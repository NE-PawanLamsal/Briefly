# Sample Letters

Fictional test letters with no real personal data, plus the JSON that the AI Analysis Service is expected to return for each one. The evaluation script (M6, task 6.0) uses these pairs.

| Letter | Expected output | What it tests |
|--------|-----------------|---------------|
| [`letters/letter-01-finanzamt-unterlagen.txt`](letters/letter-01-finanzamt-unterlagen.txt) | [`expected/letter-01-finanzamt-unterlagen.json`](expected/letter-01-finanzamt-unterlagen.json) | Explicit deadline date, two required documents, no amount (a possible consequence is mentioned but nothing has to be paid), personal identifiers left out of the summary |

## Naming
`letter-NN-<sender>-<topic>.<txt|pdf|jpg>` in `letters/`, with the expected JSON under the same name in `expected/`.

## How the output is compared
| Field | Comparison |
|-------|-----------|
| `sender`, `letterType`, `deadline`, `amount`, `officeSearchQuery` | Exact match (`amount` to 2 decimal places) |
| `requiredDocuments` | Same number of items, and each expected document is covered |
| `deadlineText` | Contains the same date or period |
| `summary`, `requiredAction` | Checked by hand for meaning, not wording |
| `confidence` | Not compared; it only has to be between 0 and 1 |

The rules behind the expected values are in [`../architecture/architecture.md`](../architecture/architecture.md) §1.6–1.7.
