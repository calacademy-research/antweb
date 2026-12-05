#!/usr/bin/env python3
"""Test first: a pull request that changes code must bring a test that FAILS on the code before the change.

    python3 tools/release/test_first.py plan --base SHA [--head SHA] [--body-file F] [--json out.json]
    python3 tools/release/test_first.py run  --base SHA [--head SHA] [--body-file F] [--json out.json]
                                            [--java] [--e2e-production]

Brian Fisher, 2026-12-05 (after Joe Russack's review of the AntWeb and AntCat pull requests since October: the tests
went in with the fixes, so nothing showed they would have caught the bugs). Adapted from bin/test_first.py of the CAS
dev-process skill (calacademy-research/cas-ai, skills/dev-process).

The rule, for base = where the PR leaves master and head = the PR head:
  * A PR that changes code (anything but docs, release notes, tests and the version files: needs_test) needs at least
    one test, added or changed in base..head, that is RED on base and GREEN on head.
  * The only way past is Brian's word in the PR text, one line:  Test-first: exempt (Brian 2026-12-05: <his words>)

What runs where:
  * tests/unit/test_*.py (Python, run as scripts): on a copy of base with head's test files, then on head.
  * test/**/*Test.java (JUnit 3/4, junit.textui.TestRunner): --java. Compiles all of src/ of base (then of head) in
    the tomcat:11-jdk21 image, against WEB-INF/lib and Tomcat's jars, with a MySQL 8.4 for the *DbTest classes, then
    the changed test classes against it (the package of the tests is test.*, so the checkout is the source path). A test that does not compile on base is
    red: it uses what the change adds.
  * tests/e2e/test_*.py: --e2e-production. Only the test functions the PR adds or changes, against PRODUCTION, which
    still runs the old code (ANTWEB_URL, normally an SSH tunnel to Tomcat's local port, with ANTWEB_PRODUCTION=1: read
    only, every request that is not GET or HEAD and every login is skipped, tests/e2e/conftest.py). Green on head is
    the staging run of the release gate (check 2). Tests that must log in or write cannot run on production: for
    those the gate accepts an e2e run of the head that failed in the changed tests while staging had the base's code
    (release gate check 11).
A test red on both sides could not run here (it needs a database or container the job does not have): "unjudged",
listed, not evidence. Exit 0: not needed, exempt, or at least one test red on base and green on head. Exit 1: none.
"""
import argparse
import ast
import fnmatch
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

# TEST_FIRST_REPO: another checkout (tests/unit/test_test_first.py runs the check on a small repository of its own)
ROOT = Path(os.environ.get("TEST_FIRST_REPO") or Path(__file__).resolve().parents[2])

# Not code: a PR that changes only these needs no test (a release PR changes .version, releaseNum.jsp and the notes).
NOT_CODE = ["docs/*", "release-notes/*", "tests/*", "test/*", "*.md", ".version",
            "web/documentation/releaseNum.jsp", ".gitignore", "LICENSE*"]
UNIT = "tests/unit/test_*.py"
JAVA = "test/*Test.java"
E2E = "tests/e2e/test_*.py"
EXEMPT = re.compile(r"^\s*Test-first:\s*exempt\s*\((Brian \d{4}-\d{2}-\d{2}: .{8,})\)\s*$", re.M | re.I)
TIMEOUT = 900


def git(*args, cwd=ROOT):
    return subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True, check=True).stdout


# ---- the plan (pure functions: tests/unit/test_test_first.py) ----

def needs_test(files):
    """The changed files that are code (not NOT_CODE)."""
    return [f for f in files if not any(fnmatch.fnmatch(f, p) for p in NOT_CODE)]


def exemption(body):
    """Brian's words from a "Test-first: exempt (Brian <date>: <words>)" line of the PR text, or None."""
    m = EXEMPT.search(body or "")
    return m.group(1).strip() if m else None


