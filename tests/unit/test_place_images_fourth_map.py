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


def place_page():
    """The body of a place's Images tab with the two shared pieces where it includes them (2026-12-27: the switch and the
    script of the small maps are also on a taxon's Images tab)."""
    page = read("web", "taxonomicPageImages-body.jsp")
    for include, piece in (('<%@ include file="/common/fourthImageSwitch.jsp" %>', "fourthImageSwitch.jsp"),
                           ('<jsp:include page="/common/rowMaps.jsp" />', "rowMaps.jsp")):
        assert page.count(include) == 1, include
        page = page.replace(include, read("web", "common", piece))
    return page


def test_switch_is_on_the_images_tab_with_view_images_words():
    page = place_page()
    assert 'id="fourth_image"' in page and "Fourth image:" in page
    assert 'id="fourth_label"' in page and ">Label</a>" in page
    assert 'id="fourth_map"' in page and "ImageRowMaps.mapLabel(" in page
    # the same words as View images' fourth column
    view = read("web", "search", "compareImages-body.jsp")
    assert "'Label'" in view and "'Map of species'" in view
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert '"Map of species"' in java and '"Map of genus"' in java


def test_choice_is_a_parameter_of_the_address_default_label():
    page = place_page()
    assert 'request.getParameter(ImageRowMaps.FOURTH)' in page
    assert 'getTargetMinusParam(request, ImageRowMaps.FOURTH)' in page
    # the label link names no parameter: Label is the default; it keeps the Shot of the address
    assert re.search(r'id="fourth_label"[^>]*href="<%= Html\.escAttr\(fourthLabelTarget\) %>"', page), "the Label link is the address without fourth="
    assert "fourthNone ? ImageRowMaps.labelTarget(fourthTarget) : fourthTarget" in page and "|| fourthNone ? \"\" : fourthOn" in page, \
        "with one image a name no choice is marked, and Label opens Shot All"
    assert "session" not in page.split('id="fourth_image"')[1].split("</div>")[0]


def test_switch_is_shown_for_every_shot_and_the_map_choice_turns_shot_to_all():
    """2026-12-22 (visitor on staging): the switch only appeared after Shot was set to All, and the default Shot is
    Head, so nobody found it. It is shown on the species and genus views whatever the Shot; choosing the map opens
    Shot All with the map (imgView=a&fourth=map), choosing Label keeps the Shot."""
    page = place_page()
    assert "ImageRowMaps.switchOffered(pageRank, fourthPlace)" in page
    assert "ImageRowMaps.offered(thumb_choice, pageRank, fourthPlace)" not in page.split('id="fourth_image"')[0][-1500:], \
        "the switch still waits for Shot All"
    assert re.search(r'id="fourth_map"[^>]*href="<%= Html\.escAttr\(fourthMapTarget\) %>"', page)
    assert 'ImageRowMaps.mapTarget(' in page
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert '"imgView=a&fourth="' in java
    assert "public static boolean switchOffered(String rank, String placeCondition)" in java
    # the maps themselves are still read and drawn in Shot All only
    assert 'return "a".equals(shot) && switchOffered(rank, placeCondition);' in java


def test_species_and_genera_links_keep_the_shot_and_the_fourth_image():
    """2026-12-22: going from Species to Genera reset Shot to Head and lost the map."""
    head = read("web", "common", "overviewHeading.jsp")
    assert "ImageRowMaps.keep(request.getParameter(PageScope.IMG_VIEW), request.getParameter(ImageRowMaps.FOURTH))" in head
    for rank in ("genus", "species"):
        assert re.search(r'id="images_menu_%s" href="[^"]*/taxonomicPage\.do\?rank=%s&[^"\n]*&images=true[^"\n]*ohImagesKeep' % (rank, rank), head), rank
    sub = re.search(r'<a [^\n]*taxonomicPage\.do\?rank=subfamily&[^"\n]*&images=true[^"\n]*"', head).group(0)
    assert "ohImagesKeep" not in sub, "the subfamily view has no map: nothing of it is kept"


def test_action_reads_the_maps_once_for_the_page():
    action = read("src", "org", "calacademy", "antweb", "TaxaPageAction.java")
    assert action.count("ImageRowMaps.load(") == 1
    assert 'request.setAttribute("rowMapsJson"' in action
    # only when the address asks for the map and the switch is offered
    assert "ImageRowMaps.shown(" in action and "ImageRowMaps.offered(" in action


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
    place = place_page()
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
    place = place_page()
    assert 'class="fourth_switch"' in place


