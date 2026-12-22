#!/usr/bin/env python3
"""A visitor's review of the result views on staging (22 Dec 2026), fixed with the one top part of all views.

R1 how a view shows things (one, imagesFrom, fourth, imgView, the field guide's options) never goes back to the
   search form; R2 ticking a species does not move the rows (the tool buttons keep their labels, the count of ticks
   stands in the controls row); R3 the field guide's caste note names the caste pictured; R4 "Sorted by name";
R5 a search cut at its limit says so plainly at the end of the count line; R6 the answer to too many searches at
   once has the top part of a result view; R7 a capped download says "the first 5,000 of 5,007 specimen records".
This reads the sources; the Java rules are in ResultViewsTest, ResultCountsTest and FieldGuideCasteTest.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def code(page):
    return re.sub(r"<%--.*?--%>", "", page, flags=re.S)


SEARCH = ("src", "org", "calacademy", "antweb", "search")
BAR = ("web", "search", "compareImagesLink.jsp")
BY_TAXON = ("web", "search", "advancedSearchResultsByTaxon-body.jsp")
SPECIMENS = ("web", "search", "advancedSearchResults-body.jsp")
COMPARE = ("web", "search", "compareImages-body.jsp")


def test_r1_how_a_view_shows_things_does_not_go_back_to_the_form():
    links = read(*SEARCH, "SearchLinks.java")
    not_for_form = re.search(r"NOT_FOR_THE_FORM = Set\.of\(([^)]*)\)", links).group(1)
    for name in ("one", "imagesFrom", "fourth", "imgView"):
        assert '"%s"' % name in not_for_form, name + " goes back to the search form with Edit search"
    assert "FieldGuideOptions.PARAMS.contains(name)" in links   # fgNames, fgImaged, fgCaste
    # and an old link that carries one is not listed under "This search also has"
    form = read("web", "search", "filters-body.jsp")
    skip = form[form.index("var skip = {"):form.index("};", form.index("var skip = {"))]
    for name in ("one", "imagesFrom", "fourth", "imgView", "fgNames", "fgImaged", "fgCaste", "ticked", "allName", "allSearchType", "ciBack"):
        assert re.search(r"\b%s: 1" % name, skip), name + " would be kept as part of the next search"


def test_r2_ticking_a_species_does_not_move_the_rows():
    """The buttons read "View images (1 ticked)" after the first tick; at about 750 px the tool bar then took two
    lines, the table dropped 33 px and the next click hit another row. The buttons keep their labels; the count of
    ticks stands once, in the species list's controls row, with Clear ticks."""
    bar = code(read(*BAR))
    assert "tb_ticked" not in bar and "' ticked)'" not in bar, "a tick still changes the label of a tool button"
    script = bar[bar.index("function tbTickedChanged()"):]
    assert "getElementById('tt_hint')" in script and "' ticked: the buttons above now show only these.'" in script
    assert "setAttribute('aria-label'" not in script
    page = code(read(*BY_TAXON))
    row = page[page.index('<div id="tt_select"'):]
    row = row[:row.index("</div>")]
    assert 'id="tt_selectall"' in row and 'id="tt_hint"' in row and '<button type="button" id="tt_clear"' in row and ">Clear ticks</button>" in row
    assert row.index('id="tt_selectall"') < row.index('id="tt_hint"') < row.index('id="tt_clear"')
    # the button keeps its room when it is not shown, so the row does not change either
    assert 'id="tt_clear" style="visibility:hidden"' in row
    assert "clear.style.visibility = n ? 'visible' : 'hidden';" in script
    assert "getElementById('tt_clear').addEventListener('click'" in page, "Clear ticks does nothing"
    assert '"Tick species to narrow further." : "Tick species, then use the buttons above to see only those."' in page


def test_r3_the_field_guide_pictures_the_caste_asked_for_and_names_the_caste_pictured():
    java = read(*SEARCH, "FieldGuideOptions.java")
    assert "public static String[] pictured(String wanted, String shownCode, List<String[]> imaged)" in java
    action = read(*SEARCH, "FieldGuideResultsAction.java")
    taxa = action[action.index("public static ArrayList<Taxon> speciesTaxa(List<String[]> species, String caste, LocalityOverview overview, Connection connection,"):]
    taxa = taxa[:taxa.index("Collections.sort(taxa);")]
    assert "FieldGuideOptions.pictured(caste, " in taxa, "the note is not made from the specimen pictured"
    assert "imagedSpecimens(connection, " in taxa, "the imaged specimens of the names are not read"
    # one query for the page, not one a species
    assert taxa.count("imagedSpecimens(connection, ") == 1 and taxa.index("for (String[] row : species)") < taxa.index("imagedSpecimens(connection, ")
    # (the loop over the species ends where its taxon is added; the queries come after it)
    assert taxa.index("taxa.add(taxon);") < taxa.index("castesOf(connection, ") < taxa.index("imagedSpecimens(connection, ")
    assert "imagedSpecimens(connection, " not in taxa[taxa.index("for (Taxon taxon : taxa) {", taxa.index("imagedSpecimens(connection, ")):].split("ImageDb imageDb")[0]


def test_r4_one_per_species_says_sorted_by_name():
    page = code(read(*COMPARE))
    assert "'. By name.'" not in page and "By name." not in page
    assert "data.onePerSpecies ? 'Sorted by name' : 'Sorted by name, then specimen code'" in page


def test_r5_a_truncated_search_says_so_at_the_end_of_its_count_line():
    action = read(*SEARCH, "SearchAction.java")
    assert action.count('request.setAttribute("resultTruncatedAt", SearchAction.getSpecimenSearchLimit())') == 2, "the lists do not say where the search stopped"
    for view in (BY_TAXON, SPECIMENS):
        page = code(read(*view))
        assert 'ResultCounts.truncated(' in page and 'request.getAttribute("resultTruncatedAt")' in page, "/".join(view)
        assert "Search results truncated" not in page and 'id="search_truncated"' not in page, "/".join(view) + ": a second line says it"
    java = read(*SEARCH, "ResultCounts.java")
    assert '"the search stopped at " + count(limit, "specimen", "specimens") + ", so these counts are incomplete"' in java


def test_r7_a_capped_download_says_the_first_of():
    bar = code(read(*BAR))
    assert "ResultCounts.downloadTitle(ciTotal, ciCap)" in bar, "the tooltip is not written in the one place"
    assert "ResultCounts.firstOf(ciTotal, ciCap)" in bar and 'id="tb_download_cap"' in bar
    assert '"The specimen records of this search as a tab-delimited file"' not in bar and "Download gives the first <%=" not in bar
    assert 'request.getAttribute("resultSpecimenTotal")' in bar
    action = read(*SEARCH, "SearchAction.java")
    assert action.count('request.setAttribute("resultSpecimenTotal"') >= 2, "the views do not say how many specimens the search has"
    assert "Download the " not in code(read(*BY_TAXON))


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError) as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
