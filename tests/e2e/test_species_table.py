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
    for col in ("Species", "Specimens", "Imaged", "Type specimen records", "Comoros", "Mayotte"):
        assert ">%s</th>" % col in head, col
    # The count line by the one rule of taxonomic counts (Brian Fisher, 23 Dec 2026; ResultCounts.speciesLines): "N
    # species (A named, B morphospecies) · M specimens · I imaged specimens"; a part with zero is left out. "(indet)"
    # is no species: it was "C not identified" inside the parenthesis (22 Dec), and is now said apart, on the line
    # under it: "S species with images · U specimens identified only to genus (K imaged): show them". Before 22 Dec
    # a heading "N species (from M specimens)" and a second line (#tt_summary).
    line = re.search(r'<p id="result_count"[^>]*>([^<]*)</p>', html)
    assert line, "no count line"
    assert 'id="tt_summary"' not in html and '<h2 class="display_count">' not in html, "the old heading or its second line is back"
    head = re.match(r"\s*([\d,]+) tax(?:a|on) \(([^)]*)\) · ([\d,]+) specimens", line.group(1))
    assert head, "the count line does not start with the species and their kinds: " + line.group(1)
    assert " 0 " not in " " + line.group(1), "a part that counts nothing is not left out: " + line.group(1)
    total = int(head.group(1).replace(",", ""))
    specimens = int(head.group(3).replace(",", ""))
    assert "not identified" not in line.group(1), 'the count line counts "(indet)" among the species: ' + line.group(1)
    m = re.fullmatch(r"(?:([\d,]+) species)?(?:, )?(?:([\d,]+) subspecies)?(?:, )?(?:([\d,]+) morphospecies)?", head.group(2))
    assert m, "the kinds of taxa are not species, subspecies and morphospecies alone: " + head.group(2)
    of_species, subspecies, morpho = (int((g or "0").replace(",", "")) for g in m.groups())
    named = of_species + subspecies
    assert total == named + morpho and total > 50, line.group(1)
    assert named > 0 and morpho > 0, line.group(1)
    # the "(indet)" names of Comoros and Mayotte (eye check 19 Dec: they were counted as named species) are not
    # species; their specimens are said apart, with the link to them, and listed under "Unidentified material"
    more = re.search(r'<p id="result_count_more"[^>]*>(.*?)</p>', html, re.S)
    assert more, "no second count line: the specimens identified only to genus of Comoros and Mayotte are not said"
    apart = re.search(r'<span id="unidentified_count">([^<]*)</span>: <a id="unidentified_show"[^>]*>(show them|show it|listed below)</a>', more.group(1))
    assert apart, "the second line has no part for the unidentified material: " + more.group(1)
    u = re.fullmatch(r"([\d,]+) specimens? identified (?:only to genus|to genus or higher)(?: \(([\d,]+) imaged\))?", apart.group(1))
    assert u, apart.group(1)
    unidentified = int(u.group(1).replace(",", ""))
    assert 0 < unidentified < specimens, (apart.group(1), line.group(1))
    assert u.group(2) is None or 0 < int(u.group(2).replace(",", "")) <= unidentified, apart.group(1)
    assert '<div id="unidentified_material"' in html and "<h2>Unidentified material</h2>" in html, "no section Unidentified material"
    section = html[html.index('<div id="unidentified_material"'):]
    section = section[:section.index("</table>")]
    listed = [int(n.replace(",", "")) for n in re.findall(r'<tr class="tt_unidentified_row">\s*<td class="tt_name">.*?</td>\s*<td>.*?</td>\s*<td class="tt_n">(?:<a [^>]*>)?([\d,]+)', section, re.S)]
    assert listed and sum(listed) == unidentified, f"Unidentified material lists {listed}; the count line says {unidentified}"
    species_rows = html[html.index("<tbody>"):html.index("</tbody>")]
    assert "(indet)" not in species_rows, 'an "(indet)" name is a row of the species table'
    rows = html[html.index("<tbody>"):html.index("</tbody>")].count('<tr class="tt_row">')
    assert 0 < rows <= total, (rows, total)
    assert 'id="tt_key"' in html, "no key to the status icons"
    assert 'name="chosen"' in html and 'id="tt_selectall"' in html, "the rows cannot be ticked"
    # Brian 2026-12-20: two "Compare images" that did different things; the tool bar alone acts on the ticked rows
    assert 'id="tt_compare"' not in html and "With selected:" not in html, "the second Compare images is back"
