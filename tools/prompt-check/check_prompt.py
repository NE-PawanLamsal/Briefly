"""Briefly prompt check (milestone 1.2).

Compares Gemini answers for the sample letters with the expected JSON in docs/samples/expected,
using the comparison rules in docs/samples/README.md. Python standard library only.

  python tools/prompt-check/check_prompt.py                 # check saved answers, no API calls
  python tools/prompt-check/check_prompt.py --live          # call Gemini for every letter, then check
  python tools/prompt-check/check_prompt.py --live 01 07    # call Gemini only for letters 01 and 07

Answers are saved in docs/prompts/<prompt>/results/<model>/. Without --live, the answers of every model are
checked. Answers copied by hand from Google AI Studio
can be saved there as letter-NN-....json and checked the same way.
--live reads GEMINI_API_KEY, GEMINI_MODEL and GEMINI_FALLBACK_MODEL from the environment or from .env and
uses the free quota. After two HTTP 429 or 503 in a row it continues with the fallback model.
"""
import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SAMPLES = ROOT / "docs" / "samples"
FIELDS = ["sender", "letterType", "summary", "requiredAction", "deadline", "deadlineText",
          "amount", "requiredDocuments", "officeSearchQuery", "confidence"]
LETTER_TYPES = {"TAX", "RESIDENCE", "INSURANCE", "BROADCAST_FEE", "OTHER"}
ID_LABELS = ("Steuernummer", "Steuer-ID", "Beitragsnummer", "Versichertennummer", "Aktenzeichen",
             "Geschäftszeichen", "Kassenzeichen", "Geburtsdatum")
SECONDS_BETWEEN_CALLS = 6  # stays well below the free-tier requests-per-minute limit
TIMEOUT_SECONDS = 60
BUSY_ANSWERS_BEFORE_SWITCH = 2  # same rule as in the AI Analysis Service


def load_env():
    env = dict(os.environ)
    env_file = ROOT / ".env"
    if env_file.exists():
        for line in env_file.read_text(encoding="utf-8").splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                key, value = line.split("=", 1)
                env.setdefault(key.strip(), value.strip())
    return env


