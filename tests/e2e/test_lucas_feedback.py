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
    assert "No specimens match this search." not in html, "a former province name finds nothing"
    assert re.search(r"Antsiranana is a former province of Madagascar.*Diana", html, re.S), "the page does not say which regions it searched"


def test_an_empty_map_search_says_nothing_matches():
    html = _get(SEARCH + "&output=mapSpecimen&genus=Pheidole&genusSearchType=equals&places=Nowhereland").text
    assert "No specimens match this search." in html, "an empty map search shows an empty map page with no message"


def test_results_have_one_compare_images_button():
    """One button for Compare images above the list. The old Compare Images of the second row of tools (select rows,
    Compare Selected) is gone with that row (Brian Fisher 2026-12-21: View images has replaced it)."""
    html = _get(SEARCH + "&output=list&searchType=equals&name=" + quote_plus("Pheidole ala")).text
    assert html.count('id="tb_compare_images"') == 1, "not exactly one Compare images button"
    assert "showTools('compare_tools')" not in html and "Compare Selected" not in html, "the old row of tools is back"


def test_compare_images_page_has_one_per_species_and_shot_labels():
    html = _get(COMPARE).text
    # the Show switch "One per species | All specimens" since 22 Dec 2026 (was the lone button #ci_one)
    assert 'id="ci_show_one"' in html and 'id="ci_one"' not in html, "no One per species choice"
    assert " of " in html and "ci_shot_of" in html, "no label for several shots of a view"


def test_a_search_without_results_says_what_was_searched_and_gives_hints():
    """2026-12-21: an empty result said only "Sorry, nothing matches your request." It says what was searched, links
    Edit search, and explains a collector written with initials; a date that is only a year is read as that year."""
    html = _get(SEARCH + "&output=list&genus=Mystrium&genusSearchType=equals&collectedBy=Z.Q.Nobodyatall&collectedBySearchType=equals").text
    # the count line of an empty result since 22 Dec 2026, with Edit search beside it
    assert "No specimens match this search." in html and html.count(">Edit search</a>") == 1
    assert 'id="results_tool_bar"' not in html, "a search without results has tools"
    assert 'id="search_summary_text"' in html and "Collected by is " in html, "the empty page does not say what was searched"
    assert 'id="edit_search"' in html and "/filters.do?" in html
    assert 'id="search_hints"' in html and "Collectors are stored by full name" in html and "Nobodyatall" in html
    # a year alone: the whole year with "on" (it matched nothing before), and the line says so
    year = _get(SEARCH + "&output=list&genus=Mystrium&genusSearchType=equals&country=Madagascar&dateCollected=2007&dateCollectedSearchType=equals").text
    assert "Date collected is in 2007" in year
    since = _get(SEARCH + "&output=list&genus=Mystrium&genusSearchType=equals&country=Madagascar&dateCollected=2007&dateCollectedSearchType=greaterThanOrEqual").text
    assert "Date collected is on or after 1 January 2007" in since and 'id="result_count"' in since and "No specimens match" not in since, "a year alone finds nothing with on or after"