def tests_of(changed):
    """{kind: [paths]} of the test files added or changed (status A or M; a deleted test is no evidence)."""
    out = {"unit": [], "java": [], "e2e": []}
    for status, path in changed:
        if status[:1] not in "AM":
            continue
        for kind, pat in (("unit", UNIT), ("java", JAVA), ("e2e", E2E)):
            if fnmatch.fnmatch(path, pat):
                out[kind].append(path)
    return out


def added_lines(diff_text):
    """Line numbers (in the new file) that a `git diff -U0` adds or changes."""
    lines = set()
    for m in re.finditer(r"^@@ -\S+ \+(\d+)(?:,(\d+))? @@", diff_text, re.M):
        start, count = int(m.group(1)), int(m.group(2) if m.group(2) is not None else 1)
        lines.update(range(start, start + count))
    return lines


def changed_test_functions(source, lines):
    """pytest ids (name, or Class::name) of the test functions whose body has a changed line. A changed decorator line
    counts for its function."""
    ids = []
    tree = ast.parse(source)

    def span(node):
        first = min([node.lineno] + [d.lineno for d in node.decorator_list])
        return set(range(first, node.end_lineno + 1))

    for node in tree.body:
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)) and node.name.startswith("test"):
            if span(node) & lines:
                ids.append(node.name)
        elif isinstance(node, ast.ClassDef) and node.name.startswith("Test"):
            for sub in node.body:
                if isinstance(sub, (ast.FunctionDef, ast.AsyncFunctionDef)) and sub.name.startswith("test"):
                    if span(sub) & lines or (span(node) & lines and not any(span(s) & lines for s in node.body)):
                        ids.append(f"{node.name}::{sub.name}")
    return ids


def java_class(path):
    """test/org/x/FooTest.java -> test.org.x.FooTest (the package of the test sources starts with test.)"""
    return path[:-len(".java")].replace("/", ".")


def verdict(results, code_files, exempt):
    """("not-needed" | "exempt" | "pass" | "fail", reason) from the per-test results."""
    if not code_files:
        return "not-needed", "no code changed"
    if exempt:
        return "exempt", exempt
    # an e2e test's green on head is the staging run of the release gate (check 2), not this job
    proof = [r for r in results if r["base"] == "red" and (r["head"] == "green" or
                                                           (r["kind"] == "e2e" and r["head"] == "staging run"))]
    if proof:
        return "pass", ", ".join(r["id"] for r in proof[:6]) + (" and more" if len(proof) > 6 else "")
    if not results:
        return "fail", "the PR changes code but adds or changes no test"
    return "fail", "no added or changed test failed on the code before the change"


# ---- running ----

def run(cmd, cwd, env=None, timeout=TIMEOUT):
    try:
        p = subprocess.run(cmd, cwd=cwd, env={**os.environ, **(env or {})}, capture_output=True, text=True,
                           timeout=timeout)
        return p.returncode, (p.stdout + p.stderr)[-3000:]
    except subprocess.TimeoutExpired:
        return 124, "timed out"


def base_tree(base, head, tests):
    """A detached worktree at base with head's copies of every changed file under tests/ and test/ (the new tests
    and their helpers)."""
    d = Path(tempfile.mkdtemp(prefix="testfirst-base-"))
    git("worktree", "add", "--detach", "-q", str(d), base)
    for path in tests:
        dst = d / path
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_bytes(subprocess.run(["git", "show", f"{head}:{path}"], cwd=ROOT, capture_output=True,
                                       check=True).stdout)
    return d


def remove_tree(d):
    subprocess.run(["git", "worktree", "remove", "--force", str(d)], cwd=ROOT, capture_output=True)
    shutil.rmtree(d, ignore_errors=True)


def unit_results(files, base_root, head_root):
    out = []
    for f in files:
        b, blog = run([sys.executable, f], base_root)
        h, hlog = run([sys.executable, f], head_root)
        out.append(result("unit", f, b, h, blog, hlog))
    return out


