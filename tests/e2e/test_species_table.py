"""The compact species table of the search results by taxon (2026-12-19, Brian Fisher: the species list of Comoros and
Mayotte was tall rows of names only). One row per species with specimens, imaged and types, a column per country for a
search of a few countries, a summary line, and ticks that the tool bar above uses.
Anonymous and read-only.
"""
import re

from antweb import BASE_URL, TIMEOUT, new_session

COMOROS = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
           "&places=Comoros%2C+Mayotte&resultRank=species&output=list")


def test_comoros_and_mayotte_species_table():
    r = new_session().get(BASE_URL + COMOROS, timeout=max(TIMEOUT, 180))
    assert r.status_code == 200, r.status_code
    html = r.text
    assert 'id="taxon_table"' in html, "no species table"
    head = html[html.index('id="taxon_table"'):html.index("</thead>")]
    for col in ("Species", "Specimens", "Imaged", "Types", "Comoros", "Mayotte"):
        assert ">%s</th>" % col in head, col
    # one count line (22 Dec 2026, ResultCounts.speciesList): "N species (A named, B morphospecies, C not identified)
    # · M specimens · I with images · T with type specimens"; a part with zero is left out. It was a heading "N
    # species (from M specimens)" and a second line (#tt_summary).
    line = re.search(r'<p id="result_count"[^>]*>([^<]*)</p>', html)
    assert line, "no count line"
    assert 'id="tt_summary"' not in html and '<h2 class="display_count">' not in html, "the old heading or its second line is back"
    head = re.match(r"\s*([\d,]+) species \(([^)]*)\) · [\d,]+ specimens", line.group(1))
    assert head, "the count line does not start with the species and their kinds: " + line.group(1)
    assert " 0 " not in " " + line.group(1), "a part that counts nothing is not left out: " + line.group(1)
    total = int(head.group(1).replace(",", ""))
    m = re.fullmatch(r"(?:([\d,]+) named)?(?:, )?(?:([\d,]+) morphospecies)?(?:, )?(?:([\d,]+) not identified)?", head.group(2))
    assert m, "the kinds of species are not named, morphospecies, not identified: " + head.group(2)
    named, morpho, indet = (int((g or "0").replace(",", "")) for g in m.groups())
    assert total == named + morpho + indet and total > 50, m.group(0)
    assert indet > 0, "the (indet) names of Comoros are counted as named species"  # eye check 19 Dec
    rows = html[html.index("<tbody>"):html.index("</tbody>")].count('<tr class="tt_row">')
    assert 0 < rows <= total, (rows, total)
    assert 'id="tt_key"' in html, "no key to the status icons"
    assert 'name="chosen"' in html and 'id="tt_selectall"' in html, "the rows cannot be ticked"
    # Brian 2026-12-20: two "Compare images" that did different things; the tool bar alone acts on the ticked rows
    assert 'id="tt_compare"' not in html and "With selected:" not in html, "the second Compare images is back"
