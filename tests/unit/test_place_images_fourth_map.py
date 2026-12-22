#!/usr/bin/env python3
"""The Images tab of a place, Shot "All": "Fourth image: Label | Map of species" (Brian Fisher, 2026-12-22).

From the place page of Mayotte: each row of the species and genus image views shows head, profile, dorsal and the
label; a switch puts a small map of the row's species (or genus) within the place in the label's place. The choice
is in the address (fourth=map; Label by default), offered on species and genus views only. The words and the look
are those of View images' fourth column (one stylesheet, one script for the small maps), and the maps of a page come
from one query (ImageRowMaps). This reads the sources; the logic is in ImageRowMapsTest, the page in
tests/e2e/test_compare_images.py.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def test_switch_is_on_the_images_tab_with_view_images_words():
    page = read("web", "taxonomicPageImages-body.jsp")
    assert 'id="fourth_image"' in page and "Fourth image:" in page
    assert 'id="fourth_label"' in page and ">Label</a>" in page
    assert 'id="fourth_map"' in page and "ImageRowMaps.mapLabel(" in page
    # the same words as View images' fourth column
    view = read("web", "search", "compareImages-body.jsp")
    assert "'Label'" in view and "'Map of species'" in view
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert '"Map of species"' in java and '"Map of genus"' in java


def test_choice_is_a_parameter_of_the_address_default_label():
    page = read("web", "taxonomicPageImages-body.jsp")
    assert 'ImageRowMaps.fourth(request.getParameter(ImageRowMaps.FOURTH))' in page
    assert 'getTargetMinusParam(request, ImageRowMaps.FOURTH)' in page
    # the label link names no parameter: Label is the default; it keeps the Shot of the address
    assert re.search(r'id="fourth_label"[^>]*href="<%= Html\.escAttr\(fourthTarget\) %>"', page), "the Label link is the address without fourth="
    assert "session" not in page.split('id="fourth_image"')[1].split("</div>")[0]


def test_switch_is_shown_for_every_shot_and_the_map_choice_turns_shot_to_all():
    """2026-12-22 (visitor on staging): the switch only appeared after Shot was set to All, and the default Shot is
    Head, so nobody found it. It is shown on the species and genus views whatever the Shot; choosing the map opens
    Shot All with the map (imgView=a&fourth=map), choosing Label keeps the Shot."""
    page = read("web", "taxonomicPageImages-body.jsp")
    assert "ImageRowMaps.switchOffered(pageRank, fourthPlace)" in page
    assert "ImageRowMaps.offered(thumb_choice, pageRank, fourthPlace)" not in page.split('id="fourth_image"')[0][-1500:], \
        "the switch still waits for Shot All"
    assert re.search(r'id="fourth_map"[^>]*href="<%= Html\.escAttr\(fourthMapTarget\) %>"', page)
    assert 'ImageRowMaps.mapTarget(' in page
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert '"&imgView=a&fourth=map"' in java
    assert "public static boolean switchOffered(String rank, String placeCondition)" in java
    # the maps themselves are still read and drawn in Shot All only
    assert 'return "a".equals(shot) && switchOffered(rank, placeCondition);' in java


def test_species_and_genera_links_keep_the_shot_and_the_fourth_image():
    """2026-12-22: going from Species to Genera reset Shot to Head and lost the map."""
    head = read("web", "common", "overviewHeading.jsp")
    assert "ImageRowMaps.keep(request.getParameter(PageScope.IMG_VIEW), request.getParameter(ImageRowMaps.FOURTH))" in head
    for rank in ("genus", "species"):
        assert re.search(r'id="images_menu_%s"[^>]*taxonomicPage\.do\?rank=%s&[^"]*&images=true[^"]*ohImagesKeep' % (rank, rank), head), rank
    sub = re.search(r'<a [^>]*taxonomicPage\.do\?rank=subfamily&[^"]*&images=true[^"]*"', head).group(0)
    assert "ohImagesKeep" not in sub, "the subfamily view has no map: nothing of it is kept"


def test_action_reads_the_maps_once_for_the_page():
    action = read("src", "org", "calacademy", "antweb", "TaxaPageAction.java")
    assert action.count("ImageRowMaps.load(") == 1
    assert 'request.setAttribute("rowMapsJson"' in action
    # only when the address asks for the map and the switch is offered
    assert "ImageRowMaps.MAP.equals(ImageRowMaps.fourth(" in action and "ImageRowMaps.offered(" in action


def test_row_keeps_head_profile_dorsal_and_gets_a_map_cell():
    cell = read("web", "taxonChildImageSet.jsp")
    assert "ImageRowMaps.antShots(" in cell
    assert 'class="row_map"' in cell and "data-key=" in cell
    assert "ImageRowMaps.key(" in cell
    # a link to the big map of the taxon in the place
    assert "bigMap.do?taxonName=" in cell and "Bigger map" in cell


def test_small_maps_are_one_script_shared_with_view_images():
    js = read("web", "common", "smallMap.js")
    assert "AntwebSmallMap" in js and "IntersectionObserver" in js and "leaflet" in js
    assert "legend" not in js.lower(), "a small map has no legend"
    view = read("web", "search", "compareImages-body.jsp")
    place = read("web", "taxonomicPageImages-body.jsp")
    for name, src in (("View images", view), ("the place's Images tab", place)):
        assert 'Asset.url(application, "/common/smallMap.js")' in src, name + " loads the shared small map script"
        assert 'Asset.url(application, "/common/smallMap.css")' in src, name + " loads the shared style"
        assert "AntwebSmallMap.draw(" in src, name
    assert "unpkg.com/leaflet" not in view, "View images loads Leaflet through the shared script"


def test_switch_looks_the_same_on_both_pages():
    css = read("web", "common", "smallMap.css")
    assert ".fourth_switch" in css and 'aria-pressed="true"' in css and 'aria-current="true"' in css
    assert "flex-wrap" in css, "the switch wraps at phone width"
    view = read("web", "search", "compareImages-body.jsp")
    assert "sw.className = 'fourth_switch'" in view
    place = read("web", "taxonomicPageImages-body.jsp")
    assert 'class="fourth_switch"' in place


def test_page_says_when_a_map_is_missing_and_why():
    place = read("web", "taxonomicPageImages-body.jsp")
    assert "No georeferenced specimens here" in place
    assert "Map not loaded" in place


def test_flow_doc_describes_it():
    doc = read("docs", "flows", "places.md")
    assert "fourth=map" in doc and "ImageRowMaps" in doc


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError) as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
