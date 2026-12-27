"""Login only where a tool is costly (Brian Fisher, 21 Dec 2026: "only need a log in if it is costly: though who log in
may be given an override on limits").

Open to visitors since 2026-12-22, with the first 200 taxa and a line that says so (util.VisitorLimits, one place;
logged-in users get them all): the field guide of a taxon and of a place (fieldGuide.do), the Overview of all species
and the Maps by species of a taxon (getComparison.do, mapComparison.do). The download of a search was opened with
them and needs a login again since 23 Dec 2026 (Brian Fisher: "My 'only if it is costly' of 21 Dec was about server
load, not about giving away data"; tests/unit/test_downloads_need_login.py). Still for logged-in users: the old follow-up
pages of ticked rows (compareResults.do, mapResults.do, fieldGuideResults.do and the two prepare actions), which no
page links to any more. Reads the sources; the Java rules are in VisitorLimitsTest.

Run: python3 tests/unit/test_login_only_where_costly.py
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = "src/org/calacademy/antweb/"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def code_only(java):
    java = re.sub(r"/\*.*?\*/", " ", java, flags=re.S)
    return re.sub(r"(?m)//.*$", " ", java)


STILL_GUARDED = ["search/CompareResultsAction.java", "search/MapResultsAction.java", "search/FieldGuideResultsAction.java",
                 "search/PrepareCompareResultsAction.java", "search/PrepareMapResultsAction.java"]


def test_the_field_guide_of_a_taxon_or_place_is_open_and_capped_for_visitors():
    action = code_only(read(SRC + "search/FieldGuideAction.java"))
    assert "loginForFeature" not in action, "fieldGuide.do still asks for a login"
    # both kinds (a taxon's children, a place's taxa) are cut before their images, maps and habitats are read
    assert action.count("VisitorLimits.limit(") == 2, "the taxon and the place field guide are not both capped in one way"
    for part in action.split("VisitorLimits.limit(")[1:]:
        assert "fieldGuide.setMembers(" in part[:600], "the cap comes after the costly part (images, maps, habitats)"
    assert "VisitorLimits.TAXON" in action and "VisitorLimits.PLACE" in action and "VisitorLimits.FIELD_GUIDE" in action
    assert "MAX_TAXA" not in action and "200" not in action, "the cap is copied into the action"
    body = read("web/search/fieldGuide-body.jsp")
    assert body.count('<%@ include file="/common/visitorLimitNote.jsp" %>') >= 1, "the field guide does not say when it is capped"


def test_the_overview_and_the_maps_of_a_taxon_are_open_and_capped_for_visitors():
    action = code_only(read(SRC + "BrowseAction.java"))
    assert "loginForFeature" not in action, "getComparison.do and mapComparison.do still ask for a login"
    assert action.count("VisitorLimits.limit(") == 1, "the comparison pages are not capped in one place"
    assert "VisitorLimits.OVERVIEW" in action and "VisitorLimits.MAPS" in action
    assert "MAX_TAXA" not in action
    # a visitor's maps are read for the taxa shown only
    assert "VisitorLimits.capFor(" in action and "child.setMap(" in action, "a visitor's maps are read for every child"
    for page in ("web/comparison-body.jsp", "web/oneView-body.jsp", "web/mapComparison-body.jsp"):
        assert '<%@ include file="/common/visitorLimitNote.jsp" %>' in read(page), page + " does not say when it is capped"


def test_the_line_is_one_include_with_a_link_to_log_in():
    note = read("web/common/visitorLimitNote.jsp")
    assert "VisitorLimits.NOTE" in note and 'id="visitor_limit_note"' in note
    assert 'id="visitor_limit_login"' in note and "/login.do?target=" in note, "no link to log in and come back"
    assert "VisitorLimits.LOGIN_LINK" in note and "VisitorLimits.LOGIN_LIFTS" in note
    assert "Html.esc(" in note and "Html.escAttr(" in note


def test_the_cap_is_in_one_place():
    limits = read(SRC + "util/VisitorLimits.java")
    assert "MAX_TAXA = 200" in limits
    assert "downloadCap" not in code_only(limits) and "5000" not in limits, "the download's cap is defined twice"
    assert "MAX_RECORDS = 5000" in read(SRC + "util/DownloadLimits.java")
    for rel in ("BrowseAction.java", "search/FieldGuideAction.java"):
        assert not re.search(r"\b200\b", code_only(read(SRC + rel))), rel + " has a cap of its own"


def test_the_download_of_a_search_needs_a_login_again():
    """Opened to visitors on 2026-12-22, closed again on 23 Dec 2026 (Brian Fisher: "Downloads need a login again").
    Its own log-in page (util.DownloadLogin), not the one of the old follow-up pages."""
    action = code_only(read(SRC + "search/SearchAction.java"))
    block = action[action.index("if (Output.DOWNLOAD.equals(output)) {"):][:700]
    assert "DownloadLogin.forSearch(request)" in block, "the download of a search is open to visitors"
    assert "loginForFeature" not in action
    assert "DownloadLogin.cap(" in action, "the download's cap is not the one of this login"
    link = read("web/search/compareImagesLink.jsp")
    assert "DownloadLogin.cap(" in link, "the titles do not give the cap of this login"
    assert "DownloadLogin.SEARCH_TITLE" in link, "the Download does not tell a visitor that a login is needed"


def test_the_old_follow_up_pages_keep_their_login_and_nothing_links_to_them():
    for rel in STILL_GUARDED:
        assert "Check.loginForFeature(request)" in code_only(read(SRC + rel)), rel + " lost its login"
    # the only pages that name the prepare actions are the page of a search nothing creates (bayArea) and comments
    for base, _dirs, files in os.walk(os.path.join(ROOT, "web")):
        for name in files:
            if not name.endswith((".jsp", ".js", ".html")):
                continue
            rel = os.path.relpath(os.path.join(base, name), ROOT)
            text = read(rel)
            text = re.sub(r"<%--.*?--%>", " ", text, flags=re.S)
            text = re.sub(r"<!--.*?-->", " ", text, flags=re.S)
            if "bayAreaSearchResults" in rel:
                continue
            assert not re.search(r"""(href|action)\s*=\s*["'][^"']*prepare(Map|Compare)Results\.do""", text), rel + " links a prepare action"


def test_the_login_message_names_only_what_still_needs_a_login():
    check = read(SRC + "util/Check.java")
    message = check[check.index("FEATURE_LOGIN_MESSAGE ="):check.index(";", check.index("FEATURE_LOGIN_MESSAGE ="))]
    assert "the tools for selected rows of a list" in message
    for gone in ("field guide", "overview", "maps by species", "download"):
        assert gone not in message.lower(), "the log-in page still names " + gone
    assert re.search(r'"([^"]+)"', message).group(1) in read("tests/e2e/test_login_needed.py"), "the live test knows another message"


def test_the_live_tests_open_the_tools_as_a_visitor():
    e2e = read("tests/e2e/test_login_needed.py")
    for name in ("test_a_visitor_opens_a_taxon_field_guide", "test_a_visitor_opens_a_place_field_guide",
                 "test_a_visitor_opens_the_overview_of_all_species", "test_a_visitor_opens_the_maps_by_species",
                 "test_a_visitor_gets_no_download_of_a_search"):
        assert "def " + name + "(" in e2e, name
    urls = e2e[e2e.index("FEATURE_URLS = ["):e2e.index("]", e2e.index("FEATURE_URLS = ["))]
    for opened in ("fieldGuide.do", "fieldguide.do", "getComparison.do", "mapComparison.do", "mapcomparison.do"):
        assert opened not in urls, opened + " is still expected to ask for a login"
    assert "def test_search_download_needs_a_login" not in read("tests/e2e/test_download_guards.py")


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok  ", t.__name__)
    print("Login only where costly: %d tests passed." % len(tests))
