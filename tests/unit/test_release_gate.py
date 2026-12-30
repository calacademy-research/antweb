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
    # the stored maps are made by the daily update (genObjectMaps, genGroupObjectMaps in UtilDataAction; 29 Dec 2026)
    assert gate.nightly_files(["src/org/calacademy/antweb/home/ObjectMapDb.java"]) == ["src/org/calacademy/antweb/home/ObjectMapDb.java"]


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


# ---- the three classes (Brian Fisher's merge rule, 2026-12-23): checks 12 to 14 and what check 2 asks for ----

SRC = "src/org/calacademy/antweb/"


def _cls(*files, content=None):
    return gate.pr_class(list(files), (lambda path: (content or {}).get(path)), lambda path: "")[0]


def test_class_3_rules_one_per_rule():
    for f in ["db/upgrade/9.6.0/2026-12-01.sql", "db/upgrade/8.85/notes.txt", "db/lookup/countries.csv", "tools/imagepick/candidates.sql",
              SRC + "upload/SpecimenUpload.java", SRC + "home/SpecimenUploadDb.java", SRC + "imageUploader/ImageUploaderAction.java",
              "src/imageUploader/processImages.pl", SRC + "util/UploadMgr.java",
              SRC + "curate/geolocale/EditGeolocaleAction.java", SRC + "curate/login/SaveLoginAction.java",
              SRC + "LoginAction.java", SRC + "util/LoginMgr.java", SRC + "ForgotPasswordAction.java", SRC + "util/PasswordHash.java",
              SRC + "CuratorAction.java", SRC + "util/ApiKeyMgr.java", SRC + "home/RememberTokenDb.java", SRC + "util/Csrf.java",
              SRC + "util/Turnstile.java", SRC + "util/SecurityHeaders.java", SRC + "util/PermissionCheck.java",
              SRC + "util/SpeciesListAccess.java", SRC + "util/SessionRequestFilter.java", SRC + "EditSessionAction.java",
              SRC + "util/RememberMeFilter.java",
              "WEB-INF/struts-config.xml", "WEB-INF/struts-configDbAnt.xml", "WEB-INF/web.xml",
              "docker/antweb/Dockerfile", "docker/caddy/Caddyfile.staging", "docker/mysql/mysql.cnf", "docker/antweb/crontab.txt",
              "docker-compose.yml", "docker-compose.prod.yml", "tools/imagepick/Dockerfile", ".dockerignore",
              ".github/workflows/deploy.yaml", ".github/workflows/deploy-staging.yaml", ".github/scripts/deploy.sh", ".github/known_hosts",
              "bin/reboot_checker.sh", "bin/db-daily-dump.sh", "etc/AppResProdDocker.properties",
              "tools/place/antweb-place-daily.cron", "tools/staging/staging-refresh.cron",
              "api/v3.1/api_keys.py", "api/v3.1/load_measurements.py", "api/v3.1/deploy.sh",
              "tools/place/place_fix.py", "tools/data/indet_form.py", "tools/staging/scrub.sql", "tools/api/create-test-key.py",
              "tools/imagepick/image_score_nightly.py"]:
        assert gate.file_class(f)[0] == 3, f
        assert _cls(f) == 3, f


def test_class_2_rules_one_per_rule():
    for f in gate.NIGHTLY_PATHS:
        sample = f.replace("*", "X")
        if "/upload/" in f or "struts-config" in f:
            assert gate.file_class(sample)[0] == 3, f   # upload code and the struts files: the higher class
        else:
            assert gate.file_class(sample)[0] == 2, f
    for f in [SRC + "util/UtilDataAction.java", SRC + "util/Scheduler.java", SRC + "ListView.java",
              SRC + "search/AdvancedSearch.java", SRC + "search/SearchAction.java", SRC + "util/CountReport.java",
              SRC + "Map.java", SRC + "BigMapAction.java", "web/maps/sdk/drawMap.js", "web/maps/map.jsp",
              "api/v3.1/api.py", "api/v3.1/api_v4.py", SRC + "Taxon.java", SRC + "util/AntwebUtil.java", "src/sh/x.sh",
              "WEB-INF/lib/struts-core.jar", "WEB-INF/classes/ApplicationResources.properties", "META-INF/MANIFEST.MF", "build.xml",
              "tools/release/gate.py", "tools/release/test_first.py", "tools/eyetest/shoot.py", "tools/ci/jsp_to_compile.py",
              ".github/workflows/e2e.yaml", ".github/workflows/release-gate.yaml", ".github/workflows/prod-smoke.yaml",
              ".github/workflows/eyetest.yaml", ".github/workflows/release.yaml", ".github/workflows/claude-review.yml",
              ".github/scripts/claude_review.py", "web/upload/upload-body.jsp", "web/login/login-body.jsp", "web/login.jsp",
              "web/imageUploader/imageUploader-body.jsp", "web/curate/uploadForm.jsp"]:
        assert gate.file_class(f)[0] == 2, f
        assert _cls(f) == 2, f


def test_class_1_rules_one_per_rule():
    for f in ["web/taxonPage-body.jsp", "web/common/antweb.css", "web/common/smartBox.js", "web/image/logo.png",
              "web/curate/curate-body.jsp",
              "web/documentation/releaseNum.jsp", "web/web/data/x.pdf",
              # the workflows that only run tests: nearly every display pull request adds a unit-test step there
              ".github/workflows/tests.yaml", ".github/workflows/test-first.yaml",
              "docs/runbook.md", "docs/flows/upload.md", "doc/cron.txt", "tests/unit/test_release_gate.py",
              "tests/e2e/test_browser.py", "tests/e2e/areas.toml", "tests/smoke/prod_smoke.py",
              "test/org/calacademy/antweb/FooTest.java", "release-notes/9.6.0.md", "README.md", "CHANGELOG.md",
              "tools/release/README.md", "tools/imagepick/README.md", ".version", ".gitignore"]:
        assert gate.file_class(f)[0] == 1, f
        assert _cls(f) == 1, f


