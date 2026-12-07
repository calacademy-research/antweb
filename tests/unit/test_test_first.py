"""The test-first check (tools/release/test_first.py; Brian Fisher, 2026-12-05): a PR that changes code needs a test
that fails on the code before the change and passes after it. Pure rules, then the check end to end on a small git
repository of its own."""
import importlib.util
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TOOL = ROOT / "tools/release/test_first.py"
spec = importlib.util.spec_from_file_location("test_first", TOOL)
tf = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tf)


def test_what_is_code():
    files = ["src/org/calacademy/antweb/A.java", "web/curate/x.jsp", "tools/place/place_daily.py", "docs/flows/a.md",
             "release-notes/1.2.3.md", "tests/unit/test_a.py", "test/org/calacademy/antweb/ATest.java", "README.md",
             ".version", "web/documentation/releaseNum.jsp", "docker/caddy/Caddyfile", ".github/workflows/e2e.yaml"]
    assert tf.needs_test(files) == ["src/org/calacademy/antweb/A.java", "web/curate/x.jsp",
                                    "tools/place/place_daily.py", "docker/caddy/Caddyfile",
                                    ".github/workflows/e2e.yaml"]
    assert tf.needs_test(["docs/a.md", "tests/e2e/test_x.py"]) == []
    # review of f44ab47: Markdown served by the site is site content (gate check 2 counts it so too)
    assert tf.needs_test(["web/help/howto.md", "docker/antweb/NOTES.md", "docs/flows/x/y.md", "CHANGES.md"]) \
        == ["web/help/howto.md", "docker/antweb/NOTES.md"]


def test_a_dependabot_bump_of_dependency_files_only_needs_no_test():
    """Brian Fisher, 2026-12-06 ("I agree with the Table so a YES to those rules"): a Dependabot bump that touches only
    the dependency files passes without his yes each time. Only Dependabot's own PRs, and only those files."""
    bot = "dependabot[bot]"
    assert tf.needs_test(["api/v3.1/requirements.txt"], bot) == []
    assert tf.needs_test(["api/v3.1/requirements.txt", "tests/e2e/requirements.txt", "docs/a.md"], bot) == [], \
        "tests/ is not code anyway"
    assert tf.needs_test(["api/v3.1/requirements.txt"]) == ["api/v3.1/requirements.txt"], "not without the author"
    assert tf.needs_test(["api/v3.1/requirements.txt"], "bpescador") == ["api/v3.1/requirements.txt"]
    assert tf.needs_test(["api/v3.1/requirements.txt", "api/v3.1/api.py"], bot) == ["api/v3.1/requirements.txt", "api/v3.1/api.py"], \
        "a bump that also changes code is judged like any PR"
    assert tf.needs_test(["tools/release/test_first.py"], bot) == ["tools/release/test_first.py"]


def test_the_standing_rule_counts_only_when_every_commit_is_dependabots_own():
    """Review of #431: the rule trusted who opened the PR; anyone with write access can push a commit of their own to a
    Dependabot branch. Every commit must be Dependabot's and signed (GitHub marks Dependabot's own commits verified);
    without the list of commits the rule does not apply."""
    bot = "dependabot[bot]"
    signed = {"verification": {"verified": True, "reason": "valid"}}
    own = {"author": {"login": bot}, "committer": {"login": "web-flow"}, "commit": signed}
    human = {"author": {"login": "someone"}, "committer": {"login": "web-flow"}, "commit": signed}
    unsigned = {"author": {"login": bot}, "committer": {"login": "web-flow"}, "commit": {"verification": {"verified": False, "reason": "unsigned"}}}
    # second review: the signature is the committer's; the author is only an email address anyone can write
    in_its_name = {"author": {"login": bot}, "committer": {"login": "someone"}, "commit": signed}
    assert tf.bump_author(bot, [own, in_its_name]) is None, "Dependabot as author, signed by someone else as committer"
    assert tf.bump_author(bot, [own, own]) == bot
    assert tf.bump_author(bot, [own, human]) is None, "a commit pushed by someone else"
    assert tf.bump_author(bot, [own, unsigned]) is None, "a commit that only names Dependabot as its author"
    assert tf.bump_author(bot, [own, {"author": None, "commit": {}}]) is None
    assert tf.bump_author(bot, []) is None and tf.bump_author(bot, None) is None, "no list of commits: no rule"
    assert tf.bump_author("bpescador", [own]) == "bpescador"
    assert tf.needs_test(["api/v3.1/requirements.txt"], tf.bump_author(bot, [own, human])) == ["api/v3.1/requirements.txt"]


