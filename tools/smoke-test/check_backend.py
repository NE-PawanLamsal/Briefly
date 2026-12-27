"""Briefly smoke test (milestones 2.2 to 3.2). Needs the running backend in mock mode: docker compose up --build -d

Sends every sample letter to POST /api/documents through the gateway, compares the combined answer (analysis,
deadline, office) with docs/samples/expected, reads the stored row back from PostgreSQL and downloads the calendar file.
Then it lists and reads the letters, changes a status and searches the offices of the sample letters.
The first run needs the internet (OpenStreetMap), later runs use the cache. Python standard library only.
It adds 10 letters and 7 deadlines to the database and never calls Gemini: it stops if AI_MODE is not mock.

  python tools/smoke-test/check_backend.py
"""
import json
import subprocess
import sys
import urllib.error
import urllib.parse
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


def post(path, body, method="POST"):
    return send(urllib.request.Request(GATEWAY + path, json.dumps(body).encode("utf-8"),
                                       {"Content-Type": "application/json"}, method=method))


def find_office(query):
    return send(GATEWAY + "/api/offices?" + urllib.parse.urlencode({"query": query}))


def right_office(query, office):
    """Only the tax office is in OpenStreetMap (checked by hand on 26.12.2026). All others have to be "not found"."""
    if query != "Finanzamt Hildesheim":
        return office is None
    return office is not None and office["name"] == query and "Lüntzelstraße" in office["address"]


def check_calendar_file(expected, deadline):
    """Compares the deadline that came with a letter, and its downloaded .ics file, with the expected date."""
    if not deadline or deadline["date"] != expected["deadline"]:
        return False
    with urllib.request.urlopen(f"{GATEWAY}/api/deadlines/{deadline['id']}/ics", timeout=20) as response:
        lines = response.read().decode("utf-8").replace("\r\n ", "").split("\r\n")  # long lines are folded
        return (response.headers["Content-Type"].startswith("text/calendar")
                and "DTSTART;VALUE=DATE:" + expected["deadline"].replace("-", "") in lines
                and f"SUMMARY:Deadline: {expected['sender']}" in lines)


def send(request):
    try:
        with urllib.request.urlopen(request, timeout=100) as response:
            return response.status, json.load(response)
    except urllib.error.HTTPError as e:
        return e.code, None


def main():
    if compose("ai-analysis-service", "printenv", "AI_MODE") != "mock":
        sys.exit("AI_MODE is not mock. Stopped, because this test would use up the Gemini quota.")
    failed = 0
    letters = []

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
            letters.append(answer)
            row = json.loads(compose("postgres", "psql", "-U", "briefly", "-d", "briefly", "-At", "-c",
                                     ROW_AS_JSON.format(id=int(answer["id"]))))
            check(f"{letter.stem}: stored", row == {"text": text, "status": "OPEN", "analysis": expected})
            check(f"{letter.stem}: office", right_office(expected["officeSearchQuery"], answer["office"]))
            if expected["deadline"]:
                check(f"{letter.stem}: deadline and calendar file", check_calendar_file(expected, answer["deadline"]))
            else:
                check(f"{letter.stem}: no deadline", answer["deadline"] is None)
    listed = send(GATEWAY + "/api/documents")[1] or []
    check("list: the 10 new letters come first, newest first",
          len(letters) == 10 and listed[:10] == letters[::-1])
    check("read one: the same as after submitting",
          all(send(f"{GATEWAY}/api/documents/{one['id']}") == (200, one) for one in letters))
    if letters:
        path = f"/api/documents/{letters[0]['id']}"
        done = {**letters[0], "status": "DONE"}
        check("status: changed to DONE", post(path + "/status", {"status": "DONE"}, "PATCH") == (200, done))
        check("status: DONE is stored", send(GATEWAY + path) == (200, done))
        check("status: back to OPEN", post(path + "/status", {"status": "OPEN"}, "PATCH") == (200, letters[0]))
        check("status: other values are rejected with 400", post(path + "/status", {"status": "LATER"}, "PATCH")[0] == 400)
    check("unknown letter returns 404", send(GATEWAY + "/api/documents/999999999")[0] == 404)
    check("unknown deadline returns 404", send(GATEWAY + "/api/deadlines/999999999/ics")[0] == 404)
    check("empty text is rejected with 400", post("/api/documents", {"text": ""})[0] == 400)
    check("/internal/analyse is not public (404)", post("/internal/analyse", {"text": "x"})[0] == 404)

    names = {json.loads(p.read_text(encoding="utf-8"))["officeSearchQuery"]
             for p in (SAMPLES / "expected").glob("*.json")} - {None}
    for name in sorted(names):
        status, office = find_office(name)
        print("      " + (f"{office['name']}, {office['address']}, {office['latitude']}, {office['longitude']}, "
                          f"opening hours: {office['openingHours']}" if status == 200 else f"HTTP {status}"))
        check(f"office {name}", status in (200, 404) and right_office(name, office))
        check(f"office {name}: same answer from the cache", find_office(name) == (status, office))
    print("All checks passed." if not failed else f"{failed} checks failed.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
