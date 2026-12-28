#!/usr/bin/env python3
"""The numbers over every map (Brian Fisher, 27 Dec 2026, D-719): one class counts and words them (MapCounts), every
large map shows them with the links to the same specimens (MapLinks), and a page explains them (mapCounts.do). Text
checks of the sources; the counting itself: MapCountsTest. Run: python3 tests/unit/test_map_counts.py"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        return f.read()


def code(text):
    return re.sub(r"<%--.*?--%>|/\*.*?\*/|(?<!:)//[^\n]*", "", text, flags=re.S)


def test_a_collections_row_without_a_code_has_no_link():
    """An empty code as a criterion is no criterion: the link would open every specimen of the search. The rule is in
    PlaceRows.criteria (what it gives for each row: MapCountsTest); the page links a row only by it."""
    page = open(os.path.join(ROOT, "web", "search", "placeRows-body.jsp"), encoding="utf-8").read()
    assert "String rowHref = row.criteria() == null ? null :" in page
    rows = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "search", "PlaceRows.java"), encoding="utf-8").read()
    rule = rows[rows.index("Map<String, String> criteria(Row row"):]
    assert rule.index("if (!row.code.isEmpty())") < rule.index("if (byCollection) return null;") < rule.index('"localityName"')


def test_one_class_writes_the_line_of_every_map():
    """The genus map said 306 localities and the search map 333 for the same specimens: each counted by itself."""
    for path in ("src/org/calacademy/antweb/Map.java", "src/org/calacademy/antweb/TaxonPages.java",
                 "src/org/calacademy/antweb/search/ResultCounts.java", "src/org/calacademy/antweb/search/MapResultsAction.java"):
        text = code(read(path))
        assert "unique map point" not in text and "specimens at " not in text, path + " writes the numbers itself"
        assert re.search(r"[cC]ounts\.text\(|counted\.text\(|MapCounts\.of\(", text), path + " does not use MapCounts"


def test_a_map_with_its_line_has_the_links():
    for path in ("web/dynamicMap-body.jsp", "web/maps/googleMapInclude.jsp"):
        page = code(read(path))
        assert "MapCounts.html(" in page and "MapLinks.html(" in page and "MapLinks.withoutHref(" in page, path


def media_blocks(css, condition):
    """The insides of the @media blocks of one condition, by their braces."""
    css = re.sub(r"/\*.*?\*/", "", css, flags=re.S)
    blocks = []
    for found in re.finditer(r"@media\s*" + re.escape(condition) + r"\s*\{", css):
        depth, end = 1, found.end()
        while depth and end < len(css):
            depth += {"{": 1, "}": -1}.get(css[end], 0)
            end += 1
        blocks.append(css[found.end():end - 1])
    return blocks


def test_on_a_phone_the_links_are_buttons():
    """Inside a block for phones, not only somewhere after one (review of #553)."""
    rules = [m.group(1) for block in media_blocks(read("web/common/responsive.css"), "(max-width: 760px)")
             for m in re.finditer(r"body #map_links a\s*\{([^}]*)\}", block)]
    assert rules, "no rule for the links under a map in a block for phones"
    assert any("border: 1px solid" in rule and "padding: 8px 10px" in rule for rule in rules), rules


def test_the_list_of_genera_without_species_is_headed_specimens_and_the_ant_is_explained():
    page = read("web/taxonReportBody.jsp")
    assert '"nospecies".equals(request.getAttribute("heldOnly")) ? "Specimens" : Rank.GENUS.equals(pageRank) ? "Taxa" : "Species"' in page
    key = page[page.index('id="list-icon-key"'):page.index("<!--  Column Headings -->")]
    assert "yellow_ant.png" in key and "added from specimens collected here, not on the list" in key


def test_the_key_of_the_yellow_ant_follows_the_rows():
    """Every kind of row can have the yellow ant (genus rows too), so its key stands outside the marks of species rows,
    and only when a row that is shown has it (review of #553)."""
    page = read("web/taxonReportBody.jsp")
    key = page[page.index('id="list-icon-key"'):page.index("<!--  Column Headings -->")]
    species_only = key[key.index('Rank.getRankLevel("species")'):key.index("redI.png")]
    after = key[key.index("redI.png"):key.index("yellow_ant.png")]
    assert "yellow_ant.png" not in species_only and after.index("<% } %>") < after.index("anyMatch("), "the key is for species rows only"
    assert "isOnlyShowUnImaged ? unimagedNames : null" in after, "the key counts rows that are not shown"


def test_the_key_explains_the_source_marks():
    """Reviewers, 27 Dec 2026: the marks of the Source column were explained only inside "About this list". The key uses
    the marks of the rows themselves (ListView.sourceIconHtml) and stands only on lists with a Source column."""
    page = read("web/taxonReportBody.jsp")
    key = page[page.index('id="list-icon-key"'):page.index("(a heading sorts the list; click it again to reverse)")]
    marks = key[key.index("Source:"):]
    for kind in ("SOURCE_SPECIMEN", "SOURCE_CURATED", "SOURCE_LITERATURE"):
        assert "ListView.sourceIconHtml(org.calacademy.antweb.ListView.%s)" % kind in marks, kind
    assert "if (!isMuseum" in key[:key.index("Source:")].splitlines()[-2], "the key stands on lists without a Source column"


def test_the_global_column_of_a_row_added_from_specimens():
    """Reviewers, 27 Dec 2026: "-" under Global beside "3 Specimens" under the place (a morphospecies that is not on the
    list), as if AntWeb had none. The number is the one the list's own rows show, and the sort by Global uses it."""
    page = read("web/taxonReportBody.jsp")
    added = page[page.index("// A row added from specimens collected here"):page.index("title=\"Not on the list: from specimens collected here\"")]
    assert "getNextGlobalSubtaxon(pageRank)" in added and "getGlobalChildCount() > 0" in added
    for name in ("OverviewTaxon", "GeolocaleTaxon", "BioregionTaxon"):
        init = read("src/org/calacademy/antweb/geolocale/%s.java" % name)
        init = init[init.index("public void init("):]
        assert "readGlobalOfUnlisted();" in init[:init.index("} catch (SQLException e)")], name


def test_the_rows_know_when_the_search_is_cut():
    """Without it a locality's name link opens specimens of other localities beyond the cut."""
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert 'PlaceRows.of(results.getResults(), Output.COLLECTIONS.equals(output), request.getAttribute("resultTruncatedAt") instanceof Integer)' in action


def test_the_numbers_doc_names_the_test_of_unidentified_specimens():
    row = next(line for line in read("docs/numbers.md").splitlines() if line.startswith("| 134 |"))
    assert "junit:ListViewTest#testUnidentifiedSpecimensOfNamesNotAskedForAreTheListRowsNumbers" in row


def test_the_page_that_explains_them():
    page = read("web/documentation/howAntWebCounts-body.jsp")
    for needed in ("Unique map points", "Recorded localities", "Specimens without coordinates", "AntWeb never merges them", "One code with different coordinates",
                   "One code used by several institutions", "Neither code nor name"):
        assert needed in page, needed
    assert '<action path="/mapCounts" forward="/documentation/howAntWebCounts.jsp"/>' in read("WEB-INF/struts-config.xml"), "the first address of the page still opens it"
    assert 'TaxonWords.METHOD_PAGE + "#map"' in read("src/org/calacademy/antweb/MapLinks.java")


def test_coordinates_none_is_a_criterion_of_every_view():
    search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    where = search[search.index("buildWhere()"):]
    assert "if (withoutCoordinates) where.add(NO_COORDINATES);" in where
    for column in ("sp.decimal_latitude", "sp.decimal_longitude"):
        assert column + " is null" in search and column + " = 0" in search, "a missing " + column + " is null or 0 (BLOCK 39 counted only one of them)"
    # it is a criterion, not a setting of a view: the tool bar and Edit search keep it
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert '"coordinates"' not in links
    assert "Only specimens without coordinates" in read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")


def test_the_stored_maps_never_count_red_flagged_specimens():
    """Review of #552: the maps of places, museums and groups searched without a red flag option, which is "include", so
    the new line over them counted specimens their dots leave out (D-NUM-6)."""
    import pathlib
    src = (pathlib.Path(__file__).resolve().parents[2] / "src/org/calacademy/antweb/search/AdvancedSearchAction.java").read_text(encoding="utf-8")
    maps = src[src.index("public Map getGoogleMap(String country"):src.index("private Map withMarks(")]
    assert maps.count("new SearchParameters()") == 3
    assert maps.count("searchParameters.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);") == 3


PREFILL = r"""
const [source, search] = process.argv.slice(1);
const added = [], note = {textContent: "", hidden: true, appendChild(n) { this.textContent += n.textContent; }};
const form = {querySelector: () => null, querySelectorAll: () => added, appendChild: n => added.push(n)};
global.document = {createElement: () => ({textContent: "", addEventListener() {}}), createTextNode: t => ({textContent: t})};
const count = new Function("form", "search", "noteBox", source + "; return afPrefill(form, search, noteBox);")(form, search, note);
console.log(JSON.stringify({count, kept: added.map(n => [n.name, n.value]), note: note.textContent, hidden: note.hidden}));
"""


def prefill(search):
    """What Edit search keeps of an address that the form has no field for: afPrefill of the page, run in node."""
    page = read("web/search/filters-body.jsp")
    source = page[page.index("function afPrefill("):page.index("(function () {\n    if (location.search.length < 2) return;")]
    assert "<%" not in source
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    out = subprocess.run([node, "-e", PREFILL, source, search], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_edit_search_keeps_only_specimens_without_coordinates():
    """The link "17 specimens without coordinates" of a map, then Edit search: the form dropped coordinates=none as if
    it were an empty value, so the next search showed every specimen without a word."""
    kept = prefill("?searchMethod=advancedSearch&coordinates=none&output=list")
    assert kept["kept"] == [["coordinates", "none"]] and kept["count"] == 1 and not kept["hidden"], kept
    assert "only specimens without coordinates" in kept["note"], kept
    # so is subspecies=none, the species itself without its subspecies (the type links of a species page)
    alone = prefill("?searchMethod=advancedSearch&genus=pheidole&species=megacephala&subspecies=none&subspeciesSearchType=equals")
    assert ["subspecies", "none"] in alone["kept"] and "without its subspecies" in alone["note"], alone
    # "none" and "off" of the other names say nothing (the blank first option of the classic form's lists)
    assert prefill("?searchMethod=advancedSearch&groupBy=none&genus=none&types=off")["kept"] == []
    assert prefill("?searchMethod=advancedSearch&coordinates=")["kept"] == []


def test_the_daily_update_makes_the_group_maps_again():
    """28 Dec 2026: a group's map was made only by its own uploads, so its numbers stayed old."""
    src = read("src/org/calacademy/antweb/home/ObjectMapDb.java")
    nightly = src[src.index("public void genObjectMaps()"):]
    assert "genStoredGroupObjectMaps();" in nightly[:nightly.index("}")]


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
