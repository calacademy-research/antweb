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


# ---------- subspecies with their species, and the line of more names (a user, 2026-12-21) ----------

def _plain(names):
    """The names of a suggestion group that are current names: not the line of more names, not an old name ("X: now Y")."""
    return [i["label"] for i in names if not i.get("more") and ": now " not in i["label"]]


def test_a_genus_lists_species_and_subspecies_together_and_says_how_many_more():
    """"I don't like that sub-species names don't show when you type in the genus": the six names were the shortest.
    After the genus its species and subspecies come by the alphabet, and the last line says how many more there are."""
    names = _suggest("Camponotus").get("name") or []
    labels = _plain(names)
    assert labels and labels[0] == "Camponotus", labels
    rest = [n.lower().split() for n in labels[1:]]
    assert rest == sorted(rest), "not in the order of the alphabet: %s" % labels
    more = [i for i in names if i.get("more")]
    assert len(more) == 1 and names[-1] is more[0], names
    assert re.fullmatch(r"[\d,]+ more names: show all", more[0]["label"]), more[0]
    assert more[0]["url"] == "description.do?taxonName=Camponotus&matches=names", more[0]


def test_the_list_of_all_names_of_a_genus_has_its_subspecies_after_their_species():
    r = new_session().get(BASE_URL + "/description.do", params={"taxonName": "Camponotus", "matches": "names"},
                          timeout=max(TIMEOUT, 120), allow_redirects=False)
    assert r.status_code == 200, "matches=names did not list the names: %s" % r.status_code
    m = re.search(r'<ul class="aw-smart-list aw-smart-name">(.*?)</ul>', r.text, re.S)
    assert m, "no list of names"
    labels = [re.sub(r"<[^>]+>", "", a).strip() for a in re.findall(r"<li>\s*<a [^>]*>(.*?)</a>", m.group(1), re.S)]
    current = [n for n in labels if n.startswith("Camponotus")]
    assert len(current) > 500, "only %d names of Camponotus" % len(current)
    three = [k for k, n in enumerate(current) if len(n.split()) == 3]
    assert three, "no subspecies in the list of all names of Camponotus"
    for k in three[:200]:
        assert current[k - 1].split()[:2] == current[k].split()[:2], \
            "%s does not follow its species (%s)" % (current[k], current[k - 1])
    # the page of a typed part of a name (50 names) links to all of them
    part = _typed("Camponotus a")
    assert 'id="smart_all_names"' in part.text and "matches=names" in part.text, "no link to all names"


# ---------- old names (a user, 2026-12-21): Iridomyrmex humilis is an old name of Linepithema humile ----------

def test_an_old_name_is_suggested_with_its_current_valid_name():
    names = _suggest("Iridomyrmex humilis").get("name") or []
    old = [i for i in names if i["label"].startswith("Iridomyrmex humilis: now ")]
    assert old, "the old name is not suggested: %s" % names
    assert old[0]["label"] == "Iridomyrmex humilis: now Linepithema humile", old[0]
    assert old[0].get("name") == "Iridomyrmex humilis", old[0]
    assert re.fullmatch(r"description\.do\?taxonName=[a-z]+iridomyrmex\+humilis", old[0]["url"]), old[0]


def test_an_old_name_typed_in_any_case_opens_its_page_which_says_what_it_is():
    for text in ("Iridomyrmex humilis", "iridomyrmex humilis"):
        r = _typed(text)
        assert r.status_code == 200 and "description.do" in r.url and "iridomyrmex" in r.url.lower(), (text, r.status_code, r.url)
        assert "Not found" not in _title(r), (text, _title(r))
        m = re.search(r'<div id="name_note"[^>]*>(.*?)</div>', r.text, re.S)
        assert m, "%s: no note at the top of the page" % text
        note = re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", m.group(1)))
        assert re.search(r"Iridomyrmex humilis( is (a|an|the) [a-z ]+ of|: .+ The current valid name is|: [^.]*) Linepithema humile( \(?[^.]*\d{4}\)?)?[. ]", note), note
        assert re.search(r'href="[^"]*description\.do\?taxonName=[^"]*linepithema(%20|\+| )humile"', m.group(1)), m.group(1)
        assert re.search(r'<a id="name_note_antcat" href="https://www\.antcat\.org/catalog/\d+"', m.group(1)), "no link to the name in AntCat"


def test_a_name_antweb_does_not_have_links_to_antcat():
    r = _typed("Zzzus qqqus")
    assert r.status_code == 200 and _title(r) == "Not found - AntWeb", (r.status_code, _title(r))
    assert "AntWeb has no taxon named Zzzus qqqus." in r.text and "Nothing in AntWeb matches" not in r.text
    assert 'id="not_found_antcat" href="https://www.antcat.org/catalog/search?qq=Zzzus+qqqus"' in r.text
    r = new_session().get(BASE_URL + "/description.do", params={"genus": "zzzus", "species": "qqqus", "rank": "species"},
                          timeout=max(TIMEOUT, 120))
    assert r.status_code == 200 and "AntWeb has no taxon named Zzzus qqqus." in r.text, r.status_code
    # one sentence (2026-12-22: the page said it twice, in two wordings)
    assert r.text.count("AntWeb has no taxon named") == 1 and "Nothing in AntWeb matches" not in r.text and "Taxon not found" not in r.text
    assert 'id="not_found_antcat"' in r.text


