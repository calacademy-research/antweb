"""Search: the advanced search form and results (specimen list and by taxon), recent images, the header
Places box (road map step 2; docs/flows/search.md).

Anonymous and read-only (GET only). Paging, sorting, the 200-a-page list and the download guards are
tested by test_download_guards.py; the header Taxa box by test_taxon_pages.py and test_browser.py.
"""
import re

import pytest

from public_pages import assert_message, assert_ok, fetch, h1, links, params, title

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Comoros"
SHOWING = re.compile(r"Showing\s+([\d,]+)(?:&ndash;|–)([\d,]+)\s+of\s+([\d,]+)")
# the count line of a list by taxon: "12 genera · 1,204 specimens · 7 with images" (22 Dec 2026, ResultCounts.speciesList)
BY_TAXON = re.compile(r'<p id="result_count"[^>]*>\s*([\d,]+) (\w+)(?: \([^)]*\))? · ([\d,]+) specimens?', re.I)


def _num(s):
    return int(s.replace(",", ""))


def test_advanced_search_form():
    r = fetch("/advSearch.do")
    assert_ok(r)
    assert title(r) == "Advanced Search - AntWeb", title(r)
    assert 'action="' in r.text and "advancedSearch" in r.text, "no search form"
    for field in ('name="genus"', 'name="resultRank"', 'name="searchMethod"'):
        assert field in r.text, f"advSearch.do: no {field} field"


def test_project_parameter_filters_by_species_list():
    """The form sends no project (Brian Fisher, 2026-10-28: advanced search covers all ants). Until 2026-12-21 a
    project= in a link was ignored; since then it is the filter of a project page's "List all specimens" link: the
    specimens filed under a name on that species list (AdvancedSearch.projectCondition). The search description
    says "Species list is ...", never "Project is"."""
    plain = fetch(SEARCH + "&resultRank=specimen")
    listed = fetch(SEARCH + "&project=worldants&resultRank=specimen")
    for r in (plain, listed):
        assert_ok(r)
        assert "Specimens" in h1(r.text), h1(r.text)   # the view name (2026-12-21; was "Advanced Search Results")
        assert "Project is" not in r.text, "the search description names a project"
    assert "Species list is" in listed.text and "Species list is" not in plain.text, "the search does not name the species list"
    a, b = SHOWING.search(plain.text), SHOWING.search(listed.text)
    assert a and b, "no 'Showing' line"
    assert 0 < _num(b.group(3)) <= _num(a.group(3)), (a.group(0), b.group(0))
    form = fetch("/advSearch.do")
    assert 'name="project"' not in form.text, "the advanced search form still sends a project"


def test_search_by_genus_rank_lists_genera():
    """resultRank=genus: headed "Genus list", "N genera (from M specimens)", each genus linked."""
    r = fetch(SEARCH + "&resultRank=genus")
    assert_ok(r)
    # the tab names the view and the search (2026-12-21; was "Search Results by Taxon - AntWeb" for every search)
    assert title(r) == "Genus list: Country is Comoros - AntWeb", title(r)
    assert "Genus list" in h1(r.text), h1(r.text)
    m = BY_TAXON.search(r.text)
    assert m, "no 'N genera · M specimens' line"
    n, word, specimens = _num(m.group(1)), m.group(2), _num(m.group(3))
    assert word.lower() == ("genus" if n == 1 else "genera") and 0 < n <= specimens, m.group(0)   # "1 Genus" since 2026-12-21
    genera = {params(p).get("genus") or params(p).get("name") for p in links(r.text, "description")
              if params(p).get("rank") == "genus"}
    assert genera, "no genus links"


def test_genus_filter_narrows_the_specimen_list():
    """A genus found in the country's genus results, searched in the same country, gives fewer or as many
    specimens as the whole country, and every specimen shown is linked to its page."""
    by_genus = fetch(SEARCH + "&resultRank=genus")
    genera = [params(p).get("genus") or params(p).get("name") for p in links(by_genus.text, "description")
              if params(p).get("rank") == "genus"]
    if not genera:
        pytest.skip("no genus in the Comoros results")
    country = fetch(SEARCH + "&resultRank=specimen")
    one = fetch(SEARCH + f"&genusSearchType=equals&genus={genera[0]}&resultRank=specimen")
    for r in (country, one):
        assert_ok(r)
        assert "Specimens" in h1(r.text), h1(r.text)   # the view name (2026-12-21; was "Advanced Search Results")
    total_country = _num(SHOWING.search(country.text).group(3))
    m = SHOWING.search(one.text)
    assert m, f"no 'Showing' line for genus {genera[0]}"
    assert 0 < _num(m.group(3)) <= total_country, (m.group(0), total_country)
    assert links(one.text, "specimen"), "no specimen links"


def _search_then_reshow():
    from antweb import new_session
    s = new_session()
    first = fetch(SEARCH + "&resultRank=specimen", session=s)
    assert_ok(first)
    again = fetch("/advancedSearchResults.do", session=s)
    assert_ok(again)
    return first, again


def test_results_shown_again_from_the_session():
    """advancedSearchResults.do shows the specimens of the session's last search page again."""
    first, again = _search_then_reshow()
    assert "Specimens" in h1(again.text), h1(again.text)
    assert SHOWING.search(again.text), "no 'Showing' line"
    codes = lambda page: {(params(p).get("code") or params(p).get("name") or "").lower() for p in links(page, "specimen")}
    assert codes(first.text) and codes(again.text) == codes(first.text)


