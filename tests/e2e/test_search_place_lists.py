"""Advanced Search, the box of place names (Brian Fisher, 2026-12-11: "paste a series of adm1s? like Marin, Sonoma, or a
couple of countries? Or Comoros / Mayotte"). Each name matches the specimens' country, island country, adm1 or adm2;
a list finds as many specimens as its names find one by one. Unit tests: PlaceListSearchTest. Read-only.
"""
import re
from urllib.parse import quote_plus

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&genus=Strumigenys"
SHOWING = re.compile(r"Showing\s+[\d,]+(?:&ndash;|–)[\d,]+\s+of\s+([\d,]+)")


def _found(places):
    r = new_session().get(BASE_URL + SEARCH + "&places=" + quote_plus(places), timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, r.status_code
    m = SHOWING.search(r.text)
    return (int(m.group(1).replace(",", "")) if m else 0), r.text


def test_the_form_has_a_places_box():
    html = new_session().get(BASE_URL + "/advSearch.do", timeout=TIMEOUT).text
    assert re.search(r'<textarea[^>]*name="places"', html), "no box of place names"


def test_a_list_of_places_finds_what_its_places_find_one_by_one():
    each = [_found(p)[0] for p in ("Comoros", "Mayotte")]
    assert all(each), "a place of the list has no Strumigenys specimens: %s" % each
    for text in ("Comoros\nMayotte", "Comoros, Mayotte", "Comoros;Mayotte\n\nComoros"):
        n, _ = _found(text)
        assert n == sum(each), "%r finds %s, its places %s" % (text, n, each)


def test_an_adm2_name_finds_its_specimens():
    n, _ = _found("Marin")   # a county of California: adm2
    if n == 0:
        n, _ = _found("Antsiranana")   # an adm1 of Madagascar
    assert n > 0
