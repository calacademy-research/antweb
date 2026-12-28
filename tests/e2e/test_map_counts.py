"""The numbers over a map (Brian Fisher, 27 Dec 2026, D-719): the map of a genus and the map of its search say the same
numbers, and each number opens exactly the specimens, localities and collections it counts. Reads only."""
import re

import pytest

from public_pages import assert_ok, fetch

GENUS = "mystrium"
SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&familySearchType=equals&family=Formicidae&redFlagOption=exclude&genusSearchType=equals&genus=" + GENUS


def _get(path):
    r = fetch(path)
    assert_ok(r, path)
    return r.text


def _text(html):
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", html)).replace("&amp;", "&").strip()


def _summary(html):
    m = re.search(r'id="map_summary".*?</(?:p|h3)>', html, re.S)
    assert m, "no numbers over the map"
    return _text("<" + m.group(0))


def _numbers(summary):
    found = {}
    for key, words in (("specimens", r"specimens?\b(?! without)"), ("points", r"unique map points?"),
                       ("without", r"specimens? without coordinates"), ("localities", r"recorded localit(?:y|ies)")):
        m = re.search(r"([\d,]+) " + words, summary)
        found[key] = int(m.group(1).replace(",", "")) if m else 0
    return found


def _href(html, link_id):
    m = re.search(r'<a id="%s"[^>]*href="([^"]+)"' % link_id, html)
    assert m, "no link " + link_id
    return m.group(1).replace("&amp;", "&")


@pytest.fixture(scope="module")
def genus_map():
    return _get("/bigMap.do?taxonName=amblyoponinae" + GENUS + "&project=allantwebants")


def test_the_map_of_a_genus_and_of_its_search_say_the_same_numbers(genus_map):
    """Eburopone, 27 Dec 2026: 306 localities on one, 333 on the other, for the same 1,404 specimens."""
    genus, search = _numbers(_summary(genus_map)), _numbers(_summary(_get(SEARCH + "&output=mapSpecimen")))
    assert genus["specimens"] > 0 and genus["points"] > 0 and genus["localities"] > 0, _summary(genus_map)
    assert genus == search


def test_each_number_opens_what_it_counts(genus_map):
    numbers = _numbers(_summary(genus_map))
    localities = _text(re.search(r'id="place_rows_line".*?</p>', _get(_href(genus_map, "map_localities_link")), re.S).group(0))
    assert re.search(r"\b%s recorded localit" % format(numbers["localities"], ","), localities), (numbers, localities)
    assert re.search(r"\b%s specimens?" % format(numbers["specimens"], ","), localities), (numbers, localities)
    collections = _text(re.search(r'id="place_rows_line".*?</p>', _get(_href(genus_map, "map_collections_link")), re.S).group(0))
    assert re.search(r"[\d,]+ collections? \u00b7 %s specimens?" % format(numbers["specimens"], ","), collections), collections
    listed = _text(_get(_href(genus_map, "map_specimens_link")))
    assert re.search(r"\b%s specimens?\b" % format(numbers["specimens"], ","), listed), numbers
    if numbers["without"]:
        without = _get(_href(genus_map, "map_without"))
        assert "Only specimens without coordinates" in without
        assert re.search(r"\b%s specimens?\b" % format(numbers["without"], ","), _text(without)), numbers


def test_a_row_of_the_localities_opens_its_specimens(genus_map):
    page = _get(_href(genus_map, "map_localities_link"))
    m = re.search(r'<td class="pr_n"><a rel="nofollow" href="([^"]*localityCode=[^"]*)">([\d,]+)</a></td></tr>', page)
    assert m, "no locality with a link"
    assert re.search(r"\b%s specimens?\b" % m.group(2), _text(_get(m.group(1).replace("&amp;", "&")))), m.group(2)


def test_a_locality_without_a_code_opens_its_specimens():
    """Reviewers, 27 Dec 2026: a row without a code had no link. Now the same search with its locality name opens
    exactly its specimens; a name that other specimens of the search have too has no link (PlaceRows.criteria)."""
    page = _get(SEARCH.replace("genus=" + GENUS, "genus=eburopone") + "&resultRank=specimen&output=localities")
    linked = re.findall(r'<tr><td>no code</td>(?:(?!</tr>).)*?<a rel="nofollow" href="([^"]*localityName=[^"]*)">([\d,]+)</a></td></tr>', page, re.S)
    if not linked:
        pytest.skip("no locality without a code that has a name of its own among the specimens of Eburopone on this server")
    for href, n in linked[:3]:
        assert re.search(r"\b%s specimens?\b" % n, _text(_get(href.replace("&amp;", "&")))), (href, n)


def test_the_localities_and_the_collections_link_each_other(genus_map):
    """Reviewers, 27 Dec 2026: the way from one list to the other led over the map."""
    page = _get(_href(genus_map, "map_localities_link"))
    other = _get(_href(page, "place_rows_other"))
    assert _href(other, "place_rows_other").count("output=localities") == 1
    count = r"([\d,]+) specimens?"
    lines = [_text(re.search(r'id="place_rows_line".*?</p>', h, re.S).group(0)) for h in (page, other)]
    said = [re.search(count, line) for line in lines]
    assert all(said), lines
    assert said[0].group(1) == said[1].group(1), lines


def test_how_these_are_counted():
    page = _text(_get("/mapCounts.do"))
    for words in ("Unique map points", "Recorded localities", "Specimens without coordinates", "AntWeb never merges them"):
        assert words in page, words
