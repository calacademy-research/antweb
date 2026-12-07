#!/usr/bin/env python3
"""Test first: a pull request that changes code must bring a test that FAILS on the code before the change.

    python3 tools/release/test_first.py plan --base SHA [--head SHA] [--exempt-file F] [--json out.json]
    python3 tools/release/test_first.py run  --base SHA [--head SHA] [--exempt-file F] [--json out.json] [--java]
    both also take [--author LOGIN --commits-file F] for the Dependabot rule (bump_author; the workflow gives them)

Brian Fisher, 2026-12-05 (after Joe Russack's review of the AntWeb and AntCat pull requests since October: the tests
went in with the fixes, so nothing showed they would have caught the bugs). Adapted from bin/test_first.py of the CAS
dev-process skill (calacademy-research/cas-ai, skills/dev-process).

The rule, for base = where the PR leaves master and head = the PR head:
  * A PR that changes code (anything but docs, release notes, tests and the version files: needs_test) needs at least
    one test, added or changed in base..head, that is RED on base and GREEN on head.
  * The only way past is Brian's word in a PR comment from his GitHub account (BRIAN_LOGIN), one line:
        Test-first: exempt <head sha> (Brian 2026-12-05: <his words>)
    Claude works through the same account and never writes that line unless Brian gave the words in chat.
  * Standing rule (Brian Fisher, 2026-12-06, so that he is not asked for a yes each time): a pull request opened by
    Dependabot that changes only dependency files (DEPENDENCY_FILES) needs no test. The Tests workflow and the
    security scan still run on it. A PR that changes the check itself keeps needing his comment.

What runs here (the Test first workflow):
  * tests/unit/test_*.py: on a copy of base with head's test files, then on head; run as a script when the file has
    a __main__ block, otherwise under pytest.
  * test/**/*Test.java (JUnit, junit.textui.TestRunner): --java. Compiles all of src/ of base (then of head) in the
    tomcat:11-jdk21 image, against WEB-INF/lib and Tomcat's jars, with a MySQL 8.4 for the *DbTest classes, then the
    changed test classes against it (the package of the tests is test.*, so the checkout is the source path). A test
    that does not compile on base is red: it uses what the change adds.
  * e2e tests (tests/e2e) are never run here: they need a site with the old code, and production must not run a PR's
    code (review of #427). Their red run is an e2e run on staging while staging has master's code; release gate
    check 11 finds it (tools/release/README.md, "Test first").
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
from pathlib import Path

# TEST_FIRST_REPO: another checkout (tests/unit/test_test_first.py runs the check on a small repository of its own)
ROOT = Path(os.environ.get("TEST_FIRST_REPO") or Path(__file__).resolve().parents[2])

# Not code: a PR that changes only these needs no test (a release PR changes .version, releaseNum.jsp and the notes).
NOT_CODE = ["docs/*", "release-notes/*", "tests/*", "test/*", "*.md", ".version",
            "web/documentation/releaseNum.jsp", ".gitignore", "LICENSE*"]
TOP_LEVEL_ONLY = {"*.md", "LICENSE*"}   # Markdown below the top (web/help/*.md) is site content, as in gate check 2
CHECK_FILES = ["tools/release/test_first.py", ".github/workflows/test-first.yaml"]   # what produces the Test first run
DEPENDABOT = "dependabot[bot]"               # the author of Dependabot's pull requests
GITHUB_COMMITTER = "web-flow"                # the committer of commits GitHub makes and signs itself (Dependabot's)
DEPENDENCY_FILES = ["api/*/requirements.txt"]   # what a version bump changes (tests/e2e/requirements.txt: not code)
UNIT = "tests/unit/test_*.py"
JAVA = "test/*Test.java"
E2E = "tests/e2e/test_*.py"
BRIAN_LOGIN = "bpescador"   # Brian Fisher's GitHub account: the only one whose comment can exempt a PR
# Test-first: exempt <head sha, 7 or more characters> (Brian <date>: <words>); the sha ties it to one commit (review
# of 9791f9f: otherwise it counted for every later push, as check 4's "nightly-checked: <sha>" was tied for that reason)
EXEMPT = re.compile(r"^\s*Test-first:\s*exempt\s+([0-9a-f]{7,40})\s*\((Brian \d{4}-\d{2}-\d{2}: .{8,})\)\s*$", re.M | re.I)
TIMEOUT = 900


def git(*args, cwd=ROOT):
    return subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True, check=True).stdout


# ---- the plan (pure functions: tests/unit/test_test_first.py) ----

def needs_test(files, author=None):
    """The changed files that are code (not NOT_CODE). [] for a Dependabot PR (author: what bump_author gives)
    whose code files are all dependency files: the standing rule of 2026-12-06."""
    def not_code(f, p):
        return fnmatch.fnmatch(f, p) and not (p in TOP_LEVEL_ONLY and "/" in f)
    code = [f for f in files if not any(not_code(f, p) for p in NOT_CODE)]
    if dependency_bump(code, author):
        return []
    return code


def dependency_bump(code, author):
    """Whether these code files are a Dependabot bump of dependency files only."""
    return bool(code) and author == DEPENDABOT and all(any(fnmatch.fnmatch(f, p) for p in DEPENDENCY_FILES) for f in code)


def bump_author(opener, commits):
    """The author to judge the PR by: DEPENDABOT only when Dependabot opened it and every commit (commits: the API's
    pulls/N/commits) is Dependabot's own: author Dependabot, committer GitHub itself (web-flow) and a valid signature,
    as Dependabot's commits here are (#349; to check: gh api repos/OWNER/REPO/pulls/N/commits). Reviews of #431: anyone with write access can push to a Dependabot
    branch; the author is only an email address anyone can write, and the signature is the committer's.
    A human commit (also "Update branch" in the web page) ends the rule for the PR: "@dependabot rebase" keeps it.
    Without the list of commits: None, the rule does not apply. What this does not stop (third review): someone with
    write access who gets GitHub itself to commit and sign in Dependabot's name; the rule saves Brian a yes on
    routine bumps, the PR's diff is still read before a merge."""
    if opener != DEPENDABOT:
        return opener
    def own(c):
        signature = (c.get("commit") or {}).get("verification") or {}
        return ((c.get("author") or {}).get("login") == DEPENDABOT and (c.get("committer") or {}).get("login") == GITHUB_COMMITTER
                and signature.get("verified") is True and signature.get("reason") == "valid")
    return DEPENDABOT if commits and all(own(c) for c in commits) else None


