"""The taxon policy on the pages (Brian Fisher, 28 Dec 2026, D-732): "taxa", with species, subspecies and morphospecies apart;
image coverage worldwide and from here; the page How AntWeb counts at both addresses; the citation line. Anonymous and read-only."""
import html as _html
import re

import pytest

from test_map_counts import _get, _text

LIST = "/taxonomicPage.do?rank=species&countryName=Comoros"
KINDS = r"([\d,]+) tax(?:a|on) \((?:([\d,]+) species)?(?:, )?(?:([\d,]+) subspecies)?(?:, )?(?:([\d,]+) morphospecies)?\)"


def _n(value):
    return int((value or "0").replace(",", ""))


def _head(page):
    return _text(re.search(r'<h2 class="display_count"[^>]*>(.*?)</h2>', page, re.S).group(1))


@pytest.mark.parametrize("view", ["", "&statusSet=all"])
def test_the_kinds_of_a_list_add_up_to_its_rows(view):
    page = _get(LIST + view)
    m = re.match(KINDS, _head(page))
    assert m, _head(page)
    total, kinds = _n(m.group(1)), [_n(m.group(i)) for i in (2, 3, 4)]
    assert total == sum(kinds) and total > 0, m.group(0)
    about = _text(re.search(r'<details id="about-list".*?</details>', page, re.S).group(0))
    assert "Taxon counts include species, subspecies and eligible morphospecies." in about and "How AntWeb counts" in about
    if not view:
        assert page.count('class="specimen_layout') == total, m.group(0)


def test_valid_says_species_and_subspecies_apart():
    head = _head(_get(LIST + "&statusSet=valid"))
    m = re.match(r"([\d,]+) Valid species and subspecies(?:: ([\d,]+) species, ([\d,]+) subspecies)?", head)
    assert m, head
    if m.group(2):
        assert _n(m.group(1)) == _n(m.group(2)) + _n(m.group(3)), head


def test_the_place_page_says_the_same_kinds_as_its_list():
    page = _get("/country.do?name=Comoros")
    assert "Counts represent names" not in page and "How AntWeb counts" in page
    kinds = re.search(r'id="taxon-kinds" data-species="(\d+)" data-subspecies="(\d+)" data-morphospecies="(\d+)"', page)
    if not kinds:
        pytest.skip("the names of the list are not stored yet (the daily update writes them)")
    m = re.match(KINDS, _head(_get(LIST)))
    assert [int(x) for x in kinds.groups()] == [_n(m.group(i)) for i in (2, 3, 4)], (kinds.groups(), m.group(0))


def test_the_two_image_coverages_of_a_place():
    page = _text(_get("/country.do?name=Comoros"))
    if "Image coverage" not in page:
        pytest.skip("not counted yet on this server")
    world = re.search(r"Image coverage — worldwide\s*([\d,]+) of ([\d,]+) taxa", page)
    assert world and _n(world.group(1)) <= _n(world.group(2)), page[:300]
    here = re.search(r"Image coverage — specimens from Comoros\s*([\d,]+) of ([\d,]+) valid species and subspecies", page)
    if not here:
        pytest.skip("Imaging progress is not counted yet on this server")
    row = re.search(r'<tr data-key="[^"]*"><td><a href="[^"]*country\.do\?name=Comoros">.*?</tr>', _get("/imagingProgress.do"), re.S)
    assert row, "Comoros is not on Imaging progress"
    numbers = re.findall(r'data-v="(-?[\d.]+)"', row.group(0))
    assert _n(here.group(2)) == int(numbers[0]) and _n(here.group(1)) == int(numbers[4]), (here.group(0), numbers)


def test_the_page_that_explains_the_counts_has_two_addresses():
    new, old = _text(_get("/howAntWebCounts.do")), _text(_get("/mapCounts.do"))
    for page in (new, old):
        assert "How AntWeb counts" in page and "Version 1.0" in page and "Unique map points" in page


def test_the_citation_names_the_list():
    page = _get(LIST)
    cite = _html.unescape(re.search(r'<span class="cite_inventory">([^<]*)</span>', page).group(1))
    assert cite == "Comoros, species list (Curated)", cite


def test_an_adm1_is_named_with_its_country():
    page = _get("/adm1.do?name=Diana&country=Madagascar")
    assert "State/Province:" not in page
    assert re.search(r"<h1>Diana, <a href=\"[^\"]+\">Madagascar</a></h1>", page), re.findall(r"<h1>.*?</h1>", page, re.S)
