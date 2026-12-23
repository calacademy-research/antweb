"""Specimen page: a link back to the search it was opened from (visitor reviews, 21 and 22 Dec 2026).

A specimen opened from a search result (the Specimens view, View images, a map popup, Compare images) had no way back
except the browser's Back button. The specimen's Overview and Images pages now show "< Back to ..." when the visitor
came from a search result. The decision is a pure function of web/common/backToSearch.js (AntwebBackToSearch.decide:
the referrer, this site, the specimen's code and what the tab remembered), run here under Node; the page part
(common/backToSearch.jsp) is read. Nothing on the server changes and no result view is touched.

Run: python3 tests/unit/test_back_to_search.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
JS = os.path.join(ROOT, "web", "common", "backToSearch.js")
SITE = "https://www.antweb.org"
SEARCH = SITE + "/advancedSearch.do?searchMethod=advancedSearch&genus=camponotus&country=Madagascar"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def decide(*calls):
    """Each call: (referrer, code, stored or None) -> the function's answer."""
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    assert os.path.exists(JS), "web/common/backToSearch.js is missing"
    script = ("var b = require(process.argv[1]); var calls = JSON.parse(process.argv[2]);"
              "console.log(JSON.stringify(calls.map(function (c) { return b.decide(c[0], c[1], c[2], c[3]); })));")
    out = subprocess.run([node, "-e", script, JS, json.dumps([[c[0], SITE, c[1], c[2]] for c in calls])],
                         capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_from_a_search_result_the_link_goes_back_to_it_and_is_remembered():
    r, = decide((SEARCH, "casent0005960", None))
    assert r["show"] and r["href"] == SEARCH, r
    assert r["store"] == {"code": "casent0005960", "href": SEARCH, "label": r["label"]}, r
    assert r["label"].startswith("\u2039 Back to "), r


def test_the_link_names_the_view():
    views = [("&output=viewImages", "\u2039 Back to View images"),
             ("&output=compareImages", "\u2039 Back to Compare images"),
             ("&output=mapSpecimen", "\u2039 Back to the map"),
             ("&output=mapLocality", "\u2039 Back to the map"),
             ("&resultRank=species", "\u2039 Back to the species list"),
             ("&resultRank=species&output=list", "\u2039 Back to the species list"),
             ("&resultRank=genus", "\u2039 Back to the genus list"),
             ("&resultRank=specimen", "\u2039 Back to the specimens of the search"),
             ("&output=list", "\u2039 Back to the specimens of the search"),
             ("", "\u2039 Back to the specimens of the search"),
             ("&output=somethingNew", "\u2039 Back to the search results")]
    got = decide(*[(SEARCH + extra, "casent0005960", None) for extra, _ in views])
    for (extra, label), r in zip(views, got):
        assert r["show"] and r["label"] == label, (extra, r)
    r, = decide((SITE + "/advancedSearchResults.do", "casent0005960", None))
    assert r["show"] and r["label"] == "\u2039 Back to the search results", r


def test_it_survives_the_specimens_own_pages():
    stored = {"code": "casent0005960", "href": SEARCH + "&output=viewImages", "label": "\u2039 Back to View images"}
    own = ["/specimenImages.do?name=casent0005960", "/specimen.do?code=CASENT0005960", "/specimen.do?name=casent0005960",
           "/bigMap.do?specimen=casent0005960", "/bigPicture.do?name=casent0005960&shot=h&number=1"]
    for r in decide(*[(SITE + p, "casent0005960", stored) for p in own]):
        assert r["show"] and r["href"] == stored["href"] and r["label"] == stored["label"] and r["store"] == stored, r


def test_it_is_cleared_anywhere_else():
    stored = {"code": "casent0005960", "href": SEARCH, "label": "x"}
    elsewhere = [("", "casent0005960", stored),                                         # typed address, bookmark
                 (SITE + "/description.do?genus=camponotus&rank=genus", "casent0005960", stored),
                 (SITE + "/specimen.do?name=casent0000001", "casent0005960", stored),   # another specimen's page
                 (SITE + "/specimenImages.do?name=casent0005960", "casent0000001", stored),  # remembered for another specimen
                 ("https://www.google.com/search?q=advancedSearch.do", "casent0005960", stored),
                 ("https://evil.example/advancedSearch.do?genus=x", "casent0005960", None),  # not this site
                 (SITE + "/advancedSearch.do", "casent0005960", None),                  # a search without its criteria
                 (SITE + "/advSearch.do", "casent0005960", None),                       # the search form, not a result
                 (SITE + "/specimenImages.do?name=casent0005960", "casent0005960", None)]
    for call, r in zip(elsewhere, decide(*elsewhere)):
        assert not r["show"] and r["store"] is None and not r.get("href"), (call[0], r)


def test_a_remembered_address_that_is_not_a_search_of_this_site_is_never_used():
    for href in ["javascript:alert(1)", "https://evil.example/advancedSearch.do?genus=x", SITE + "/logout.do?x=1"]:
        stored = {"code": "casent0005960", "href": href, "label": "\u2039 Back to the search results"}
        r, = decide((SITE + "/specimenImages.do?name=casent0005960", "casent0005960", stored))
        assert not r["show"] and r["store"] is None, (href, r)


def test_the_script_guards_storage_and_writes_text_not_html():
    js = read("web/common/backToSearch.js")
    assert "sessionStorage" in js and js.count("try {") >= 2, "storage access is not wrapped in try/catch"
    assert "textContent" in js and "innerHTML" not in js
    assert "document.referrer" in js


def test_the_specimen_pages_include_the_line_above_the_title():
    part = read("web/common/backToSearch.jsp")
    assert 'id="back_to_search"' in part and 'id="back_to_search_link"' in part
    assert 'style="display:none' in part, "the line must be hidden until the script shows it"
    assert re.search(r'Asset\.url\(application, "/common/backToSearch\.js"\)', part), "the script needs its ?v= token"
    assert re.search(r"AntwebBackToSearch\.init\(", part)
    assert "Html.js(" in part, "the specimen code must be escaped for the script"
    for page in ("web/specimen-body.jsp", "web/specimenImages-body.jsp"):
        body = read(page)
        inc = body.find('<%@ include file="/common/backToSearch.jsp" %>')
        assert inc > 0, page + " does not include common/backToSearch.jsp"
        assert inc < body.find('<%@ include file="/common/taxonTitle.jsp" %>'), page + ": the line belongs above the title"


def test_the_link_reads_as_a_link_at_the_top_of_the_page():
    # review of #515, 23 Dec 2026: the link was very small (13 px, 6 px under it): 14 px, 8 px above and below.
    # Its colour is the page's own link colour (a reviewer on staging, 23 Dec 2026: it was #448ccb, the colour of
    # the old style sheet, beside the page's links in #556b83): no colour of its own, so the rule for links of
    # common/base.css applies, as to every other link of the page.
    part = read("web/common/backToSearch.jsp")
    line = re.search(r'<p id="back_to_search" style="([^"]*)">', part).group(1)
    link = re.search(r'<a id="back_to_search_link" style="([^"]*)">', part)
    assert "margin:8px 0;" in line and "font-size:14px;" in line, line
    assert "13px" not in part
    assert link and "font-size:14px;" in link.group(1), "the link has no size of its own"
    assert "color" not in link.group(1) and "448ccb" not in part, "the link has a colour of its own, not the page's link colour"
    assert re.search(r"(?m)^a\s*\{[^}]*color:\s*#556b83", read("web/common/base.css")), "#556b83 is no longer the pages' link colour"


def test_no_result_view_was_needed():
    # the views of the search are being changed elsewhere; this fix must not depend on them
    for page in ("web/search/compareImages-body.jsp", "web/search/advancedSearchResults-body.jsp"):
        assert "backToSearch" not in read(page), page


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