def test_the_workflow_gives_the_check_the_author_and_the_commits():
    """Review of #431: without --author and --commits-file on both calls Dependabot's PRs fail Test first again."""
    text = (ROOT / ".github/workflows/test-first.yaml").read_text()
    wired = '--author "${PR_AUTHOR:-}" --commits-file /tmp/commits.json'
    assert text.count("test_first.py plan ") == 1 and text.count("test_first.py run ") == 1, "the two calls"
    assert text.count(wired) == 2, "plan and run both get the author and the commits"
    assert "pulls/$PR/commits" in text, "the commits come from the PR"


def test_the_docstring_gives_the_exemption_line_the_check_accepts():
    """Review of #427: the module text gave the line without the head sha, which the check refuses without a message."""
    line = [l.strip() for l in tf.__doc__.splitlines() if l.strip().startswith("Test-first: exempt")]
    assert line, tf.__doc__[:600]
    sample = line[0].replace("<head sha>", "abcdef1").replace("<his words>", "help text wording only")
    assert tf.exemption(sample, "abcdef1234"), sample


def test_exemption_needs_brians_dated_words_and_the_head():
    """Review of 9791f9f: an exemption names the commit it was given for, so a later push needs a new one (as check 4's
    "nightly-checked: <sha>")."""
    head = "9791f9fc22c0b8516e8ea3769bea3dab22f2cc3f"
    assert tf.exemption("Rollback: revert\nTest-first: exempt 9791f9f (Brian 2026-12-05: wording of a help box only)\n",
                        head) == "Brian 2026-12-05: wording of a help box only"
    assert tf.exemption(f"Test-first: exempt {head} (Brian 2026-12-05: wording of a help box only)", head)
    assert tf.exemption("Test-first: exempt 1234567 (Brian 2026-12-05: wording of a help box only)", head) is None, \
        "another commit"
    assert tf.exemption("Test-first: exempt (Brian 2026-12-05: wording of a help box only)", head) is None, "no commit"
    assert tf.exemption("Test-first: exempt 9791f9 (Brian 2026-12-05: wording of a help box only)", head) is None, \
        "at least 7 characters"
    assert tf.exemption("Test-first: exempt", head) is None
    assert tf.exemption("Test-first: exempt 9791f9f (Claude 2026-12-05: trivial change here)", head) is None
    assert tf.exemption("Test-first: exempt 9791f9f (Brian: no date given here)", head) is None
    assert tf.exemption("Test-first: exempt 9791f9f (Brian 2026-12-05: ok)", head) is None, "a few real words"
    assert tf.exemption(None, head) is None


def test_which_tests_count():
    changed = [("A", "tests/unit/test_new.py"), ("M", "test/org/calacademy/antweb/home/XDbTest.java"),
               ("D", "tests/unit/test_gone.py"), ("M", "tests/e2e/test_login.py"), ("M", "tests/unit/helpers.py"),
               ("A", "src/org/calacademy/antweb/Y.java")]
    assert tf.tests_of(changed) == {"unit": ["tests/unit/test_new.py"],
                                    "java": ["test/org/calacademy/antweb/home/XDbTest.java"],
                                    "e2e": ["tests/e2e/test_login.py"]}
    assert tf.java_class("test/org/calacademy/antweb/home/XDbTest.java") == "test.org.calacademy.antweb.home.XDbTest"


def test_changed_e2e_functions_only():
    src = ("import pytest\n\n"
           "def test_old():\n    assert 1\n\n"
           "@pytest.mark.skipif(False, reason='x')\n"
           "def test_new():\n    assert 2\n\n"
           "def helper():\n    return 3\n\n"
           "class TestPages:\n    def test_a(self):\n        assert 1\n\n    def test_b(self):\n        assert 2\n")
    assert tf.changed_test_functions(src, {6}) == ["test_new"], "a changed decorator counts"
    assert tf.changed_test_functions(src, {8}) == ["test_new"]
    assert tf.changed_test_functions(src, {11}) == [], "a helper is not a test"
    assert tf.changed_test_functions(src, {17}) == ["TestPages::test_b"]
    assert tf.changed_test_functions(src, {4}) == ["test_old"]
    # review of 6e798a6: a class docstring or attribute must not crash the gate
    cls = ('class TestForm:\n    """Doc."""\n    pytestmark = []\n\n    def test_a(self):\n        assert 1\n\n'
           '    def test_b(self):\n        assert 2\n')
    assert tf.changed_test_functions(cls, {9}) == ["TestForm::test_b"]
    assert tf.changed_test_functions(cls, {2}) == ["TestForm::test_a", "TestForm::test_b"], "a class-level change: all"
    diff = "@@ -3,0 +4,2 @@\n+a\n+b\n@@ -10 +12 @@\n-x\n+y\n@@ -20,2 +21,0 @@\n-gone\n"
    assert tf.added_lines(diff) == {4, 5, 12}
    # review of f44ab47: a GitHub patch has context lines; only the + lines count (new-file numbers)
    github = "@@ -10,7 +10,9 @@ def f():\n a\n b\n c\n+new1\n+new2\n-gone\n d\n e\n\\ No newline at end of file\n"
    assert tf.added_lines(github) == {13, 14}


