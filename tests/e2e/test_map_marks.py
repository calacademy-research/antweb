"""Red-flagged specimens and possible outliers marked on the maps, for a visitor (Brian Fisher, 27 Dec 2026, D-718:
"the proposed curator map is what the public gets"). Read-only: the pages' own map script holds the marks."""
import html as _html
import re

import pytest

from public_pages import assert_ok, fetch

SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
          "&country=Madagascar&redFlagOption=%s&resultRank=specimen&output=%s")


def _marks(text):
    """{code: kind} of the page's marks."""
    out = {}
    for kinds, codes in re.findall(r"antwebMapMarks\('[^']*', \[[^\]]*\], \[[^\]]*\], new Array\(([^)]*)\), new Array\(.*?\), new Array\(([^)]*)\), new Array\(", text):
        out.update(zip(re.findall(r"'([^']*)'", codes), re.findall(r"'([^']*)'", kinds)))
    return out


def _flagged_with_a_place():
    text = fetch(SEARCH % ("only", "list") + "&sortBy=images&sortOrder=down").text
    codes = list(dict.fromkeys(re.findall(r"specimen\.do\?code=([\w-]+)", text)))
    for code in codes[:25]:
        page = fetch("/specimen.do?code=" + code).text
        if _marks(page).get(code.lower()) == "flagged":
            return code.lower(), page
    pytest.skip("no red-flagged specimen of Madagascar with coordinates on this server")


def test_a_red_flagged_specimen_is_marked_on_its_own_map_and_on_the_map_of_a_search_that_does_not_count_it():
    code, page = _flagged_with_a_place()
    genus = re.search(r"[?&;]genus=([a-z]+)", _html.unescape(page)).group(1)
    path = SEARCH % ("exclude", "mapSpecimen") + "&genus=" + genus + "&genusSearchType=equals"
    r = fetch(path)   # a visitor
    assert_ok(r, path)
    if "drawGoogleMap" not in r.text:
        pytest.skip("every specimen of the genus with coordinates is red-flagged")
    assert _marks(r.text).get(code) == "flagged", (code, genus, _marks(r.text))
    line = re.search(r'<p id="red_flags_not_shown"[^>]*>(.*?)</p>', r.text, re.S).group(1)
    assert "not counted; marked on the map where" in line and "<a " not in line, line
    # its own dots are the others: the code is in the marks only
    assert r.text.lower().count("'" + code + "'") == 1, "the red-flagged specimen is a counted dot too"


def test_a_taxon_map_and_a_stored_place_map_say_nothing_of_answers():
    for path in ("/bigMap.do?taxonName=amblyoponinaemystrium&project=allantwebants", "/country.do?name=Comoros"):
        r = fetch(path)
        assert_ok(r, path)
        assert set(_marks(r.text).values()) <= {"flagged", "outlier"}