def call_gemini(prompt_dir, letter_text, key, model):
    """Returns (answer_dict, None) or (None, error_message). Never raises for API problems."""
    body = {
        "systemInstruction": {"parts": [{"text": (prompt_dir / "system-instruction.md").read_text(encoding="utf-8")}]},
        "contents": [{"role": "user", "parts": [{"text": "Letter text:\n<<<\n" + letter_text + "\n>>>"}]}],
        "generationConfig": {
            "responseMimeType": "application/json",
            "responseSchema": json.loads((prompt_dir / "response-schema.json").read_text(encoding="utf-8")),
        },
    }
    request = urllib.request.Request(
        f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent",
        data=json.dumps(body).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": key},  # key in a header, never in the URL
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            data = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        if e.code == 429:
            return None, "HTTP 429: Gemini quota or rate limit reached, try again later"
        if e.code == 503:
            return None, "HTTP 503: Gemini is overloaded right now, try again later"
        return None, f"HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:300]}"
    except (urllib.error.URLError, TimeoutError) as e:
        return None, f"network error or timeout: {e}"
    try:
        text = data["candidates"][0]["content"]["parts"][0]["text"]
        return json.loads(text), None
    except (KeyError, IndexError, json.JSONDecodeError) as e:
        return None, f"invalid answer from Gemini ({type(e).__name__}): {str(data)[:300]}"


def schema_errors(a):
    """Checks the structure rules of architecture.md 1.6/1.7."""
    if not isinstance(a, dict):
        return ["answer is not a JSON object"]
    errors = [f"missing field {f}" for f in FIELDS if f not in a]
    errors += [f"unexpected field {f}" for f in a if f not in FIELDS]
    for f in ("sender", "summary", "requiredAction"):
        if not isinstance(a.get(f), str) or not a.get(f, "").strip():
            errors.append(f"{f} must be a non-empty string")
    if a.get("letterType") not in LETTER_TYPES:
        errors.append(f"letterType {a.get('letterType')!r} is not allowed")
    d = a.get("deadline")
    if d is not None and not (isinstance(d, str) and re.fullmatch(r"\d{4}-\d{2}-\d{2}", d)):
        errors.append(f"deadline {d!r} is not YYYY-MM-DD or null")
    for f in ("deadlineText", "officeSearchQuery"):
        v = a.get(f)
        if v is not None and (not isinstance(v, str) or not v.strip() or v.strip().upper() in {"N/A", "NULL", "NONE"}):
            errors.append(f"{f} must be a real string or null, got {v!r}")
    amount = a.get("amount")
    if amount is not None and (not isinstance(amount, (int, float)) or isinstance(amount, bool) or amount < 0):
        errors.append(f"amount {amount!r} is not a positive number or null")
    docs = a.get("requiredDocuments")
    if not isinstance(docs, list) or not all(isinstance(x, str) and x.strip() for x in docs):
        errors.append("requiredDocuments must be a list of non-empty strings")
    c = a.get("confidence")
    if not isinstance(c, (int, float)) or isinstance(c, bool) or not 0 <= c <= 1:
        errors.append(f"confidence {c!r} is not between 0 and 1")
    return errors


def german_date(iso):
    y, m, d = iso.split("-")
    return f"{d}.{m}.{y}"


def compare(actual, expected, letter_text):
    """Automatic part of the comparison in docs/samples/README.md. Returns a list of differences."""
    diffs = []
    for f in ("sender", "letterType", "deadline", "officeSearchQuery"):
        if actual.get(f) != expected[f]:
            diffs.append(f"{f}: expected {expected[f]!r}, got {actual.get(f)!r}")
    ea, aa = expected["amount"], actual.get("amount")
    if (ea is None) != (aa is None) or (ea is not None and round(float(aa), 2) != round(float(ea), 2)):
        diffs.append(f"amount: expected {ea!r}, got {aa!r}")
    if len(actual.get("requiredDocuments") or []) != len(expected["requiredDocuments"]):
        diffs.append(f"requiredDocuments: expected {len(expected['requiredDocuments'])} items, "
                     f"got {len(actual.get('requiredDocuments') or [])}")
    et, at = expected["deadlineText"], actual.get("deadlineText")
    if et is None and at is not None:
        diffs.append(f"deadlineText: expected null, got {at!r}")
    elif et is not None:
        if at is None:
            diffs.append(f"deadlineText: expected {et!r}, got null")
        elif expected["deadline"] and german_date(expected["deadline"]) not in at:
            diffs.append(f"deadlineText: {at!r} does not contain {german_date(expected['deadline'])}")
        elif not expected["deadline"] and et.lower() not in at.lower() and at.lower() not in et.lower():
            diffs.append(f"deadlineText: expected the period {et!r}, got {at!r}")
    # Privacy: identifiers printed in the letter must not appear in summary or requiredAction.
    text_out = (actual.get("summary") or "") + " " + (actual.get("requiredAction") or "")
    for line in letter_text.splitlines():
        label, _, value = line.partition(":")
        if label.strip() in ID_LABELS and value.strip() and value.strip() in text_out:
            diffs.append(f"privacy: {label.strip()} copied into summary or requiredAction")
    if re.search(r"\bDE\d{2}[ \d]{10,}", text_out):
        diffs.append("privacy: IBAN copied into summary or requiredAction")
    return diffs


def call_live(prompt_dir, letters, env, call=call_gemini, sleep=time.sleep):
    """Sends the letters and saves the answers. Returns the models that answered."""
    key = env.get("GEMINI_API_KEY")
    models = [env.get("GEMINI_MODEL"), env.get("GEMINI_FALLBACK_MODEL")]
    if not key or not all(models):
        print("ERROR GEMINI_API_KEY, GEMINI_MODEL or GEMINI_FALLBACK_MODEL is not set")
        return []
    model, busy, used, first = models[0], 0, [], True
    for letter in letters:
        while True:
            if not first:
                sleep(SECONDS_BETWEEN_CALLS)
            first = False
            answer, error = call(prompt_dir, letter.read_text(encoding="utf-8"), key, model)
            if not error:
                busy = 0
                result_file = prompt_dir / "results" / model / f"{letter.stem}.json"
                result_file.parent.mkdir(parents=True, exist_ok=True)
                result_file.write_text(json.dumps(answer, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
                print(f"SAVED {letter.stem} ({model})")
                if model not in used:
                    used.append(model)
                break
            print(f"ERROR {letter.stem} ({model}): {error}")
            if not error.startswith(("HTTP 429", "HTTP 503")):
                break
            if model == models[1]:
                print("      Stopped to save quota; the remaining letters were not sent.")
                return used
            busy += 1
            if busy >= BUSY_ANSWERS_BEFORE_SWITCH:
                model = models[1]
                print(f"      Busy {busy} times in a row, continuing with {model}.")
    return used


def check_saved(results_dir, letters):
    """Checks the saved answers of one model. Returns how many letters pass."""
    print(f"\n{results_dir.name}")
    passed = saved = 0
    for letter in letters:
        result_file = results_dir / f"{letter.stem}.json"
        if not result_file.exists():
            print(f"SKIP  {letter.stem}: no saved answer")
            continue
        saved += 1
        try:
            actual = json.loads(result_file.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            print(f"FAIL  {letter.stem}\n      - saved answer is not valid JSON: {e}")
            continue
        expected = json.loads((SAMPLES / "expected" / f"{letter.stem}.json").read_text(encoding="utf-8"))
        problems = schema_errors(actual) or compare(actual, expected, letter.read_text(encoding="utf-8"))
        if problems:
            print(f"FAIL  {letter.stem}")
            for p in problems:
                print(f"      - {p}")
        else:
            passed += 1
            print(f"PASS  {letter.stem}")
    print(f"{passed} of {saved} saved answers pass the automatic checks.")
    return passed


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("letters", nargs="*", help="letter numbers such as 01 07 (default: all)")
    parser.add_argument("--live", action="store_true", help="call Gemini (uses the free quota)")
    parser.add_argument("--prompt", default="letter-analysis-v1", help="prompt folder in docs/prompts")
    args = parser.parse_args()

    prompt_dir = ROOT / "docs" / "prompts" / args.prompt
    letters = sorted((SAMPLES / "letters").glob("letter-*.txt"))
    if args.letters:
        letters = [p for p in letters if p.stem.split("-")[1] in args.letters]
    if args.live:
        models = call_live(prompt_dir, letters, load_env())
    else:
        models = sorted(p.name for p in (prompt_dir / "results").iterdir() if p.is_dir())

    passed = [check_saved(prompt_dir / "results" / model, letters) for model in models]
    print("\nsummary, requiredAction and the wording of requiredDocuments still need a manual check.")
    return 0 if sum(passed) >= len(letters) * max(len(models), 1) else 1


if __name__ == "__main__":
    sys.exit(main())
