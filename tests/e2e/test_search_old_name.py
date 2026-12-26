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