def test_page_says_when_a_map_is_missing_and_why():
    place = place_page()
    assert "No georeferenced specimens here" in place
    # the words of a row left out are in smallMap.js since 2026-12-22 (tests/unit/test_small_map_not_shown.py)
    assert "AntwebSmallMap.NOT_SHOWN" in place and "Map not shown here" in read("web", "common", "smallMap.js")


def test_flow_doc_describes_it():
    doc = read("docs", "flows", "places.md")
    assert "fourth=map" in doc and "ImageRowMaps" in doc


# ---------------------------------------------------------------------------------------------------------------
# 2026-12-22, Brian Fisher on production: "maps are ugly - too much white space and what about the map of specimen?"
# The map was 225 x 169 px in the top left of a 233 px tile, "Bigger map" a line under it, the rest white.

def _rule(css, selector):
    """The declarations of the rules whose selector list holds exactly this selector."""
    out = []
    for sel, body in re.findall(r"([^{}]+)\{([^{}]*)\}", re.sub(r"/\*.*?\*/", "", css, flags=re.S)):
        if selector in [x.strip() for x in sel.split(",")]:
            out.append(body)
    return ";".join(out)


def test_map_fills_its_tile():
    css = read("web", "common", "smallMap.css")
    box = _rule(css, ".row_map_cell .row_map")
    assert box, "no rule for the map box in its tile"
    assert not re.search(r"(?<![-\w])(width|height)\s*:\s*\d+px", box), "the map has a fixed size in pixels: " + box
    assert re.search(r"(?<![-\w])width\s*:\s*100%", box) and re.search(r"(?<![-\w])height\s*:\s*100%", box), box
    assert "position:absolute" in box.replace(" ", ""), "the map covers the tile edge to edge"
    cell = _rule(css, ".slide.row_map_cell")
    flat = cell.replace(" ", "")
    # the tile keeps the size of the photograph tiles (.slide.medium, and its phone rule in responsive.css): no size here
    assert "position:relative" in flat and "padding:0" in flat and "display:block" in flat, cell
    assert not re.search(r"(?<![-\w])(width|height)\s*:", cell), "the map tile sets its own size: " + cell
    assert "225px" not in css and "169px" not in css
    js = read("web", "common", "smallMap.js")
    assert "invalidateSize" in js, "Leaflet is told the box's size after layout"


def test_bigger_map_is_a_pill_over_the_map():
    css = read("web", "common", "smallMap.css")
    link = _rule(css, ".row_map_cell .row_map_link").replace(" ", "")
    assert "position:absolute" in link and "z-index" in link, link
    pill = _rule(css, ".row_map_cell .row_map_link a").replace(" ", "")
    assert "background:#fff" in pill and "border-radius" in pill, pill
    cell = read("web", "taxonChildImageSet.jsp")
    tile = cell.split('row_map_cell">')[1].split("<%          }")[0]
    inside = tile[:tile.rindex("</div>")]   # up to the tile's own closing tag
    assert inside.count("<div") == inside.count("</div>") == 2 and "Bigger map" in inside, "Bigger map is inside the map tile"
    # the controls stay clear of the places: a margin for them in the fit, a compact attribution
    js = read("web", "common", "smallMap.js")
    assert "paddingTopLeft" in js and "paddingBottomRight" in js
    assert "setPrefix(false)" in js and "OpenStreetMap" in js


def test_zoom_is_capped_so_the_surroundings_show():
    js = read("web", "common", "smallMap.js")
    assert re.search(r"maxZoom:\s*o\.zoomMax \|\| POINTS_ZOOM_MAX", js) and "var POINTS_ZOOM_MAX = 8;" in js, "several places close together are not fitted closer than zoom 8"
    place = place_page()
    assert "zoomOne: anywhere ? 5 : 8" in place, "one place of a species: zoom 8, as the small maps of taxon pages (drawMap.js ONE_PLACE_ZOOM)"
    assert "zoomOne: anywhere ? 5 : 6" in place, "the specimen's place: zoom 6, as View images' map of the specimen"
    assert "ONE_PLACE_ZOOM = 8" in read("web", "maps", "sdk", "drawMap.js")


def test_three_choices_label_map_of_specimen_map_of_species():
    page = place_page()
    ids = re.findall(r'<a id="(fourth_\w+)"', page)
    assert ids == ["fourth_label", "fourth_specimen", "fourth_map"], ids
    assert "ImageRowMaps.SPECIMEN_LABEL" in page and "ImageRowMaps.mapLabel(" in page
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert 'SPECIMEN_LABEL = "Map of specimen"' in java
    view = read("web", "search", "compareImages-body.jsp")
    assert "'Map of specimen'" in view, "the words of View images"
    assert 'ImageRowMaps.mapTarget(fourthTarget, ImageRowMaps.SPECIMEN)' in page
    assert "No coordinates for this specimen" in page
    cell = read("web", "taxonChildImageSet.jsp")
    assert "bigMap.do?specimen=" in cell, "Bigger map of a specimen's map is the specimen's map"


