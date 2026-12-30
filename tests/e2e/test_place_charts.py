"""Place-page charts, option A (Brian Fisher 2026-12-10: "I like A ... switch them now to A bars and progress").

The country, adm1, bioregion, museum and project pages show bars for species and specimens per subfamily, the
endemic / native / introduced bar and the imaging progress bar, drawn on the server (no d3). The bars' numbers
are those of the subfamily slices the pies used; the endemic bar and the progress bar use the numbers of the
page's statistics table. Unit-tested in PlaceChartsTest (CI).
"""
import re

import pytest

from antweb import BASE_URL, REPO_ROOT, TIMEOUT, classify, new_session


def _page(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    if classify(r).category != "ok":
        pytest.skip(f"{path}: {classify(r).category}")
    return r.text


def _stat(html, key):
    m = re.search(r'<tr data-stat="%s" data-n="(-?\d+)"' % key, html)
    return int(m.group(1)) if m else None


def test_place_page_uses_the_charts_include_not_d3():
    body = (REPO_ROOT / "web/overview-body.jsp").read_text(encoding="utf-8", errors="replace")
    assert '<%@ include file="/chart/placeCharts.jsp" %>' in body
    assert "d3pie" not in body and "d3.min.js" not in body


def test_country_page_shows_bars_endemic_bar_and_progress():
    html = _page("/country.do?name=Madagascar")
    assert 'id="place_charts"' in html
    # one chart, two columns (Brian Fisher 2026-12-12), not two long charts
    assert "Taxa and specimens by subfamily" in html and "specimens per subfamily" not in html
    assert "d3pie" not in html
    nums = [int(n.replace(",", "")) for n in re.findall(r'<a class="pc_num" href="[^"]*">([\d,]+)</a>', html)]
    assert nums, "no bars"
    valid, endemic, introduced = _stat(html, "valid"), _stat(html, "endemic"), _stat(html, "introduced")
    if valid and endemic is not None and introduced is not None and endemic + introduced <= valid:
        assert "Endemic %s (" % f"{endemic:,}" in html
        assert "Introduced %s<" % f"{introduced:,}" in html
    # Brian Fisher 2026-12-11: "we don't care how many of the specimens are imaged, we care how many of the species
    # from that place are imaged". The specimens-imaged bar is gone until the species-imaged bar replaces it.
    assert "Specimens imaged" not in html
    # the bar of species imaged (2026-12-11): once the daily update has stored the list's names, "N of M" with M the
    # table's Species, subspecies and morphospecies
    species = _stat(html, "species")
    m = re.search(r"Image coverage — worldwide</span><b>([\d,]+) of ([\d,]+) taxa \(", html)
    if m and species:
        assert int(m.group(2).replace(",", "")) == species, (m.group(0), species)
        assert int(m.group(1).replace(",", "")) <= species


def test_bars_are_largest_first_and_link_to_the_subfamily_here():
    html = _page("/country.do?name=Madagascar")
    block = html[html.index("Taxa and specimens by subfamily"):]
    block = block[:block.index("</div></div>", block.index("pc_row2"))] if "pc_row2" in block else block
    nums = [int(n.replace(",", "")) for n in re.findall(r'<a class="pc_num" href="[^"]*">([\d,]+)</a>', block)]
    assert nums == sorted(nums, reverse=True), nums
    links = re.findall(r'<a class="pc_label" href="([^"]+)"', block)
    assert links and all("rank=subfamily" in l and "subfamily=" in l and "Madagascar" in l for l in links), links[:3]


@pytest.mark.parametrize("path,title", [
    ("/country.do?name=Madagascar", "Taxa by adm1"),
    ("/bioregion.do?name=Afrotropical", "Taxa by country"),
    ("/region.do?name=Africa", "Taxa by subregion"),   # Brian Fisher 2026-12-12
])
def test_species_per_part_of_the_place(path, title):
    """Brian Fisher 2026-12-11: a country's species by adm1, a bioregion's (and a subregion's) by country; each number
    is the Species, subspecies and morphospecies of that place's page."""
    html = _page(path)
    i = html.find(title)
    assert i > 0, f"{path}: no chart {title!r}"
    m = re.search(r'<a class="pc_label" href="([^"]+)">([^<]+)</a>.*?<a class="pc_num" href="[^"]+">([\d,]+)</a>', html[i:], re.S)
    assert m, f"{path}: the chart has no bars"
    href, name, n = m.group(1).replace("&amp;", "&"), m.group(2), int(m.group(3).replace(",", ""))
    first = _page(href[href.index("/", 8):] if href.startswith("http") else href)
    assert _stat(first, "species") == n, (name, n, _stat(first, "species"))


def test_bolton_catalog_shows_valid_species_per_country():
    """Brian Fisher 2026-12-12: the Bolton World Catalog page shows the number of species per country, as the
    bioregion pages do, but valid species only: each number is the Valid species and subspecies of that country's page."""
    html = _page("/project.do?name=worldants")
    i = html.find("Valid species and subspecies by country")
    assert i > 0, "no chart 'Valid species and subspecies by country' on the Bolton World Catalog page"
    rows = re.findall(r'<a class="pc_label" href="([^"]+)">([^<]+)</a><span class="pc_track">.*?<a class="pc_num" href="[^"]+">([\d,]+)</a>',
                      html[i:i + 20000], re.S)
    assert len(rows) >= 10, f"only {len(rows)} countries in the chart"
    nums = [int(n.replace(",", "")) for _, _, n in rows]
    assert nums == sorted(nums, reverse=True), nums
    href, name, n = rows[0][0].replace("&amp;", "&"), rows[0][1], nums[0]
    assert "country.do" in href, href
    first = _page(href[href.index("/", 8):] if href.startswith("http") else href)
    assert _stat(first, "valid") == n, (name, n, _stat(first, "valid"))


def test_bolton_catalog_shows_valid_species_per_bioregion():
    """Brian Fisher 2026-12-12: beside the countries, the valid species of each bioregion; each number is the Valid
    species / subspecies of that bioregion's page."""
    html = _page("/project.do?name=worldants")
    i = html.find("Valid species and subspecies by bioregion")
    assert i > 0, "no chart 'Valid species and subspecies by bioregion' on the Bolton World Catalog page"
    rows = re.findall(r'<a class="pc_label" href="([^"]+)">([^<]+)</a><span class="pc_track">.*?<a class="pc_num" href="[^"]+">([\d,]+)</a>',
                      html[i:i + 8000], re.S)
    assert len(rows) >= 5, rows
    href, name, n = rows[0][0].replace("&amp;", "&"), rows[0][1], int(rows[0][2].replace(",", ""))
    assert "bioregion.do" in href, href
    first = _page(href[href.index("/", 8):] if href.startswith("http") else href)
    assert _stat(first, "valid") == n, (name, n, _stat(first, "valid"))


def test_museum_page_shows_valid_species_per_country():
    """Brian Fisher 2026-12-12: a museum page shows, per country, the valid species of the museum's specimens from
    there (valid names, not fossils, as the museum's Valid species count; morphospecies not counted)."""
    html = _page("/museum.do?code=CASC")
    i = html.find("Valid species and subspecies by country")
    assert i > 0, "no chart 'Valid species and subspecies by country' on the CAS museum page"
    rows = re.findall(r'<a class="pc_label" href="([^"]+)">([^<]+)</a><span class="pc_track">.*?<a class="pc_num" href="[^"]+">([\d,]+)</a>',
                      html[i:i + 60000], re.S)
    assert len(rows) >= 10, f"only {len(rows)} countries"
    nums = [int(n.replace(",", "")) for _, _, n in rows]
    assert nums == sorted(nums, reverse=True), nums
    valid = _stat(html, "valid")
    assert valid and nums[0] <= valid, (nums[0], valid)
    assert all("country.do" in h for h, _, _ in rows[:30]), rows[:3]


def test_wide_charts_come_first_and_long_lists_take_two_columns():
    """Brian Fisher 2026-12-12: no large white space beside a long chart. The subfamily chart comes first, then the
    imaging and endemic bars side by side, then the species-per-place chart across the whole width, two columns."""
    body = (REPO_ROOT / "web/chart/placeCharts.jsp").read_text(encoding="utf-8", errors="replace")
    i = body.index('<div class="place_charts" id="place_charts">')
    order = [body.index(x, i) for x in ("<%= pcSpecies %>", "<%= pcImaged %>", "<%= pcRichness %>")]
    assert order == sorted(order), order
    html = _page("/country.do?name=Madagascar")
    assert 'class="pc_bars pc_cols"' in html


@pytest.mark.parametrize("path, word", [
    ("/countries.do", "country"),
    ("/museums.do", "museum"),
    ("/bioregions.do", "bioregion"),
    ("/projects.do", "project"),
    ("/regions.do", "region"),
    ("/subregions.do", "subregion"),
])
def test_list_of_places_shows_bars_of_its_table(path, word):
    """Brian Fisher, 2026-12-29 18:13: the lists of places still had pie charts; "make the data presenation uniform,
    like we do now for countries and adm1". Two charts of bars, and the places and numbers of the bars are those of
    the table on the same page: same places (none lost, none added but those the table shows without specimens), same
    numbers. The bars behind "Show all N" are in the same page (a <details> block, PlaceCharts.richness), so every
    bar is read."""
    html = _page(path)
    assert "d3pie" not in html and "d3.min.js" not in html, f"{path} still loads the pie code"
    table = html[html.index("<table>"):html.index("</table>")]
    rows = re.findall(r"<tr><td><a href=\"[^\"]*\">(.*?)</a></td>(.*?)</tr>", table.replace("\n", ""), re.S)
    assert len(rows) >= 2, f"{path}: the table has {len(rows)} rows"

    def number(cell):
        cell = re.sub(r"<[^>]+>", "", cell).replace(",", "").strip()
        return int(cell) if cell.isdigit() else 0
    specimens, images = [], []
    for _name, rest in rows:
        cells = re.findall(r"<td>(.*?)</td>", rest, re.S)
        specimens.append(number(cells[-2]))
        images.append(number(cells[-1]))
    for title, column in (("Specimens by " + word, specimens), ("Image files by " + word, images)):
        i = html.find(title)
        assert i > 0, f"{path}: no chart {title!r}"
        end = html.find('<div class="pc_section', i)
        chart = html[i:end if end > 0 else len(html)]
        bars = [int(n.replace(",", "")) for n in re.findall(r'<a class="pc_num" href="[^"]+">([\d,]+)</a>', chart)]
        expected = sorted((n for n in column if n > 0), reverse=True)
        assert bars == expected, (f"{path} {title}: {len(bars)} bars adding up to {sum(bars)}, the table has "
                                  f"{len(expected)} places with a number, adding up to {sum(expected)}")
        assert len(re.findall(r'<a class="pc_label" href="[^"]+">', chart)) == len(bars)
