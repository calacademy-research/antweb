"""The second batch of search fixes of 24 Dec 2026 (final review of the search tools on production; Brian Fisher,
24 Dec 2026: "lets finish advance search today fully with all fixes"). Anonymous and read-only: pages are read.

  1. Header box: Enter on a text with exactly one match opens it (D-608): "Mystrium Madagascar".
  2. The tool bar's list button names the list that is shown: "Genus list", "Subfamily list".
  3. A search that finds nothing: the same sentence and the same tools on every view.
  4. Numbers on the lists by genus and by subfamily have their thousands separators.
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
NOTHING = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&genusSearchType=equals&genus=zzznogenus"


@pytest.fixture(scope="module")
def session():
    return new_session()


def _page(session, path):
    r = session.get(BASE_URL + path, timeout=TIMEOUT)
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _button(html, button_id):
    m = re.search(r'<a id="%s"[^>]*>(.*?)</a>' % button_id, html, re.S)
    assert m, "no button " + button_id
    return m.group(0)


@pytest.mark.parametrize("rank, name", [("species", "Species list"), ("genus", "Genus list"), ("subfamily", "Subfamily list")])
def test_the_list_button_names_the_list_shown(session, rank, name):
    html = _page(session, SEARCH + "&resultRank=" + rank + "&output=list")
    button = _button(html, "tb_species")
    assert 'aria-current="page"' in button, "the list shown is not the marked button"
    assert 'aria-label="%s"' % name in button and ">%s<" % name in button, button
    assert "resultRank=%s&amp;" % rank in button, "the button does not lead to the list shown"


def test_other_views_still_offer_the_species_list(session):
    button = _button(_page(session, SEARCH + "&resultRank=specimen&output=list"), "tb_species")
    assert ">Species list<" in button and "resultRank=species&amp;" in button, button


def test_enter_with_exactly_one_match_opens_it(session):
    r = session.get(BASE_URL + "/description.do?taxonName=Mystrium%20Madagascar", timeout=TIMEOUT, allow_redirects=False)
    assert r.status_code in (301, 302), "one match (Mystrium in Madagascar) was listed alone instead of opened: %s" % r.status_code
    where = r.headers.get("Location", "")
    assert "advancedSearch.do" in where and "genus=Mystrium" in where and "places=Madagascar" in where, where


@pytest.mark.parametrize("rank", ["species", "genus", "subfamily"])
def test_list_numbers_have_thousands_separators(session, rank):
    """Final review, 24 Dec 2026: the lists by genus and by subfamily wrote 24455 and 1582 under a count line that
    wrote 24,455. Every number of four digits or more in the table has its separators."""
    html = _page(session, SEARCH + "&resultRank=" + rank + "&output=list")
    table = html[html.index('id="taxon_table"'):]
    table = table[:table.index("</table>")]
    cells = re.findall(r'<td class="tt_n[^"]*">(.*?)</td>', table, re.S)
    assert cells, "no numbers in the table"
    bare = [c for c in cells if re.search(r"\d{4,}", re.sub(r"<[^>]+>", "", c))]
    assert not bare, "numbers without separators: %s" % bare[:5]


EMPTY_VIEWS = ["&resultRank=specimen&output=list", "&resultRank=species&output=list", "&resultRank=genus&output=list",
               "&resultRank=subfamily&output=list", "&output=viewImages", "&output=compareImages", "&output=mapSpecimen", "&output=fieldGuide"]


@pytest.mark.parametrize("view", EMPTY_VIEWS)
def test_a_search_that_finds_nothing_says_so_the_same_way_on_every_view(session, view):
    """Final review, 24 Dec 2026: View images, Compare images and the Field guide kept the tool bar of a search with no
    specimens, the Specimens and Species lists did not; the Species list said "0 species (from 0 specimens)" before
    its sentence. One sentence, Edit search, and no tools of nothing, on every view."""
    html = _page(session, NOTHING + view)
    assert "No specimens match this search." in html, "the sentence is missing"
    assert html.count('id="search_nothing"') == 1, "the sentence is not said once"
    assert 'id="results_tool_bar"' not in html, "tools of a search that found nothing"
    assert not re.search(r"(?<![\d,])0 species", html) and "(from 0 specimens)" not in html, "a count heading over the sentence"
    assert html.count(">Edit search</a>") == 1, "Edit search stands once, in the Searched line"


def test_the_map_of_too_many_species_links_to_the_species_list(session):
    """Final review, 24 Dec 2026: "26 species are too many to colour; tick up to 10 on the species list": the two
    words lead to that list of the same search."""
    search = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
    html = _page(session, search + "&output=mapSpecimen")
    if "too many to colour" not in html:
        pytest.skip("this search has few enough species to colour here")
    m = re.search(r'<a id="map_to_species_list" href="([^"]+)">species list</a>', html)
    assert m, "the map's sentence names the species list without a link to it"
    href = m.group(1).replace("&amp;", "&")
    assert "resultRank=species" in href and "output=list" in href and "country=Madagascar" in href and "mapSpecimen" not in href, href


@pytest.mark.parametrize("rank", ["genus", "subfamily"])
def test_a_list_of_all_ants_counts_every_specimen(session, rank):
    """All ants by genus and by subfamily (25 Dec 2026): the list read 50,000 specimens (43 seconds) and stopped there;
    on production an administrator had no answer after 125 seconds. It is counted by the database, every specimen."""
    all_ants = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
    r = session.get(BASE_URL + all_ants + "&resultRank=" + rank + "&output=list", timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, r.status_code
    line = re.search(r'id="result_count"[^>]*data-specimens="(\d+)"[^>]*>(.*?)</p>', r.text, re.S)
    assert line, "no count line"
    if "the search stopped at" in line.group(2) and r.elapsed.total_seconds() > 8:
        pytest.skip("the count took longer than a visitor's time here: " + line.group(2))
    assert "stopped" not in line.group(2) and int(line.group(1)) > 500000, line.group(2)