def test_every_file_of_the_repository_has_a_rule():
    """A file no rule matches makes its PR class 3: the table is kept complete for the tree as it is."""
    out = subprocess.run(["git", "ls-files", "-z"], cwd=ROOT, capture_output=True, text=True)
    if out.returncode != 0:
        return   # not a git checkout
    unknown = [f for f in out.stdout.split("\0") if f and gate.file_class(f)[1] is None]
    assert unknown == [], unknown[:20]


def test_the_highest_class_of_a_mixed_list_wins_and_its_files_are_named():
    jsp, css, search, mapjs, struts = ("web/taxonPage-body.jsp", "web/common/antweb.css", SRC + "search/AdvancedSearch.java",
                                       "web/maps/sdk/drawMap.js", "WEB-INF/struts-config.xml")
    assert gate.pr_class([jsp, css]) == (1, [jsp, css], [])
    assert gate.pr_class([jsp, css, ".github/workflows/tests.yaml", "tests/unit/test_x.py"])[0] == 1
    assert gate.pr_class([jsp, ".github/workflows/e2e.yaml"])[0] == 2
    cls, deciding, notes = gate.pr_class([jsp, search, css, mapjs, "tests/unit/test_x.py"], None, lambda p: "")
    assert (cls, deciding, notes) == (2, [search, mapjs], [])
    line = gate.class_line(cls, deciding, notes)
    assert line == f"Class 2 (RESULTS): {search}, {mapjs}", line
    cls, deciding, notes = gate.pr_class([jsp, search, struts, "docs/runbook.md"], None, lambda p: "")
    assert (cls, deciding, notes) == (3, [struts], [])
    assert gate.class_line(cls, deciding, notes) == "Class 3 (DATA): WEB-INF/struts-config.xml"
    assert gate.class_line(1, [jsp], []) == f"Class 1 (DISPLAY): {jsp}"
    many = [f"web/p{i}.jsp" for i in range(9)]
    assert gate.class_line(1, many, []).endswith("web/p5.jsp and 3 more")


def test_an_unknown_kind_of_file_is_the_higher_class_and_the_line_says_why():
    cls, deciding, notes = gate.pr_class(["web/taxonPage-body.jsp", "newthing/data.bin"])
    assert cls == 3 and deciding == ["newthing/data.bin"]
    assert notes == ["newthing/data.bin: no rule for this kind of file, so the higher class"]
    line = gate.class_line(cls, deciding, notes)
    assert line.startswith("Class 3 (DATA): newthing/data.bin") and "no rule for this kind of file" in line, line
    assert gate.pr_class(["Makefile"])[0] == 3


def _patch(*lines):
    return "@@ -10,6 +10,8 @@ public class X {\n" + "\n".join(lines)


FEEDBACK_JAVA = 'public final class Feedback {\n    public static final String TABLE = "feedback";\n    static final String RECORDS = "specimen";\n}\n'


def test_java_is_judged_by_the_sql_writes_of_its_changed_lines():
    """Class 3 only when an added or removed line of the diff writes to a table that holds records, changes or removes
    structure, or writes to a table the gate cannot name; the unchanged rest of the file does not count."""
    three = [
        (_patch('+        stmt.executeUpdate("update specimen set flag = \'red\', issue = ? where code = ?");'), "holds records (specimen)"),
        (_patch('-        String dml = "delete from proj_taxon where project_name = \'" + name + "\'";'), "holds records (proj_taxon)"),
        (_patch('+    String q = "INSERT IGNORE INTO geolocale_taxon (geolocale_id) values (" + id + ")";'), "holds records (geolocale_taxon)"),
        (_patch('+    String q = "replace into object_map (name) values (?)";'), "holds records (object_map)"),
        (_patch('+    String q = "update specimen s "', '+        + " set s.country = ? where code = ?";'), "holds records (specimen)"),
        (_patch('+    String q = "update feedback f join specimen s on f.code = s.code set s.flag = 1";'), "holds records (specimen)"),
        (_patch('+    String q = "DELETE s FROM specimen s JOIN x ON s.code = x.code";'), "holds records (specimen)"),
        (_patch('+    s.executeUpdate("ALTER TABLE specimen ADD COLUMN adm2 varchar(64)");'), "holds records (specimen)"),
        (_patch('+    s.executeUpdate("create table if not exists image_score (id int)");'), "holds records (image_score)"),
        (_patch('+    s.executeUpdate("alter table feedback drop column status");'), "changes or removes"),
        (_patch('+    s.executeUpdate("alter table feedback modify status varchar(20)");'), "changes or removes"),
        (_patch('+    s.executeUpdate("drop table feedback");'), "changes or removes"),
        (_patch('+    s.executeUpdate("truncate table feedback");'), "changes or removes"),
        (_patch('+    s.executeUpdate("create table feedback_copy (id int) select id from feedback");'), "select"),
        # a table the changed lines do not name: a variable, or a constant the file does not declare
        (_patch('+    String q = "insert into " + table + " (a) values (?)";'), "table not known (table)"),
        (_patch('+    s.executeUpdate("alter table " + OTHER + " add column a int");'), "table not known (OTHER)"),
        (_patch('+    s.executeUpdate("update " + RECORDS + " set flag = null");'), "holds records (specimen)"),
    ]
    for patch, why in three:
        cls, text = gate.java_sql_class(patch, lambda: FEEDBACK_JAVA)
        assert cls == 3 and why in text, (patch, text)
    two = [
        _patch('+    String q = "select count(*) from specimen where country = ?";', '+    ResultSet r = stmt.executeQuery(q);'),
        _patch('+    p.executeUpdate();'),                                    # no SQL in a string
        _patch('+     *  missing (each "alter table ... add column" with its default; "delete from specimen")'),   # a comment
        _patch('+    // "delete from specimen where code = ?"'),
        _patch('+    String label = "Update the list and set the flag";', '+    list.insert(0, x); map.delete(key);'),
        _patch('+    String updated = rset.getString("last_updated"); int created = 0;'),
        _patch(' int a;', '+int b;'),
        "",
    ]
    for patch in two:
        assert gate.java_sql_class(patch, lambda: FEEDBACK_JAVA) == (2, None), patch
    # no patch from GitHub (too large a diff: #517 changed every line ending of Taxon.java): the whole file at the head counts
    cls, text = gate.java_sql_class(None, lambda: 'class T { String q = "update specimen set flag = 1"; }')
    assert cls == 3 and "no patch" in text and "whole file" in text and "holds records (specimen)" in text, text
    cls, text = gate.java_sql_class(None, lambda: 'class T { String q = "select code from specimen"; }\n' + FEEDBACK_JAVA)
    assert cls == 2 and "no patch" in text and "whole file" in text, text
    for content in (None, lambda: None):   # and it cannot be read: the higher class
        cls, text = gate.java_sql_class(None, content)
        assert cls == 3 and "no patch" in text and "could not be read" in text, text


