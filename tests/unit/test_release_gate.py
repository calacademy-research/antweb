"""The release gate's checks (tools/release/gate.py) and the known-failures list (tests/e2e/known-failures.toml)."""
import json
import os
import subprocess
import datetime as dt
import importlib.util
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("gate", ROOT / "tools/release/gate.py")
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)

UTC = dt.timezone.utc


def test_known_failures_list_is_valid_today():
    entries = gate.read_known_failures()
    assert gate.known_failure_problems(entries, dt.date.today()) == []


def test_known_failure_rules():
    d = dt.date(2026, 11, 6)
    ok = {"test": "t", "reason": "r", "decided_by": "Brian Fisher", "decided": d, "expires": d + dt.timedelta(days=7)}
    assert gate.known_failure_problems([ok], d) == []
    assert "expired" in gate.known_failure_problems([dict(ok, expires=d - dt.timedelta(days=1))], d)[0]
    assert "at most 7" in gate.known_failure_problems([dict(ok, expires=d + dt.timedelta(days=8))], d)[0]
    assert "missing reason" in gate.known_failure_problems([dict(ok, reason="")], d)[0]
    # review of #330: a future decision date would stretch the 7 days; a datetime is refused, not a crash
    assert "future" in gate.known_failure_problems([dict(ok, decided=d + dt.timedelta(days=30), expires=d + dt.timedelta(days=35))], d)[0]
    assert "must be dates" in gate.known_failure_problems([dict(ok, decided=dt.datetime(2026, 11, 6, 9, 0))], d)[0]


def test_window():
    # 2026-11-06 is PST (UTC-8)
    assert gate.window_closed(dt.datetime(2026, 11, 6, 12, 45, tzinfo=UTC))       # 04:45
    assert gate.window_closed(dt.datetime(2026, 11, 6, 16, 14, tzinfo=UTC))       # 08:14
    assert not gate.window_closed(dt.datetime(2026, 11, 6, 16, 15, tzinfo=UTC))   # 08:15
    assert not gate.window_closed(dt.datetime(2026, 11, 6, 12, 44, tzinfo=UTC))   # 04:44
    assert gate.window_closed(dt.datetime(2026, 7, 1, 12, 0, tzinfo=UTC))         # 05:00 PDT


def test_window_follows_the_daily_update():
    # Brian Fisher, 2026-11-24: the update ended at 05:55 and the fixed clock kept the gate closed until 08:15.
    def answer(run):
        return lambda: (200, {}, json.dumps({"runs": [run]}))
    at = lambda h, m: dt.datetime(2026, 11, 24, h + 8, m, tzinfo=UTC)   # Pacific (PST) on 2026-11-24
    ended = {"started": "2026-11-24T05:00:00", "ended": "2026-11-24T06:03:00", "state": "ok"}
    running = {"started": "2026-11-24T05:00:00", "ended": None, "state": "running"}
    yesterday = {"started": "2026-11-23T05:00:00", "ended": "2026-11-23T06:01:00", "state": "ok"}
    failed = {"started": "2026-11-24T05:00:00", "ended": None, "state": "failed"}
    ok, text = gate.window_check(at(6, 20), answer(ended))
    assert ok and "today's daily update has ended" in text, text
    assert gate.window_check(at(6, 20), answer(failed))[0]                 # a failed run has ended too
    assert not gate.window_check(at(5, 30), answer(running))[0]
    # 04:50: the newest run is yesterday's; today's has not started, so a merge would run into it
    ok, text = gate.window_check(at(4, 50), answer(yesterday))
    assert not ok and "has not started" in text, text
    # 04:50: a run started by hand at 01:30 today has ended, but the 05:00 run is still to come
    early = {"started": "2026-11-24T01:30:00", "ended": "2026-11-24T02:20:00", "state": "ok"}
    ok, text = gate.window_check(at(4, 50), answer(early))
    assert not ok and "has not started" in text, text
    assert not gate.window_check(at(4, 50), answer(early), True)[0]
    # the page cannot be read inside the window: closed; outside the window nothing is fetched
    def boom():
        raise OSError("no network")
    assert not gate.window_check(at(6, 20), boom)[0]
    assert not gate.window_check(at(6, 20), lambda: (403, {"cf-mitigated": "challenge"}, ""))[0]
    assert not gate.window_check(at(6, 20), lambda: (200, {}, '<p id="daily-update-state" data-state="ok">'))[0]   # no date on the page
    assert gate.window_check(at(8, 15), boom)[0] and gate.window_check(at(4, 44), boom)[0]
    # read by hand (--daily-update-ended; the page cannot be reached from here): opens from 05:15, never before,
    # and never against an answer that says the run is running or has not started
    assert gate.window_check(at(6, 20), boom, True)[0] and not gate.window_check(at(5, 10), boom, True)[0]
    assert not gate.window_check(at(5, 30), answer(running), True)[0]
    assert not gate.window_check(at(5, 30), answer(yesterday), True)[0]
    assert not gate.window_check(at(5, 30), lambda: (200, {}, '{"runs": []}'), True)[0]
    # every answer the gate cannot read takes the person's reading (review of fc0966c: not a list of wordings)
    for unread in ((200, {}, "<html>Sign in</html>"), (200, {}, '{"other": 1}'),
                   (200, {}, json.dumps({"runs": [{"started": "2026-11-24T05:00:00", "state": "ok", "ended": None}]})),
                   (200, {}, '<p id="daily-update-state" data-state="ok">'), (502, {}, "")):
        assert not gate.window_check(at(6, 20), lambda: unread)[0], unread
        ok, text = gate.window_check(at(6, 20), lambda: unread, True)
        assert ok and "--daily-update-ended" in text, unread
    assert "--daily-update-ended" in gate.window_check(at(6, 20), boom)[1]      # the closed text names the flag


