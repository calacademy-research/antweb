"""Login only where a tool is costly (Brian Fisher, 21 Dec 2026). Open to every visitor: the field guide of a search,
and since 2026-12-22 the field guides of a taxon or a place, the Overview of all species and the Maps by species of a
taxon (the first 200 for a visitor, with a line that says so; util.VisitorLimits). The download of a search was opened
with them and needs a login again since 23 Dec 2026 (test_downloads_need_login.py). Still for logged-in users (any
login): the old pages for ticked rows of a list
(compareResults.do, mapResults.do, fieldGuideResults.do and their prepare actions), which no page links to any more.
There anonymous visitors get the log-in page with an explanation; after logging in they return to the page they asked
for (a same-site relative path only)."""
import html
from urllib.parse import urlparse
import re

import pytest

from antweb import BASE_URL, TIMEOUT, classify, new_session

MESSAGE = "This page needs an AntWeb login: the tools for selected rows of a list."

FEATURE_URLS = [
    "/prepareMapResults.do?resultRank=specimen",
    "/prepareCompareResults.do?resultRank=specimen",
    "/mapResults.do",
    "/compareResults.do",
    "/fieldGuideResults.do",
]

SLOW = max(TIMEOUT, 120)

TARGET = re.compile(r'<input type="hidden" name="target" value="([^"]*)"')


@pytest.mark.parametrize("url", FEATURE_URLS)
def test_anonymous_gets_explained_login(url):
    r = new_session().get(BASE_URL + url, timeout=TIMEOUT, allow_redirects=True)
    assert classify(r).category == "login", f"{url}: {classify(r)}"
    assert MESSAGE in r.text, f"{url}: no explanation on the log-in page"
    assert 'value="Create Account"' in r.text


def test_field_guide_of_a_search_needs_no_login():
    """Brian Fisher, 21 Dec 2026: the field guide of a search is open to every visitor, as Compare images and Map of
    a search (at most 200 species)."""
    url = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
           "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=fieldGuide")
    r = new_session().get(BASE_URL + url, timeout=TIMEOUT, allow_redirects=True)
    assert classify(r).category != "login", f"{url}: {classify(r)}"
    assert '<h1 id="view_heading">Field guide</h1>' in r.text and 'id="results_tool_bar"' in r.text


def _visitor(url):
    """The page a visitor without a login gets: never the log-in page, never a message page."""
    r = new_session().get(BASE_URL + url, timeout=SLOW, allow_redirects=True)
    assert r.status_code == 200, f"{url}: HTTP {r.status_code}"
    assert classify(r).category == "ok", f"{url}: {classify(r)}"
    assert "This page needs an AntWeb login" not in r.text and 'name="userName"' not in r.text, f"{url}: the log-in page"
    return r


@pytest.mark.parametrize("url", [
    "/fieldGuide.do?genus=mystrium&rank=genus&countryName=Madagascar",
    "/fieldguide.do?genus=mystrium&rank=genus&countryName=Madagascar",
])
def test_a_visitor_opens_a_taxon_field_guide(url):
    r = _visitor(url)
    assert re.search(r"<title>\s*Field Guide \w[^<]*- AntWeb\s*</title>", r.text), f"{url}: not the field guide"
    assert "mystrium" in r.text.lower()
    assert 'id="visitor_limit_note"' not in r.text, "a small genus is told it was cut"


def test_a_visitor_opens_a_place_field_guide():
    url = "/fieldGuide.do?countryName=Comoros&rank=genus"
    r = _visitor(url)
    assert "Field Guide of Genera in Comoros" in r.text, f"{url}: not the field guide of the place"
    assert 'id="visitor_limit_note"' not in r.text, "the genera of Comoros are told they were cut"


def test_a_visitor_opens_the_overview_of_all_species():
    """The old address of "Overview of all species" (getComparison.do) opens the Images tab of the genus, without a
    login (D-739, Brian Fisher, 29 Dec 2026)."""
    url = "/getComparison.do?genus=mystrium&rank=genus&project=allantwebants"
    r = _visitor(url)
    assert "/images.do?" in r.url, f"{url}: went to {r.url}"
    assert ('id="status_toggle"' in r.text or 'id="fourth_image"' in r.text) and 'name="userName"' not in r.text, f"{url}: not the Images tab"


def test_a_shot_on_the_images_tab_is_not_a_blank_page():
    """images.do?shot=h was an empty page: only the old one-view page takes shot= (29 Dec 2026)."""
    url = "/images.do?genus=mystrium&rank=genus&shot=h"
    r = _visitor(url)
    assert 'id="status_toggle"' in r.text or 'id="fourth_image"' in r.text, f"{url}: not the Images tab"


@pytest.mark.parametrize("url", [
    "/mapComparison.do?genus=mystrium&rank=genus&countryName=Madagascar",
    "/mapcomparison.do?genus=mystrium&rank=genus&countryName=Madagascar",
])
def test_a_visitor_opens_the_maps_by_species(url):
    r = new_session().get(BASE_URL + url, timeout=SLOW, allow_redirects=True)
    if "Simultaneous map comparison limit exceeded" in r.text:
        pytest.skip("two map comparisons at a time for visitors")
    assert classify(r).category == "ok", f"{url}: {classify(r)}"
    assert "<h2>Maps by " in r.text and 'name="userName"' not in r.text, f"{url}: not the maps page"


def test_a_visitor_gets_no_download_of_a_search():
    """The Download of a search's result views needs a login again (Brian Fisher, 23 Dec 2026): the log-in page with
    its own sentence, no file. The rest: test_downloads_need_login.py."""
    url = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
           "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=download")
    r = new_session().get(BASE_URL + url, timeout=SLOW, allow_redirects=True)
    if "why=download" not in r.url:
        pytest.skip("downloads need a login: not deployed on this server")
    assert classify(r).category == "login", f"{url}: {classify(r)}"
    assert "attachment" not in r.headers.get("Content-Disposition", "") and "SpecimenCode\t" not in r.text
    assert "Please log in to download specimen records." in r.text and MESSAGE not in r.text


def test_login_page_has_no_change_view_menu():
    """The log-in page shown in place of a page that needs a login has no Change View menu (2026-10-27: it was built
    from the page asked for and linked that page without its taxon)."""
    for url in ("/prepareCompareResults.do?resultRank=specimen", "/prepareMapResults.do?resultRank=specimen"):
        r = new_session().get(BASE_URL + url, timeout=TIMEOUT, allow_redirects=True)
        assert classify(r).category == "login", f"{url}: {classify(r)}"
        assert 'id="change_view"' not in r.text, f"{url}: Change View menu on the log-in page"


def test_return_target_is_the_requested_page():
    url = "/prepareMapResults.do?resultRank=specimen"
    r = new_session().get(BASE_URL + url, timeout=TIMEOUT, allow_redirects=True)
    m = TARGET.search(r.text)
    assert m, "no return target in the log-in form"
    target = html.unescape(m.group(1))
    assert target.startswith("/prepareMapResults.do?") and "resultRank=specimen" in target, target


def test_post_return_target_ignores_other_sites():
    """A POST from another site's page gets no return target from its Referer."""
    s = new_session()
    r = s.post(BASE_URL + "/mapResults.do", headers={"Referer": "https://evil.example/x"},
               timeout=TIMEOUT, allow_redirects=True)
    assert MESSAGE in r.text
    m = TARGET.search(r.text)
    if m:
        value = html.unescape(m.group(1))
        assert "evil.example" not in value, value
        assert value.startswith("/") or urlparse(value).hostname == urlparse(BASE_URL).hostname, value
