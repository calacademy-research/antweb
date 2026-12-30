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


# Every public data page (Brian Fisher, 2026-12-29; PageTools): the button in the page controls, the line "See something
# amiss? Let us know." and Cite this page; one form a page, which knows the place.
PLACE_AND_NUMBER_PAGES = {
    "/country.do?name=Comoros": "Comoros",
    "/taxonomicPage.do?rank=species&countryName=Comoros": "Comoros, species list",
    "/bioregion.do?name=Malagasy": "Malagasy",
    "/countries.do": None,
    "/museums.do": None,
    "/statsPage.do": None,
    "/imagingProgress.do": None,
    "/groups.do": None,
    "/bigMap.do?countryName=Comoros": None,   # a map and a field guide of a place hold no form themselves
    "/fieldGuide.do?countryName=Comoros&rank=genus": None,
}


def test_place_and_number_pages_have_feedback_amiss_and_cite():
    for page, about in PLACE_AND_NUMBER_PAGES.items():
        html = _get(page).text
        for part, times in (('class="page_tool fb-open', 1), ('id="fb_form"', 1), ('class="amiss-report"', 1), ('id="cite"', 1)):
            assert html.count(part) == times, "%s: %d times %s" % (page, html.count(part), part)
        box = re.search(r'<div id="page_feedback" class="fb_no_pill"([^>]*)>', html)
        assert box, "no form under the body of " + page
        if about:
            assert 'data-fb-code="%s' % about in box.group(1), page + ": " + box.group(0)
        else:
            assert "data-fb-code" not in box.group(1), page + ": " + box.group(0)


def test_views_of_a_search_have_the_line_and_cite_once():
    for page in (VIEW, LIST):
        html = _get(page).text
        for part in ('id="fb_open"', 'id="fb_form"', 'class="amiss-report"', 'id="cite"'):
            assert html.count(part) == 1, "%s: %d times %s" % (page, html.count(part), part)
        assert ".fb-waits" not in html, page + ": the waiting button is shown beside the page's own"
