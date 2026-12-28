"""An advanced search for an old name that finds nothing says what the name is today (Brian Fisher, 26 Dec 2026, D-706).

Ochetellus itoi abbotti is a synonym of Ochetellus glaber: the page says so, links the same search for Ochetellus glaber,
which finds specimens, and the old name in AntCat; with the name in one box or in Genus, Species and Subspecies.
Anonymous and read-only.
"""
import html as htmllib
import re

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&output=list&resultRank="


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


@pytest.mark.parametrize("rank", ["specimen", "species"])
@pytest.mark.parametrize("name", [
    "&name=Ochetellus+itoi+abbotti",
    "&genus=ochetellus&genusSearchType=equals&species=itoi&speciesSearchType=equals&subspecies=abbotti&subspeciesSearchType=equals",
])
def test_an_old_name_that_finds_nothing_leads_to_todays_name_and_to_antcat(name, rank):
    page = _get(SEARCH + rank + name)
    note = re.search(r'<ul id="old_name_note".*?</ul>', page, flags=re.S)
    assert note, "no note about the old name"
    text = re.sub(r"\s+", " ", htmllib.unescape(re.sub(r"<[^>]+>", "", note.group(0))))
    assert "Ochetellus itoi abbotti is a synonym of Ochetellus glaber." in text, text
    assert re.search(r'href="https://www\.antcat\.org/catalog/\d+"', note.group(0)), note.group(0)
    link = htmllib.unescape(re.search(r'class="old_name_search"[^>]*href="([^"]+)"', note.group(0)).group(1))
    assert "species=glaber" in link and "itoi" not in link and "resultRank=" + rank in link, link
    found = _get(link[link.index("/advancedSearch.do"):])
    assert "No specimens match this search." not in found and "Ochetellus" in found, "the link finds nothing"


def test_a_current_name_that_finds_nothing_gets_no_such_note():
    page = _get(SEARCH + "specimen&genus=ochetellus&genusSearchType=equals&species=glaber&speciesSearchType=equals&country=Madagascar")
    assert 'id="old_name_note"' not in page


def test_a_type_search_by_a_later_combination_finds_the_types_of_the_name_as_first_described():
    """D-707: the syntype CASENT0909545 is a type of Iridomyrmex itoi; a visitor asks for Ochetellus itoi."""
    page = _get(SEARCH + "specimen&typeOf=Ochetellus+itoi")
    assert "casent0909545" in page.lower(), "the syntype of Iridomyrmex itoi is not found"
    assert "Type of Ochetellus itoi (described as Iridomyrmex itoi)" in htmllib.unescape(re.sub(r"<[^>]+>", "", page))
    assert "casent0909545" in _get(SEARCH + "specimen&typeOf=Iridomyrmex+itoi").lower()


def _types_none(page):
    m = re.search(r'<div id="types_note".*?</div>', page, flags=re.S)
    assert m, "no sentence about the types"
    return m.group(0), re.sub(r"\s+", " ", htmllib.unescape(re.sub(r"<[^>]+>", " ", m.group(0)))).strip()


def test_a_type_search_without_a_type_in_antweb_leads_to_antcat():
    """D-710: AntWeb has no type of the name."""
    page = _get(SEARCH + "specimen&typeOf=Ochetellus+itoi+abbotti")
    if 'id="types_none"' not in page:
        assert "abbotti" in page   # the types have been added since
        return
    block, text = _types_none(page)
    assert "AntWeb has no type specimens recorded for this name." in text and "No specimens match" not in page, text
    assert "Originally described as Iridomyrmex itoi abbotti ." in text, text
    assert re.search(r'href="https://www\.antcat\.org/catalog/\d+">View type material and depository information in AntCat</a>', block), block


@pytest.mark.parametrize("filters", ["&country=Madagascar", "&museumCode=UTIC", "&genus=mystrium&genusSearchType=equals"])
def test_a_type_search_whose_filters_leave_the_types_out_shows_them_all(filters):
    """D-710: CASENT0909545 is a syntype of Iridomyrmex itoi from Japan; another country, museum or genus hides it."""
    block, text = _types_none(_get(SEARCH + "specimen&typeOf=Iridomyrmex+itoi" + filters))
    assert re.search(r"No type specimens match your current filters\. Show (the type specimen|all \d+ type specimens)$", text), text
    link = htmllib.unescape(re.search(r'id="show_all_types"[^>]*href="([^"]+)"', block).group(1))
    assert "casent0909545" in _get(link[link.index("/advancedSearch.do"):]).lower(), link


def test_a_type_search_for_a_name_antweb_does_not_have_says_so():
    block, text = _types_none(_get(SEARCH + "specimen&typeOf=Mystrium+rogerixx&country=Peru"))
    assert text.startswith("AntWeb does not recognize this name. Check the spelling or edit your search"), text
    edit = htmllib.unescape(re.search(r'id="types_edit"[^>]*href="([^"]+)"', block).group(1))
    assert "/filters.do?" in edit and "typeOf=Mystrium" in edit and "country=Peru" in edit, edit