def result(kind, ident, base_code, head_code, base_log="", head_log=""):
    r = {"kind": kind, "id": ident, "base": "green" if base_code == 0 else "red",
         "head": "green" if head_code == 0 else "red"}
    if r["base"] == "red" and r["head"] == "red":
        r["note"] = "unjudged: fails on head too here (needs a database or container this job lacks?)"
        r["head_log"] = head_log[-600:]
    if r["base"] == "red":
        r["base_log"] = base_log[-600:]
    return r


JAVA_SCRIPT = r"""
set -u
cd /tree
find src -name '*.java' > /tmp/sources.txt
mkdir -p /tmp/classes /tmp/res /tmp/tc
cp etc/AppResStageDocker.properties /tmp/res/AntwebResources.properties 2>/dev/null || true
cp docker/antweb/platform.properties /tmp/res/ 2>/dev/null || true
CP="/tmp/res:/tmp/classes:/tree/WEB-INF/lib/*:/usr/local/tomcat/lib/*:/tree/test/lib/junit-4.12.jar"
javac -nowarn -encoding UTF-8 -proc:none -cp "WEB-INF/lib/*:/usr/local/tomcat/lib/*" -d /tmp/classes @/tmp/sources.txt \
  > /tmp/src.txt 2>&1 || { echo "SOURCES DO NOT COMPILE"; tail -20 /tmp/src.txt; exit 3; }
for f in $TESTS; do
  cls=$(echo "${f%.java}" | tr / .)
  if ! javac -nowarn -encoding UTF-8 -proc:none -cp "$CP" -sourcepath /tree -d /tmp/tc "/tree/$f" > /tmp/c.txt 2>&1; then
    echo "RESULT $cls compile"; tail -5 /tmp/c.txt; continue
  fi
  if java -cp "/tmp/tc:$CP" junit.textui.TestRunner "$cls" > /tmp/o.txt 2>&1; then echo "RESULT $cls ok"
  else echo "RESULT $cls fail"; grep -v LogMgr /tmp/o.txt | tail -8; fi
done
"""


def java_side(tree, files, network):
    """{class: (status, log)} for one side: status ok, fail or compile; ("sources", log) when src/ does not compile."""
    code, log = run(["docker", "run", "--rm", "--network", network, "-e", "TESTS=" + " ".join(files),
                     "-e", "ANTWEB_TEST_DB_URL=jdbc:mysql://mysql:3306/ant?useSSL=false&allowPublicKeyRetrieval=true",
                     "-v", f"{tree}:/tree:ro", "--entrypoint", "sh", "tomcat:11-jdk21", "-c", JAVA_SCRIPT],
                    cwd=ROOT, timeout=2400)
    if code == 3:
        return {java_class(f): ("sources", log) for f in files}
    out = {}
    for line in log.splitlines():
        m = re.match(r"RESULT (\S+) (ok|fail|compile)$", line)
        if m:
            out[m.group(1)] = (m.group(2), log)
    return out


def java_results(files, base_root, head_root, network):
    b, h = java_side(base_root, files, network), java_side(head_root, files, network)
    out = []
    for f in files:
        cls = java_class(f)
        bs, blog = b.get(cls, ("fail", "no result"))
        hs, hlog = h.get(cls, ("fail", "no result"))
        if bs == "sources":   # base's own code does not compile: nothing to judge on that side
            out.append({"kind": "java", "id": cls, "base": "unjudged", "head": "green" if hs == "ok" else "red",
                        "note": "src/ of base does not compile"})
            continue
        r = result("java", cls, 0 if bs == "ok" else 1, 0 if hs == "ok" else 1, blog, hlog)
        if bs == "compile":
            r["note"] = "does not compile on base (uses what the change adds)"
        out.append(r)
    return out


