"""tools/release/correction.py and the gate's reading of it (Brian Fisher, 2026-12-26 18:33: "when a correction changes
only test files, only the failed and corrected tests are run again"). Plain functions, no network.

    python3 tests/unit/test_release_correction.py
"""
import importlib.util
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "tools/release" / f"{name}.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


c, gate = load("correction"), load("gate")
A, B = "a" * 40, "b" * 40
OLD = "import re\nX = 1\n\ndef helper():\n    return 1\n\ndef test_one():\n    assert X\n\ndef test_two():\n    assert helper()\n"
NEW = OLD.replace("assert X", "assert X == 1")
P, Q = "tests/e2e/test_p.py", "tests/e2e/test_q.py"
FAILED = [{"title": "e2e timing", "message": "full run: 68 min"},
          {"title": "e2e failed tests", "message": "2 failed: test_one[a, b]; test_q_rows"}]


def test_only_test_files_may_change():
    assert c.not_test_files([P, "tests/unit/test_x.py", "test/org/x/YTest.java", "docs/decisions.md", "tests/e2e/areas.toml"]) == []
    for site in ("web/index.jsp", "src/org/x/Y.java", "api/v4/api_v4.py", "tests/e2e/conftest.py", "tests/e2e/antweb.py", "tests/e2e/snapshots.json",
                 "tests/e2e/known-failures.toml", ".github/workflows/e2e.yaml", "tools/release/correction.py", "db/upgrade/x.sql"):
        assert c.not_test_files([P, site]) == [site], site


def test_a_changed_test_runs_alone_and_a_changed_helper_runs_its_whole_file():
    assert c.changed_tests(OLD, NEW) == ["test_one"]
    assert c.changed_tests(OLD, OLD + "\ndef test_three():\n    pass\n") == ["test_three"]
    assert c.changed_tests(OLD, OLD.replace("return 1", "return 2")) is None
    assert c.changed_tests(OLD, OLD.replace("X = 1", "X = 2")) is None
    assert c.changed_tests(None, OLD) is None and c.changed_tests(OLD, "def (") is None
    assert c.changed_tests(OLD, OLD + "\n# a remark\n") == []


def test_the_failed_and_the_corrected_tests_are_chosen():
    failed, count = c.failed_functions(FAILED)
    assert (failed, count) == ({"test_one", "test_q_rows"}, 2)
    files = {P: NEW, Q: "class TestQ:\n    def test_q_rows(self):\n        pass\n"}
    assert c.targets(failed, [P], {P: OLD}.get, files.get, files) == [P + "::test_one", Q + "::TestQ::test_q_rows"]
    # a whole file takes the place of its tests
    files[P] = OLD.replace("return 1", "return 2")
    assert c.targets({"test_one"}, [P], {P: OLD}.get, files.get, files) == [P]


def test_when_a_full_run_is_needed():
    run = {"status": "completed", "conclusion": "failure"}
    assert c.refusal({"test_one"}, 1, run, [P], "ahead", ["x"]) is None
    assert "more than test files" in c.refusal({"test_one"}, 1, run, [P, "web/a.jsp"], "ahead", ["x"])
    assert "without naming" in c.refusal(set(), 0, run, [P], "ahead", ["x"])
    assert "11 tests failed" in c.refusal({"test_one"}, 11, run, [P], "ahead", ["x"])
    assert "does not follow" in c.refusal({"test_one"}, 1, run, [P], "diverged", ["x"])
    assert "not finished" in c.refusal({"test_one"}, 1, {"status": "in_progress", "conclusion": None}, [P], "ahead", ["x"])
    assert "no test" in c.refusal(set(), 0, {"status": "completed", "conclusion": "success"}, ["docs/a.md"], "ahead", [])


def state(ran=P + "::test_one " + Q + "::test_q_rows", conclusion="success", files=(P,), full_notes=None, staged=lambda run, shas: True, status="ahead"):
    texts = {A: {P: OLD, Q: "def test_q_rows():\n    pass\n"}, B: {P: NEW, Q: "def test_q_rows():\n    pass\n"}}
    full = {"id": 7, "name": "End-to-end tests", "head_sha": A, "status": "completed", "conclusion": "failure"}
    get = lambda path: full if path.endswith("/runs/7") else {"status": status, "files": [{"filename": f} for f in files]}
    return gate.correction_state(B, {"id": 8, "conclusion": conclusion}, [{"title": "e2e correction", "message": "of run 7: " + ran}], get,
                                 lambda run_id: FAILED if full_notes is None else full_notes, lambda sha: texts[sha].get, lambda sha: texts[sha], staged)


def test_the_gate_works_it_out_again():
    ok, text = state()
    assert ok and "only test files changed" in text and "run 8" in text, text
    assert state(ran=P + " " + Q)[0], "whole files hold the tests"
    for bad, words in ((dict(conclusion="failure"), "failure"), (dict(ran=P + "::test_one"), "left out " + Q),
                       (dict(files=(P, "src/X.java")), "more than test files"), (dict(status="diverged"), "does not follow"),
                       (dict(full_notes=[{"title": "e2e timing", "message": "quick run: 6 min"}]), "not a full run"),
                       (dict(staged=lambda run, shas: False), "whole of the full run"),
                       (dict(staged=lambda run, shas: run["id"] == 7), "same site")):
        ok, text = state(**bad)
        assert not ok and words in text, (bad, text)
    assert gate.correction_state(B, {"id": 8}, [], None, None, None, None, None) == (False, "no correction run")