def test_verdicts():
    red_green = {"kind": "unit", "id": "a", "base": "red", "head": "green"}
    green_green = {"kind": "unit", "id": "b", "base": "green", "head": "green"}
    both_red = {"kind": "unit", "id": "c", "base": "red", "head": "red"}
    assert tf.verdict([], [], None)[0] == "not-needed"
    assert tf.verdict([], ["src/A.java"], "Brian 2026-12-05: copy change only")[0] == "exempt"
    assert tf.verdict([], ["src/A.java"], None)[0] == "fail"
    assert tf.verdict([green_green], ["src/A.java"], None)[0] == "fail", "a test green on the old code proves nothing"
    assert tf.verdict([both_red], ["src/A.java"], None)[0] == "fail", "unjudged is no evidence"
    assert tf.verdict([green_green, red_green], ["src/A.java"], None) == ("pass", "a")


_TMP = tempfile.TemporaryDirectory(prefix="tf-tests-")   # removed when the run ends (review of 9791f9f)


def _repo():
    """A git repository with tools/add.py (a bug: subtracts) on master; returns its path."""
    d = Path(tempfile.mkdtemp(prefix="tf-repo-", dir=_TMP.name))
    g = lambda *a: subprocess.run(["git", *a], cwd=d, check=True, capture_output=True)
    g("init", "-q", "-b", "master")
    g("config", "user.email", "t@example.org")
    g("config", "user.name", "t")
    (d / "tools").mkdir()
    (d / "tests/unit").mkdir(parents=True)
    (d / "tools/add.py").write_text("def add(a, b):\n    return a - b\n")
    (d / "tests/unit/test_old.py").write_text("assert 1 == 1\n")
    g("add", ".")
    g("commit", "-qm", "base")
    return d, g


def _check(repo, comments=None, author=None, commits=None):
    env = {**os.environ, "TEST_FIRST_REPO": str(repo)}
    args = [sys.executable, str(TOOL), "run", "--base", "master", "--head", "HEAD"]
    if author is not None:
        args += ["--author", author]
    if commits is not None:
        f = repo.parent / (repo.name + "-commits.json")
        f.write_text(json.dumps(commits))
        args += ["--commits-file", str(f)]
    if comments is not None:
        f = repo.parent / (repo.name + "-comments.json")
        f.write_text(json.dumps(comments))
        args += ["--exempt-file", str(f)]
    p = subprocess.run(args, env=env, capture_output=True, text=True, cwd=repo)
    return p.returncode, p.stdout + p.stderr


TEST_ADD = ("import sys, pathlib\nsys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2] / 'tools'))\n"
            "from add import add\nassert add(2, 3) == 5, add(2, 3)\n")


def test_end_to_end_a_fix_with_a_test_that_fails_first_passes():
    repo, g = _repo()
    g("checkout", "-qb", "fix")
    (repo / "tools/add.py").write_text("def add(a, b):\n    return a + b\n")
    (repo / "tests/unit/test_add.py").write_text(TEST_ADD)
    g("add", ".")
    g("commit", "-qm", "fix")
    code, out = _check(repo)
    assert code == 0, out
    assert "PASS" in out and "tests/unit/test_add.py: base red, head green" in out, out


def test_end_to_end_a_test_that_passes_on_the_old_code_is_refused():
    repo, g = _repo()
    g("checkout", "-qb", "fix")
    (repo / "tools/add.py").write_text("def add(a, b):\n    return a + b\n")
    (repo / "tests/unit/test_weak.py").write_text("assert True\n")
    g("add", ".")
    g("commit", "-qm", "fix with a weak test")
    code, out = _check(repo)
    assert code == 1, out
    assert "FAIL" in out and "base green" in out, out


