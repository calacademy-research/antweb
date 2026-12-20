"""The All filters page (filters.do, 2026-12-19): every filter on one screen in four groups, the smart box on top,
a link to the classic form, and a search sent from it that finds specimens. Anonymous and read-only.
"""
from antweb import BASE_URL, TIMEOUT, new_session


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def test_the_page_shows_the_groups_and_the_place_lists():
    r = _get("/filters.do")
    assert r.status_code == 200, r.status_code
    html = r.text
    for group in ("Taxon", "Place", "Collecting", "Specimen"):
        assert "<legend>%s</legend>" % group in html, group
    assert "name='country'" in html and "name='bioregion'" in html, "the place lists are missing"
    assert 'class="smart_box ' in html and "/advSearch.do" in html


def test_a_search_from_the_page_finds_specimens():
    # what the page sends for genus Mystrium, country Madagascar, View images (empty fields are left out by the page)
    r = _get("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
             "&resultRank=specimen&genusSearchType=equals&genus=Mystrium&country=Madagascar&output=viewImages")
    assert r.status_code == 200 and "Mystrium" in r.text, r.status_code


def test_header_and_classic_form_link_the_new_page():
    html = _get("/advSearch.do").text
    assert 'id="adv_try_new"' in html and "/filters.do" in html
    assert 'advanced_search_link"><a href="' in html and '/filters.do">Advanced search</a>' in html