def test_specimen_points_cost_one_query_a_page():
    action = read("src", "org", "calacademy", "antweb", "TaxaPageAction.java")
    assert action.count("ImageRowMaps.loadSpecimens(") == 1
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    body = java.split("public static Points loadSpecimens(")[1].split("\n    }\n")[0]
    assert body.count("executeQuery(") == 1 and "for (" not in body.split("executeQuery(")[0], "one query, not one a row"
    cell = read("web", "taxonChildImageSet.jsp")
    assert "executeQuery" not in cell and "getConnection" not in cell


def test_flow_doc_describes_the_specimen_map():
    doc = read("docs", "flows", "places.md")
    assert "fourth=specimen" in doc and "Map of specimen" in doc


def test_small_place_is_the_view_of_every_map_of_the_page():
    # 2026-12-22 (Mayotte: the island tiny in open sea at zoom 8): a small place's stored box is the view of every map
    java = read("src", "org", "calacademy", "antweb", "ImageRowMaps.java")
    assert "public static final double SMALL_PLACE_MAX_DEGREES = 8;" in java, "the threshold is one named constant"
    assert java.count("SMALL_PLACE_MAX_DEGREES") >= 2
    action = read("src", "org", "calacademy", "antweb", "TaxaPageAction.java")
    assert action.count("ImageRowMaps.placeViewJson(ImageRowMaps.placeBox(overview))") == 1
    assert '"rowMapsView"' in action
    # only for the map of the species or genus, never for the map of the specimen
    block = action.split('"rowMapsView"')[0].rsplit("if (", 1)[1]
    assert "ImageRowMaps.MAP.equals(rowMapsKind)" in block, block
    # no query: the box is the one stored with the place, which the site keeps in memory
    for fn in ("placeBox", "placeView", "placeViewJson"):
        body = java.split("public static ", 1)[1]
        body = [b for b in java.split("    public static ") if re.match(r"\S+ " + fn + r"\(", b)][0]
        assert "executeQuery" not in body and "Connection" not in body and "Db." not in body, fn


def test_page_passes_one_view_and_the_script_uses_it_only_when_given():
    page = place_page()
    assert page.count('request.getAttribute("rowMapsView")') == 1, "the view is read once for the page"
    assert "var placeView = " in page
    assert re.search(r"AntwebSmallMap\.draw\(box, \{ points: pts, zoomOne: anywhere \? 5 : 8, view: placeView \}\)", page), "every species or genus map gets the same view"
    assert re.search(r"if \(pts && pts\.length && ofSpecimen\) \{ AntwebSmallMap\.draw\(box, \{ points: \[\], marker: pts\[0\], markerTip: key\.toUpperCase\(\), zoomOne: anywhere \? 5 : 6 \}\)", page), \
        "the map of the specimen is as before: no view"
    # View images does not pass a view: its maps are as before
    assert "view:" not in read("web", "search", "compareImages-body.jsp").split("AntwebSmallMap.draw(")[1].split("\n")[0]
    js = read("web", "common", "smallMap.js")
    assert "var PLACE_ZOOM_MAX = 11;" in js and "var POINTS_ZOOM_MAX = 8;" in js, "the caps are named"
    assert "maxZoom: o.zoomMax || POINTS_ZOOM_MAX" in js, "without a view: the fit of the points, not closer than zoom 8"
    fit = js.split("function fit()")[1].split("\n      }\n")[0]
    assert re.search(r"if \(o\.view\) \{[^}]*maxZoom: PLACE_ZOOM_MAX", fit), "with a view: the place, not closer than zoom 11"
    assert fit.index("if (o.view)") < fit.index("b.length === 1"), "the view comes before the rules of the points"
    # a point outside the box is in the view too
    assert re.search(r"L\.latLngBounds\(o\.view\)", js) and ".extend(" in js
    # the map object is on its box, for tests and the console
    assert "box._antwebMap = map" in js


def test_flow_doc_describes_the_place_view():
    doc = read("docs", "flows", "places.md")
    assert "SMALL_PLACE_MAX_DEGREES" in doc and "PLACE_ZOOM_MAX" in doc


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