def test_end_to_end_a_dependabot_bump_by_its_commits():
    """Review of a57c383: the whole command with --author and --commits-file, as the workflow calls it."""
    repo, g = _repo()
    (repo / "api/v3.1").mkdir(parents=True)
    (repo / "api/v3.1/requirements.txt").write_text("flask==3.0.0\n")
    g("add", ".")
    g("commit", "-qm", "requirements")
    g("checkout", "-qb", "dependabot/pip/flask")
    (repo / "api/v3.1/requirements.txt").write_text("flask==3.0.3\n")
    g("add", ".")
    g("commit", "-qm", "Bump flask")
    bot = "dependabot[bot]"
    own = {"author": {"login": bot}, "committer": {"login": "web-flow"}, "commit": {"verification": {"verified": True, "reason": "valid"}}}
    human = dict(own, author={"login": "someone"})
    code, out = _check(repo, author=bot, commits=[own])
    assert code == 0 and "FAIL" not in out, out
    code, out = _check(repo, author=bot, commits=[own, human])
    assert code == 1 and "FAIL" in out, out
    code, out = _check(repo, author=bot, commits=[])
    assert code == 1, "an empty list of commits (the workflow's default) is no rule: " + out


def test_end_to_end_no_test_refused_unless_exempt():
    repo, g = _repo()
    g("checkout", "-qb", "fix")
    (repo / "tools/add.py").write_text("def add(a, b):\n    return a + b  # fixed\n")
    g("add", ".")
    g("commit", "-qm", "fix without a test")
    code, out = _check(repo)
    assert code == 1 and "adds or changes no test" in out, out
    sha = subprocess.run(["git", "rev-parse", "HEAD"], cwd=repo, capture_output=True, text=True).stdout.strip()
    line = f"Test-first: exempt {sha[:9]} (Brian 2026-12-05: emergency fix, test follows tomorrow)\n"
    code, out = _check(repo, [{"user": {"login": "bpescador"},
                               "body": "Test-first: exempt 0000000 (Brian 2026-12-05: emergency fix, test follows tomorrow)"}])
    assert code == 1, "an exemption for another commit: " + out
    code, out = _check(repo, [{"user": {"login": "someone"}, "body": line}])
    assert code == 1, "only Brian's account can exempt: " + out
    code, out = _check(repo, [{"user": {"login": "bpescador"}, "body": line}])
    assert code == 0 and "EXEMPT" in out, out


def test_end_to_end_docs_only_needs_nothing():
    repo, g = _repo()
    g("checkout", "-qb", "docs")
    (repo / "docs").mkdir()
    (repo / "docs/a.md").write_text("words\n")
    g("add", ".")
    g("commit", "-qm", "docs")
    code, out = _check(repo)
    assert code == 0 and "NOT-NEEDED" in out, out


def test_end_to_end_a_pytest_style_file_runs_under_pytest():
    """Review of #427: a test file without a __main__ block only defines functions; run as a script it exits 0 on both
    sides, so it runs under pytest."""
    repo, g = _repo()
    g("checkout", "-qb", "fix")
    (repo / "tools/add.py").write_text("def add(a, b):\n    return a + b\n")
    (repo / "tests/unit/test_add_pytest.py").write_text(
        "import sys, pathlib\nsys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2] / 'tools'))\n"
        "from add import add\n\ndef test_add():\n    assert add(2, 3) == 5\n")
    g("add", ".")
    g("commit", "-qm", "fix with a pytest-style test")
    code, out = _check(repo)
    assert code == 0 and "test_add_pytest.py: base red, head green" in out, out
    assert tf.unit_command(repo / "tests/unit/test_add_pytest.py")[1:3] == ["-m", "pytest"]
    assert tf.unit_command(repo / "tests/unit/test_old.py")[1:] == [str(repo / "tests/unit/test_old.py")]
    assert tf.unit_command(TOOL.parents[2] / "tests/unit/test_test_first.py")[1:2] != ["-m"], "a __main__ block: script"
    # review of 6e798a6: class-style and async test files run under pytest too
    for i, body in enumerate(["class TestX:\n    def test_a(self):\n        assert 0\n",
                              "async def test_a():\n    assert 0\n"]):
        f = repo / f"tests/unit/test_style{i}.py"
        f.write_text(body)
        assert tf.unit_command(f)[1:3] == ["-m", "pytest"], body


if __name__ == "__main__":
    for name, fn in list(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
    print("ok")