def test_an_early_run_never_opens_the_window_before_0515():
    at = lambda h, m: dt.datetime(2026, 11, 24, h + 8, m, tzinfo=UTC)
    early = lambda: (200, {}, json.dumps({"runs": [{"started": "2026-11-24T04:46:00", "ended": "2026-11-24T04:55:00", "state": "ok"}]}))
    ok, text = gate.window_check(at(4, 56), early)
    assert not ok and "05:00 run is still to come" in text, text
    assert not gate.window_check(at(5, 14), early, True)[0]
    # a fault in reading the answer is not "no answer": it must show, not open the window with the by-hand flag
    was = gate.todays_update_ended
    gate.todays_update_ended = lambda *a: (_ for _ in ()).throw(TypeError("bug"))
    try:
        gate.window_check(at(6, 20), early, True)
    except TypeError:
        pass
    else:
        raise AssertionError("a parsing fault must not be read as no answer")
    finally:
        gate.todays_update_ended = was
    # the same for check 8 (review of d55812d)
    was = gate.daily_update_state
    gate.daily_update_state = lambda *a: (_ for _ in ()).throw(TypeError("bug"))
    try:
        gate.daily_check(early, True)
    except TypeError:
        pass
    else:
        raise AssertionError("a parsing fault in check 8 must not be read as unknown")
    finally:
        gate.daily_update_state = was


def test_the_two_flags_reach_their_own_check_with_one_request():
    at = dt.datetime(2026, 11, 24, 14, 20, tzinfo=UTC)   # 06:20 Pacific
    calls = []
    def boom():
        calls.append(1)
        raise OSError("no network")
    window, daily = gate.daily_update_checks(at, boom, True, False)
    assert window[0] and not daily[0] and len(calls) == 1, (window, daily, calls)
    calls.clear()
    window, daily = gate.daily_update_checks(at, boom, False, True)
    assert not window[0] and daily[0] and len(calls) == 1, (window, daily, calls)


def test_checks_6_and_8_share_one_request():
    calls = []
    def fetch():
        calls.append(1)
        return 200, {}, '{"runs": []}'
    get = gate.once(fetch)
    assert get() == get() and len(calls) == 1
    def boom():
        calls.append(1)
        raise OSError("no network")
    get = gate.once(boom)
    for _ in range(2):
        try:
            get()
            assert False
        except OSError:
            pass
    assert len(calls) == 2                                                       # the error is kept, not fetched again


def test_rollback_line():
    assert gate.has_rollback("text\n\nRollback: revert this PR (no database step).")
    assert gate.has_rollback("**Rollback:** revert")
    assert not gate.has_rollback("roll back if needed")
    assert not gate.has_rollback(None)


def test_nightly_files():
    files = ["src/org/calacademy/antweb/util/Scheduler.java", "src/org/calacademy/antweb/home/PlaceViewTotalDb.java",
             "src/org/calacademy/antweb/home/GroupCountDb.java", "web/overview-body.jsp", "tests/e2e/test_x.py"]
    assert gate.nightly_files(files) == files[:3]
    # the type mark of names is written by the daily update (TaxonDb.crawlForType; review of #532)
    assert gate.nightly_files(["src/org/calacademy/antweb/home/TaxonDb.java"]) == ["src/org/calacademy/antweb/home/TaxonDb.java"]


def test_review_state():
    head = "d13a8863e8dd17bf09e9046ccb7d12b9175f6587"
    def c(text, sha="d13a886"):
        return {"body": f"{gate.REVIEW_MARKER}\n### Claude review\n\n{text}\n\n<sub>Automatic review of {sha} by `m`.</sub>",
                "user": {"login": gate.REVIEW_BOT}}
    assert gate.review_state([], head)[0] is False
    assert gate.review_state([c("No blocking issues. Should fix: ...")], head)[0] is True
    assert gate.review_state([c("No blocking issues.", sha="bbd866d")], head)[0] is False
    assert gate.review_state([c("No blocking issues."), c("**Blocking**: x")], head)[0] is False
    assert gate.review_state([c("**No blocking issues**\n\n### Should fix")], head)[0] is True    # bold verdict (#409)
    assert gate.review_state([{"body": "an ordinary comment"}, c("No blocking issues.")], head)[0] is True
    # review of #330: a comment in the review's form posted by someone else does not count
    forged = dict(c("No blocking issues."), user={"login": "someone"})
    assert gate.review_state([c("**Blocking**: x"), forged], head)[0] is False


