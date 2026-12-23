#!/usr/bin/env python3
"""The production review pictures only read: a visitor's GET requests, no sign-in, no form that writes.

Twin of tests/unit/test_smoke_read_only.py for tools/review/ and the workflows that open production with a browser
(.github/workflows/prod-review-shots.yaml, and eyetest.yaml with target=production). Absolute rule (release gate,
2026-11-07): nothing that writes ever runs against production. A browser can do more than urllib, so the check has
two halves: the sources hold no sign of a write or a sign-in, and the script's own guards are in place (every request
of the browser passes may_send, which stops anything but GET; every step passes check_step).
Run: python3 tests/unit/test_review_shots_read_only.py   (also in .github/workflows/tests.yaml)
"""
import glob
import os
import re
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
SHOOT = "tools/review/shoot_release.py"
WORKFLOWS = (".github/workflows/prod-review-shots.yaml", ".github/workflows/eyetest.yaml")

# In the code of tools/review/ (comments and the guard's own word lists aside, see allowed()).
FORBIDDEN = [
    (r"(?i)\.post\(|\.put\(|\.delete\(|\.patch\(", "a POST/PUT/DELETE/PATCH call"),
    (r"(?i)method\s*=\s*['\"](?!GET['\"])", "an HTTP method other than GET"),
    (r"(?i)\brequests\b\.|import requests", "the requests library"),
    (r"(?i)post_data|form\s*=|multipart|set_input_files|urlencode", "form data or a file upload"),
    (r"(?i)add_cookies|storage_state|http_credentials|extra_http_headers", "a prepared session or credentials"),
    (r"subprocess|os\.system|\bcurl\b|http\.client|urllib\.request", "a way around the browser's guard"),
    (r"tests[/.]e2e|import antweb|from antweb|post_login", "the e2e helpers (they can sign in)"),
    (r"(?i)e2e_user|e2e_pass|ANTWEB_USER|ANTWEB_PASS", "a test login"),
]
# Steps of the built-in pages and tasks: no address or selector that signs in, writes or sends feedback.
STEP_WORDS = r"(?i)login|logout|password|feedback|fb_send|turnstile|captcha|upload|curate|admin"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def load():
    import importlib.util
    spec = importlib.util.spec_from_file_location("shoot_release", os.path.join(ROOT, SHOOT))
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def problems():
    out = []
    files = sorted(f for f in glob.glob(os.path.join(ROOT, "tools", "review", "**", "*.py"), recursive=True))
    if not os.path.exists(os.path.join(ROOT, SHOOT)):
        return [SHOOT + " is missing"]
    for path in files:
        rel = os.path.relpath(path, ROOT)
        if os.path.basename(path) == "publish_release.py":
            continue    # never talks to the site: it files the pictures on a branch (git only)
        text = read(rel)
        for pat, what in FORBIDDEN:
            for m in re.finditer(pat, text):
                line = text.count("\n", 0, m.start()) + 1
                out.append(f"{rel}:{line}: {what} ({m.group(0)!r})")
    src = read(SHOOT)
    # the guards are wired in
    if 'ctx.route("**/*", s.guard)' not in src:
        out.append(SHOOT + ": the browser's requests do not all pass the guard (ctx.route(\"**/*\", s.guard))")
    if src.count("new_context(") != 1:
        out.append(SHOOT + ": more than one browser context (each must pass the guard)")
    if "reason = may_send(req.method, req.url, self.site_hosts)" not in src or "return route.abort()" not in src:
        out.append(SHOOT + ": the guard does not stop a request that may_send refuses")
    if ".request.get(" not in src or re.search(r"\.request\.(?!get\()\w+\(", src.replace("route.request.frame", "")):
        out.append(SHOOT + ": --origin must fetch with GET only")
    try:
        m = load()
    except Exception as e:      # the checks below need the module
        return out + [f"{SHOOT} does not load: {e}"]
    site = {"www.antweb.org"}
    for method in ("POST", "PUT", "DELETE", "PATCH"):
        if m.may_send(method, "https://www.antweb.org/advancedSearch.do", site) is None:
            out.append(f"{SHOOT}: may_send lets a {method} through")
    # The log-in page may be LOOKED AT (23 Dec 2026: a visitor who clicks Download lands there, and the reviewers
    # check its words): /login.do alone or with why= and target=. Any other parameter could sign in: refused.
    for path in ("/login.do?userName=a&password=b", "/login.do?value=Login", "/login.do?why=download&userName=a", "/loginAs.do",
                 "/login.do;jsessionid=1", "/logout.do", "/feedback.do", "/curate.do", "/upload.do"):
        if m.may_send("GET", "https://www.antweb.org" + path, site) is None:
            out.append(f"{SHOOT}: may_send opens {path}")
    if m.may_send("POST", "https://www.antweb.org/login.do", site) is None:
        out.append(f"{SHOOT}: may_send lets a POST to the log-in page through")
    for key, path, _ in m.PAGES:
        if re.search(STEP_WORDS, path) and path != "/login.do":
            out.append(f"{SHOOT}: page {key} opens {path}")
    for key, _, steps in m.TASKS:
        for s in steps:
            try:
                m.check_step(s)
            except ValueError as e:
                out.append(f"{SHOOT}: task {key}: {e}")
            for field in ("path", "sel", "text", "value"):
                if re.search(STEP_WORDS, str(s.get(field, ""))) and not (field == "path" and s[field] == "/login.do"):
                    out.append(f"{SHOOT}: task {key} step {s} names a sign-in, Feedback or a writing page")
    for step in ({"do": "click", "sel": "#feedback_send"}, {"do": "goto", "path": "/login.do?userName=a"},
                 {"do": "click", "sel": "#download_data_login"}, {"do": "fill", "sel": "#userName", "text": "login name"},
                 {"do": "fill", "sel": "input[type=password]", "text": "x"}, {"do": "click", "sel": ".cf-turnstile"}):
        try:
            m.check_step(step)
            out.append(f"{SHOOT}: check_step allows {step}")
        except ValueError:
            pass
    # the workflows: production is opened only by the review script, never by the e2e suite or a login secret
    for wf in WORKFLOWS:
        if not os.path.exists(os.path.join(ROOT, wf)):
            out.append(f"{wf} is missing")
            continue
        s = read(wf)
        if "tools/review/shoot_release.py --base" not in s and "uses: ./.github/workflows/prod-review-shots.yaml" not in s:
            out.append(f"{wf}: does not run tools/review/shoot_release.py")
        if wf.endswith("prod-review-shots.yaml") and ("pytest" in s or "tests/e2e/test_" in s or "requirements.txt\n" in s):
            out.append(f"{wf}: runs or installs the e2e suite")
        for secret in re.findall(r"secrets\.([A-Z0-9_]+)", s):
            if secret not in ("SSH_PRIVATE_KEY", "SSH_HOST", "SSH_USER", "STAGING_SSH_PRIVATE_KEY", "STAGING_SSH_HOST", "STAGING_SSH_USER"):
                out.append(f"{wf}: uses the secret {secret} (only the tunnel's SSH secrets are needed)")
        # the production server is used for the tunnel and to read etc/git-commit, nothing else
        for m2 in re.finditer(r"ssh [^\n]*\"\$SSH_USER@\$SSH_HOST\"([^\n]*)", s):
            rest = m2.group(1).strip()
            if rest and not rest.startswith("'cat \"$HOME/antweb/etc/git-commit\"'"):
                out.append(f"{wf}: runs a command on the server: {rest[:80]}")
    return out


def main():
    p = problems()
    for x in p:
        print("FAIL", x)
    if p:
        sys.exit(1)
    print("The production review pictures only read (GET, no sign-in, no Feedback, no upload); their workflows open production with the review script only.")


if __name__ == "__main__":
    main()
