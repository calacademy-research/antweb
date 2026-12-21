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