def e2e_results(files, head, base):
    """Run the changed test functions of each file against production (old code): red there is the evidence; green on
    head comes from the staging run (gate check 2)."""
    ids = []
    for f in files:
        diff = git("diff", "-U0", base, head, "--", f)
        source = git("show", f"{head}:{f}")
        ids += [f"{f}::{t}" for t in changed_test_functions(source, added_lines(diff))]
    if not ids:
        return []
    if os.environ.get("ANTWEB_PRODUCTION") != "1" or not os.environ.get("ANTWEB_URL"):
        raise SystemExit("--e2e-production needs ANTWEB_URL and ANTWEB_PRODUCTION=1 (read-only run)")
    xml = Path(tempfile.mkdtemp()) / "e2e.xml"
    run([sys.executable, "-m", "pytest", "-q", "-p", "no:cacheprovider", f"--junitxml={xml}", *ids], ROOT,
        timeout=1800)
    out = []
    for case in (ET.parse(xml).getroot().iter("testcase") if xml.exists() else []):
        name = case.get("name", "").split("[", 1)[0]
        f = case.get("file") or ""
        bad = case.find("failure") if case.find("failure") is not None else case.find("error")
        skipped = case.find("skipped") is not None
        ident = next((i for i in ids if i.endswith("::" + name) or i.endswith(name)), name)
        state = "skipped" if skipped else ("red" if bad is not None else "green")
        r = {"kind": "e2e", "id": ident, "base": state, "head": "staging run"}
        if bad is not None:
            r["base_log"] = (bad.get("message") or "")[:600]
        if state == "skipped":
            r["note"] = "skipped on production (logs in or writes): needs a staging run on the base's code"
        out.append(r)
    return out


def changed_files(base, head):
    rows = [l.split("\t") for l in git("diff", "--name-status", "--no-renames", base, head).splitlines() if l.strip()]
    return [(r[0], r[-1]) for r in rows]


def report(res):
    lines = [f"Test first: {res['verdict'].upper()} - {res['reason']}"]
    if res["code_files"]:
        lines.append(f"  code changed: {len(res['code_files'])} files ({', '.join(res['code_files'][:5])}"
                     f"{' ...' if len(res['code_files']) > 5 else ''})")
    for r in res["results"]:
        lines.append(f"  {r['kind']:5} {r['id']}: base {r['base']}, head {r['head']}"
                     + (f"  ({r['note']})" if r.get("note") else ""))
    return "\n".join(lines)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("action", choices=["plan", "run"])
    ap.add_argument("--base", required=True, help="where the PR leaves master (git merge-base origin/master HEAD)")
    ap.add_argument("--head", default="HEAD")
    ap.add_argument("--body-file", help="the PR text (for an exemption line)")
    ap.add_argument("--json", type=Path)
    ap.add_argument("--java", action="store_true", help="run changed Java tests (needs docker and the network NAME "
                                                         "of a MySQL 8.4 container called mysql: --java-network)")
    ap.add_argument("--java-network", default="testfirst")
    ap.add_argument("--e2e-production", action="store_true",
                    help="run changed e2e test functions against production (read-only; ANTWEB_URL, ANTWEB_PRODUCTION=1)")
    args = ap.parse_args(argv)

    head = git("rev-parse", args.head).strip()
    base = git("rev-parse", args.base).strip()
    changed = changed_files(base, head)
    code = needs_test([p for _, p in changed])
    body = Path(args.body_file).read_text() if args.body_file else ""
    exempt = exemption(body)
    tests = tests_of(changed)
    results = []
    if args.action == "run" and code and not exempt:
        support = [p for s, p in changed if s[:1] in "AM" and (p.startswith("tests/") or p.startswith("test/"))]
        tree = base_tree(base, head, support)
        try:
            results += unit_results(tests["unit"], tree, ROOT)
            if args.java and tests["java"]:
                results += java_results(tests["java"], tree, ROOT, args.java_network)
            if args.e2e_production and tests["e2e"]:
                results += e2e_results(tests["e2e"], head, base)
        finally:
            remove_tree(tree)
    v, reason = verdict(results, code, exempt) if args.action == "run" else ("plan", f"tests: {tests}")
    res = {"base": base, "head": head, "code_files": code, "exempt": exempt, "tests": tests, "results": results,
           "verdict": v, "reason": reason}
    print(report(res))
    if args.json:
        args.json.write_text(json.dumps(res, indent=1))
    return 0 if v in ("pass", "exempt", "not-needed", "plan") else 1


if __name__ == "__main__":
    sys.exit(main())