def test_java_that_only_adds_empty_columns_or_writes_tables_without_records_is_class_2():
    """Brian Fisher's amendment, in Java: Feedback.ensureSchema adds its columns itself. The table is a constant of the
    file, read at the head. Rows written to a table that holds no records (feedback) are not class 3 either."""
    ensure = _patch('             s.executeUpdate("create table if not exists " + TABLE + " (id int not null auto_increment primary key,"',
                    '-                + " login_id int not null default 0, key (created)) engine=InnoDB default charset=utf8mb4");',
                    '+                + " login_id int not null default 0, " + STATUS_COLUMNS[0][1] + ", key (created), key (status))"',
                    '+                + " engine=InnoDB default charset=utf8mb4");',
                    '+                s.executeUpdate("alter table " + TABLE + " add column " + col[1]);',
                    '+            if (added && !have.contains("status")) s.executeUpdate("alter table " + TABLE + " add key (status)");',
                    '             p.executeUpdate();')
    cls, why = gate.java_sql_class(ensure, lambda: FEEDBACK_JAVA)
    assert cls == 2 and "feedback" in why and "without records" in why, why
    save = _patch('+        try (PreparedStatement p = c.prepareStatement("update " + TABLE',
                  '+                + " set status = ?, status_note = ?, status_by = ?, status_at = now() where id = ?")) {',
                  '+            p.executeUpdate();',
                  '+        String q = "insert into " + TABLE + " (created, verdict) values (now(), ?)";',
                  '+        String d = "delete from api_rate where minute < ?";')
    cls, why = gate.java_sql_class(save, lambda: FEEDBACK_JAVA)
    assert cls == 2 and "feedback" in why and "api_rate" in why, why
    # the constant cannot be read (GitHub did not answer, no file): the table is not known, the higher class
    for content in (None, lambda: None, lambda: "class X {}"):
        cls, why = gate.java_sql_class(ensure, content)
        assert cls == 3 and "table not known (TABLE)" in why, why
    # the file's text is asked for only when a changed line needs a constant
    asked = []
    gate.java_sql_class(_patch('+    String q = "update feedback set status = ?";', '+ int b;'), lambda: asked.append(1) or "")
    assert asked == []


def test_java_changed_next_to_a_write_on_records_is_class_3():
    """The cheap form of "the diff touches a method that writes": the unchanged lines GitHub shows around a change."""
    near = _patch('         String dml = "update specimen set country = ? where code = ?";',
                  '-        stmt.setString(1, country);',
                  '+        stmt.setString(1, country.trim());',
                  '         stmt.executeUpdate();')
    cls, why = gate.java_sql_class(near, lambda: "")
    assert cls == 3 and "next to" in why and "holds records (specimen)" in why, why
    far = _patch('         String q = "select code from specimen where genus = ?";',
                 '-        int limit = 100;',
                 '+        int limit = 200;')
    assert gate.java_sql_class(far, lambda: "") == (2, None)