def test_failed_tests_and_unlisted():
    notes = [{"title": "e2e failed tests", "message": "2 failed: test_a, test_b"},
             {"title": "e2e failure", "message": "test_c: AssertionError: x"},
             {"title": "e2e timing", "message": "full run: 40 min"}]
    failed = gate.failed_tests(notes)
    assert failed == {"test_a", "test_b", "test_c"}
    assert gate.unlisted(failed, [{"test": "test_x.py::test_b"}, {"test": "test_c"}]) == ["test_a"]
    # the e2e workflow separates the names with "; " (2026-11-06, run 42249265193)
    assert gate.failed_tests([{"title": "e2e failed tests", "message": "2 failed: test_a; test_b"}]) == {"test_a", "test_b"}


def _json(*runs):
    import json
    return 200, {"Content-Type": "application/json"}, json.dumps({"runs": list(runs)})


def test_daily_update_state_json():
    running = {"started": "2026-11-09T05:00:00", "ended": None, "state": "running", "steps": []}
    ok = {"started": "2026-11-08T05:00:00", "ended": "2026-11-08T07:41:00", "state": "ok", "steps": []}
    failed = {"started": "2026-11-08T05:00:00", "ended": None, "state": "failed", "steps": []}
    assert gate.daily_update_state(*_json(running, ok))[0] == "running"
    assert gate.daily_update_state(*_json(ok, failed))[0] == "not running"
    assert gate.daily_update_state(*_json(failed, ok))[0] == "not running"
    assert gate.daily_update_state(*_json())[0] == "not running"
    # conservative: an ok run with no end, a state the gate does not know, other JSON
    assert gate.daily_update_state(*_json(dict(ok, ended=None)))[0] == "unknown"
    assert gate.daily_update_state(*_json(dict(ok, state="waiting")))[0] == "unknown"
    assert gate.daily_update_state(200, {}, '{"status": "fine"}')[0] == "unknown"
    assert gate.daily_update_state(200, {}, "[]")[0] == "unknown"


def test_daily_update_state_unreachable():
    challenge = "<html><title>Just a moment...</title><script src='/cdn-cgi/challenge-platform/x'></script>"
    assert gate.daily_update_state(403, {}, challenge)[0] == "unknown"
    assert gate.daily_update_state(200, {"cf-mitigated": "challenge"}, "")[0] == "unknown"
    assert gate.daily_update_state(404, {}, "not found")[0] == "unknown"
    assert gate.daily_update_state(502, {}, "")[0] == "unknown"
    # a login page (the HTML page needs a curator login)
    assert gate.daily_update_state(200, {}, "<html><form action='login.do'>")[0] == "unknown"


def test_daily_update_state_page():
    # markup of DailyUpdateAction.runCard (util/dailyUpdate-body.jsp)
    def page(state):
        return ('<div class="aw-card" id="daily-update-latest"><h2>Today\'s daily update (running)</h2>'
                f'<p class="aw-lead" id="daily-update-state" data-state="{state}">2026-11-09, started 05:00: x.</p>'
                '<table class="daily-update-steps"><tr data-step="end" data-state="done"></tr></table></div>')
    assert gate.daily_update_state(200, {}, page("running"))[0] == "running"
    assert gate.daily_update_state(200, {}, page("ok"))[0] == "not running"
    assert gate.daily_update_state(200, {}, page("failed"))[0] == "not running"
    assert gate.daily_update_state(200, {}, page("weird"))[0] == "unknown"
    assert gate.daily_update_state(200, {}, '<div class="aw-card" id="daily-update-none"><p>No daily update</p></div>')[0] == "not running"


def test_daily_check():
    running = {"started": "2026-11-09T05:00:00", "ended": None, "state": "running"}
    ok = {"started": "2026-11-08T05:00:00", "ended": "2026-11-08T07:41:00", "state": "ok"}

    def boom():
        raise OSError("Tunnel connection failed: 403 Forbidden")
    # running: closed, also with --daily-update-checked
    assert gate.daily_check(lambda: _json(running), False)[0] is False
    assert gate.daily_check(lambda: _json(running), True)[0] is False
    assert gate.daily_check(lambda: _json(ok), False)[0] is True
    # unknown fails closed unless it was read by hand
    ok_, text = gate.daily_check(boom, False)
    assert ok_ is False and gate.UNKNOWN_DAILY in text
    ok_, text = gate.daily_check(lambda: (403, {"cf-mitigated": "challenge"}, ""), False)
    assert ok_ is False and gate.UNKNOWN_DAILY in text
    ok_, text = gate.daily_check(boom, True)
    assert ok_ is True and gate.UNKNOWN_DAILY in text and "--daily-update-checked" in text
    # user wording: "daily update", never "nightly" in what check 8 says (the flag's name aside)
    for fetch, by_hand in ((lambda: _json(running), False), (lambda: _json(ok), False), (boom, False)):
        assert "nightly" not in gate.daily_check(fetch, by_hand)[1].replace("--daily-update-checked", "")


