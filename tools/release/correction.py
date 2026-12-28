#!/usr/bin/env python3
"""A correction run: after a full end-to-end run that failed only because of its tests, run the failed and the corrected
tests again, not all of them (Brian Fisher, 2026-12-26 18:33: "yes add the rule please: ... when a correction changes
only test files, only the failed and corrected tests are run again").

    gh workflow run e2e.yaml --ref BRANCH -f correction_of=RUN_ID

The full run RUN_ID was of an earlier commit of the same branch. The rule holds only when every file changed since then
is a test file (TEST_FILES): the site is then the one the other tests passed on. A changed page, script, helper of the
tests (conftest.py, antweb.py ...), recorded page or workflow of the end-to-end tests asks for a full run. The run takes
every failed test, and every changed test file: only its changed tests when nothing else in the file changed, else all.
One recorded page may be added (Brian Fisher, 2026-12-27 15:20, D-724): one new line in the list of actions of
tests/e2e/expectations.json, when it is the only correction beside documents and unit tests. The run then takes the test
that opens every action too. A changed or removed line, or a second one, asks for a full run.
The release gate (gate.py, check 2) works all of this out again from GitHub and does not rely on this script's word.

Used by .github/workflows/e2e.yaml ("Choose the tests") and gate.py. Tests: tests/unit/test_release_correction.py.
"""
import argparse
import ast
import fnmatch
import json
import os
import re
import subprocess
import sys
from pathlib import Path

REPO = "calacademy-research/antweb"
ROOT = Path(__file__).resolve().parents[2]
E2E = "tests/e2e/test_*.py"
# files that change neither the site nor what the other end-to-end tests do
TEST_FILES = [E2E, "tests/unit/*", "test/*", "docs/*", "tests/e2e/areas.toml", "tests/e2e/README.md", ".github/workflows/tests.yaml"]
EXPECTATIONS = "tests/e2e/expectations.json"
ADDED_PAGE_TESTS = ["tests/e2e/test_actions.py::test_action_anonymous", "tests/e2e/test_actions.py::test_every_action_has_a_decision"]
MOST_FAILED = 10   # more failures than this are not a slip in a test (and the list of names could be cut short)
MOST_FILES = 300   # GitHub's list of changed files ends there
NOTICE = "e2e correction"


def not_test_files(changed):
    """The changed files that ask for a full run."""
    return sorted(f for f in changed if not any(fnmatch.fnmatch(f, p) for p in TEST_FILES))


def _pairs(pairs):
    if len({k for k, _ in pairs}) != len(pairs):
        raise ValueError("a name stands there twice")
    return dict(pairs)


def added_page(old, new):
    """The one action the new expectations.json has more than the old one ("/mapCounts"), or None when anything else in
    it differs: an entry changed or removed, more than one added, another part of the file."""
    try:
        was, now = (json.loads(text, object_pairs_hook=_pairs) for text in (old, new))
        more = [k for k in now["actions"] if k not in was["actions"]]
        if len(more) != 1 or not re.fullmatch(r"/[A-Za-z0-9_/]+", more[0]) or now["actions"][more[0]] not in ("ok", "login", "message"):
            return None
        rest = dict(now, actions={k: v for k, v in now["actions"].items() if k != more[0]})
    except (TypeError, ValueError, KeyError, AttributeError):
        return None
    return more[0] if rest == was else None


def settle(changed, old, new):
    """(changed, tests): the changed files without expectations.json, and the tests to run for it, when one added page is
    the only correction (D-724); else the files as they are and no tests. old, new: path -> a file's text then and now."""
    if EXPECTATIONS not in changed or any(fnmatch.fnmatch(f, E2E) for f in changed) or added_page(old(EXPECTATIONS), new(EXPECTATIONS)) is None:
        return changed, []
    return [f for f in changed if f != EXPECTATIONS], list(ADDED_PAGE_TESTS)


def function(name):
    """"test_y" of an annotation's name: "test_y", "TestX::test_y", "test_y[param]"."""
    return name.split("[", 1)[0].rsplit("::", 1)[-1].strip()


def failed_functions(notes):
    """(names, number of failures) of a run from its "e2e failed tests" notice."""
    for a in notes:
        m = re.match(r"(\d+) failed: (.*)", a.get("message") or "", re.S) if a.get("title") == "e2e failed tests" else None
        if m:
            return {function(n) for n in re.split(r";", m.group(2)) if function(n).startswith("test_")}, int(m.group(1))
    return set(), 0


def unplaced(notes, files):
    """The failures of a full run that no test function explains: a file that could not be read (a collection error), a
    test that no file has any more. files: {path: text} of the end-to-end tests at the full run's commit."""
    known = set()
    for text in files.values():
        try:
            tree = ast.parse(text)
        except SyntaxError:
            continue   # a file that cannot be read explains no failure
        known |= {n.name for n in ast.walk(tree) if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef))}
    for a in notes:
        m = re.match(r"\d+ failed: (.*)", a.get("message") or "", re.S) if a.get("title") == "e2e failed tests" else None
        if m:
            return sorted(n.strip() for n in m.group(1).split(";") if n.strip() and function(n) not in known)
    return []


def _parts(source):
    """The top level of a test file: {name: code} of its test functions, and the code of everything else, in order."""
    tests, rest = {}, []
    for node in ast.parse(source).body:
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)) and node.name.startswith("test_") and node.name not in tests:
            tests[node.name] = ast.dump(node)
        else:
            rest.append(ast.dump(node))
    return tests, rest


