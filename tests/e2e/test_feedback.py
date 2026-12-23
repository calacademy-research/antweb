"""The Feedback button of the tool pages (Brian Fisher, 2026-12-19): it is on search results and View images, and
feedback.do refuses an answer without a verdict (a POST that stores nothing; staging only). The list is for admins
(tests/e2e/expectations.json).
"""
import re

from antweb import BASE_URL, TIMEOUT, new_session

VIEW = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
        "&output=viewImages&searchType=equals&name=Mystrium+rogeri")
LIST = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
        "&genusSearchType=equals&genus=Mystrium")


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def test_the_tool_pages_have_a_feedback_button():
    for page in (VIEW, LIST):
        html = _get(page).text
        assert 'id="fb_open"' in html, "no Feedback button on " + page
        assert re.search(r'<form id="fb_form" method="post" action="[^"]*/feedback\.do"', html)


def test_an_answer_without_a_verdict_is_refused():
    r = new_session().post(BASE_URL + "/feedback.do", data={"verdict": "maybe", "comment": "test", "page": "/x.do"},
                           timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    assert r.json().get("error"), r.text[:200]


# Taxon and specimen pages (Brian Fisher said yes, 23 Dec 2026): the same pill, once, in the heading row
# (web/common/pageFeedback.jsp). The page hands the form its taxon (rank and catalogue name) or its specimen code.
TAXON_PAGES = {
    "/description.do?genus=mystrium&species=rogeri&rank=species": ("species", "Mystrium rogeri"),
    "/browse.do?genus=mystrium&species=rogeri&rank=species": ("species", "Mystrium rogeri"),
    "/images.do?genus=mystrium&species=rogeri&rank=species": ("species", "Mystrium rogeri"),
    "/description.do?genus=mystrium&rank=genus": ("genus", "Mystrium"),
    "/description.do?subfamily=amblyoponinae&rank=subfamily": ("subfamily", "Amblyoponinae"),
}
SPECIMEN_PAGES = ("/specimen.do?name=casent0103190", "/specimenImages.do?name=casent0103190")


def test_taxon_pages_have_one_feedback_pill_that_knows_the_taxon():
    for page, (rank, name) in TAXON_PAGES.items():
        html = _get(page).text
        assert html.count('id="fb_open"') == 1, "%d Feedback buttons on %s" % (html.count('id="fb_open"'), page)
        box = re.search(r'<div id="page_feedback"([^>]*)>', html)
        assert box, "no pill in the heading row of " + page
        assert 'data-fb-rank="%s"' % rank in box.group(1) and 'data-fb-taxon="%s"' % name in box.group(1), box.group(0)
        assert "data-fb-code" not in box.group(1), box.group(0)


def test_specimen_pages_have_one_feedback_pill_that_knows_the_code():
    for page in SPECIMEN_PAGES:
        html = _get(page).text
        assert html.count('id="fb_open"') == 1, "%d Feedback buttons on %s" % (html.count('id="fb_open"'), page)
        box = re.search(r'<div id="page_feedback"([^>]*)>', html)
        assert box and 'data-fb-code="casent0103190"' in box.group(1), page
        assert "data-fb-taxon" not in box.group(1), box.group(0)