def test_no_site_code():
    # only docs, unit tests, the production checks, the release tools: no staging run needed (check 2)
    assert gate.no_site_code(["tests/smoke/prod_smoke.py", ".github/workflows/prod-speed.yaml", "docs/runbook.md",
                              "tests/unit/test_prod_smoke_logic.py", "tools/release/gate.py", "README.md"])
    assert gate.no_site_code([".github/workflows/release-gate.yaml"])
    # the place tools run only by hand need no staging run; the daily place report (host cron, writes) and the site do
    for f in ("iso_states.py", "build_iso3166_2.py", "iso3166_2.tsv", "iso3166_countries.tsv", "english_names.tsv", "country_rename.py", "island_countries.py", "place_fix.py", "empty_states.py", "adm1_boxes_gadm.py"):
        assert gate.no_site_code(["tools/place/" + f, "tests/unit/test_iso_states.py"]), f
    assert sorted(gate.HAND_RUN_PLACE_TOOLS) == sorted(["iso_states.py", "build_iso3166_2.py", "iso3166_2.tsv", "iso3166_countries.tsv",
                                                        "english_names.tsv", "country_rename.py", "island_countries.py", "place_fix.py", "empty_states.py",
                                                        "adm1_boxes_gadm.py"])
    for f in ("tools/place/place_daily.py", "tools/place/place_corrections.py", "tools/place/coordinate_country.py",
              "tools/place/adm1_shape_map.csv", "tools/place/antweb-place-daily.cron", "tools/place/sub/iso_states.py",
              "src/org/calacademy/antweb/util/GeolocaleMgr.java"):
        assert not gate.no_site_code(["tools/place/iso_states.py", f]), f
    # markdown at the top level only: one inside the site needs staging
    assert not gate.no_site_code(["web/help/howto.md"]) and not gate.no_site_code(["docker/antweb/NOTES.md"])
    # anything of the site, the e2e tests (they run against staging) or the other workflows needs staging
    for f in ("src/org/calacademy/antweb/BrowseAction.java", "web/showBrowse-body.jsp", "tests/e2e/test_api.py",
              "api/v3.1/api.py", "docker/antweb/Dockerfile", ".github/workflows/tests.yaml", "db/upgrade/x.sql"):
        assert not gate.no_site_code(["docs/runbook.md", f]), f
    assert not gate.no_site_code([])


def test_the_daily_place_report_uses_no_hand_run_tool():
    # review of #393: the exemption is by file name, so neither the scripts the host's cron runs every day nor the site
    # may import or read a tool exempted as hand-run. The scripts are parsed (ast): every imported module and every
    # string constant is checked against the names and their stems; comments and docstrings do not count.
    import ast
    import re
    root = Path(__file__).resolve().parents[2]
    place = root / "tools" / "place"
    names = set(gate.HAND_RUN_PLACE_TOOLS)
    stems = {n.rsplit(".", 1)[0] for n in names}
    cron = (place / "antweb-place-daily.cron").read_text(encoding="utf-8")
    daily = set(re.findall(r"tools/place/(\w+\.py)", cron))
    assert "place_daily.py" in daily, "the cron line no longer names place_daily.py: update this guard to what it runs"
    todo, seen = sorted(daily), set()
    while todo:
        f = todo.pop()
        if f in seen:
            continue
        seen.add(f)
        tree = ast.parse((place / f).read_text(encoding="utf-8"))
        docstrings = {id(n.body[0].value) for n in ast.walk(tree) if isinstance(n, (ast.Module, ast.FunctionDef, ast.ClassDef))
                      and n.body and isinstance(n.body[0], ast.Expr) and isinstance(n.body[0].value, ast.Constant)}
        modules = [a.name for n in ast.walk(tree) if isinstance(n, ast.Import) for a in n.names]
        modules += [n.module for n in ast.walk(tree) if isinstance(n, ast.ImportFrom) and n.module]
        strings = [n.value for n in ast.walk(tree) if isinstance(n, ast.Constant) and isinstance(n.value, str) and id(n) not in docstrings]
        assert not stems & {m.split(".")[0] for m in modules}, (f, modules)
        for text in strings:
            assert not any(n in text for n in names) and not any(re.search(r"\b%s\b" % re.escape(st), text) for st in stems), (f, text[:80])
            assert "iso3166" not in text.lower(), (f, text[:80])      # the ISO files, also by a name built in parts
        for m in modules + [t for t in strings if t.endswith(".py")]:
            m = m.split(".")[0] + ".py" if not m.endswith(".py") else m
            if (place / m).exists():
                todo.append(m)
    assert {"place_daily.py", "coordinate_country.py", "place_corrections.py"} <= seen, seen
    # the site: the code, the pages, the image and the deploy never name one (outside Java and shell comments)
    site = [p for d in ("src", "web", "docker", "api") for p in (root / d).rglob("*") if p.is_file() and p.suffix in
            (".java", ".jsp", ".py", ".sh", ".xml", ".properties", ".yaml", ".yml", ".conf", "")]
    site += [root / "deploy.sh"] + sorted((root / ".github" / "workflows").glob("deploy*.y*ml"))
    for p in site:
        if not p.exists():
            continue
        try:
            text = p.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        code = re.sub(r"(?s)/\*.*?\*/", "", text)
        code = "\n".join(re.split(r"//|(?<![\w$])#", line)[0] for line in code.splitlines())
        assert not any("tools/place/" + n in code or (n.endswith(".tsv") and n in code) for n in names), p