def changed_tests(old, new):
    """The names of the changed or new test functions of a file, or None when anything else in it changed (a helper, a
    constant, an import: every test of the file can be affected) or it is new."""
    if old is None:
        return None
    try:
        (was, rest_was), (now, rest_now) = _parts(old), _parts(new)
    except SyntaxError:
        return None
    if rest_was != rest_now:
        return None
    return sorted(n for n, code in now.items() if was.get(n) != code)


def targets(failed, changed, old, new, files):
    """The pytest arguments of a correction run, sorted. failed: the failed functions; changed: the files changed since;
    old, new: a file's text at the full run's commit and now (None: not there); files: {path: text} of every end-to-end
    test file now. A failed test that no file has any more was removed: it must be among the changed files."""
    wanted = set()
    for path in changed:
        if fnmatch.fnmatch(path, E2E) and new(path) is not None:
            names = changed_tests(old(path), new(path))
            wanted |= {path} if names is None else {f"{path}::{n}" for n in names}
    for path, text in files.items():
        names = {n.name for n in ast.walk(ast.parse(text)) if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef))}
        classes = {c.name: {n.name for n in c.body if isinstance(n, ast.FunctionDef)} for c in ast.parse(text).body if isinstance(c, ast.ClassDef)}
        for name in failed & names:
            inside = [c for c, members in classes.items() if name in members]
            wanted |= {f"{path}::{c}::{name}" for c in inside} or {f"{path}::{name}"}
    return sorted(t for t in wanted if "::" not in t or t.split("::", 1)[0] not in wanted)


def base_files(files, changed, old):
    """{path: text} of the end-to-end tests at the full run's commit: today's, with the changed ones as they were."""
    out = {p: t for p, t in files.items() if p not in changed}
    for path in changed:
        text = old(path) if fnmatch.fnmatch(path, E2E) else None
        if text is not None:
            out[path] = text
    return out


def refusal(failed, count, run, changed, status, chosen, lost=()):
    """Why no correction run can stand for a full run, or None. run: the full run; status: how the head compares with
    its commit ("ahead": it follows it)."""
    if run.get("status") != "completed" or run.get("conclusion") not in ("success", "failure"):
        return "the full run has not finished"
    if status not in ("ahead", "identical"):
        return "the head does not follow the commit of the full run"
    if len(changed) >= MOST_FILES:
        return f"{len(changed)} files changed since the full run: GitHub's list may be cut short"
    if lost:
        return "a failure that is no test function: " + ", ".join(lost)[:200]
    site = not_test_files(changed)
    if site:
        return "more than test files changed since the full run: " + ", ".join(site[:4])
    if run["conclusion"] == "failure" and not failed:
        return "the full run failed without naming a test"
    if count > MOST_FAILED:
        return f"{count} tests failed (at most {MOST_FAILED})"
    if not chosen:
        return "no test to run again"
    return None


# ---- the workflow's step ----

def _gh(path, raw=False):
    head = ["-H", "Accept: application/vnd.github.raw"] if raw else []
    return subprocess.run(["gh", "api", *head, path], capture_output=True, text=True, check=True).stdout


def _file_at(sha):
    def text(path):
        try:
            return _gh(f"repos/{REPO}/contents/{path}?ref={sha}", raw=True)
        except subprocess.CalledProcessError:
            return None
    return text


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--run", required=True, help="the id of the full run that failed")
    ap.add_argument("--sha", required=True, help="the commit to test now")
    args = ap.parse_args(argv)
    if not re.fullmatch(r"\d+", args.run):
        sys.exit("--run is a run id")
    run = json.loads(_gh(f"repos/{REPO}/actions/runs/{args.run}"))
    notes = []
    for job in json.loads(_gh(f"repos/{REPO}/actions/runs/{args.run}/jobs?per_page=100"))["jobs"]:
        notes += json.loads(_gh(f"repos/{REPO}/check-runs/{job['id']}/annotations?per_page=100"))
    compare = json.loads(_gh(f"repos/{REPO}/compare/{run['head_sha']}...{args.sha}"))
    changed = [f["filename"] for f in compare["files"]] + [f["previous_filename"] for f in compare["files"] if f.get("previous_filename")]
    failed, count = failed_functions(notes)
    files = {str(p.relative_to(ROOT)): p.read_text() for p in sorted(ROOT.glob(E2E))}
    was = _file_at(run["head_sha"])
    changed, page_tests = settle(changed, was, lambda p: (ROOT / p).read_text() if (ROOT / p).is_file() else None)
    if not_test_files(changed) or len(compare["files"]) >= MOST_FILES:   # refused below without reading a file
        chosen, lost = [], []
    else:
        try:
            chosen, lost = sorted(set(targets(failed, changed, was, files.get, files)) | set(page_tests)), unplaced(notes, base_files(files, changed, was))
        except SyntaxError as e:
            chosen, lost = [], [f"a test file that cannot be read now ({e.filename or ''} line {e.lineno})"]
    why = refusal(failed, count, run, changed, compare["status"], chosen, lost)
    if why:
        print(f"::error::no correction run: {why}. Start a full run.")
        return 1
    with open(os.environ["GITHUB_ENV"], "a") as f:
        f.write(f"E2E_TARGETS={' '.join(chosen)}\nE2E_AREAS=correction of run {args.run}\nE2E_CORRECTION={args.run}\n")
    print(f"::notice title={NOTICE}::of run {args.run}: {' '.join(chosen)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
