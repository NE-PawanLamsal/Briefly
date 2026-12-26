"""Briefly smoke test (milestone 2.2). Needs the running backend in mock mode: docker compose up --build -d

Sends every sample letter to POST /api/documents through the gateway, compares the answer with
docs/samples/expected and reads the stored row back from PostgreSQL. Python standard library only.
It adds 10 letters to the database and never calls Gemini: it stops if AI_MODE is not mock.

  python tools/smoke-test/check_backend.py
"""
import json
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SAMPLES = ROOT / "docs" / "samples"
GATEWAY = "http://localhost:8080"
ROW_AS_JSON = """select json_build_object('text', text, 'status', status, 'analysis', json_build_object(
  'sender', sender, 'letterType', letter_type, 'summary', summary, 'requiredAction', required_action,
  'deadline', deadline, 'deadlineText', deadline_text, 'amount', amount,
  'requiredDocuments', required_documents, 'officeSearchQuery', office_search_query,
  'confidence', confidence)) from documents.documents where id = {id}"""


def compose(*args):
    result = subprocess.run(["docker", "compose", "exec", "-T", *args], cwd=ROOT, capture_output=True, encoding="utf-8")
    if result.returncode:
        sys.exit(f"docker compose exec failed, is the backend running?\n{result.stderr}")
    return result.stdout.strip()


def post(path, body):
    request = urllib.request.Request(GATEWAY + path, json.dumps(body).encode("utf-8"),
                                     {"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(request, timeout=75) as response:
            return response.status, json.load(response)
    except urllib.error.HTTPError as e:
        return e.code, None


def main():
    if compose("ai-analysis-service", "printenv", "AI_MODE") != "mock":
        sys.exit("AI_MODE is not mock. Stopped, because this test would use up the Gemini quota.")
    failed = 0

    def check(name, ok):
        nonlocal failed
        failed += not ok
        print("PASS " if ok else "FAIL ", name)

    for letter in sorted((SAMPLES / "letters").glob("letter-*.txt")):
        text = letter.read_text(encoding="utf-8")
        expected = json.loads((SAMPLES / "expected" / f"{letter.stem}.json").read_text(encoding="utf-8"))
        status, answer = post("/api/documents", {"text": text})
        check(f"{letter.stem}: analysed", status == 201 and answer["analysis"] == expected)
        if status == 201:
            row = json.loads(compose("postgres", "psql", "-U", "briefly", "-d", "briefly", "-At", "-c",
                                     ROW_AS_JSON.format(id=int(answer["id"]))))
            check(f"{letter.stem}: stored", row == {"text": text, "status": "OPEN", "analysis": expected})
    check("empty text is rejected with 400", post("/api/documents", {"text": ""})[0] == 400)
    check("/internal/analyse is not public (404)", post("/internal/analyse", {"text": "x"})[0] == 404)
    print("All checks passed." if not failed else f"{failed} checks failed.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