def exemption(text, head):
    """Brian's words from a "Test-first: exempt <sha> (Brian <date>: <words>)" line whose sha starts the head, or None."""
    for m in EXEMPT.finditer(text or ""):
        if head and head.lower().startswith(m.group(1).lower()):
            return m.group(2).strip()
    return None


def exemption_from_comments(comments, head):
    """Brian's words from the newest PR comment of BRIAN_LOGIN with an exemption line (review of #427: a line in the
    PR text could be added by anyone who can edit it), or None."""
    for c in reversed(comments or []):
        if (c.get("user") or {}).get("login") == BRIAN_LOGIN:
            words = exemption(c.get("body"), head)
            if words:
                return words
    return None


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
    """Line numbers (in the new file) of the + lines of a unified diff (`git diff -U0`, or GitHub's patch with its
    context lines: those are not changes)."""
    lines, n = set(), None
    for line in diff_text.splitlines():
        m = re.match(r"@@ -\S+ \+(\d+)(?:,\d+)? @@", line)
        if m:
            n = int(m.group(1))
        elif n is None or line.startswith("\\"):
            continue
        elif line.startswith("+"):
            lines.add(n)
            n += 1
        elif not line.startswith("-"):
            n += 1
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
                    funcs = [s for s in node.body if isinstance(s, (ast.FunctionDef, ast.AsyncFunctionDef))]
                    if span(sub) & lines or (span(node) & lines and not any(span(s) & lines for s in funcs)):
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
    proof = [r for r in results if r["base"] == "red" and r["head"] == "green"]
    if proof:
        return "pass", ", ".join(r["id"] for r in proof[:6]) + (" and more" if len(proof) > 6 else "")
    if not results:
        return "fail", "the PR changes code but adds or changes no test this job runs (e2e tests: a staging run on master's code, gate check 11)"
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


def unit_command(path):
    """A file that defines test functions but has no __main__ block to call them would exit 0 on both sides as a
    script (review of #427), so it runs under pytest. Every other file runs as a script, the CI style here (a
    __main__ block, or checks at the top level)."""
    source = path.read_text(encoding="utf-8", errors="replace")
    tests = re.search(r"^(async def test|def test|class Test)", source, re.M)
    if re.search(r"^if __name__ == .__main__.:", source, re.M) or not tests:
        return [sys.executable, str(path)]
    return [sys.executable, "-m", "pytest", "-q", "-p", "no:cacheprovider", str(path)]


def unit_results(files, base_root, head_root):
    out = []
    for f in files:
        b, blog = run(unit_command(Path(head_root) / f)[:-1] + [f], base_root)
        h, hlog = run(unit_command(Path(head_root) / f)[:-1] + [f], head_root)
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
    ap.add_argument("--author", help="the login that opened the PR (Dependabot's dependency bumps need no test)")
    ap.add_argument("--commits-file", help="the PR's commits, as JSON (gh api .../pulls/N/commits): see bump_author")
    ap.add_argument("--exempt-file", help="the PR comments of BRIAN_LOGIN, as JSON (gh api .../issues/N/comments)")
    ap.add_argument("--json", type=Path)
    ap.add_argument("--java", action="store_true", help="run changed Java tests (needs docker and the network NAME "
                                                         "of a MySQL 8.4 container called mysql: --java-network)")
    ap.add_argument("--java-network", default="testfirst")
    args = ap.parse_args(argv)

    head = git("rev-parse", args.head).strip()
    base = git("rev-parse", args.base).strip()
    changed = changed_files(base, head)
    commits = json.loads(Path(args.commits_file).read_text() or "[]") if args.commits_file else None
    code = needs_test([p for _, p in changed], bump_author(args.author, commits))
    exempt = exemption_from_comments(json.loads(Path(args.exempt_file).read_text() or "[]"), head) if args.exempt_file else None
    tests = tests_of(changed)
    results = []
    if args.action == "run" and code and not exempt:
        support = [p for s, p in changed if s[:1] in "AM" and (p.startswith("tests/") or p.startswith("test/"))]
        tree = base_tree(base, head, support)
        try:
            results += unit_results(tests["unit"], tree, ROOT)
            if args.java and tests["java"]:
                results += java_results(tests["java"], tree, ROOT, args.java_network)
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
