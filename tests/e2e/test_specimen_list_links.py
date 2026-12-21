"""The "List all specimens held by / collected in ..." link of museum, country, bioregion and project pages
(2026-12-21): it opens a specimen search that is filtered to the museum or place.

Before: museum.do?code=MCZC linked advancedSearch.do with museum=MCZC, Cambridge (the title), which the search does
not read, so the list held every specimen in AntWeb. Region, subregion and curated project pages had the same link
with parameters the search does not read: they no longer show it. The All AntWeb page named its list by the internal
key ("collected in allantwebants").

Anonymous and read-only. The rules without a server: tests/unit/test_specimen_list_links.py and
test/org/calacademy/antweb/PlaceTaxonNotesTest.java.
"""
import re
from html import unescape
from urllib.parse import parse_qs, urlsplit

import pytest

import numbers_sample as ns

LINK = re.compile(r'<a rel=["\']nofollow["\'] href=["\']([^"\']*advancedSearch\.do\?[^"\']*resultRank=specimen[^"\']*)["\'][^>]*>'
                  r"\s*(List all specimens [^<]+)</a>")
SHOWING = re.compile(r"Showing\s+([\d,]+)(?:&ndash;|–)([\d,]+)\s+of\s+([\d,]+)")


def _link(html):
    """(address, query parameters, text) of the page's List all specimens link, or None."""
    m = LINK.search(html)
    if not m:
        return None
    href = unescape(m.group(1))
    return href, parse_qs(urlsplit(href).query), unescape(m.group(2)).strip()


def _total(html):
    m = SHOWING.search(html)
    return ns.n(m.group(3)) if m else None


def _specimens(html):
    m = re.search(r'<tr data-stat="specimens" data-n="(\d+)"', html)
    return int(m.group(1)) if m else None


def test_museum_link_lists_only_the_museums_specimens():
    page = ns.get("/museum.do?code=MCZC")
    link = _link(page)
    assert link, "museum.do?code=MCZC: no List all specimens link"
    href, query, text = link
    assert text.startswith("List all specimens held by MCZC"), text
    assert query.get("museumCode") == ["MCZC"], href
    assert "museum" not in query, href
    held = _specimens(page)
    results = ns.get(href)
    total = _total(results)
    assert total, f"{href}: no 'Showing a-b of N'"
    assert "useum code" in ns.text_of(results), "the search does not say it is limited to a museum code"
    if held:
        # every record, under any name: not fewer than the page's Specimens, and far from all of AntWeb
        assert held <= total <= held * 3 + 1000, f"MCZC page: {held} specimens, the link lists {total}"


@pytest.mark.parametrize("path, key, value, words", [
    ("/country.do?name=Comoros", "country", "Comoros", "List all specimens collected in Comoros"),
    ("/bioregion.do?name=Afrotropical", "bioregion", "Afrotropical", "List all specimens collected in Afrotropical"),
])
def test_place_link_passes_a_field_the_search_reads(path, key, value, words):
    link = _link(ns.get(path))
    assert link, f"{path}: no List all specimens link"
    href, query, text = link
    assert text == words, text
    assert query.get(key) == [value], href
    assert not {"subregion", "region", "project", "museum"} & set(query), href


def test_adm1_link_passes_country_and_adm1():
    link = _link(ns.get("/adm1.do?name=Antananarivo&country=Madagascar"))
    if not link:
        pytest.skip("adm1.do?name=Antananarivo&country=Madagascar has no List all specimens link on this server")
    href, query, _text = link
    assert query.get("country") == ["Madagascar"] and query.get("adm1") == ["Antananarivo"], href


@pytest.mark.parametrize("path", ["/subregion.do?name=Eastern+Africa", "/region.do?name=Africa"])
def test_no_link_where_the_search_has_no_filter(path):
    """Advanced Search has no region or subregion filter: the link listed every specimen in AntWeb."""
    assert _link(ns.get(path)) is None, f"{path}: a List all specimens link the search cannot filter"


def test_all_antweb_page_does_not_print_its_internal_key():
    page = ns.get("/project.do?name=allantwebants")
    assert "List all specimens collected in allantwebants" not in ns.text_of(page)
    link = _link(page)
    if link:
        assert "allantwebants" not in link[2], link[2]
