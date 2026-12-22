"""The smart search box (search/smartBox.jsp, 2026-12-19): one box in the header and on the home page in place of
the Taxa and Places boxes. suggest.do answers names, places, specimen codes and "name in place" searches as JSON.
Anonymous and read-only.
"""
import re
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


# ---------- Enter in the box (reviewers 2026-12-21): the form goes to description.do?taxonName=<typed> ----------

def _typed(text, **kw):
    return new_session().get(BASE_URL + "/description.do", params={"taxonName": text}, timeout=max(TIMEOUT, 120), **kw)


def _title(r):
    m = re.search(r"<title>(.*?)</title>", r.text, re.S)
    return re.sub(r"\s+", " ", m.group(1)).strip() if m else ""


def test_part_of_a_name_lists_the_matches():
    """"campon" + Enter opened the genus Camponotus silently; now a page lists what matches, with the typed text."""
    r = _typed("campon")
    assert r.status_code == 200 and "taxonName=campon" in r.url, (r.status_code, r.url)
    assert _title(r) == "Search: campon - AntWeb", _title(r)
    m = re.search(r'<div class="wide_left aw-smart-results">(.*?)</div>', r.text, re.S)
    assert m, "no list of matches"
    assert "campon" in re.sub(r"<[^>]+>", "", m.group(1)), "the typed text is not shown"
    assert re.search(r'href="[^"]*description\.do\?taxonName=Camponotus"', m.group(1)), "Camponotus is not listed"
    assert "/filters.do" in m.group(1), "no link to the search page"
    assert re.search(r'<input[^>]*smart_box_input[^>]*value="campon"', r.text), "the search box lost the typed text"


def test_part_of_a_specimen_code_lists_the_specimens():
    """"CASENT000596" + Enter opened specimen CASENT0005960; now the codes that start with it are listed."""
    r = _typed("CASENT010319")
    assert r.status_code == 200 and "specimen.do" not in r.url, (r.status_code, r.url)
    m = re.search(r'<div class="wide_left aw-smart-results">(.*?)</div>', r.text, re.S)
    assert m and re.search(r'href="[^"]*specimen\.do\?code=casent0103190"', m.group(1)), "CASENT0103190 is not listed"


def test_exact_text_opens_its_page():
    """What was typed exactly (any case) opens at once: a place, a specimen code, a name."""
    for text, lands in (("madagascar", "place.do?placeName=Madagascar"), ("CASENT0103190", "specimen.do?code=casent0103190"),
                        ("camponotus", "description.do?")):
        r = _typed(text, allow_redirects=False)
        assert r.status_code in (301, 302, 303), (text, r.status_code)
        assert lands in r.headers.get("Location", ""), (text, r.headers.get("Location"))
        assert "taxonName=" + text not in r.headers.get("Location", ""), (text, r.headers.get("Location"))


def test_a_code_typed_with_a_space_finds_its_specimen():
    """Reviewers 2026-12-21: "CASENT 0005966", as printed on labels, answered "Specimen:casent 0005966 is not in the
    AntWeb database". The text without its spaces is the code: suggested, opened by Enter and by specimen.do."""
    codes = _suggest("CASENT 01031").get("code") or []
    assert codes and all(i["label"].startswith("CASENT01031") for i in codes), codes
    r = _typed("CASENT 0103190", allow_redirects=False)
    assert r.status_code in (301, 302, 303) and "specimen.do?code=casent0103190" in r.headers.get("Location", ""), \
        (r.status_code, r.headers.get("Location"))
    for path in ("/specimen.do?code=CASENT%200103190", "/specimenImages.do?code=casent%200103190"):
        page = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
        assert page.status_code == 200 and "code=casent0103190" in page.url, (path, page.status_code, page.url)
        assert _title(page).upper().endswith("CASENT0103190") or "CASENT0103190" in _title(page).upper(), _title(page)
