"""A specimen page says what kind of name the specimen has (26 Dec 2026, after the Mississippi Entomological Museum's
952 hybrids showed a red "Note: Not a Valid Taxon Name"): a hybrid counts for its genus, "(indet)" is identified to
genus only. The page of a hybrid also opens with the name as it is written, "invicta x richteri". Read-only."""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&output=list&resultRank=specimen&genus=solenopsis&genusSearchType=equals&species="


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _first_specimen(species):
    codes = re.findall(r'specimen\.do\?(?:code|name)=([A-Za-z0-9.\-]+)', _get(SEARCH + species))
    if not codes:
        pytest.skip("no Solenopsis " + species + " on this server")
    return _get("/specimen.do?code=" + codes[0])


@pytest.mark.parametrize("species, words", [
    ("indet", "Identified to genus only."),
    ("invicta+x+richteri", "Identified as a hybrid of two species. The specimen counts for the genus, not as a species."),
])
def test_a_specimen_page_says_what_kind_of_name_it_has(species, words):
    page = _first_specimen(species)
    assert page.count('id="name_note"') == 1 and words in page
    assert "Not a Valid Taxon Name" not in page


def test_a_hybrids_page_opens_with_the_name_as_written():
    if 'id="no_match' in _get(SEARCH + "invicta+x+richteri") or "No specimens match this search." in _get(SEARCH + "invicta+x+richteri"):
        pytest.skip("no hybrid on this server")
    page = _get("/description.do?rank=species&genus=solenopsis&species=invicta%20x%20richteri")
    assert "Specimens identified as hybrids." in page and "AntWeb has no taxon named" not in page
