"""The Feedback pill is on taxon pages and specimen pages, once (Brian Fisher said yes, 23 Dec 2026).

The pill and its dialog are web/common/feedbackButton.jsp, the one the result views of a search use. On the pages
of a taxon (description.do, browse.do, images.do, the taxon's bigMap.do) and of a specimen (specimen.do,
specimenImages.do, bigPicture.do, the specimen's bigMap.do) it sits at the right end of the heading row:
web/common/pageFeedback.jsp, a right float after the title and the tabs, so neither moves, and on a narrow screen
it wraps under them.

The page of an answer says what the person looked at: "/description.do (species: Mystrium rogeri, tab Images)",
"/specimen.do (CASENT0172015)" (Feedback.pageText; FeedbackTest). The page hands the form the rank and name of
its taxon, or its specimen code (Feedback.pageData); the address's query is never sent.
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WEB = os.path.join(ROOT, "web")

# layout -> how many times it names the pill's include (the map page has two branches, a specimen's and a taxon's)
LAYOUTS = {
    "taxonPage-body.jsp": 1,        # description.do: Overview
    "showBrowse-body.jsp": 1,       # browse.do: the list tab (Genera, Species, Specimens)
    "imagePage-body.jsp": 1,        # images.do: Images
    "dynamicMap-body.jsp": 2,       # bigMap.do: Map of a taxon, Map of a specimen
    "specimen-body.jsp": 1,         # specimen.do
    "specimenImages-body.jsp": 1,   # specimenImages.do
    "bigPicture-body.jsp": 1,       # bigPicture.do: one large image
}
PILL = '<%@ include file="/common/pageFeedback.jsp" %>'


def _read(rel):
    with open(os.path.join(WEB, *rel.split("/")), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def _code(rel):
    return re.sub(r"<%--.*?--%>", "", _read(rel), flags=re.S)


def _expanded(rel, seen=()):
    """The page with its static includes put in (comments left out)."""
    text = _code(rel)

    def put(m):
        inc = m.group(1).lstrip("/")
        if inc in seen or not os.path.exists(os.path.join(WEB, *inc.split("/"))):
            return ""
        return _expanded(inc, seen + (rel,))
    return re.sub(r'<%@\s*include\s+file="([^"]+)"\s*%>', put, text)


def test_the_pill_of_a_page_is_the_form_of_the_result_views_in_a_right_float():
    page = _code("common/pageFeedback.jsp")
    assert page.count('<%@ include file="/common/feedbackButton.jsp" %>') == 1, "not the one Feedback form"
    box = re.search(r'<div id="page_feedback"[^>]*style="([^"]*)"', page)
    assert box, "no #page_feedback box"
    assert re.search(r"float:\s*right", box.group(1)), box.group(1)
    assert "Feedback.pageData(" in page, "the page does not hand the form its taxon or specimen"
    assert "instanceof org.calacademy.antweb.Specimen" in page
    # nothing a person typed: no request parameter, no query string
    assert "getParameter" not in page and "getQueryString" not in page


def test_every_taxon_and_specimen_layout_has_the_pill_once():
    for layout, times in LAYOUTS.items():
        text = _code(layout)
        assert text.count(PILL) == times, "%s names the pill %d times, not %d" % (layout, text.count(PILL), times)
        assert "feedbackButton.jsp" not in text, layout + " includes the form itself"
    # one pill a page: with every include put in, the form's button is there once
    for layout in LAYOUTS:
        if layout == "dynamicMap-body.jsp":
            continue
        whole = _expanded(layout)
        assert whole.count('id="fb_open"') == 1, "%s: %d Feedback buttons" % (layout, whole.count('id="fb_open"'))
        assert whole.count('id="page_feedback"') == 1, layout
        assert 'id="search_summary"' not in whole, layout + " also has the Searched line of a search"


def test_the_map_page_has_one_pill_in_each_branch_and_none_beside_a_search():
    text = _code("dynamicMap-body.jsp")
    search = text.index("} else if (isSearch) {")
    specimen = text.index("} else if (isSpecimen) {")
    last = text.index("} else {", specimen)
    top = text.index('<%@ include file="/search/resultTop.jsp" %>')
    assert search < top < specimen, "the search branch is not where the test expects it"
    first, second = [m.start() for m in re.finditer(re.escape(PILL), text)]
    assert specimen < first < last < second, "the pills are not in the specimen and the taxon branch"
    assert PILL not in text[:specimen], "a pill beside the Searched line's own, or on the map of a locality"
    # the taxon's pill is for a taxon only, not for the map of a place or a museum
    taxon_branch = text.index("// Taxon!", last)
    assert taxon_branch < second, "the pill is outside the taxon's part of the last branch"


def test_the_pill_is_in_the_heading_row_after_the_title_and_the_tabs():
    for layout in LAYOUTS:
        text = _code(layout)
        for m in re.finditer(re.escape(PILL), text):
            before = text[:m.start()]
            title = max(before.rfind('<%@ include file="/common/taxonTitle.jsp" %>'),
                        before.rfind('<%@include file="/common/taxonTitle.jsp" %>'), before.rfind("</h1>"))
            assert title >= 0, layout + ": no title before the pill"
            tabs = max(before.rfind('<%@ include file="/common/taxonTabs.jsp" %>'), before.rfind("SpecimenShow.tabs("))
            assert tabs > title, layout + ": the pill is not after the tabs"
            # the same row: the row's clearing div comes after the pill, none between the title and the pill
            assert 'class="clear"' not in text[title:m.start()], layout + ": the row is cleared before the pill"
            after = text[m.end():]
            assert 'class="clear"' in after[:900], layout + ": the heading row is not cleared after the pill"
            # rightmost: before View in AntCat, the row's other right float
            antcat = after.find("viewInAntCat.jsp")
            assert antcat < 0 or 'viewInAntCat.jsp' not in text[title:m.start()], layout + ": View in AntCat comes first"


def test_the_form_sends_what_the_page_showed_and_never_the_query():
    form = _code("common/feedbackButton.jsp")
    for name in ("pageRank", "pageTaxon", "pageCode"):
        assert re.search(r'<input type="hidden" name="%s" id="fb_%s">' % (name, name), form), name
    assert "getElementById('page_feedback')" in form
    for attr in ("data-fb-rank", "data-fb-taxon", "data-fb-code"):
        assert "getAttribute('%s')" % attr in form, attr
    assert "location.search)" in form and form.count("location.search") == 1, "the query is used beyond output and resultRank"
    assert "location.href" not in form
    with open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "util", "FeedbackAction.java"), encoding="utf-8") as f:
        action = f.read()
    for name in ("pageRank", "pageTaxon", "pageCode"):
        assert 'request.getParameter("%s")' % name in action, name


def test_the_administrators_list_escapes_the_page():
    body = _code("util/feedback-body.jsp")
    assert 'Html.esc(r.get("page"))' in body


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok  ", name)
