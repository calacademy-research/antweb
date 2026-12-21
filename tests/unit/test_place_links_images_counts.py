#!/usr/bin/env python3
"""Place pages, reviews of 21 Dec 2026: their links, images pages and counts agree with the place they name.

Source checks that need no server or database (the logic is in PlaceListSearchTest, PlaceChartsTest and ListSortTest;
the pages on staging in tests/e2e/test_browser.py).

Run: python3 tests/unit/test_place_links_images_counts.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8", newline="") as f:
        return f.read().replace("\r\n", "\n")


def test_region_and_subregion_images_pages_choose_images_like_countries():
    """taxonomicPage.do?rank=genus&regionName=Africa&images=true said "0 Genera imaged (out of 143)": a region or
    subregion skipped the search for a specimen to show (only curator-picked species had a picture)."""
    src = read("src/org/calacademy/antweb/Taxon.java")
    assert "overview instanceof Region || overview instanceof Subregion" not in src, \
        "regions and subregions still skip the choice of a specimen to show"
    assert "skipGetUnpickedDefault" not in src
    i = src.index("private String getUnpickedDefault(Connection connection, Overview overview, String caste)")
    assert "speciesNameSet = getSpeciesNameSet(connection, overview);" in src[i:i + 1500]


def test_species_images_view_counts_imaged_by_the_one_rule():
    """Comoros: overview 108 of 110 imaged, Images > Species 103 with 7 named as no image. The images view counted the
    names it found a specimen to show for (valid, morphotaxon or indetermined names with a first head, profile, dorsal
    or ventral shot); the overview counts names with any image of the ant (StatisticsDb.antImagedNames)."""
    action = read("src/org/calacademy/antweb/TaxaPageAction.java")
    assert "if (withImages && Rank.SPECIES.equals(rank) && Caste.DEFAULT.equals(caste)) taxaPage.findAntImaged(connection);" in action
    page = read("src/org/calacademy/antweb/TaxaPage.java")
    assert "StatisticsDb.antImagedNamesKept(connection, names)" in page
    assert "ImagesAnywhere.ANY_IMAGED_SPECIMEN_SQL" in page
    body = read("web/taxonomicPageImages-body.jsp")
    assert "java.util.Set<String> ruleImaged = taxaPage.getAntImagedNames();" in body
    assert "if (ImagesAnywhere.isImaged(imgChild, ruleImaged)) ++imagedChildrenCount;" in body
    assert "if (imgChild.getHasImages()) ++imagedChildrenCount" not in body
    un = read("web/unImagedTaxa.jsp")
    assert "if (!ImagesAnywhere.isImaged(thisChild, ruleImaged))" in un
    # the genus and subfamily images pages include the same line: they declare no rule names
    assert "java.util.Set<String> ruleImaged = null;" in read("web/taxonChildImages.jsp")


def test_subfamily_chart_counts_the_names_of_the_default_list():
    """The chart "Species and specimens per subfamily" used the stored pie of every list row (Malagasy 3,050 where the
    list has 1,470). Its species column now counts the stored names of the list's default view, by subfamily."""
    db = read("src/org/calacademy/antweb/home/PlaceViewTotalDb.java")
    assert "public java.util.Map<String, Integer> speciesBySubfamily(Overview overview)" in db
    assert "from place_view_name v left join taxon t on t.taxon_name = v.taxon_name" in db
    action = read("src/org/calacademy/antweb/OverviewAction.java")
    assert 'request.setAttribute("placeSpeciesBySubfamily", viewTotals.speciesBySubfamily(overview));' in action
    jsp = read("web/chart/placeCharts.jsp")
    assert 'request.getAttribute("placeSpeciesBySubfamily")' in jsp
    assert "PlaceCharts.listSlices(" in jsp


def test_images_menu_species_number_is_the_default_list():
    """The Images menu's "N Species" (shown instead of a link on large lists) was the stored count of every row."""
    src = read("web/common/overviewHeading.jsp")
    assert 'request.getAttribute("placeViewTotals")' in src
    assert "Formatter.commaFormat(ohSpecies) %> Species" in src
    assert "Formatter.commaFormat(overview.getSpeciesCount()) %> Species" not in src


def test_field_guide_says_where_its_maps_and_summaries_come_from_and_prints_well():
    """fieldGuide.do?countryName=Comoros&rank=species: each species shows a map and a habitat summary of all AntWeb
    specimens of the species, with no statement; and the page printed with the site's header, menus and footer."""
    src = read("web/search/fieldGuide-body.jsp")
    assert 'id="fg_scope_note"' in src
    assert "Maps and habitat summaries use all AntWeb specimens of each species, not only those from <%= Html.esc(fgPlace) %>." in src
    assert "PlaceTaxonNotes.placeName(overview)" in src
    assert "@media print" in src
    css = src[src.index("@media print"):]
    css = css[:css.index("</style>")]
    for hidden in ("#masthead", "#navigation", "#site_footer", ".leaflet-control-container", ".links"):
        assert hidden in css, hidden + " is not hidden in print"
    assert "display: none" in css
    assert re.search(r"\.fg_taxon\s*\{[^}]*break-inside:\s*avoid", css), "a species block may break across pages"
    assert src.count('<div class="fg_taxon"') == 1
    # one block a taxon, closed inside the loop
    loop = src[src.index("for (Taxon fgTaxon : fieldGuideArrayList)"):src.index("} // for each taxon")]
    assert loop.count('<div class="fg_taxon"') == 1 and "</div><%-- fg_taxon --%>" in loop


def test_one_name_for_the_field_guide_button():
    """Place pages say "Field Guides"; the taxon page's button said "Create Field Guide"."""
    src = read("web/common/pageToolLinks.jsp")
    assert "Create Field Guide" not in src
    assert re.search(r'<a id="taxon_field_guide" href="[^"]*">Field guide</a>', src)


def test_no_leaked_sentence_about_tonights_update():
    """Printed on places whose image numbers are not counted (yet): "(images of the ant and label images appear apart
    after tonight's update)"."""
    for path in ("web/overview-body.jsp",):
        src = read(path)
        assert "tonight" not in src, path


def test_a_place_that_is_not_live_and_has_no_data_gets_a_short_page():
    """adm1.do?name=Abkhazia&country=Georgia ("Not Live", nothing recorded) showed a table of zeros and definitions."""
    src = read("web/overview-body.jsp")
    assert "boolean emptyNotLive = isGeolocale && !geolocale.getIsLive() && overview.getSpecimenCount() == 0" in src
    assert '<p id="place-empty">No specimens in AntWeb are recorded from <%= Html.esc(overview.getName()) %>.</p>' in src
    i = src.index('<p id="place-empty">')
    j = src.index('<div id="place-stats"')
    k = src.index('<%@ include file="/chart/placeCharts.jsp" %>')
    assert i < j < k
    assert "<% } else { // a place with data, or live %>" in src[i:j]
    assert "<% } // emptyNotLive %>" in src[k:k + 200]


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except AssertionError as e:
            failed += 1
            print("FAIL", t.__name__, "-", e)
    if failed:
        sys.exit(1)
    print(f"{len(TESTS)} checks passed")
