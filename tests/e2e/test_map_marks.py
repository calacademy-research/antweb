"""Red-flagged specimens and possible outliers marked on the maps, for a visitor (Brian Fisher, 27 Dec 2026, D-718:
"the proposed curator map is what the public gets"). Read-only: the pages' own map script holds the marks."""
import html as _html
import re

import pytest

from public_pages import assert_ok, fetch

SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
          "&redFlagOption=%s&resultRank=specimen&output=%s")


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
    pytest.skip("no red-flagged specimen with coordinates on this server")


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


def test_a_specimen_without_coordinates_says_so_in_the_words_of_d753():
    """Brian Fisher, 30 Dec 2026 (D-753): one specimen without coordinates reads "No geographic coordinates recorded in
    AntWeb."; "map point" is only a point on a map, so no page says a specimen "has no map point". CASENT0172015 had no
    coordinates on 30 Dec 2026; if it gets some, the page shows its map and no line."""
    path = "/bigMap.do?specimen=casent0172015"
    r = fetch(path)
    assert_ok(r, path)
    page = r.text
    assert "has no map point" not in page
    line = re.search(r'<p id="no_map_point">([^<]*)</p>', page)
    drawn = re.search(r"drawGoogleMap\w*\(", page)   # the call that draws the map (staging 30 Dec: drawGoogleMapSpecimens("big", ...))
    assert line or drawn, "the map page of casent0172015 has neither a map nor the sentence (the empty page of #557)"
    if line:
        assert line.group(1) in ("No geographic coordinates recorded in AntWeb.",
                                 "This specimen has coordinates but is not shown on a map."), line.group(1)