def test_staged_by_tree():
    # Claude stages a PR as a "merge -s ours" commit: another sha with the head's tree
    trees = {"stage1": "T-old", "stage2": "T-head", "stage3": "T-head"}
    runs = [{"head_sha": "stage1", "conclusion": "success", "created_at": "2026-11-17T10:00:00Z"},
            {"head_sha": "stage2", "conclusion": "failure", "created_at": "2026-11-17T11:00:00Z"},
            {"head_sha": "stage3", "conclusion": "success", "created_at": "2026-11-17T12:00:00Z"}]
    assert gate.staged_by_tree("T-head", runs, trees.get)["head_sha"] == "stage3"
    assert gate.staged_by_tree("T-head", runs[:2], trees.get) is None        # the one with the tree failed
    # a failed redeploy of the same tree after a good one: the newest decides
    later = runs + [{"head_sha": "stage4", "conclusion": "failure", "created_at": "2026-11-17T13:00:00Z"}]
    assert gate.staged_by_tree("T-head", later, dict(trees, stage4="T-head").get) is None
    assert gate.staged_by_tree("T-other", runs, trees.get) is None
    assert gate.staged_by_tree("T-head", [], trees.get) is None


def test_nightly_checked_by_comment():
    head = "387bd550c905e9dbccecd6175e6a0e095e826164"
    c = lambda body, who="OWNER": {"body": body, "author_association": who}
    assert gate.nightly_checked_by_comment([c("Morning read.\nnightly-checked: 387bd55")], head)
    assert gate.nightly_checked_by_comment([c("nightly-checked: " + head, "COLLABORATOR")], head)
    # another commit's sha, an outsider, too short a sha, or no mark: no
    assert not gate.nightly_checked_by_comment([c("nightly-checked: 53d28ae")], head)
    assert not gate.nightly_checked_by_comment([c("nightly-checked: 387bd55", "NONE")], head)
    assert not gate.nightly_checked_by_comment([c("nightly-checked: 387b")], head)
    assert not gate.nightly_checked_by_comment([c("the nightly was checked")], head)


def test_e2e_while_staged():
    trees = {"a": "T-A", "b": "T-B", "a2": "T-A"}
    runs = [{"head_sha": "a", "conclusion": "success", "created_at": "2026-11-17T10:00:00Z", "updated_at": "2026-11-17T10:05:00Z"},
            {"head_sha": "b", "conclusion": "success", "created_at": "2026-11-17T11:00:00Z", "updated_at": "2026-11-17T11:05:00Z"}]
    w = lambda start, end, rs=runs, tree="T-A": gate.e2e_while_staged(start, end, rs, trees.get, tree)
    # PR A's full run while A was on staging
    assert w("2026-11-17T10:10:00Z", "2026-11-17T10:50:00Z")
    # PR B staged before A's run started (A deployed by its own commit, then B): A's run tested B's code
    assert not w("2026-11-17T11:30:00Z", "2026-11-17T12:10:00Z")
    assert w("2026-11-17T11:30:00Z", "2026-11-17T12:10:00Z", tree="T-B")
    # B's deploy started during A's run (still running or finished after the start): staging changed under the run
    assert not w("2026-11-17T10:30:00Z", "2026-11-17T11:10:00Z")
    running = runs[:1] + [{"head_sha": "b", "status": "in_progress", "created_at": "2026-11-17T10:40:00Z"}]
    assert not w("2026-11-17T10:30:00Z", "2026-11-17T11:10:00Z", running)
    # A staged again (same tree) during its run: fine; its deploy failed before the run: no
    again = runs[:1] + [{"head_sha": "a2", "conclusion": "success", "created_at": "2026-11-17T10:40:00Z", "updated_at": "2026-11-17T10:45:00Z"}]
    assert w("2026-11-17T10:30:00Z", "2026-11-17T11:00:00Z", again)
    failed = runs + [{"head_sha": "a2", "conclusion": "failure", "created_at": "2026-11-17T12:00:00Z", "updated_at": "2026-11-17T12:05:00Z"}]
    assert not w("2026-11-17T12:30:00Z", "2026-11-17T13:00:00Z", failed)
    # B created before A's deploy finished, still running when A's run started: no
    overlap = [{"head_sha": "a", "conclusion": "success", "created_at": "2026-11-17T10:00:00Z", "updated_at": "2026-11-17T10:05:00Z"},
               {"head_sha": "b", "conclusion": "success", "created_at": "2026-11-17T10:03:00Z", "updated_at": "2026-11-17T10:20:00Z"}]
    assert not w("2026-11-17T10:10:00Z", "2026-11-17T10:50:00Z", overlap)
    # no deploy before the run: no
    assert not w("2026-11-17T09:00:00Z", "2026-11-17T09:40:00Z")