def test_pr_class_reads_the_patches_of_java_files():
    db, action, jsp = SRC + "home/SearchDb.java", SRC + "util/FeedbackAction.java", "web/x.jsp"
    write = _patch('+    String q = "delete from specimen where code = ?";')
    read = _patch('+    String q = "select code from specimen where genus = ?";')
    assert gate.file_class(db)[0] == 2
    assert gate.pr_class([jsp, db], None, lambda p: read) == (2, [db], [])
    cls, deciding, notes = gate.pr_class([jsp, db, action], None, {db: write, action: read}.get)
    assert (cls, deciding) == (3, [db]) and notes == [db + ": a changed line writes to a table that holds records (specimen)"], notes
    # a Java file that is not a *Db class is judged the same way
    cls, deciding, notes = gate.pr_class([db, action], None, {db: read, action: write}.get)
    assert (cls, deciding) == (3, [action]), notes
    # no patch (too large), or no patches at all: the higher class, and the line says why
    cls, deciding, notes = gate.pr_class([db], None, lambda p: None)
    assert cls == 3 and "no patch" in notes[0], notes
    assert gate.pr_class([db])[0] == 3
    cls, deciding, notes = gate.pr_class([db], lambda p: 'String q = "select 1";', lambda p: None)
    assert cls == 2 and "whole file" in notes[0], notes
    # the amendment: the file's constants are read at the head
    feedback = SRC + "util/Feedback.java"
    patch = _patch('+                s.executeUpdate("alter table " + TABLE + " add column " + col[1]);')
    cls, deciding, notes = gate.pr_class([jsp, feedback], lambda p: FEEDBACK_JAVA, lambda p: patch)
    assert (cls, deciding) == (2, [feedback]) and "feedback" in notes[0], notes
    assert gate.pr_class([jsp, feedback], lambda p: None, lambda p: patch)[0] == 3
    # only Java under src is read this way; a JSP, a test or the API keep the class of their path
    asked = []
    gate.pr_class([jsp, "api/v3.1/api.py", "tests/unit/test_x.py", "test/org/XTest.java"], None, lambda p: asked.append(p) or write)
    assert asked == [], asked
    # a daily-update count class is class 2 for a changed select, class 3 for a changed write on records, and nightly code
    count = SRC + "home/TaxonCountDb.java"
    assert gate.pr_class([count], None, lambda p: read)[0] == 2 and gate.nightly_files([count]) == [count]
    assert gate.pr_class([count], None, lambda p: _patch('+ String q = "update taxon set specimen_count = 0";'))[0] == 3


