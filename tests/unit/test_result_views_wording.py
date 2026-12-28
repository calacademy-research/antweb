#!/usr/bin/env python3
"""The words at the top of a search's result views (wording review approved by Brian Fisher, 22 Dec 2026).

Specimens, Species list, View images, Map, Compare images and Field guide: one word for one thing ("localities",
"species" for counts and "names" only for what was typed or ticked), no count said twice, no zero parts, buttons
that say what they do. This reads the sources, each text where it is written; the Java rules are in ResultViewsTest,
TaxonTableTest and FieldGuideOptionsTest, the pages in tests/e2e.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


COMPARE = ("web", "search", "compareImages-body.jsp")
BAR = ("web", "search", "compareImagesLink.jsp")
BY_TAXON = ("web", "search", "advancedSearchResultsByTaxon-body.jsp")
GUIDE = ("web", "search", "fieldGuide-body.jsp")


def test_1_view_pills_have_no_numbers_and_caste_pills_a_tooltip():
    page = read(*COMPARE)
    # the View buttons are drawn without their count; the Caste buttons keep it and say what it counts
    assert "buttons(document.getElementById('ci_views'), VIEWS, 'view', state.view, false," in page
    assert "buttons(document.getElementById('ci_castes'), CASTES, 'caste', state.caste, true," in page
    assert "' with images'" in page and "function casteCountTitle(" in page
    assert "specimens with images" in page or "' specimens') + ' with images'" in page


def test_2_the_field_guide_heading_is_always_field_guide():
    page = read(*GUIDE)
    assert "Field guide of the ticked species" not in page
    assert 'search_title = "Field guide";' in page


def test_3_the_ticked_notice_leads_back_with_show_all_species():
    bar = read(*BAR)
    assert "Back to all species of the search" not in bar
    # the number of species of the whole search is not known on a view of the ticked names without a query: no number
    assert re.search(r'<a id="back_to_all" [^\n]*?href="<%= [^\n]*? %>">Show all taxa of the search</a>', bar), "no Show all species of the search link"


def test_4_the_map_says_map_points():
    java = read("src", "org", "calacademy", "antweb", "Map.java")
    assert '%s on the map' not in java and "drawn once at each place" not in java
    assert "One dot per map point, split where species share it." in java
    js = read("web", "maps", "sdk", "drawMap.js")
    assert '"map point" : "map points"' in js and '"site" : "sites"' not in js


def test_4b_the_map_heading_says_species_or_names_when_ticked():
    counts = read("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")
    assert "static String mapLead(int names, boolean ticked)" in counts
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    # (since 23 Dec 2026 the search's red flag option follows the ticked mark in the call)
    assert '"1".equals(request.getParameter("ticked")), AdvancedSearch.redFlagOptionUsed(' in action, "the map of a search does not say whether its names were ticked"


def test_5_the_from_switch():
    page = read(*COMPARE)
    m = re.search(r'<div class="ci_group" id="ci_from" role="group" aria-label="Images from" style="display:none">'
                  r'<span class="ci_label">From</span>'
                  r'<button type="button" id="ci_from_search" data-from="search" aria-pressed="false" title="[^"]*">This search</button>'
                  r'<button type="button" id="ci_from_all" data-from="all" aria-pressed="false" title="[^"]*">All of AntWeb</button></div>', page)
    assert m, "no From switch: This search | All of AntWeb"
    assert "All AntWeb</button>" not in page and "This search only</button>" not in page
    assert "'ci_insearch', 'in this search')" in page and "'ci_insearch', 'this search')" not in page
    assert "'Images from all of AntWeb" in page and "a specimen this search finds is marked \"in this search\".'" in page
    assert "'Images of the specimens this search finds.'" in page
    assert "Species of this search; images from" not in page
    # the default is still all of AntWeb: only the other choice is written into the address
    assert "if (mine === 'search' || data.imagesFromExplicit) q += (q ? '&' : '?') + 'imagesFrom=' + mine;" in page


def test_6_the_column_says_workers_of_imaged_specimens():
    page = read(*COMPARE)
    assert "function castePlural(" in page
    assert "' imaged specimen'" in page and "' imaged specimens'" in page
    assert "(ns === 1 ? ' specimen' : ' specimens') + ' of '" not in page


def test_7_the_buttons_say_ticked():
    bar = read(*BAR)
    # since the visitor review of 22 Dec 2026 the buttons keep their labels (a longer label made the tool bar wrap and
    # the rows jump); the species list's controls row says "3 ticked: the buttons above now show only these."
    assert "' ticked)'" not in bar and "' ticked: the buttons above now show only these.'" in bar


def test_8_9_view_images_sorted_line_and_help():
    page = read(*COMPARE)
    # at the right end of the row of controls since 22 Dec 2026, without a full stop
    assert "'Sorted by name, then code'" in page and "By name, then code." not in page
    assert "'One row per specimen. '" in page and "One row a specimen." not in page


def test_11_lower_case_nouns_in_the_headings():
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    assert "public static String listHeading(" in links
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "SearchLinks.listHeading(" in action
    specimens = read("web", "search", "advancedSearchResults-body.jsp")
    assert "<%= showingHtml %> specimens<%" in specimens and "<%= showingHtml %> Specimens" not in specimens


def test_12_zoom_all_to_one_part():
    page = read(*COMPARE)
    assert "Zoom to an area" not in page.replace("/* Zoom to an area (2026-12-15", "")
    assert page.count("Zoom all to one part") >= 3   # the button, its help, the script that puts the label back


def test_13_download_the_n_specimen_records():
    bar = read(*BAR)
    """Since 22 Dec 2026 the tool bar's Download gives the specimen records on every view, so the second link
    "Download the 463 specimen records" is gone; the species list links its table: "Download this table"."""
    assert ">Download specimen records<" not in bar and "Download the " not in bar
    assert "ResultCounts.downloadTitle(ciTotal, ciCap)" in bar
    assert ">Download this table</a>" in read(*BY_TAXON)


def test_14_no_source_in_the_status_icon_title():
    for name in os.listdir(os.path.join(ROOT, "web", "common")):
        if name.startswith("statusDisplay") and name.endswith(".jsp"):
            assert "Source = " not in read("web", "common", name), name
    core = read("web", "common", "statusDisplayCore.jsp")
    assert 'title="Valid name<%= ' in core, "the title would end in spaces when there is no note"


def test_15_the_chooser_line():
    page = read(*COMPARE)
    assert "This search has ' + list.length" not in page and "Choose up to" not in page
    assert "(fromAll ? ' in all of AntWeb' : '')" in page
    assert "'Tick up to ' + max + ' taxa to compare side by side." in page


def test_a_the_ticked_list_shows_its_rows_ticked():
    page = read(*BY_TAXON)
    assert 'boolean ttTicked = "1".equals(request.getParameter("ticked"));' in page
    assert 'name="chosen" value="<bean:write name="index"/>"<%= ttTicked ? " checked" : "" %>' in page
    assert "ResultCounts.untickedHint(resultRank)" in page   # what a tick does there, in words that are true
    assert ": ResultCounts.tickHint(resultRank);" in page   # "Tick species, ..."; "Tick genera, ..." on a list by genus (24 Dec 2026)
    # the ticked view has its own stored ticks (its names differ from the whole search's); with none stored yet its
    # rows stay ticked, and the stored ticks of the whole list are not touched
    assert "var TICKED_VIEW = <%= ttTicked %>;" in page
    assert "if (stored === null && TICKED_VIEW)" in page
    bar = read("web", "search", "compareImagesLink.jsp")   # the key of the ticks: one rule, in the tool bar (tbTicksKey)
    assert '"ticked"' in bar[bar.index("var VIEW = ["):bar.index("var SHOWN")] and "var key = tbTicksKey(location.search);" in page


def test_b_the_field_guide_opens_on_every_name_with_a_count_line():
    java = read("src", "org", "calacademy", "antweb", "search", "FieldGuideOptions.java")
    assert "CompareImages.namesChoice(namesView != null ? namesView : fgNames)" in java   # none: every name (27 Dec 2026, D-715)
    assert "public static String countLine(" in java
    page = read(*GUIDE)
    assert 'id="fg_counts"' in page
    assert page.index('id="fg_counts"') < page.index('id="fg_options"')
    assert page.index('/search/resultTop.jsp') < page.index('id="fg_counts"')
    # the line says what the guide shows (22 Dec 2026): "10 valid species of 27 species", and the switch Names
    # ("of 27 names" until the audit rows of 23 Dec 2026: the number of species of the other views, speciesOfViews)
    assert 'ResultCounts.fieldGuide(namesOfSearch, namedOfSearch, speciesOfSearch, options.names, options.imagedOnly, speciesOfViews, taxaOfSearch)' in read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'id="fg_hint"' in page and 'request.getAttribute("fieldGuideHint")' in page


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
