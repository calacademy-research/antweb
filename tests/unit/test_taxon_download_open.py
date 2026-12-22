"""The Download of a taxon page is open to visitors (Brian Fisher, 21 Dec 2026: a login only where a tool is costly).

getSpecimenList.do (util.SpecimenListAction) answered "You must log in to access this functionality." to a visitor
(the box of the page, common/data_download_overlay.jsp) and the log-in page (the action). Since 2026-12-22 a visitor
gets the file at the cap every user has (5,000 specimens; administrators none), a few visitors at a time
(util.DownloadLimiter, its own counter: the one of the search is private to SearchAction), under a file name that
needs no login. When the taxon has more specimens than the file holds, the page says so before the file is asked for.
Reads the sources; the Java rules are in TaxonDownloadTest.

Run: python3 tests/unit/test_taxon_download_open.py
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def code_only(java):
    java = re.sub(r"/\*.*?\*/", " ", java, flags=re.S)
    return re.sub(r"(?m)//.*$", " ", java)


def test_the_action_asks_for_no_login():
    action = code_only(read("src/org/calacademy/antweb/util/SpecimenListAction.java"))
    assert "Check.loginValid(" not in action and "Check.login(" not in action, "getSpecimenList.do still asks for a login"
    assert "Please log in" not in action
    assert "Check.valid(request, mapping)" in action, "the request is no longer checked"
    assert "accessLogin.getId()" not in action.replace("accessLogin == null ? null : accessLogin.getId()", ""), \
        "the file name reads the id of a login a visitor does not have"
    assert "DownloadLimits.taxonFileName(" in action


def test_the_cap_and_the_rank_rule_are_kept():
    action = code_only(read("src/org/calacademy/antweb/util/SpecimenListAction.java"))
    assert "VisitorLimits.downloadCap(accessLogin != null, LoginMgr.isAdmin(accessLogin))" in action
    assert "DownloadLimits.isDownloadRank(rank)" in action and "DownloadLimits.RANK_REFUSED" in action
    assert "5000" not in action, "the cap is copied into the action"
    assert "Specimen.getDataHeader()" in action, "the first line of the file changed"


def test_visitors_a_few_at_a_time_and_the_slot_is_given_back():
    action = code_only(read("src/org/calacademy/antweb/util/SpecimenListAction.java"))
    assert action.count("DownloadLimiter.tryAcquire(") == 1 and "DownloadLimiter.BUSY" in action
    acquire = action.index("DownloadLimiter.tryAcquire(")
    assert acquire < action.index("DBUtil.getConnection("), "a visitor beyond the limit must not take a connection"
    release = action.index("DownloadLimiter.release(")
    assert "finally" in action[acquire:release], "the slot is not given back in a finally block"
    limiter = code_only(read("src/org/calacademy/antweb/util/DownloadLimiter.java"))
    assert "new ConcurrencyLimiter(MAX_AT_ONCE)" in limiter
    assert "SearchAction" not in limiter


def test_the_box_no_longer_tells_a_visitor_to_log_in():
    box = read("web/common/data_download_overlay.jsp")
    assert "MUST_LOGIN_MESSAGE %>" not in box and "isLoggedIn" not in box
    assert box.count('<div id="download_data_overlay"') == 1, "two boxes with one id"
    assert 'id="tab_data"' in box and "click the link, or right-click it and save the file.</p>" in box


def test_the_page_says_when_the_file_will_not_hold_every_specimen():
    box = read("web/common/data_download_overlay.jsp")
    tools = read("web/common/pageToolLinks.jsp")
    assert 'if (Utility.notBlank(taxon.getGenus())) { %>' in tools, "Download is offered for a taxon with a genus only"
    for name, src in (("the box", box), ("the Download tool", tools)):
        assert "VisitorLimits.downloadNote(" in src, name + " does not say that the file is cut"
        assert "VisitorLimits.downloadCap(" in src, name
    assert 'id="download_cap_note"' in box
    assert re.search(r'id="download_data"[^>]*title="<%= [^%]*Html\.escAttr\(', tools), "the note of the Download tool is not escaped"
    # the number the page already has (the taxon in this place), no query in the page
    for src in (box, tools):
        assert "getTaxonSet().getSpecimenCount()" in src
        assert "Db(" not in src.split("VisitorLimits.downloadNote(")[1][:400]
    limits = code_only(read("src/org/calacademy/antweb/util/VisitorLimits.java"))
    assert 'DOWNLOAD = "the download gives"' in limits


def test_the_tests_and_documents_follow():
    exp = read("tests/e2e/expectations.json")
    # without a taxon the action answers one plain line ("Invalid taxon name.", common/justMessage.jsp), not the log-in page
    assert '"/getSpecimenList": "ok"' in exp, "an anonymous getSpecimenList.do no longer gets the log-in page"
    e2e = read("tests/e2e/test_download_guards.py")
    assert "def test_a_visitor_downloads_a_genus_of_a_country(" in e2e
    guide = read("docs/guides/downloads.md")
    row = [l for l in guide.splitlines() if "`getSpecimenList.do`" in l and l.startswith("|")][0]
    assert "Login needed" not in row and "No login" in row
    catalog = [l for l in read("docs/catalog/actions.md").splitlines() if l.startswith("| `/getSpecimenList.do`")][0]
    assert "needs a login" not in catalog and "| logged-in |" not in catalog and "| public | - | ok |" in catalog


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