tspec = importlib.util.spec_from_file_location("gate_targets", ROOT / "tools/release/gate_targets.py")
gate_targets = importlib.util.module_from_spec(tspec)
tspec.loader.exec_module(gate_targets)


def test_gate_targets_only_the_pr_concerned():
    """Review of #375: a PR event or a finished run of a PR's head gates that PR, not every open PR (API limit)."""
    t = gate_targets.targets
    open_prs = {374: "aaa", 376: "bbb", 380: "ccc"}
    assert t("pull_request_target", "376", [], "", open_prs) == [376]
    assert t("pull_request_target", "999", [], "", open_prs) == []          # closed meanwhile: nothing
    assert t("workflow_run", "", [{"number": 380, "head": {"sha": "ccc"}}], "ccc", open_prs) == [380]
    assert t("workflow_run", "", [], "bbb", open_prs) == [376]              # GitHub named no PR: the head decides
    assert t("workflow_run", "", [], "staged-merge", open_prs) == [374, 376, 380]   # Deploy Staging: every PR
    assert t("schedule", "", [], "", open_prs) == [374, 376, 380]
    assert t("workflow_dispatch", "", [], "", open_prs) == [374, 376, 380]
    assert t("workflow_run", "", [{"number": 1}], "zzz", {}) == []
    assert gate_targets.read_open(["374 aaa", "", "x y", "376 bbb"]) == {374: "aaa", 376: "bbb"}




def test_workflow_keeps_the_status_of_the_later_gating():
    """Review of #377: runs of different concurrency groups can gate one PR at once; a run that began gating earlier
    must not overwrite the status written by one that began later (each status says when its run began)."""
    wf = (ROOT / ".github/workflows/release-gate.yaml").read_text(encoding="utf-8")
    assert "github.event.workflow_run.pull_requests[0].number" in wf
    assert 'started=$(date -u +%Y-%m-%dT%H:%M:%SZ)' in wf
    assert '[[ "$lastchecked" > "$started" ]]' in wf
    assert '· checked $started"' in wf


def test_check_11_test_first():
    """Brian Fisher, 2026-12-05: code needs a test that failed on the code before the change."""
    wf = {"event": "pull_request", "path": ".github/workflows/test-first.yaml"}
    ok = lambda **kw: {"status": "completed", "conclusion": "success", "id": 1, **wf, **kw}
    bad = {"status": "completed", "conclusion": "failure", "id": 2, **wf}
    code = ["src/org/calacademy/antweb/A.java", "tests/unit/test_a.py"]
    assert gate.test_first_state(["docs/a.md", "tests/e2e/test_x.py"], None, [], None)[0] is True
    assert gate.test_first_state(code, None, [ok()], None) == (True, "Test first passed, run 1")
    assert gate.test_first_state(code, None, [ok(), bad], None)[0] is False, "the newest run decides"
    assert gate.test_first_state(code, None, [bad, ok(id=3)], None)[0] is True
    assert gate.test_first_state(code, None, [], None) == (False, "no finished Test first run for the head")
    assert gate.test_first_state(code, None, [bad], {"id": 9}) == (True, "red on staging with master's code: e2e run 9")
    assert gate.test_first_state(code, "Brian 2026-12-05: help text wording only", [bad], None) \
        == (True, "exempt: Brian 2026-12-05: help text wording only")
    assert gate.test_first_state(code, None, [{"status": "completed", "conclusion": "cancelled", "id": 4, **wf}], None)[0] is False


def test_check_11_counts_only_pull_request_runs_of_the_workflow_file():
    """Review of f44ab47: a workflow_dispatch run (any base) or another workflow named "Test first" proves nothing."""
    code = ["src/org/calacademy/antweb/A.java"]
    run = lambda **kw: {"status": "completed", "conclusion": "success", "id": 5, "event": "pull_request",
                        "path": ".github/workflows/test-first.yaml", **kw}
    assert gate.test_first_state(code, None, [run()], None)[0] is True
    assert gate.test_first_state(code, None, [run(event="workflow_dispatch")], None)[0] is False
    assert gate.test_first_state(code, None, [run(path=".github/workflows/other.yaml")], None)[0] is False


