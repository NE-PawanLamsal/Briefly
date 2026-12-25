# Briefly – Glossary of German Terms

Short explanations of the German words that appear in official letters (*Behördenbriefe*) and in this project's documentation. The schema rules in [`architecture/architecture.md`](architecture/architecture.md) §1.7 refer to these terms.

## Authorities and senders
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Behörde / Amt | public authority / office | Generic word for the sender |
| Finanzamt | tax office | `letterType` = `TAX` |
| Ausländerbehörde | foreigners' (immigration) office | `letterType` = `RESIDENCE` |
| Bürgeramt / Bürgerbüro | citizens' office | Registration, ID documents → `OTHER` |
| Krankenkasse | statutory health insurer | `letterType` = `INSURANCE` |
| ARD ZDF Deutschlandradio Beitragsservice | broadcasting fee service | `letterType` = `BROADCAST_FEE`; no public counter → `officeSearchQuery` = `null` |
| Jobcenter / Agentur für Arbeit | job centre / employment agency | `OTHER` |

## Letter types
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Amtsdeutsch | bureaucratic German | The formal style these letters are written in |
| Bescheid | official decision / notice | Legally binding; often contains an amount and an appeal period |
| Steuerbescheid | tax assessment notice | May lead to a payment (*Nachzahlung*) or a refund (*Erstattung*) |
| Festsetzungsbescheid | assessment notice (fee is set) | Common for the Rundfunkbeitrag |
| Anhörung | hearing / request for a statement | The user is asked to respond before a decision is made |
| Aufforderung / Anforderung von Unterlagen | request (for documents) | Usually has a deadline and `requiredDocuments` |
| Zahlungsaufforderung | request for payment | Has an `amount` |
| Mahnung | payment reminder | Keeps the `letterType` of the original debt |
| Vollstreckungsankündigung | notice of enforcement | Final warning before collection; keeps the original `letterType` |
| Einladung / Termin | invitation / appointment | An appointment date counts as the deadline |

## Deadlines
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Frist | deadline | |
| bis zum 14.01.2027 | by 14 Jan 2027 | Explicit date → `deadline` = `"2027-01-14"` |
| innerhalb von / binnen 4 Wochen | within 4 weeks | Relative → `deadline` = `null`, wording in `deadlineText` |
| Bekanntgabe | official notification (when the letter counts as received) | Starting point of many relative deadlines; not calculated by the model |
| Fristablauf | expiry of the deadline | |
| Fristverlängerung | extension of a deadline | The user can usually ask for one |

## Money
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Betrag / Gesamtbetrag | amount / total amount | `amount` = total due |
| Nachzahlung | additional payment | Counts as `amount` |
| Erstattung / Guthaben | refund / credit | Not a payment → `amount` = `null` |
| Säumniszuschlag | late-payment surcharge | Part of the total due |
| Verspätungszuschlag | late-filing surcharge | Part of the total due |
| Ratenzahlung / Rate | instalment payment / instalment | `amount` = next instalment |
| Kassenzeichen / Verwendungszweck | payment reference | Must be used in the bank transfer; never copied into `summary` |
| Bankverbindung / IBAN | bank details | Personal data → never copied into `summary` |

## Legal remedies
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Rechtsbehelfsbelehrung | notice of the right to appeal | Contains an appeal period; this is **not** the `deadline` unless objecting is the only action |
| Einspruch | objection | Against tax notices (Finanzamt) |
| Widerspruch | objection | Against most other administrative decisions |
| Klage | lawsuit | Out of scope; Briefly gives no legal advice |

## Identifiers and documents
| German | English | Notes for Briefly |
|--------|---------|-------------------|
| Aktenzeichen / Geschäftszeichen | file / reference number | Personal → never copied into `summary` |
| Ihr Zeichen / Unser Zeichen | your reference / our reference | |
| Steuernummer | tax number (per tax office) | Personal |
| Steuer-ID (Steueridentifikationsnummer) | tax identification number (lifelong) | Personal |
| Beitragsnummer | contributor number (Rundfunkbeitrag) | Personal |
| Unterlagen | documents | → `requiredDocuments` |
| Nachweis / Bescheinigung | proof / certificate | → `requiredDocuments` |
| Meldebescheinigung | proof of registration of address | Common required document |
| Aufenthaltstitel | residence permit | `RESIDENCE` letters |
| Mietvertrag | rental contract | Common required document |
