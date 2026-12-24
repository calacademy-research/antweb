"""The place page equals the search (Brian Fisher, 24 Dec 2026): "'(indet)' and uncurated morphospecies count as
specimens; red-flagged specimens and non-ants never do. The place page must equal the search for the same place ...
Correct everything on the page that uses the same count: Specimens, Imaged specimens and the specimens by subfamily."
"Add a test that the place page and the search give the same number." One rule for every kind of place
(PlaceSpecimens; junit: PlaceEqualsSearchDbTest).

Read-only, any server, no login. For a country, a state, a bioregion and a museum: the Specimens number of the page
against the number of specimens of the search the page itself links ("List all specimens collected in ..."), and
Imaged specimens against the imaged specimens of the same search. Until this change Comoros showed 3,047 specimens
where the search finds 3,206 (production, 24 Dec 2026: 147 specimens of morphospecies no curator listed, 12 "(indet)").

The numbers of a place page are stored by the daily update. After a deploy or a restart they are still those of the
last daily update, perhaps by an older rule: the Specimens row says data-counted="true" once a daily update has
counted the places since the server started (PlaceSpecimens.countedSinceStart), and this test waits for that. The
same check right after "Update statistics" on a place, which needs no daily update, is in test_place_recalc.py
(staging, administrator).
"""
import re
from html import unescape

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

PLACES = [
    ("country", "/country.do?name=Comoros"),
    ("adm1", "/adm1.do?name=Antananarivo&country=Madagascar"),
    ("bioregion", "/bioregion.do?name=Malagasy"),
    ("museum", "/museum.do?code=CASC"),
]

SPECIMENS_ROW = re.compile(r'<tr data-stat="specimens" data-n="(\d+)"([^>]*)>(.*?)</tr>', re.S)
IMAGED_ROW = re.compile(r'<tr data-stat="imaged" data-n="(\d+)"')
# the species view reads every specimen of the search: only for a place of at most this many
SPECIES_VIEW_LIMIT = 20000


def search_link(row_html):
    """The search the Specimens row links: every specimen of the place (PlaceTaxonNotes.allSpecimensUrl)."""
    m = re.search(r'href="([^"]*advancedSearch\.do\?[^"]*resultRank=specimen[^"]*)"', row_html)
    return unescape(m.group(1)) if m else None


def search_total(session, url):
    """The specimens a search finds: data-total of its count line (advancedSearchResults-body.jsp)."""
    r = session.get(url if url.startswith("http") else BASE_URL + url, timeout=max(TIMEOUT, 300))
    assert r.status_code == 200, f"{url}: HTTP {r.status_code}"
    if "No specimens match this search" in r.text:
        return 0
    m = re.search(r'id="result_count"[^>]*data-total="(\d+)"', r.text)
    assert m, f"{url}: the search page has no count line with data-total"
    return int(m.group(1))


def search_imaged(session, url):
    """(specimens, imaged specimens) of a search by its species view ("... · 3,206 specimens · 254 imaged specimens",
    ResultCounts.speciesLines), or None when the view stopped at its limit."""
    by_species = url.replace("resultRank=specimen", "resultRank=species")
    r = session.get(by_species if by_species.startswith("http") else BASE_URL + by_species, timeout=max(TIMEOUT, 600))
    assert r.status_code == 200, f"{by_species}: HTTP {r.status_code}"
    m = re.search(r'id="result_count"[^>]*>(.*?)</p>', r.text, re.S)
    assert m, f"{by_species}: the species view has no count line"
    line = re.sub(r"\s+", " ", unescape(re.sub(r"<[^>]+>", " ", m.group(1)))).replace("\xa0", " ")
    if "the search stopped at" in line:
        return None
    specimens = re.search(r"([\d,]+) specimens?\b", line)
    imaged = re.search(r"([\d,]+) imaged specimens?\b", line)
    assert specimens, f"{by_species}: no specimens in the count line {line!r}"
    return int(specimens.group(1).replace(",", "")), int(imaged.group(1).replace(",", "")) if imaged else 0


def check_page_equals_search(session, path, page, what=""):
    """Specimens and Imaged specimens of a place page (its HTML) = the search the page links. Used here after a daily
    update and by test_place_recalc.py right after Update statistics."""
    row = SPECIMENS_ROW.search(page)
    assert row, f"{path}{what}: no Specimens row in the statistics table"
    shown = int(row.group(1))
    link = search_link(row.group(3))
    assert link, f"{path}{what}: the Specimens row links no search for all specimens of the place"
    assert "family=formicidae" in link, f"{path}{what}: the search of the Specimens row is not ants only: {link}"
    assert "redFlagOption=exclude" in link, (f"{path}{what}: the search of the Specimens row does not leave out red-flagged "
                                             f"specimens as the search page does: {link}")
    found = search_total(session, link)
    assert shown == found, (f"{path}{what}: the page says Specimens {shown:,}, the search it links finds {found:,} "
                            f"({link}). The place page must equal the search for the same place (Brian Fisher, 24 Dec 2026).")
    imaged = IMAGED_ROW.search(page)
    if imaged and found <= SPECIES_VIEW_LIMIT:
        counted = search_imaged(session, link)
        if counted is not None:
            assert counted[0] == found, f"{link}: its species view counts {counted[0]:,} specimens, its specimen view {found:,}"
            assert int(imaged.group(1)) == counted[1], (
                f"{path}{what}: the page says Imaged specimens {int(imaged.group(1)):,}, the search it links finds "
                f"{counted[1]:,} imaged specimens ({link})")
    return shown


@pytest.mark.parametrize("kind, path", PLACES)
def test_place_page_equals_the_search(kind, path):
    s = new_session()
    r = s.get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, f"{path}: HTTP {r.status_code}"
    row = SPECIMENS_ROW.search(r.text)
    if not row:
        pytest.skip(f"{path}: no Specimens row on this server (the place has no statistics here)")
    if "data-counted=" not in row.group(2):
        pytest.skip("the rule 'the place page equals the search' (24 Dec 2026) is not deployed on this server yet")
    if 'data-counted="true"' not in row.group(2):
        pytest.skip("no daily update has counted the places since this server started: the stored numbers may still be "
                    "those of an older rule (run this test again after the next daily update: it must not skip then)")
    check_page_equals_search(s, path, r.text)


@pytest.mark.parametrize("kind, path", PLACES)
def test_specimens_by_subfamily_add_up_to_specimens(kind, path):
    """The Specimens column of "Species and specimens per subfamily" adds up to the page's Specimens: the specimens
    identified only to family have their own row (Brian Fisher, 24 Dec 2026; until then Malagasy was 389 short)."""
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, f"{path}: HTTP {r.status_code}"
    row = SPECIMENS_ROW.search(r.text)
    if not row or 'data-counted="true"' not in row.group(2):
        pytest.skip("not deployed, or no daily update has counted the places since this server started")
    numbers = [int(n.replace(",", "")) for n in re.findall(r'<span class="pc_num2">([\d,]+)</span>', r.text)]
    if not numbers:
        pytest.skip(f"{path}: no chart of specimens per subfamily on this page")
    assert sum(numbers) == int(row.group(1)), (
        f"{path}: the specimens per subfamily add up to {sum(numbers):,}, Specimens is {int(row.group(1)):,}")