def test_check_11_judges_a_dependabot_pr_by_its_commits():
    """Reviews of #431: the gate goes by the PR's commits, not only by who opened it; and when the commits cannot be
    read, check 11 says so."""
    bot = "dependabot[bot]"
    own = {"author": {"login": bot}, "committer": {"login": "web-flow"}, "commit": {"verification": {"verified": True, "reason": "valid"}}}
    other = dict(own, committer={"login": "someone"})
    asked = []
    assert gate.pr_author("bpescador", lambda: asked.append(1)) == ("bpescador", None) and not asked, "no lookup for people"
    assert gate.pr_author(bot, lambda: [own]) == (bot, None)
    assert gate.pr_author(bot, lambda: [own, other]) == (None, None)

    def down():
        raise subprocess.CalledProcessError(1, "gh", stderr="HTTP 403: rate limit")
    author, error = gate.pr_author(bot, down)
    assert author is None and "rate limit" in error, (author, error)
    ok, text = gate.test_first_state(["api/v3.1/requirements.txt"], None, [], None, author=author, commits_error=error)
    assert not ok and "could not read the PR's commits" in text and "rate limit" in text, text
    # third review: the failed lookup counts only where the rule could have passed the PR; a fault in the code is not
    # read as "GitHub did not answer"
    passed = [{"id": 5, "event": "pull_request", "path": ".github/workflows/test-first.yaml", "status": "completed", "conclusion": "success"}]
    ok, text = gate.test_first_state(["docker/antweb/Dockerfile"], None, passed, None, author=None, commits_error=error)
    assert ok and "Test first passed" in text, text
    try:
        gate.safe_gh(lambda: {}["missing"])
        assert False, "a KeyError is a fault in the gate, not a failed lookup"
    except KeyError:
        pass


def test_check_11_a_dependabot_bump_of_dependency_files_passes():
    """Brian Fisher, 2026-12-06: the standing rule (tools/release/README.md, "Test first")."""
    ok, text = gate.test_first_state(["api/v3.1/requirements.txt"], None, [], None, author="dependabot[bot]")
    assert ok and "Dependabot" in text, text
    assert gate.test_first_state(["api/v3.1/requirements.txt"], None, [], None, author="bpescador")[0] is False
    assert gate.test_first_state(["api/v3.1/requirements.txt", "src/A.java"], None, [], None, author="dependabot[bot]")[0] is False
    assert gate.test_first_state(["api/v3.1/requirements.txt"], None, [], None)[0] is False


def test_check_11_a_github_error_is_a_failed_check_not_a_gate_that_stops():
    """Review of #427: a rate limit or a failed gh call while looking for the red e2e run ended the gate with no
    output for the other checks."""

    def fails():
        raise subprocess.CalledProcessError(1, ["gh", "api", "x"], stderr="API rate limit exceeded")

    assert gate.safe_gh(lambda: {"id": 9}) == ({"id": 9}, None)
    run, error = gate.safe_gh(fails)
    assert run is None and "rate limit" in error, error
    ok, text = gate.test_first_state(["src/A.java"], None, [], None, lookup_error=error)
    assert ok is False and "rate limit" in text and "again" in text, text
    wf = {"event": "pull_request", "path": ".github/workflows/test-first.yaml"}
    passed = {"status": "completed", "conclusion": "success", "id": 1, **wf}
    assert gate.test_first_state(["src/A.java"], None, [passed], None, lookup_error=error)[0] is True, \
        "a passed Test first run needs no e2e evidence"


def test_check_11_a_pr_that_changes_the_check_itself_needs_brians_exemption():
    """Review of f44ab47: the Test first run uses the PR's own copy of the workflow and of test_first.py."""
    run = {"status": "completed", "conclusion": "success", "id": 6, "event": "pull_request",
           "path": ".github/workflows/test-first.yaml"}
    for f in ("tools/release/test_first.py", ".github/workflows/test-first.yaml"):
        ok, text = gate.test_first_state(["src/A.java", f], None, [run], None)
        assert ok is False and "changes the test-first check" in text, text
        assert gate.test_first_state(["src/A.java", f], None, [], {"id": 9})[0] is False
        assert gate.test_first_state(["src/A.java", f], "Brian 2026-12-05: reviewed the change to the check", [], None)[0]