E = "tests/e2e/expectations.json"
WAS = '{"actions": {"/index": "ok", "/login": "login"}, "pages": {"/a.do?x=1": "ok"}, "recorded_at": "1"}'
ONE = WAS.replace('"/login": "login"', '"/login": "login", "/mapCounts": "ok"')


def test_one_added_page_is_a_correction():
    # Brian Fisher, 27 Dec 2026 15:20, D-724: "If that one added line is the only correction after a full run ..."
    assert c.added_page(WAS, ONE) == "/mapCounts"
    for other in (WAS, ONE.replace('"/index": "ok"', '"/index": "message"'), ONE.replace('"/index": "ok", ', ""),
                  ONE.replace('"/mapCounts": "ok"', '"/mapCounts": "ok", "/more": "ok"'), ONE.replace('"/mapCounts": "ok"', '"/mapCounts": "error"'),
                  ONE.replace('"x=1": "ok"', "").replace('"/a.do?x=1": "ok"', '"/a.do?x=1": "login"'), ONE.replace('"recorded_at": "1"', '"recorded_at": "2"'),
                  ONE.replace('"/mapCounts": "ok"', '"/mapCounts": "ok", "/index": "ok"'), "{", None):
        assert c.added_page(WAS, other) is None, other
    old, new = {E: WAS}.get, {E: ONE}.get
    assert c.settle([E, "docs/a.md"], old, new) == (["docs/a.md"], c.ADDED_PAGE_TESTS)
    assert c.settle([E, P], old, new) == ([E, P], []), "with a changed test it is not the only correction"
    assert c.settle([E], old, {E: WAS.replace('"ok"', '"login"')}.get) == ([E], [])
    assert c.not_test_files([E]) == [E], "any other change of the file asks for a full run"
    for t in c.ADDED_PAGE_TESTS:
        path, name = t.split("::")
        assert f"def {name}(" in (ROOT / path).read_text(), t


def test_the_gate_takes_one_added_page():
    def answer(now, ran):
        texts = {A: {P: OLD, E: WAS}, B: {P: OLD, E: now}}
        full = {"id": 7, "name": "End-to-end tests", "head_sha": A, "status": "completed", "conclusion": "failure"}
        get = lambda path: full if path.endswith("/runs/7") else {"status": "ahead", "files": [{"filename": E}]}
        notes = [{"title": "e2e timing", "message": "full run: 68 min"}, {"title": "e2e failed tests", "message": "1 failed: test_one"}]
        return gate.correction_state(B, {"id": 8, "conclusion": "success"}, [{"title": "e2e correction", "message": "of run 7: " + ran}], get,
                                     lambda run_id: notes, lambda sha: texts[sha].get, lambda sha: {P: texts[sha][P]}, lambda run, shas: True)
    every = " ".join([P + "::test_one"] + c.ADDED_PAGE_TESTS)
    ok, text = answer(ONE, every)
    assert ok and "one page was added" in text, text
    ok, text = answer(ONE, P + "::test_one")
    assert not ok and "left out" in text, text
    ok, text = answer(ONE.replace('"/index": "ok"', '"/index": "login"'), every)
    assert not ok and "more than test files" in text, text


def test_a_failure_that_is_no_test_asks_for_a_full_run():
    notes = [{"title": "e2e failed tests", "message": "2 failed: test_one; tests/e2e/test_broken.py"}]
    assert c.unplaced(notes, {P: OLD}) == ["tests/e2e/test_broken.py"], "a file that could not be read"
    assert c.unplaced([{"title": "e2e failed tests", "message": "1 failed: test_two[x-1]"}], {P: OLD}) == []
    broken = {P: OLD, Q: "def test_broken(:\n"}
    assert c.unplaced(notes, broken) == ["tests/e2e/test_broken.py"], "a file with a syntax error stops nothing"
    old = {P: OLD, Q: "def test_gone():\n    pass\n"}
    base = c.base_files({P: NEW}, [P, Q, "docs/x.md"], old.get)
    assert base == old and c.unplaced([{"title": "e2e failed tests", "message": "1 failed: test_gone"}], base) == [], "a test removed since"
    run = {"status": "completed", "conclusion": "failure"}
    assert "no test function" in c.refusal({"test_one"}, 2, run, [P], "ahead", [P], ["tests/e2e/test_broken.py"])
    assert "cut short" in c.refusal({"test_one"}, 1, run, [P] * 300, "ahead", [P])


def test_the_workflow_runs_it():
    w = (ROOT / ".github/workflows/e2e.yaml").read_text()
    assert "correction_of:" in w and 'python3 tools/release/correction.py --run "$CORRECTION_OF" --sha "$SHA"' in w
    assert '"$ANTWEB_URL" != "https://staging.antweb.org"' in w and "echo correction || echo quick" in w
    assert w.index('if [ -n "$CORRECTION_OF" ]') < w.index('case "$EVENT" in')


if __name__ == "__main__":
    for name, fn in list(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
    print("ok")
