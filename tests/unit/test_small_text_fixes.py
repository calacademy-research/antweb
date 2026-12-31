#!/usr/bin/env python3
"""Small text and label fixes found by reviewers on the live site (2026-12-21). Each test reads the JSP or Java
source and checks that the wrong text is gone and the right text is there.

 1  Statistics page: the column header "Subfamiles" is spelt "Subfamilies".
 2  A count of one is singular: "1 Genus", "1 Specimen" on list rows, "(1 additional specimen)", "1 Genus (from 1 specimen)".
 3  Large map pages: "5,007 specimens, 147 localities, 116 of them mappable", with a tooltip saying what mappable means.
 4  No "Elevation: m" for a specimen without an elevation.
 5  "This map was cached. Refresh map." is shown to administrators only.
 6  The message page is titled "AntWeb" (tests know it by a mark in the page); a map of a taxon, specimen or place is
    titled "Map of <name> - AntWeb"; "selected results" only where rows were ticked.
 7  About and Tools pages: examples link to pages that exist; typing errors.
 8  The site's name is written AntWeb in the remaining places.
 9  Compare images chooser: a gap between "View all images (N specimens)" and "0 of 10 chosen".
10  Download popups: one bullet, "Download the tab-delimited file".
11  List page headings without a colon.
12  Thousands separators on the place lists and in the search results heading, which has no full stop.
13  Status page: "AntCat", "its".
14  API page: "programmatic", "a JSON".

Run: python3 tests/unit/test_small_text_fixes.py
"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def test_01_statistics_header_is_spelt_subfamilies():
    src = read("src/org/calacademy/antweb/home/StatisticsDb.java")
    assert "Subfamiles" not in src
    assert 'prefix + "Subfamilies"' in src


def test_02_one_is_singular():
    rank = read("src/org/calacademy/antweb/Rank.java")
    assert "public static String getRankLabel(String rank, int count)" in rank
    assert "public static String getNextRankLabel(String rank, int depth, int count)" in rank
    taxon_set = read("src/org/calacademy/antweb/TaxonSet.java")
    assert '</span> " + Rank.getNextPluralRank(' not in taxon_set, "a count is followed by the plural whatever the number"
    assert taxon_set.count("Rank.getNextRankLabel(rank, depth, subtaxonCount)") == 1
    assert "Rank.getNextRankLabel(rank, 1, globalChildCount)" in taxon_set
    rows = read("web/taxonReportBody.jsp")
    assert 'viewGenera + "</span> " + Rank.getNextPluralRank(pageRank, 1)' not in rows
    assert "Rank.getNextRankLabel(pageRank, 1, viewGenera)" in rows
    place = read("web/overview-body.jsp")
    assert "</span> additional specimens)" not in place
    assert 'placeImages.labelOnlySpecimens == 1 ? "specimen" : "specimens"' in place
    search = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert 'taxonList.size() + " " + Rank.getPluralRank(resultRank)' not in search
    assert "SearchLinks.listHeading(resultRank, taxonList == null ? null : taxonList.size(), resultSetSize)" in search
    assert "Rank.getRankLabel(resultRank, taxa)" in read("src/org/calacademy/antweb/search/SearchLinks.java")


def test_03_map_numbers_line():
    java = read("src/org/calacademy/antweb/Map.java")
    assert "public static String subtitleHtml(String subtitle)" in java
    assert "of them mappable" in java and "Formatter.commaFormat" in java
    assert "title='Mappable: localities with coordinates" in java
    include = read("web/maps/googleMapInclude.jsp")
    assert '"<h3>" + map.getSubtitle() + "</h3>"' not in include
    assert "Map.subtitleHtml(map.getSubtitle())" in include


def test_04_no_elevation_unit_without_an_elevation():
    rows = read("web/specimenReport.jsp")
    assert 'Elevation: <%= Html.esc(Utility.notBlankValue(thisChild.getElevation())) %>m</span>' not in rows
    assert "if (Utility.notBlank(thisChild.getElevation())) {" in rows
    for rel, bean in (("web/specimen-body.jsp", "specimen"), ("web/locality-body.jsp", "locality"), ("web/collection-body.jsp", "locality")):
        src = read(rel)
        assert '(%s.getElevation() != null) ? "m" : ""' % bean not in src, rel
        assert 'Utility.notBlank(%s.getElevation()) ? "m" : ""' % bean in src, rel


def test_05_cached_note_for_administrators_only():
    src = read("web/dynamicMap-body.jsp")
    assert "Log in as curator to refresh." not in src
    note = src[src.index("String cacheNote"):src.index("boolean isLocality")]
    # with the taxon pages' fix of the same day: only for a map that was kept from an earlier request
    assert "if (map.getCached() != null && !justCached && LoginMgr.isAdmin(request)) {" in note


def test_06_message_page_title_and_mark():
    for rel in ("web/common/message.jsp", "web/common/unboldMessage.jsp", "web/curate/adminMessage.jsp"):
        src = read(rel)
        assert 'header = "message..."' not in src, rel
        assert 'header = "AntWeb"' in src and 'request.setAttribute("awMessagePage", Boolean.TRUE)' in src, rel
    for rel in ("web/common/message-body.jsp", "web/common/unboldMessage-body.jsp"):
        src = read(rel)
        assert 'request.getAttribute("awMessagePage")' in src and 'id="aw-message-page"' in src, rel
    # the e2e helpers know the message page by its mark (and by the old title while a server still has it)
    for rel in ("tests/e2e/antweb.py", "tests/e2e/linkcheck.py"):
        assert 'id="aw-message-page"' in read(rel), rel
    assert "MESSAGE_PAGE_MARK in body" in read("tests/e2e/antweb.py")


def test_06_map_and_field_guide_titles():
    page = read("web/dynamicMap.jsp")
    assert '"Selected Results"' not in page and '+ " from AntWeb"' not in page
    for part in ('"Map - AntWeb"', '"Map of " + mapOf + " - AntWeb"', '"selected results"', '"mapOfSelection"'):
        assert part in page, part
    assert 'request.setAttribute("mapOfSelection"' in read("src/org/calacademy/antweb/search/MapResultsAction.java")
    guide = read("web/search/fieldGuide-body.jsp")
    assert '"Field Guide of Selected Results"' not in guide
    assert '"Field guide of selected results"' in guide and '"Field guide"' in guide and '"fieldGuideOfSelection"' in guide
    assert 'request.setAttribute("fieldGuideOfSelection"' in read("src/org/calacademy/antweb/search/FieldGuideResultsAction.java")


def test_07_about_and_tools_examples():
    about = read("web/about-body.jsp")
    for old in ("page.do?name=california", "mapComparison.do", "Images and and", "managed by AntCat.org\n", "managed by AntCat.org\r\n"):
        assert old not in about, old
    for new in ("https://www.antweb.org/country.do?name=Madagascar", "https://www.antweb.org/fieldGuide.do?countryName=Madagascar&amp;rank=genus",
                "https://www.antweb.org/bigMap.do?taxonName=amblyoponinaeadetomyrma&amp;project=allantwebants",
                "Images and collection data", "managed by AntCat.org."):
        assert new in about, new
    # every example address is shown as its own link text
    for href, text in re.findall(r'<a href="(https://www\.antweb\.org/[^"]+)"><span><span style="text-decoration:underline">([^<]+)</span>', about):
        assert href == text, (href, text)
    tools = read("web/tools-body.jsp")
    assert "/description.do?rank=genus&genus=aphaenogaster&project=californiaants\">maps on AntWeb" not in tools
    assert "/bigMap.do?taxonName=myrmicinaeaphaenogaster&project=allantwebants\">maps on AntWeb</a>" in tools


def test_08_site_name_is_written_antweb():
    lists = read("web/overviews-body.jsp")
    # the two pie footers ("Source: Data submitted to AntWeb.org") left with the pies on 2026-12-29 (bars, PlaceCharts)
    assert "Antweb.org" not in lists
    assert "maintaining Antweb." not in read("web/team/staff.jsp") and "maintaining AntWeb." in read("web/team/staff.jsp")
    specimen = read("src/org/calacademy/antweb/SpecimenAction.java")
    # the sentence that named "All Antweb" is gone: a missing specimen gets the not-found page (util.NotFound)
    assert "All Antweb" not in specimen and "NotFound.specimen(code)" in specimen
    assert "Antweb" not in read("src/org/calacademy/antweb/util/NotFound.java").replace("AntwebProps", "").replace("antweb.", "")
    liked = read("src/org/calacademy/antweb/util/ListAction.java")
    assert '"Favorite images as selected by the curators of AntWeb.org."' in liked
    assert "making the antweb data" not in read("web/documentation/api/apiV3_1-body.jsp")


def test_09_compare_chooser_gap_before_the_counter():
    src = read("web/search/compareImages-body.jsp")
    rule = re.search(r"#ci_chooser #ci_chosen_count \{([^}]*)\}", src)
    assert rule and "margin:8px 0 0 12px" in rule.group(1), rule and rule.group(1)


def test_10_download_popups():
    # web/search/download_results.jsp is gone: Download of a search is a direct link since the result views' tool bar
    assert not os.path.exists(os.path.join(ROOT, "web/search/download_results.jsp"))
    for rel in ("web/common/data_download_overlay.jsp", "web/common/overviewHeading.jsp"):
        src = read(rel)
        assert "Right-click and save to your desktop" not in src, rel
        assert "click the link, or right-click it and save the file.</p>" in src, rel
    heading = read("web/common/overviewHeading.jsp")
    assert "<li>&middot; <a" not in heading and 'target="new">Download the tab-delimited file</a></li>' in heading
    for rel in ("src/org/calacademy/antweb/search/SearchListAction.java", "src/org/calacademy/antweb/util/SpecimenListAction.java"):
        src = read(rel)
        assert "Tab-delimited data" not in src and "&middot;" not in src, rel
        assert '\\" target=\\"new\\">Download the tab-delimited file</a>' in src, rel


def test_11_list_headings_have_no_colon():
    assert "<h1><%= heading %></h1>" in read("web/overviews-body.jsp")
    assert "<h1>Curators</h1>" in read("web/curators-body.jsp")
    assert "<h1>Specimen Contributors</h1>" in read("web/groups-body.jsp")
    assert "<h1>Artists (Photographers)</h1>" in read("web/artists-body.jsp")


def test_12_thousands_separators():
    lists = read("web/overviews-body.jsp")
    for getter in ("getValidSpeciesCount", "getSpecimenCount", "getImageCount"):
        assert '"<td>" + overview.%s()' % getter not in lists and '"" + overview.%s())' % getter not in lists, getter
        assert "Formatter.commaFormat(overview.%s())" % getter in lists, getter
    search = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert '" (from " + resultSetSize + " specimens)."' not in search and 'resultSetSize + " specimens" + greaterThanModifier' not in search
    # the heading of a list by taxon is written by SearchLinks.listHeading since 22 Dec 2026 (lower case nouns)
    assert search.count("Formatter.commaFormat(resultSetSize)") == 1 and "SearchLinks.listHeading(" in search
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert "Formatter.commaFormat(taxa)" in links and "Formatter.commaFormat(specimens)" in links


def test_13_status_page_text():
    src = read("web/common/statusDisplayPage.jsp")
    assert "Antcat" not in src and "<h3><u>AntCat Taxon Statuses</u></h3>" in src
    assert "in it's name" not in src and "in its name" in src


def test_14_api_page_text():
    src = read("web/documentation/api/apiV3_1-body.jsp")
    assert "programatic" not in src and "an Json" not in src
    assert "allows for programmatic access to the AntWeb database, making the AntWeb data available to the public in a JSON format." in src


def test_no_em_dash_or_nightly_in_the_changed_text():
    for rel in ("web/about-body.jsp", "web/tools-body.jsp", "web/dynamicMap.jsp", "web/common/message.jsp"):
        src = read(rel)
        assert "\u2014" not in src and "&mdash;" not in src, rel


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok   " + name)
            except AssertionError as e:
                failed += 1
                print("FAIL " + name + ": " + str(e)[:300])
    print("%d failed" % failed if failed else "all passed")
    sys.exit(1 if failed else 0)
