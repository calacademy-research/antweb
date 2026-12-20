"""The smart search box (search/smartBox.jsp, 2026-12-19): one box in the header and on the home page in place of
the Taxa and Places boxes. suggest.do answers names, places, specimen codes and "name in place" searches as JSON.
Anonymous and read-only.
"""
from urllib.parse import unquote_plus

from antweb import BASE_URL, TIMEOUT, new_session


def _suggest(q):
    r = new_session().get(BASE_URL + "/suggest.do", params={"q": q}, timeout=max(TIMEOUT, 60))
    assert r.status_code == 200, (q, r.status_code)
    assert "json" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    data = r.json()
    return {g["kind"]: g["items"] for g in data.get("groups", [])}


def test_a_genus_name_is_suggested_with_its_taxon_page():
    groups = _suggest("Mystrium")
    names = groups.get("name") or []
    assert names, groups
    assert any("mystrium" in i["label"].lower() for i in names), names
    assert all("description.do?taxonName=" in i["url"] for i in names), names


def test_a_country_is_suggested_with_its_place_page():
    places = _suggest("Madagascar").get("place") or []
    assert any(i["label"].lower().startswith("madagascar") for i in places), places
    assert all("place.do?placeName=" in i["url"] for i in places), places


def test_a_name_in_a_place_becomes_a_search():
    combos = _suggest("Mystrium Madagascar").get("combo") or []
    assert combos, "no name-in-place search"
    url = unquote_plus(combos[0]["url"])
    assert "advancedSearch.do" in url and "places=" in url and "Madagascar" in url, url
    r = new_session().get(BASE_URL + "/" + combos[0]["url"], timeout=max(TIMEOUT, 120))
    assert r.status_code == 200 and "Mystrium" in r.text, r.status_code


def test_a_specimen_code_prefix_is_suggested():
    codes = _suggest("CASENT00").get("code") or []
    assert codes, "no specimen codes"
    assert all(i["label"].startswith("CASENT00") and "specimen.do?code=" in i["url"] for i in codes), codes


def test_short_or_empty_text_gives_no_suggestions():
    assert _suggest("") == {} or all(not v for v in _suggest("").values())


def test_the_header_and_home_page_have_the_smart_box():
    html = new_session().get(BASE_URL + "/", timeout=max(TIMEOUT, 60)).text
    # one search box per page (Brian Fisher 2026-12-19): the home page's larger box, no header box
    assert html.count('class="smart_box ') == 1 and "smart_box_home" in html and "smartBox.js" in html
    other = new_session().get(BASE_URL + "/about.do", timeout=max(TIMEOUT, 60)).text
    assert other.count('class="smart_box ') == 1 and "smart_box_header" in other
    assert 'id="placeName"' not in other, "the old Places box is still in the header"
