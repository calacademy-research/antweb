#!/usr/bin/env python3
"""The slow tests a pull request's full run leaves to the night (tests/e2e/areas.toml [night]; Brian Fisher, 2026-12-26
19:34 and 19:37), and the release gate, which works the choice out again and refuses a run that left out what it should not."""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / "tests/e2e"), str(ROOT / "tools/release")]
import areas  # noqa: E402
import gate  # noqa: E402

DISPLAY = ["web/common/pageToolLinks.jsp", "web/about-body.jsp", "docs/decisions.md", "tests/unit/test_x.py"]
SEARCH = ["src/org/calacademy/antweb/search/SearchAction.java", "web/search/filters-body.jsp"]
TOUCHES = ["src/org/calacademy/antweb/upload/SpecimenUpload.java", "src/org/calacademy/antweb/home/TaxonDb.java",
           "src/org/calacademy/antweb/util/CountCheckAction.java", "src/org/calacademy/antweb/search/ResultCounts.java",
           "src/org/calacademy/antweb/curate/OutlierReviewAction.java", "web/possibleOutliers-body.jsp",
           "db/upgrade/9.7.0/x.sql", "WEB-INF/web.xml", "docker-compose.yml", "tests/e2e/conftest.py",
           "tests/e2e/test_count_check.py", "web/curate/uploadForm.jsp", "src/org/calacademy/antweb/upload/TaxonWorksUploader.java"]


def test_the_list_is_the_agreed_23():
    tests = areas.load()["night"]["tests"]
    assert len(tests) == len(set(tests)) == 23 and all("::" in t for t in tests), tests


def test_left_out_only_when_nothing_of_theirs_changes():
    every = areas.load()["night"]["tests"]
    assert areas.night_left_out(DISPLAY) == every and areas.night_left_out(SEARCH) == every
    for f in TOUCHES:
        assert areas.night_left_out(SEARCH + [f]) == [], f + " needs these tests"
    assert areas.night_left_out([]) == [], "files not known: every test"


def test_the_gate_does_not_take_the_run_s_word():
    note = [{"title": "e2e night tests", "message": "left out: " + " ".join(areas.load()["night"]["tests"])}]
    assert gate.night_tests_missing(note, DISPLAY) == []
    assert gate.night_tests_missing([], TOUCHES) == [], "a run of every test stands"
    for f in TOUCHES:
        assert len(gate.night_tests_missing(note, [f])) == 23, f
    other = [{"title": "e2e night tests", "message": "left out: test_curator.py::test_login"}]
    assert gate.night_tests_missing(other, DISPLAY) == ["test_curator.py::test_login"], "only the agreed tests"


def test_the_nightly_run_runs_all():
    w = (ROOT / ".github/workflows/e2e.yaml").read_text()
    assert w.count("--night") == 1 and "pull_request:*) python3 tests/e2e/select_tests.py --night" in w
    assert 'cron: "17 6 * * *"' in w


if __name__ == "__main__":
    try:
        for name, test in list(globals().items()):
            if name.startswith("test_"):
                test()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
    print("night tests: ok")