def test_a_search_for_an_old_name_that_finds_nothing_says_which_name_to_search():
    r = new_session().get(BASE_URL + "/advancedSearch.do", timeout=max(TIMEOUT, 120), params={
        "searchMethod": "advancedSearch", "advanced": "true", "searchType": "equals", "name": "Iridomyrmex humilis",
        "resultRank": "specimen"})
    assert r.status_code == 200, r.status_code
    if 'id="search_nothing"' in r.text:     # specimens kept under the old name would be listed instead
        # the note links that search and the old name in AntCat (D-706)
        text = re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", r.text))
        assert "Specimens are filed under the current valid name: search Linepithema humile." in text, "no hint for the old name"


# ---------- bioregions (Brian Fisher, 2026-12-21): "Malagasy" did nothing in the box ----------

def test_a_bioregion_is_suggested_with_the_places_and_opens_its_page():
    places = _suggest("Malagasy").get("place") or []
    bio = [i for i in places if i["label"] == "Malagasy (bioregion)"]
    assert bio, "the bioregion is not suggested: %s" % places
    assert bio[0]["url"] == "bioregion.do?name=Malagasy" and bio[0].get("name") == "Malagasy", bio[0]
    r = _typed("malagasy", allow_redirects=False)
    assert r.status_code in (301, 302, 303) and "bioregion.do?name=Malagasy" in r.headers.get("Location", ""), \
        (r.status_code, r.headers.get("Location"))
    page = new_session().get(BASE_URL + "/bioregion.do", params={"name": "Malagasy"}, timeout=max(TIMEOUT, 120))
    assert page.status_code == 200 and "Malagasy" in _title(page), (page.status_code, _title(page))
    listed = _typed("malag")
    assert re.search(r'href="[^"]*bioregion\.do\?name=Malagasy"[^>]*>Malagasy \(bioregion\)<', listed.text), "not on the page of matches"


def test_a_name_in_a_bioregion_becomes_a_search():
    combos = _suggest("Mystrium Malagasy").get("combo") or []
    bio = [c for c in combos if c["label"] == "Mystrium in Malagasy (bioregion)"]
    assert bio, combos
    url = unquote_plus(bio[0]["url"])
    assert "advancedSearch.do" in url and url.endswith("&bioregion=Malagasy"), url
    r = new_session().get(BASE_URL + "/" + bio[0]["url"], timeout=max(TIMEOUT, 120))
    assert r.status_code == 200 and "Mystrium" in r.text and 'id="search_nothing"' not in r.text, r.status_code


# ---------- a place and then a name (Brian Fisher, 2026-12-23): "Tapinoma Malagasy" worked, "Malagasy Tapinoma" did not ----------

def _searches_listed(text):
    """The searches (label, address) on the page that Enter opens for a text typed in the box; None when the text has
    exactly one match, which Enter opens itself (D-608, 24 Dec 2026)."""
    r = _typed(text)
    if _title(r).startswith("Specimen list: "):
        return None
    assert r.status_code == 200 and _title(r) == "Search: %s - AntWeb" % text, (text, r.status_code, _title(r))
    m = re.search(r'<div class="wide_left aw-smart-results">(.*?)</div>', r.text, re.S)
    assert m, "no list of matches for " + text
    return [(re.sub(r"<[^>]+>", "", label).strip(), href.replace("&amp;", "&"))
            for href, label in re.findall(r'<a[^>]*href="([^"]*advancedSearch\.do[^"]*)"[^>]*>(.*?)</a>', m.group(1), re.S)]


def test_a_place_and_then_a_name_is_the_same_search_as_the_name_and_then_the_place():
    for name_first, place_first, label in (("Tapinoma Malagasy", "Malagasy Tapinoma", "Tapinoma in Malagasy (bioregion)"),
                                           ("Mystrium Madagascar", "Madagascar Mystrium", "Mystrium in Madagascar")):
        old = _suggest(name_first).get("combo") or []
        new = _suggest(place_first).get("combo") or []
        assert label in [c["label"] for c in old], (name_first, old)
        assert new == old, (place_first, new, old)
        # Enter: the same page of matches with the same search, not the not-found page
        listed_old, listed_new = _searches_listed(name_first), _searches_listed(place_first)
        if listed_new is None or listed_old is None:   # the one match, opened itself, whichever word comes first
            assert listed_new == listed_old and len(new) == 1, (place_first, listed_new, listed_old, new)
            assert _typed(place_first).url == _typed(name_first).url
            continue
        assert listed_new and listed_new == listed_old, (place_first, listed_new, listed_old)
        assert label in [l for l, _ in listed_new], listed_new
    r = new_session().get(BASE_URL + "/" + (_suggest("Malagasy Tapinoma").get("combo") or [{"url": "none"}])[0]["url"], timeout=max(TIMEOUT, 120))
    assert r.status_code == 200 and "Tapinoma" in r.text and 'id="search_nothing"' not in r.text, r.status_code
