"""bioregionCountryList.do: AntWeb's preferred country and adm1 spellings (Phil Ward, 2026-11-29), and its download.

Why: curators asked for one list of the names to write in their upload files. The page lists every valid country A to
Z with its ISO code and bioregion, its valid adm1s, and the other spellings an upload translates to each ("also
accepted"). The download is the same list as a tab-separated file, the one TaxonWorks gets. Read-only.
"""
import html

from antweb import BASE_URL, TIMEOUT, new_session

URL = BASE_URL + "/bioregionCountryList.do"


def test_the_page_lists_countries_with_their_adm1s_and_accepted_spellings():
    r = new_session().get(URL, timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    text = html.unescape(r.text)
    assert "<h1>Country and adm1 names</h1>" in text
    assert "could not be read" not in text
    # Madagascar: its ISO code and bioregion and a region. The six former provinces are not valid since 2026-12-13
    # (Brian Fisher), so they are no longer listed as adm1s; until then they showed as "a former province: not used".
    assert "<b>Madagascar</b> (MG), Malagasy" in text, "Madagascar line"
    assert "Analamanga" in text
    assert "Fianarantsoa (a former province" not in text
    # a country lists what the Country column may hold for it, not as adm1s (Michele Esposito, 2026-12-05)
    assert "in the Country column, also read as this country:" in text
    # the United Kingdom says its adm1s are the four nations and a county is the adm2 (Brian Fisher, 2026-12-05), once
    # the place table says so too: until then the counties are still listed as the adm1s and no note contradicts them
    note = "The adm1s of the United Kingdom are England, Scotland, Wales and Northern Ireland" in text
    counties_as_adm2 = "its adm2 names (the level below the adm1); written in the Adm1 column, each is stored as the adm2:" in text
    # the note is there only with the UK's own adm2 names; other countries have adm2 names too since 2026-12-06 (Belgium,
    # Fiji and six more took GADM level 1 as the adm1), so the label alone no longer says the UK was changed
    assert counties_as_adm2 or not note, (note, counties_as_adm2)
    assert "bioregionCountryList.do?action=geographyNames" in text


def test_the_download_is_the_tab_separated_list():
    r = new_session().get(URL + "?action=geographyNames", timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    assert "attachment" in r.headers.get("Content-disposition", "")
    lines = r.content.decode("utf-8").splitlines()
    assert lines[0] == "level\tcountry\tvalue\tiso_code\tlive\tvariants", lines[0]
    rows = [l.split("\t") for l in lines[1:]]
    assert all(len(x) == 6 for x in rows)
    countries = {x[2]: x for x in rows if x[0] == "country"}
    assert countries["Madagascar"][3] == "MG"
    assert len(countries) > 200 and sum(1 for x in rows if x[0] == "adm1") > 3000
    assert any(x[0] == "adm1" and x[1] == "Madagascar" and x[2] == "Analamanga" for x in rows)