FEEDBACK_STATUS_SQL = """-- Managing the Feedback answers (Brian Fisher, 2026-12-23): each answer has a status.
--   feedback   new columns
-- Undo: alter table feedback drop key status, drop column status, drop column status_note, drop column status_by,
--       drop column status_at;

ALTER TABLE feedback
  ADD COLUMN status varchar(10) NOT NULL DEFAULT 'new',
  ADD COLUMN status_note varchar(500) NOT NULL DEFAULT '',
  ADD COLUMN status_by int NOT NULL DEFAULT 0,
  ADD COLUMN status_at datetime NULL,
  ADD KEY status (status);
"""
FEEDBACK_TABLE_SQL = """-- the Feedback button's answers; delete from specimen is only named in this comment
CREATE TABLE IF NOT EXISTS feedback (
  id int NOT NULL AUTO_INCREMENT PRIMARY KEY,
  created datetime NOT NULL,
  verdict varchar(3) NOT NULL,
  comment varchar(2000) NOT NULL DEFAULT 'update taxon; drop it',
  page varchar(300) NOT NULL,
  login_id int NOT NULL DEFAULT 0,
  KEY (created)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""


def test_an_upgrade_that_only_adds_new_empty_columns_or_tables_is_class_2():
    """Brian Fisher, 2026-12-23 07:40: adding new empty columns or tables that hold no specimen, taxon, image or place
    records (such as feedback) is class 2, not class 3."""
    for sql in (FEEDBACK_STATUS_SQL, FEEDBACK_TABLE_SQL, FEEDBACK_TABLE_SQL + FEEDBACK_STATUS_SQL,
                "alter table feedback add status_seen tinyint not null default 0;",
                "ALTER TABLE `feedback` ADD INDEX page_idx (page), ADD UNIQUE KEY one (id, page)",
                "create table api_rate (minute int not null, calls int not null, primary key (minute));\n"
                "alter table ant.long_request add column note varchar(100) null;"):
        cls, why = gate.upgrade_class(sql)
        assert cls == 2 and "only adds new empty tables or columns" in why, (sql[:50], why)
    assert "(feedback)" in gate.upgrade_class(FEEDBACK_STATUS_SQL)[1]
    f = "db/upgrade/9.6.0/2026-12-23-feedback-status.sql"
    cls, deciding, notes = gate.pr_class(["web/feedback-body.jsp", f], lambda p: FEEDBACK_STATUS_SQL)
    assert (cls, deciding) == (2, [f]) and notes[0].startswith(f + ": only adds new empty tables or columns"), notes
    assert "Class 2 (RESULTS): " + f in gate.class_line(cls, deciding, notes)
    # only *.sql files of db/upgrade are read this way
    assert gate.pr_class(["db/upgrade/9.6.0/notes.txt"], lambda p: FEEDBACK_STATUS_SQL)[0] == 3
    assert gate.pr_class(["tools/staging/scrub.sql"], lambda p: FEEDBACK_STATUS_SQL)[0] == 3


def test_an_upgrade_that_changes_removes_or_touches_records_stays_class_3():
    three = {
        "alter table feedback drop column status": "changes or removes",
        "ALTER TABLE feedback ADD COLUMN a int, DROP KEY status": "changes or removes",
        "alter table feedback modify column status varchar(20) not null": "changes or removes",
        "alter table feedback change status state varchar(10)": "changes or removes",
        "alter table feedback rename to feedback_old": "changes or removes",
        "alter table feedback rename column status to state": "changes or removes",
        "alter table feedback add constraint fk foreign key (login_id) references login (id)": "changes or removes",
        "alter table feedback add primary key (id)": "changes or removes",
        "alter table feedback engine = MyISAM": "changes or removes",
        "drop table feedback": "not only new",
        "drop table if exists feedback; " + FEEDBACK_TABLE_SQL: "not only new",
        "rename table feedback to feedback_old": "not only new",
        "truncate table feedback": "not only new",
        "update feedback set status = 'done'": "not only new",
        FEEDBACK_STATUS_SQL + "update feedback set status = 'done' where id < 10;": "not only new",
        "delete from feedback where id = 3": "not only new",
        "insert into feedback (id) values (1)": "not only new",
        "insert into specimen (code) values ('x')": "not only new",
        "create index feedback_page on feedback (page)": "not only new",
        "create table feedback_copy as select * from feedback": "not only new",
        "create table feedback_copy (id int) select id from feedback": "filled from a select",
        "create table feedback_copy like feedback": "not only new",
        "grant all on ant.* to someone": "not only new",
        # a statement on a table that holds records, or with a foreign key to one
        "ALTER TABLE specimen ADD COLUMN adm2 varchar(64) NULL": "holds records (specimen)",
        "alter table `taxon` add key status_idx (status)": "holds records",
        "alter table ant.geolocale add column note varchar(10)": "holds records",
        "alter table image add column score double null": "holds records (image)",
        "alter table login add column last_seen datetime null": "holds records (login)",
        "create table image_score (image_id int not null primary key)": "holds records (image_score)",
        "create table specimen_backup_20261223 (code varchar(64))": "holds records",
        "create table place_note (id int)": "holds records",
        "create table note (id int, code varchar(64), foreign key (code) references specimen (code))": "foreign key",
        "": "no SQL statement",
        "-- nothing but a comment\n": "no SQL statement",
        "call some_procedure()": "not only new",
    }
    for sql, why in three.items():
        cls, text = gate.upgrade_class(sql)
        assert cls == 3 and why in text, (sql[:60], text)
    cls, text = gate.upgrade_class(None)
    assert cls == 3 and "could not be read" in text
    f = "db/upgrade/9.6.0/2026-12-23-specimen-adm2.sql"
    cls, deciding, notes = gate.pr_class(["web/x.jsp", f], lambda p: "ALTER TABLE specimen ADD COLUMN adm2 varchar(64);")
    assert (cls, deciding) == (3, [f]) and "holds records (specimen)" in notes[0], notes
    assert "holds records (specimen)" in gate.class_line(cls, deciding, notes)
    assert gate.pr_class([f])[0] == 3 and "could not be read" in gate.pr_class([f])[2][0]
    for name in ("specimen", "taxon", "image", "geolocale", "proj_taxon", "museum", "bioregion_taxon", "login", "upload_line",
                 "description_edit", "`ant`.`specimen`", "adm1", "country", "favorite_images", "dwc_specimen"):
        assert gate.record_table(name), name
    for name in ("feedback", "api_rate", "long_request", "server", "admin_alerts", "daily_update_step", "background_job"):
        assert not gate.record_table(name), name


def test_check_12_declared_class_lower_equal_higher_missing():
    assert gate.declared_class("Fixes the header.\n\nClass: 1, because only CSS changes\nRollback: revert") == 1
    assert gate.declared_class("**Class:** 2, because the search changes") == 2
    assert gate.declared_class("- Class: 3 (db/upgrade)\r\n") == 3
    assert gate.declared_class("class:2") == 2
    for body in (None, "", "Rollback: revert the merge", "First class: work", "Class: display", "Class: 4, because",
                 "Class: 1, 2 or 3, because ..."):   # the last is the unfilled template
        assert gate.declared_class(body) is None, body
    ok, text = gate.class_check(2, 1)
    assert not ok and "class 1" in text and "class 2" in text and "lower" in text, text
    assert not gate.class_check(3, 2)[0] and not gate.class_check(3, 1)[0]
    for computed, declared in ((1, 1), (2, 2), (3, 3), (1, 2), (1, 3), (2, 3)):
        assert gate.class_check(computed, declared)[0], (computed, declared)
    assert "class 3 applies" in gate.class_check(1, 3)[1]
    ok, text = gate.class_check(2, None)
    assert not ok and "no 'Class:" in text and "class 2" in text, text


def test_check_13_agreed_by_brian_line():
    assert gate.agreed_by_brian("Class: 1\nAgreed by Brian: 2026-12-23, \"yes, go ahead\"\n") == '2026-12-23, "yes, go ahead"'
    assert gate.agreed_by_brian("**Agreed by Brian:** 23 Dec, approved") == "23 Dec, approved"
    for body in (None, "", "Class: 1\nRollback: revert", "Agreed by Brian:", "Agreed by Brian:   \nmore text",
                 "Agreed by Brian: <date>, <his words>", "Not yet agreed by Brian: no", "Agreed: yes"):
        assert gate.agreed_by_brian(body) is None, body


def test_check_14_class_3_needs_brians_yes():
    body = "Class: 3, because db/upgrade\nAgreed by Brian: 2026-12-23, yes\nRollback: restore the dated table"
    assert gate.brians_yes(body) is None
    ok, text = gate.yes_check(3, gate.brians_yes(body))
    assert not ok and "what changes" in text and "how many records" in text and "how to undo" in text, text
    assert "Brian's yes:" in text
    with_yes = body + "\nBrian's yes: 2026-12-23, \"yes, drop the 41 rows\""
    words = gate.brians_yes(with_yes)
    assert words == '2026-12-23, "yes, drop the 41 rows"'
    assert gate.yes_check(3, words) == (True, "Brian's yes: " + words)
    assert gate.brians_yes(body.replace("Rollback", "Brian\u2019s yes: 23 Dec, yes\nRollback")) == "23 Dec, yes"
    assert gate.brians_yes(body + "\nBrian's yes:") is None
    assert gate.brians_yes(body + "\nBrian's yes: <date>, <his words>") is None
    # a comment counts only from a member or collaborator
    comment = lambda who: [{"author_association": who, "body": "Brian's yes: 2026-12-23, go"}]
    assert gate.brians_yes(body, comment("MEMBER")) == "2026-12-23, go"
    assert gate.brians_yes(body, comment("NONE")) is None and gate.brians_yes(body, comment("CONTRIBUTOR")) is None
    # classes 1 and 2 do not need it
    assert gate.yes_check(1, None)[0] and gate.yes_check(2, None)[0]


def test_class_1_takes_a_quick_staged_run_class_2_and_3_refuse_it():
    quick = [{"title": "e2e timing", "message": "quick run: 6.1 min wall clock; tests' own time 14.0 min"}]
    full = [{"title": "e2e timing", "message": "full run: 21.3 min wall clock"}]
    assert gate.run_kind(quick) == "quick" and gate.run_kind(full) == "full"
    assert gate.run_kind([{"title": "e2e timing", "message": "6.1 min wall clock"}]) is None and gate.run_kind([]) is None
    pr_run = {"id": 1, "event": "pull_request", "conclusion": "success"}
    files = ["web/taxonPage-body.jsp", "web/common/antweb.css"]
    assert gate.e2e_run_accepted(1, files, pr_run, quick)
    assert not gate.e2e_run_accepted(2, files, pr_run, quick)
    assert not gate.e2e_run_accepted(3, files, pr_run, quick)
    for cls in (1, 2, 3):   # the full run counts for every class, as before
        assert gate.e2e_run_accepted(cls, files, pr_run, full)
        assert gate.e2e_run_accepted(cls, files, {"id": 2, "event": "workflow_dispatch"}, full)
    # a quick run started by hand (the API does not say which site or changes), a run that says neither quick nor full
    assert not gate.e2e_run_accepted(1, files, {"id": 3, "event": "workflow_dispatch"}, quick)
    assert not gate.e2e_run_accepted(1, files, pr_run, [])
    # a class 1 PR that changes how the quick run chooses its tests needs the full run
    for f in ("tests/e2e/areas.toml", "tests/e2e/select_tests.py", "tests/e2e/areas.py", "tests/e2e/conftest.py"):
        assert gate.file_class(f)[0] == 1
        assert not gate.e2e_run_accepted(1, files + [f], pr_run, quick), f
        assert gate.e2e_run_accepted(1, files + [f], pr_run, full), f


def test_class_1_quick_run_counts_only_while_staged():
    """The quick run of a push starts before the head is staged: it counts once it is started again after staging
    (the run keeps created_at; run_started_at is the latest attempt's start)."""
    head_tree = "T1"
    tree = {"s1": "T1"}.get
    staging = [{"head_sha": "s1", "status": "completed", "conclusion": "success",
                "created_at": "2026-12-23T18:00:00Z", "updated_at": "2026-12-23T18:06:00Z"}]
    run = {"created_at": "2026-12-23T17:50:00Z", "run_started_at": "2026-12-23T17:50:05Z", "updated_at": "2026-12-23T17:58:00Z"}
    assert not gate.e2e_while_staged(gate.latest_start(run), run["updated_at"], staging, tree, head_tree)
    again = dict(run, run_started_at="2026-12-23T18:10:00Z", updated_at="2026-12-23T18:17:00Z")
    assert gate.latest_start(again) == "2026-12-23T18:10:00Z"
    assert gate.e2e_while_staged(gate.latest_start(again), again["updated_at"], staging, tree, head_tree)
    assert gate.latest_start({"created_at": "2026-12-23T17:50:00Z"}) == "2026-12-23T17:50:00Z"

    # class1_e2e_run: the newest run that can be taken AND ran while staged; runs that cannot be taken are passed over
    quick = [{"title": "e2e timing", "message": "quick run: 6 min"}]
    full = [{"title": "e2e timing", "message": "full run: 21 min"}]
    runs = [dict(id=1, event="pull_request", status="completed", conclusion="success", created_at="1", notes=quick),
            dict(id=2, event="pull_request", status="completed", conclusion="success", created_at="2", notes=full),
            dict(id=3, event="workflow_dispatch", status="completed", conclusion="success", created_at="3", notes=quick),
            dict(id=4, event="pull_request", status="completed", conclusion="cancelled", created_at="4", notes=quick),
            dict(id=5, event="pull_request", status="in_progress", conclusion=None, created_at="5", notes=[])]
    saved = gate.runs_for, gate.annotations_of
    gate.runs_for = lambda sha, name: list(runs)
    gate.annotations_of = lambda run_id: next(r for r in runs if r["id"] == run_id)["notes"]
    try:
        files = ["web/x.jsp"]
        run, notes, kind, state = gate.class1_e2e_run("h", files, lambda r, start: r["id"] == 1)
        assert (run["id"], kind, state) == (1, "quick", "staged")
        run, notes, kind, state = gate.class1_e2e_run("h", files, lambda r, start: True)
        assert (run["id"], kind, state) == (2, "full", "staged")     # 3 by hand, 4 cancelled, 5 not finished
        assert gate.class1_e2e_run("h", files, lambda r, start: False) == (None, [], None, "not staged")
        assert gate.class1_e2e_run("h", files, lambda r, start: r["id"] == 3) == (None, [], None, "not staged")
        runs[:] = runs[2:]
        assert gate.class1_e2e_run("h", files, lambda r, start: True) == (None, [], None, "none")
    finally:
        gate.runs_for, gate.annotations_of = saved


DEFINITIONS_MD = """# AntWeb definitions

Settled by Brian Fisher. New code follows them.

## Images

### Image files
All files. Settled 2026-10-12.

### Images (settled 2026-10-12)
Images showing the ant: head, profile, dorsal, ventral, field.

### Imaged specimen
A specimen with at least one image of the ant.

## Names

### Valid species: what counts
Status valid, rank species.

#### a deeper heading is not a definition
"""


def test_check_15_a_pull_request_that_changes_pages_or_code_names_its_definitions():
    """Brian Fisher, 2026-12-23 08:46: a pull request that changes a count, label, list or filter names the
    definitions it uses (the "### " headings of docs/definitions.md)."""
    assert gate.definition_names(DEFINITIONS_MD) == ["Image files", "Images (settled 2026-10-12)", "Imaged specimen",
                                                     "Valid species: what counts"]
    code = ["web/taxonPage-body.jsp", "tests/unit/test_x.py"]
    lines = "Class: 1, because\nRollback: revert\n"
    # present: one name, several, any case, a heading's name without its date or its part after the colon
    for line in ("Definitions: Imaged specimen", "Definitions: imaged specimen, IMAGE FILES", "**Definitions:** Images; Valid species",
                 "- Definitions: Images (settled 2026-10-12), Valid species: what counts", "definitions: `Imaged specimen`."):
        ok, text = gate.definitions_check(code, lines + line + "\nmore", DEFINITIONS_MD)
        assert ok and "docs/definitions.md" in text, (line, text)
    # none, in Brian's words or short
    for line in ("Definitions: none (no count, label, list or filter changes)", "Definitions: None", "Definitions: none."):
        ok, text = gate.definitions_check(code, lines + line, DEFINITIONS_MD)
        assert ok and "none" in text, (line, text)
        assert gate.definitions_check(code, lines + line, None)[0]          # needs no file
    # missing or empty: closed, and the message says what to write
    for body in (None, "", lines, lines + "Definitions:", lines + "Definitions:   \nImaged specimen", lines + "The definitions: see below"):
        ok, text = gate.definitions_check(code, body, DEFINITIONS_MD)
        assert not ok and "Definitions:" in text and "docs/definitions.md" in text and "none (no count, label, list or filter changes)" in text, (body, text)
    # an unknown name: closed, with the valid names
    ok, text = gate.definitions_check(code, lines + "Definitions: Imaged specimen, Pictured specimen", DEFINITIONS_MD)
    assert not ok and "Pictured specimen" in text and "Imaged specimen, " in text and "Valid species: what counts" in text, text
    assert not gate.definitions_check(code, lines + "Definitions: nonesuch", DEFINITIONS_MD)[0]
    assert not gate.definitions_check(code, lines + "Definitions: Image", DEFINITIONS_MD)[0]      # not a whole name
    # the file is not in the repository yet: the names cannot be checked, the line says so, the gate is not closed for it
    ok, text = gate.definitions_check(code, lines + "Definitions: Imaged specimen", None)
    assert ok and "docs/definitions.md" in text and "not checked" in text, text
    assert not gate.definitions_check(code, lines, None)[0]                  # the line is still asked for
    # a file with no definitions in it is not a list to check against either
    ok, text = gate.definitions_check(code, lines + "Definitions: Imaged specimen", "# Definitions\n\nnothing yet\n")
    assert ok and "not checked" in text, text


def test_check_15_which_pull_requests_need_the_definitions_line():
    for files in (["src/org/calacademy/antweb/Taxon.java"], ["web/taxonPage-body.jsp"], ["web/common/smartBox.js"],
                  ["web/maps/sdk/drawMap.js"], ["api/v3.1/api_v4.py"], ["docs/runbook.md", "src/sh/x.sh"]):
        assert gate.needs_definitions(files), files
        assert not gate.definitions_check(files, "Rollback: revert", DEFINITIONS_MD)[0], files
    # docs, tests, tools, styles, images, workflows and settings alone need no line
    for files in (["docs/runbook.md", "docs/definitions.md"], ["tests/unit/test_x.py", "tests/e2e/test_browser.py"],
                  ["tools/release/gate.py", ".github/workflows/tests.yaml"], ["web/common/antweb.css", "web/image/logo.png"],
                  ["db/upgrade/9.6.0/x.sql", "docker/antweb/Dockerfile", "README.md"], []):
        assert not gate.needs_definitions(files), files
        ok, text = gate.definitions_check(files, "Rollback: revert", None)
        assert ok and "no line needed" in text, (files, text)


def test_the_gate_prints_the_class_and_the_new_checks():
    """main() with GitHub replaced: the class line, checks 12 to 14, and GATE OPEN only when every check passes."""
    import contextlib
    import io

    def run_gate(body, files, e2e_note, sql="select 1"):
        head = "a" * 40
        e2e = dict(id=7, name="End-to-end tests", event="pull_request", status="completed", conclusion="success",
                   created_at="2026-12-23T18:10:00Z", run_started_at="2026-12-23T18:10:00Z", updated_at="2026-12-23T18:20:00Z")
        okrun = lambda name: dict(id=8, name=name, event="pull_request", status="completed", conclusion="success",
                                  created_at="2026-12-23T18:00:00Z", path=gate.test_first.CHECK_FILES[1])
        review = {"body": gate.REVIEW_MARKER + "\n### Claude review\nNo blocking issues. Automatic review of " + head[:7],
                  "user": {"login": gate.REVIEW_BOT}}

        def gh(path):
            if "/pulls/" in path:
                return {"title": "t", "body": body, "head": {"sha": head}, "user": {"login": "bpescador"}}
            if "deploy-staging.yaml" in path:
                return {"workflow_runs": [dict(head_sha=head, status="completed", conclusion="success",
                                               created_at="2026-12-23T18:00:00Z", updated_at="2026-12-23T18:05:00Z")]}
            raise AssertionError(path)

        def gh_all(path, key=None):
            if "/files" in path:
                return [{"filename": f, "status": "modified", "patch": ""} for f in files]
            if "/comments" in path:
                return [review]
            raise AssertionError(path)
        names = ("gh", "gh_all", "runs_for", "annotations_of", "tree_of", "raw_file", "fetch_daily_update", "read_known_failures", "window_closed")
        saved = {n: getattr(gate, n) for n in names}
        gate.gh, gate.gh_all = gh, gh_all
        gate.runs_for = lambda sha, name: [e2e] if name == "End-to-end tests" else [okrun(name)]
        gate.annotations_of = lambda run_id: [{"title": "e2e timing", "message": e2e_note}]
        gate.tree_of = lambda sha: "T"
        gate.raw_file = lambda path, ref: DEFINITIONS_MD if path == "docs/definitions.md" else sql
        gate.fetch_daily_update = lambda: (200, {}, json.dumps({"runs": [{"started": "2026-12-22T05:00:00", "ended": "2026-12-22T06:00:00", "state": "ok"}]}))
        gate.read_known_failures = lambda: []
        gate.window_closed = lambda now: False
        out = io.StringIO()
        try:
            with contextlib.redirect_stdout(out):
                code = gate.main(["517"])
        finally:
            for n, v in saved.items():
                setattr(gate, n, v)
        return code, out.getvalue()

    lines = "Rollback: revert the merge\nAgreed by Brian: 2026-12-23, \"yes\"\nDefinitions: Imaged specimen\n"
    display = ["web/taxonPage-body.jsp", "tests/unit/test_x.py"]
    search = display + [SRC + "search/AdvancedSearch.java"]

    code, out = run_gate(lines + "Class: 1, because only the page changes", display, "quick run: 6 min")
    assert "Class 1 (DISPLAY): web/taxonPage-body.jsp, tests/unit/test_x.py" in out, out
    assert "2 staging   PASS  class 1: quick e2e success" in out, out
    assert "12 class     PASS" in out and "13 agreed    PASS" in out and "14 yes       PASS" in out, out
    assert "15 defs      PASS  Imaged specimen (docs/definitions.md)" in out, out
    assert code == 0 and out.rstrip().endswith("GATE OPEN"), out
    # no Definitions line, or a name the file does not have: closed
    code, out = run_gate(lines.replace("Definitions: Imaged specimen\n", "") + "Class: 1, because", display, "quick run: 6 min")
    assert code == 1 and "15 defs      FAIL  no 'Definitions:' line" in out, out
    code, out = run_gate(lines.replace("Imaged specimen", "Pictured specimen") + "Class: 1, because", display, "quick run: 6 min")
    assert code == 1 and "15 defs      FAIL" in out and "Pictured specimen" in out and "Image files" in out, out

    # class 2 with the same quick run: check 2 stays closed, as before
    code, out = run_gate(lines + "Class: 2, because the search changes", search, "quick run: 6 min")
    assert "Class 2 (RESULTS): " + SRC + "search/AdvancedSearch.java" in out, out
    assert "2 staging   FAIL  no finished full e2e run for the head" in out and code == 1 and "GATE CLOSED" in out, out
    code, out = run_gate(lines + "Class: 2, because the search changes", search, "full run: 21 min")
    assert code == 0 and "2 staging   PASS  full e2e success" in out, out

    # a lower declared class, a missing Class line, a missing Agreed line: closed
    code, out = run_gate(lines + "Class: 1, because", search, "full run: 21 min")
    assert code == 1 and "12 class     FAIL" in out and "lower" in out, out
    code, out = run_gate(lines, display, "full run: 21 min")
    assert code == 1 and "12 class     FAIL  no 'Class:" in out, out
    code, out = run_gate("Rollback: revert\nDefinitions: none\nClass: 1, because", display, "full run: 21 min")
    assert code == 1 and "13 agreed    FAIL" in out and "12 class     PASS" in out, out

    # declared higher than computed: the higher class's checks apply (no quick run for a declared class 2)
    code, out = run_gate(lines + "Class: 2, because unsure", display, "quick run: 6 min")
    assert code == 1 and "Class 1 (DISPLAY)" in out and "12 class     PASS" in out and "2 staging   FAIL" in out, out

    # class 3: closed without Brian's yes, open with it
    data = search + ["db/upgrade/9.6.0/2026-12-23-specimen-adm2.sql"]
    adm2 = "alter table specimen add column adm2 varchar(64) null;"
    code, out = run_gate(lines + "Class: 3, because db/upgrade", data, "full run: 21 min", adm2)
    assert "Class 3 (DATA): db/upgrade/9.6.0/2026-12-23-specimen-adm2.sql" in out and "holds records (specimen)" in out, out
    assert code == 1 and "14 yes       FAIL  class 3 (DATA) needs Brian's yes" in out and "how many records" in out, out
    assert "2 staging   PASS" in out and "12 class     PASS" in out, out
    code, out = run_gate(lines + "Class: 3, because db/upgrade\nBrian's yes: 2026-12-23, \"yes, add the column\"", data, "full run: 21 min", adm2)
    assert code == 0 and "14 yes       PASS  Brian's yes: 2026-12-23" in out, out

    # new empty columns on feedback: class 2, no "Brian's yes" needed (Brian Fisher, 2026-12-23 07:40)
    feedback = search + ["db/upgrade/9.6.0/2026-12-23-feedback-status.sql"]
    code, out = run_gate(lines + "Class: 2, because new feedback columns", feedback, "full run: 21 min", FEEDBACK_STATUS_SQL)
    assert "Class 2 (RESULTS): " in out and "only adds new empty tables or columns" in out, out
    assert code == 0 and "14 yes       PASS  class 2: not needed" in out, out


if __name__ == "__main__":
    for name, fn in list(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
    print("ok")
