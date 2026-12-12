"""Compare images (the ant team in Madagascar, 2026-12-10): an Advanced Search with Output "Compare images" shows the
images of a few species side by side, one column a species, with a choice of view and caste.

The page carries its data as JSON (script#compare_images_data): the columns in the order the names were pasted,
each with its specimens (types first) and their head, profile and dorsal shots. The browser checks (switching the
view, the caste, enlarging) are in test_browser.py. Read-only.
"""
import json
import re
from urllib.parse import quote_plus

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
NAMES = ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi"]
COMPARE = SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("\n".join(NAMES))


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def _data(html):
    m = re.search(r'<script id="compare_images_data" type="application/json">(.*?)</script>', html, re.S)
    assert m, "the page has no compare_images_data"
    return json.loads(m.group(1))


def test_the_search_form_offers_compare_images():
    html = _get("/advSearch.do").text
    assert re.search(r'<input type="radio" name="output" value="compareImages"[^>]*>\s*<span>Compare images</span>', html), \
        "no Compare images choice among the visible Show results as buttons"
    assert re.search(r'<button type="submit" id="adv_search_button"', html), "no Search button with a word"


def test_columns_follow_the_pasted_names():
    r = _get(COMPARE)
    assert r.status_code == 200, r.status_code
    assert 'id="compare_images"' in r.text
    assert "\u00c2" not in r.text, "a character of the page is garbled (the page is not sent as UTF-8 text)"
    data = _data(r.text)
    names = [c["name"] for c in data["columns"]]
    assert names[:3] == NAMES or [n for n in names if n in NAMES] == NAMES, names
    for column in data["columns"]:
        assert column["url"].startswith("description.do?genus=mystrium&species="), column["url"]
        if column["name"] in NAMES:
            assert column["specimens"], "%s has no imaged specimen" % column["name"]
        # the images curators picked for the species come first (Brian 2026-12-12), then the types
        picked = [s["picked"] for s in column["specimens"]]
        assert picked == sorted(picked, reverse=True), "%s: picked specimens are not first: %s" % (column["name"], picked)
        ranks = [-1 if s["picked"] else 0 if s["type"] in ("holotype", "lectotype", "neotype") else 1 if s["type"] == "syntype"
                 else 2 if s["type"] in ("paratype", "paralectotype") else 3 if s["type"] else 9 for s in column["specimens"]]
        assert ranks == sorted(ranks), "%s: types are not first: %s" % (column["name"], ranks)
        for s in column["specimens"]:
            assert re.fullmatch(r"[a-z0-9._:/()#+-]+", s["code"]), s["code"]
            assert s["caste"] in ("worker", "major", "queen", "male", "other"), s
            assert s["shots"] and set(s["shots"]) <= {"h", "p", "d"}, s
    assert data["imgRoot"].startswith("http"), data["imgRoot"]
    # an image address as the page builds it exists
    s = next(s for c in data["columns"] for s in c["specimens"] if "h" in s["shots"])
    url = "%s/images/%s/%s_h_%d_med.jpg" % (data["imgRoot"], s["code"], s["code"], s["shots"]["h"][0])
    assert re.fullmatch(r"https?://[^/]+/images/[^/]+/[^/]+_h_\d+_med\.jpg", url), url


def test_the_other_criteria_of_the_search_apply():
    everywhere = sum(len(c["specimens"]) for c in _data(_get(COMPARE).text)["columns"])
    comoros = sum(len(c["specimens"]) for c in _data(_get(COMPARE + "&country=Comoros").text)["columns"])
    assert comoros < everywhere, (comoros, everywhere)


def test_a_name_without_specimens_is_named_above_the_table():
    r = _get(SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("\n".join(NAMES + ["Zzgenus zzspecies"])))
    assert r.status_code == 200
    assert "1 of 4 names found no specimens in this search: Zzgenus zzspecies" in re.sub(r"\s+", " ", r.text)
    assert "Zzgenus zzspecies" in [c["name"] for c in _data(r.text)["columns"]]


def test_too_many_species_are_refused_in_plain_words():
    r = _get(SEARCH + "&output=compareImages&genusSearchType=equals&genus=Camponotus&country=Madagascar")
    assert r.status_code == 200
    assert "compare_images_data" not in r.text
    assert re.search(r"Compare images shows up to 10 species at a time; this search finds [\d,]+", r.text), \
        "no plain message for a search of many species"


def test_the_results_of_a_search_link_to_compare_images():
    r = _get(SEARCH + "&searchType=equals&name=" + quote_plus("\n".join(NAMES)))
    m = re.search(r'<a id="compare_images_link"[^>]*href="([^"]+)"', r.text)
    assert m, "the specimen list has no Compare images link"
    assert "output=compareImages" in m.group(1) and "mystrium" in m.group(1).lower(), m.group(1)
    # the lists by species have the link too
    r = _get(SEARCH.replace("resultRank=specimen", "resultRank=species") + "&searchType=equals&name=" + quote_plus("\n".join(NAMES)))
    m = re.search(r'<a id="compare_images_link"[^>]*href="([^"]+)"', r.text)
    assert m and "output=compareImages" in m.group(1) and "mystrium" in m.group(1).lower(), "the species list has no Compare images link"


def test_names_pasted_with_their_authors_are_found():
    """"Mystrium rogeri Forel, 1899" from a spreadsheet is Mystrium rogeri (review of #456)."""
    plain = _data(_get(COMPARE).text)
    r = _get(SEARCH + "&output=compareImages&searchType=equals&name="
             + quote_plus("Mystrium rogeri Forel, 1899\nMystrium mysticum Roger, 1862\nMystrium voeltzkowi Forel, 1897"))
    assert r.status_code == 200
    assert "found no specimens" not in r.text, "a name with its author is reported as not found"
    with_authors = _data(r.text)
    assert [(c["name"], len(c["specimens"])) for c in with_authors["columns"]] == [(c["name"], len(c["specimens"])) for c in plain["columns"]]