# More than one page of specimens (200 a page), so the session holds one page of a longer search.
BIG_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
              "&genusSearchType=equals&genus=pheidole&resultRank=specimen")


def test_results_shown_again_keep_the_total():
    """Finding F25 (fixed 2026-10-27): shown again, the page counted the 200 rows kept in the session ("Showing
    1-200 of 200", no Next). Now advancedSearchResults.do sends a paged search back to advancedSearch.do with its
    query and page, so the total, the range and Next are those of the search."""
    from antweb import new_session
    s = new_session()
    first = fetch(BIG_SEARCH + "&page=2", session=s)
    assert_ok(first)
    m1 = SHOWING.search(first.text)
    assert m1, "no 'Showing' line"
    if _num(m1.group(3)) <= 400:
        pytest.skip(f"the search has {m1.group(3)} specimens: not enough for a second page and a Next link")
    hop = fetch("/advancedSearchResults.do", session=s, allow_redirects=False)
    assert hop.status_code in (301, 302, 303), (hop.status_code, hop.text[:200])
    location = hop.headers.get("Location", "")
    assert "/advancedSearch.do?" in location and "page=2" in location and "genus=pheidole" in location, location
    again = fetch("/advancedSearchResults.do", session=s)
    assert_ok(again)
    m2 = SHOWING.search(again.text)
    assert m2 and m2.group(0) == m1.group(0), (m1.group(0), m2 and m2.group(0))
    assert "page=3" in again.text, "no link to the next page"


def test_search_without_a_method():
    """advancedSearch.do without searchMethod answers with a message and a link to the search form, not an error."""
    r = fetch("/advancedSearch.do?genus=camponotus")
    assert_message(r, "This address is not a complete search.")
    assert '/filters.do">Open Advanced search</a>' in r.text


def test_the_bare_search_addresses_open_a_page_to_search_from():
    """27 Dec 2026: both said "Invalid searchType: not found. Case#... Please report behavior to ..."."""
    assert "/filters.do" in fetch("/advancedSearch.do").url
    assert "searchMethod=recentImageSearch" in fetch("/recentSearchResults.do").url


def test_recent_images():
    r = fetch("/recentSearchResults.do?searchMethod=recentImageSearch&daysAgo=30")
    assert_ok(r)
    assert title(r) == "Recently Added Specimen Images - AntWeb", title(r)


def test_recent_images_needs_a_following_parameter():
    """Pinned: searchMethod=recentImageSearch must be followed by another parameter (SearchAction looks for
    the next '&')."""
    assert_message(fetch("/recentSearchResults.do?searchMethod=recentImageSearch"),
                   "RecentImageSearch was expecting ampersand parameter")


# ---------- the header Places box ----------

@pytest.mark.parametrize("typed, page", [
    ("madagascar", "/country.do?name=Madagascar"),
    # Analamanga, not Antananarivo: the former provinces are not valid since 2026-12-13 (Brian Fisher)
    ("Analamanga, Madagascar", "/adm1.do?name=Analamanga"),
])
def test_place_name_opens_the_place_page(typed, page):
    """place.do?placeName= redirects to the place's page (lower case is capitalised; 'Adm1, Country' finds an adm1)."""
    r = fetch(f"/place.do?placeName={typed}")
    assert_ok(r)
    assert r.history, "no redirect"
    assert page.split("?")[0] in r.url and params(page)["name"] == params(r.url)["name"], r.url


@pytest.mark.parametrize("path, expected", [
    ("/place.do?placeName=Atlantis", "Place not found:Atlantis"),
    ("/place.do", "Must enter a place name for the search."),
])
def test_place_not_found(path, expected):
    assert_message(fetch(path), expected, path)


def test_place_autocomplete():
    from antweb import BASE_URL, new_session
    r = new_session().get(BASE_URL + "/search/autoCompletePlaceKeys.jsp?q=madag", timeout=60)
    assert r.status_code == 200, r.status_code
    assert "Madagascar" in r.text, r.text[:300]


@pytest.mark.parametrize("more, view", [
    ("&resultRank=specimen&output=list", "Specimen list"),
    ("&resultRank=species&output=list", "Species list"),
    ("&output=viewImages", "View images"),
    ("&output=compareImages", "Compare images"),
    ("&genus=Zzznogenus&genusSearchType=equals&resultRank=species&output=list", "Species list"),   # nothing found
])
def test_result_view_tab_title_names_the_view_and_the_search(more, view):
    """Brian Fisher, 2026-12-21: two tabs with two searches read the same. Every result view is titled
    "<View name>: <what was searched> - AntWeb", the search as the line under the heading says it."""
    r = fetch(SEARCH + more)
    assert_ok(r)
    t = title(r)
    assert t.startswith(view + ": ") and t.endswith(" - AntWeb"), t
    assert "Country is Comoros" in t, t
    assert "<" not in t and len(t) <= len(view) + 2 + 83 + len(" - AntWeb"), t
    other = title(fetch(SEARCH.replace("Comoros", "Mayotte") + more))
    assert other != t and "Country is Mayotte" in other, other
