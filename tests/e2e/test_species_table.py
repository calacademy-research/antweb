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
    # the count is in the heading ("N species (from M specimens)"), the summary starts at its parts, and a part with
    # zero is left out (wording review, 22 Dec 2026)
    head = re.search(r'<h2 class="display_count">\s*([\d,]+) species \(from [\d,]+ specimens\)', html)
    assert head, "no heading with the number of species in lower case"
    total = int(head.group(1).replace(",", ""))
    m = re.search(r'id="tt_summary">(?:([\d,]+) named)?(?:, )?(?:([\d,]+) morphospecies)?(?:, )?(?:([\d,]+) not identified to species)?\.', html)
    assert m, "no summary line"
    assert 'id="tt_summary">%s species' % head.group(1) not in html and " 0 " not in re.search(r'id="tt_summary">([^<]*)<', html).group(1)
    named, morpho, indet = (int((g or "0").replace(",", "")) for g in m.groups())
    assert total == named + morpho + indet and total > 50, m.group(0)
    assert indet > 0, "the (indet) names of Comoros are counted as named species"  # eye check 19 Dec
    rows = html[html.index("<tbody>"):html.index("</tbody>")].count('<tr class="tt_row">')
    assert 0 < rows <= total, (rows, total)
    assert 'id="tt_key"' in html, "no key to the status icons"
    assert 'name="chosen"' in html and 'id="tt_selectall"' in html, "the rows cannot be ticked"
    # Brian 2026-12-20: two "Compare images" that did different things; the tool bar alone acts on the ticked rows
    assert 'id="tt_compare"' not in html and "With selected:" not in html, "the second Compare images is back"
