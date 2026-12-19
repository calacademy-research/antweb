"""Lucas Ralambo's test of Advanced Search and Compare images (2026-12-14, six Malagasy Pheidole): the points where a
user got stuck or was misled, one test each. Read-only."""
import json
import re
from urllib.parse import quote_plus

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
PHEIDOLE = ["Pheidole ala", "Pheidole avaratra", "Pheidole goavana", "Pheidole longipilosa", "Pheidole mavesatra",
            "Pheidole tenebrovulgaris"]
COMPARE = SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("\n".join(PHEIDOLE))


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def _data(html):
    m = re.search(r'<script id="compare_images_data" type="application/json">(.*?)</script>', html, re.S)
    assert m, "the page has no compare_images_data"
    return json.loads(m.group(1))


def test_a_former_province_searches_its_regions():
    """"Antsiranana, Mahajanga" with Pheidole found nothing: the specimens carry the regions (Diana, Sava ...)."""
    html = _get(SEARCH + "&output=list&genus=Pheidole&genusSearchType=equals&places=" + quote_plus("Antsiranana, Mahajanga")).text
    assert "nothing matches your request" not in html, "a former province name finds nothing"
    assert re.search(r"Antsiranana is a former province of Madagascar.*Diana", html, re.S), "the page does not say which regions it searched"


def test_an_empty_map_search_says_nothing_matches():
    html = _get(SEARCH + "&output=mapSpecimen&genus=Pheidole&genusSearchType=equals&places=Nowhereland").text
    assert "nothing matches your request" in html, "an empty map search shows an empty map page with no message"


def test_results_have_one_compare_images_button():
    """One button for the new Compare images above the list. The old Compare Images (select rows, Compare Selected)
    stays in the tool bar until View images has replaced it (Brian Fisher 2026-12-18: a tool with a different function
    stays until its replacement is live; tests/unit/test_search_old_compare.py)."""
    html = _get(SEARCH + "&output=list&searchType=equals&name=" + quote_plus("Pheidole ala")).text
    assert html.count('id="compare_images_link"') == 1, "not exactly one Compare images button"
    assert "showTools('compare_tools')" in html, "the old Compare Images is gone before its replacement is live"


def test_compare_images_page_has_one_per_species_and_shot_labels():
    html = _get(COMPARE).text
    assert 'id="ci_one"' in html, "no One per species button"
    assert " of " in html and "ci_shot_of" in html, "no label for several shots of a view"
