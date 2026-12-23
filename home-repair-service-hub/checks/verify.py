"""Run after ./mvnw package. Tests the packaged app over HTTP with a temporary H2 file database.

Covers what the MockMvc tests cannot: real error bodies, records surviving a restart,
and simultaneous requests for the same email.
"""
from concurrent.futures import ThreadPoolExecutor
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

root = Path(__file__).resolve().parent.parent
jar, = (root / "target").glob("*.jar")
with socket.socket() as sock:
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]


def call(method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = Request(f"http://127.0.0.1:{port}/api{path}", data=data, method=method,
                      headers={"Content-Type": "application/json"})
    try:
        response = urlopen(request, timeout=10)
    except HTTPError as error:
        response = error
    with response:
        return response.status, json.loads(response.read())


def expect(label, actual, expected):
    assert actual == expected, f"{label}: expected {expected}, got {actual}"
    print("PASS", label)


def start(directory, log):
    env = dict(os.environ, DB_URL=f"jdbc:h2:file:{directory}/lab", DB_USER="sa", DB_PASSWORD="")
    app = subprocess.Popen(["java", "-jar", str(jar), f"--server.port={port}"],
                           stdout=log, stderr=subprocess.STDOUT, env=env)
    for _ in range(120):
        if app.poll() is not None:
            break
        try:
            call("GET", "/profiles")
            return app
        except URLError:
            time.sleep(0.5)
    stop(app)
    raise RuntimeError("App did not start:\n" + Path(log.name).read_text())


def stop(app):
    app.terminate()
    app.wait(timeout=30)


with tempfile.TemporaryDirectory() as directory, open(Path(directory) / "app.log", "w") as log:
    app = start(directory, log)
    try:
        expect("empty list", call("GET", "/profiles"), (200, []))

        sam = dict(name="Sam Patel", email="sam@example.test",
                   description="Customer in North District", tags=["north-district"])
        status, profile = call("POST", "/profiles", sam)
        expect("create Sam Patel", (status, profile), (201, dict(sam, id=profile.get("id"))))

        tap = dict(title="Leaking kitchen tap", description="Kitchen tap leaks at the base",
                   tags=["plumbing"], ownerId=profile["id"])
        status, listing = call("POST", "/listings", tap)
        expect("create Leaking kitchen tap", (status, listing), (201, dict(tap, id=listing.get("id"))))

        expect("find profile by mixed-case tag", call("GET", "/profiles/search?tag=North-DISTRICT"), (200, [profile]))
        expect("find listing by mixed-case tag", call("GET", "/listings/search?tag=Plumbing"), (200, [listing]))
        expect("find listing through its owner", call("GET", f"/listings/by-owner/{profile['id']}"), (200, [listing]))

        status, error = call("GET", "/listings/by-owner/999")
        expect("unknown owner", (status, error["message"]), (404, "Customer profile 999 not found"))
        status, error = call("POST", "/profiles", dict(sam, email="SAM@example.test"))
        expect("duplicate email", (status, error["message"]), (409, "Contact email is already in use"))
        status, error = call("POST", "/profiles", dict(sam, email="nope"))
        expect("invalid email", (status, [e["field"] for e in error["errors"]]), (400, ["email"]))

        with ThreadPoolExecutor(16) as pool:
            results = pool.map(lambda _: call("POST", "/profiles", dict(sam, email="race@example.test"))[0], range(16))
            expect("16 simultaneous creates with one email", sorted(results), [201] + [409] * 15)

        before = call("GET", "/profiles"), call("GET", "/listings")
        stop(app)
        app = start(directory, log)
        expect("records survive a restart", (call("GET", "/profiles"), call("GET", "/listings")), before)
        expect("tag search after restart", call("GET", "/listings/search?tag=plumbing"), (200, [listing]))
    finally:
        if app.poll() is None:
            stop(app)
print("All checks passed")