def test_check_11_exemption_only_from_brians_comment():
    """Review of #427: a line in the PR text could be added by anyone who can edit the PR."""
    head = "abcdef1234567890abcdef1234567890abcdef12"
    line = "Test-first: exempt abcdef1 (Brian 2026-12-05: emergency fix, test follows)"
    ex = gate.test_first.exemption_from_comments
    assert ex([{"user": {"login": "bpescador"}, "body": line}], head) == "Brian 2026-12-05: emergency fix, test follows"
    assert ex([{"user": {"login": "bpescador"}, "body": line}], "1234567" + head[7:]) is None, "a later push"
    assert ex([{"user": {"login": "someone-else"}, "body": line}], head) is None
    assert ex([{"user": {"login": "github-actions[bot]"}, "body": line}], head) is None
    assert ex([], head) is None


def test_check_11_an_unreadable_e2e_file_fails_check_11_only():
    """Review of 9791f9f: a syntax error in a PR's e2e file (or a gh error) stopped the whole gate."""
    pr_files = [{"filename": "tests/e2e/test_x.py", "status": "modified", "patch": "@@ -1 +1 @@\n-a\n+def test_x(:"}]
    names, error = gate.safe_changed_e2e_functions(pr_files, lambda path: "def test_x(:\n")
    assert names == set() and error and "tests/e2e/test_x.py" in error, (names, error)
    ok, text = gate.test_first_state(["src/A.java"], None, [], None, error)
    assert ok is False and "could not read" in text, text


def test_check_11_staging_red_run_matches_the_real_annotation_names():
    """Review of #427: the e2e annotations name a test without its file (conftest.py: _plain_id(...).split("::")[-1])."""
    head_text = ("def test_old():\n    assert 1\n\n"
                 "def test_from_species_page():\n    assert 2\n\n"
                 "class TestForm:\n    def test_button(self):\n        assert 3\n")
    pr_files = [{"filename": "tests/e2e/test_login.py", "status": "modified",
                 "patch": "@@ -3,0 +4,2 @@\n+def test_from_species_page():\n+    assert 2\n@@ -8 +9 @@\n-x\n+        assert 3"},
                {"filename": "src/org/calacademy/antweb/A.java", "status": "modified", "patch": "@@ -1 +1 @@\n-a\n+b"}]
    names = gate.changed_e2e_functions(pr_files, lambda path: head_text)
    assert names == {"test_from_species_page", "test_button"}, names
    conftest = (ROOT / "tests/e2e/conftest.py").read_text(encoding="utf-8")
    assert '.split("::", 1)[-1]' in conftest, "the annotations still name tests without their file"
    assert gate.red_on_base_staging({"test_from_species_page"}, names)
    assert gate.red_on_base_staging({"TestForm::test_button"}, names)
    assert gate.red_on_base_staging({"test_from_species_page[/x.do]"}, names)
    assert not gate.red_on_base_staging({"test_old"}, names), "a failure of a test the PR did not touch is no evidence"


def test_a_repeated_e2e_test_name_is_no_evidence():
    """Review of 6e798a6: annotations carry no file name, and some test names occur in several e2e files."""
    names = {"test_page_needs_login", "test_a_name_only_the_pr_has"}
    assert gate.unique_e2e_names(names, ["tests/e2e/test_red_flags.py"], ROOT) == {"test_a_name_only_the_pr_has"}


def test_changed_e2e_functions_from_a_real_github_patch_with_context():
    """Review of f44ab47: GitHub's patches carry 3 context lines; a test next to the change is not changed."""
    head_text = ("def test_old():\n    assert 1\n\n"
                 "def test_new():\n    assert 2\n")
    patch = ("@@ -1,2 +1,5 @@\n def test_old():\n     assert 1\n+\n+def test_new():\n+    assert 2\n")
    pr_files = [{"filename": "tests/e2e/test_x.py", "status": "modified", "patch": patch}]
    assert gate.changed_e2e_functions(pr_files, lambda path: head_text) == {"test_new"}


def test_the_workflow_starts_only_on_events_that_start_it():
    """2026-12-06: since about 2026-12-01 every pull_request_target run of the Release gate ended as "startup_failure"
    (57 runs, an email each to Brian Fisher; the same file started on its other events). The gate is started by the
    runs that every push to a PR starts (Tests, Test first, ...), hourly and by hand: the file and the gate's code still
    come from master on those events."""
    text = (ROOT / ".github/workflows/release-gate.yaml").read_text(encoding="utf-8")
    code = "\n".join(line for line in text.splitlines() if not line.lstrip().startswith("#"))
    on = code.split("\non:\n", 1)[1].split("\nconcurrency:", 1)[0]
    assert "pull_request_target" not in on and "pull_request:" not in on, on
    for trigger in ("Tests", "End-to-end tests", "Deploy Staging", "Claude review", "Test first"):
        assert '"%s"' % trigger in on, trigger
    assert "schedule:" in on and "workflow_dispatch:" in on
    # review of #436: a finished run of a fork's PR must not start the job (it reads a production key)
    job = code.split("\njobs:\n", 1)[1].split("steps:", 1)[0]
    assert "github.event.workflow_run.head_repository.full_name == github.repository" in job, job


if __name__ == "__main__":
    for name, fn in list(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
    print("ok")
