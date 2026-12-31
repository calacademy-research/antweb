"""Taxon pages of every rank (description.do, browse.do, images.do, the taxon map, the old comparison tools): what
the reviewers of 2026-12-20 and 2026-12-21 found, each pinned here by reading the sources or by running the real
map script under Node (no server needed). The pure Java logic is tested by
test/org/calacademy/antweb/TaxonPagesTest.java, the pages on staging by tests/e2e/test_browser.py.

Run: python3 tests/unit/test_taxon_pages_review.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read()


# Runs web/maps/sdk/drawMap.js and web/maps/drawGoogleMap.js with a stand-in for Leaflet that records the options of
# the map and of every tile layer, each marker's popup and the legend's HTML.
MAP_JS = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const chain = () => { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o }); return o; };
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "", offsetWidth: 974 });
const rec = { tiles: [], mapOptions: [], popups: [], legends: [] };
const marker = () => { const m = { bindPopup(html) { rec.popups.push(html); return m; }, on() { return m; } }; return m; };
const L = {
  map: (el, options) => { rec.mapOptions.push(options || {}); return { setView() { return this; }, fitBounds() {}, invalidateSize() {}, setZoom() {}, getContainer: () => element() }; },
  tileLayer: (url, options) => { rec.tiles.push(options || {}); return chain(); },
  layerGroup: () => ({ addTo() { return this; }, addLayer() {} }),
  featureGroup: () => ({ getBounds: () => null }),
  circleMarker: () => marker(),
};
L.control = (options) => ({ addTo(map) { const div = this.onAdd && this.onAdd(map); if (div) rec.legends.push(div.innerHTML); return this; } });
L.control.layers = () => chain(); L.control.zoom = () => chain(); L.control.attribution = () => chain();
const sandbox = { L, console, setTimeout: () => 0,
  document: { createElement: element, head: { appendChild() {} }, body: { appendChild() {} }, getElementById: () => element(), addEventListener() {} } };
sandbox.window = sandbox;
vm.createContext(sandbox);
for (const f of ["web/maps/sdk/drawMap.js", "web/maps/drawGoogleMap.js"]) vm.runInContext(fs.readFileSync(path.join(process.argv[1], f), "utf8"), sandbox, { filename: f });
const out = {};
for (const [name, call] of Object.entries(JSON.parse(process.argv[2]))) {
  rec.tiles.length = rec.mapOptions.length = rec.popups.length = rec.legends.length = 0;
  let error = null;
  try { vm.runInContext(call, sandbox); } catch (e) { error = String(e); }
  out[name] = { tiles: rec.tiles.slice(), mapOptions: rec.mapOptions.slice(), popups: rec.popups.slice(), legends: rec.legends.slice(), error };
}
process.stdout.write(JSON.stringify(out));
"""


def run_maps(calls):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    out = subprocess.run([node, "-e", MAP_JS, ROOT, json.dumps(calls)], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def legend_names(legend_html):
    """The names of a legend, in order, without their tags and site counts."""
    rows = re.findall(r"<div>(.*?)</div>", legend_html)
    return [re.sub(r"\s*\(\d[\d,]* map points?\)$", "", re.sub(r"<[^>]+>", "", row)).strip() for row in rows]


DOMAIN = "'https://www.antweb.org/'"
# As Map.java writes a taxon map: names, codes, images, the site address, one line of detail per point, and what the
# legend lists.
SUBFAMILY_MAP = ("drawGoogleMapSpecimens('big', 'm1',new Array(1,2,3,4,5,6),new Array(1,2,3,4,5,6),"
                 "new Array('Solenopsis tennesseensis','Solenopsis geminata','Pheidole megacephala','Pheidole (indet)','Pheidole (indet)','Pheidole (indet)'),"
                 "new Array('c1','c2','c3','c4','c5','c6'),new Array('','','','','',''), " + DOMAIN + ", "
                 "new Array('Ranomafana, Madagascar. Collected 2019-03-04','','','','',''), 'genus');")
GENUS_MAP = SUBFAMILY_MAP.replace("'genus');", "'species');")
OLD_CALL = ("drawGoogleMapSpecimens('big', 'm2',new Array(1,2),new Array(1,2),new Array('Pheidole ala','Pheidole goavana'),"
            "new Array('c1','c2'),new Array('',''), " + DOMAIN + ");")


def test_map_legend_lists_genera_on_a_subfamily_map_and_indet_last():
    """Finding 2: the legend of the Myrmicinae map listed species ("Solenopsis tennesseensis"). A subfamily's map lists
    genera, a genus's map species; "(indet)" names come last whatever their number of sites."""
    r = run_maps({"subfamily": SUBFAMILY_MAP, "genus": GENUS_MAP, "old": OLD_CALL})
    for name in r:
        assert not r[name]["error"], (name, r[name]["error"])
    assert legend_names(r["subfamily"]["legends"][0]) == ["Pheidole", "Solenopsis"], r["subfamily"]["legends"]
    assert legend_names(r["genus"]["legends"][0]) == ["Pheidole megacephala", "Solenopsis geminata",
                                                    "Solenopsis tennesseensis", "Pheidole (indet)"], r["genus"]["legends"]
    assert legend_names(r["old"]["legends"][0]) == ["Pheidole ala", "Pheidole goavana"], "search maps keep their legend"


def test_map_popup_shows_locality_country_and_date():
    """Finding 15: a point's popup on a taxon map showed only the name and the code."""
    r = run_maps({"subfamily": SUBFAMILY_MAP, "old": OLD_CALL})
    first = [p for p in r["subfamily"]["popups"] if "specimen.do?name=c1" in p]
    assert first and "Ranomafana, Madagascar. Collected 2019-03-04" in first[0], r["subfamily"]["popups"]
    others = [p for p in r["subfamily"]["popups"] if "specimen.do?name=c1" not in p]
    assert others and not any("Collected" in p or "undefined" in p for p in others + r["old"]["popups"])
    java = read("src/org/calacademy/antweb/Map.java")
    assert "sp.localityname, sp.country, sp.adm1, sp.datecollectedstart" in java, "the map's own query carries the detail"
    assert java.count('getStatement(connection, "Map.setPoints(taxon)")') == 1, "no second query for the popups"


def test_map_does_not_repeat_the_world():
    """Finding 2: at low zoom the world repeated sideways (a second Africa beside the first, without dots)."""
    r = run_maps({"genus": GENUS_MAP})["genus"]
    assert r["tiles"] and all(t.get("noWrap") is True for t in r["tiles"]), r["tiles"]
    assert r["mapOptions"] and r["mapOptions"][0].get("maxBounds"), r["mapOptions"]


TAB_PAGES = ["web/taxonPage-body.jsp", "web/showBrowse-body.jsp", "web/imagePage-body.jsp", "web/dynamicMap-body.jsp",
             "web/comparison-body.jsp", "web/oneView-body.jsp", "web/mapComparison-body.jsp", "web/search/fieldGuide-body.jsp"]


def test_family_map_says_why_and_offers_the_subfamily_maps():
    """Finding 1: bigMap.do?taxonName=formicidae showed "*This map was cached. Refresh map." and a map of no height;
    "Map Subfamilies" a heading and nothing else. The family is not drawn on one map (Map.taxonSpecimensFromWhere
    needs a subfamily or a genus): the pages say so and link the subfamily maps; no button leads to an empty page."""
    action = read("src/org/calacademy/antweb/BigMapAction.java")
    assert "TaxonPages.MAP_TOO_LARGE" in action, "BigMapAction does not tell the page the family is not mapped"
    body = read("web/dynamicMap-body.jsp")
    assert 'id="map_too_large"' in body and "too many records to draw on one map" in body
    assert "bigMap.do?taxonName=" in body.split('id="map_too_large"')[1].split("</div>")[0], "no links to the subfamily maps"
    # the cache note only for a map that was cached (no map is cached since MapMgr was switched off)
    before_note = body[:body.index('cacheNote = "<b>*</b>This map was cached')]
    assert "if (map.getCached() != null && !justCached && LoginMgr.isAdmin(request)) {" in before_note[-400:], "the cache note is written for maps that were never cached"
    tools = read("web/common/pageToolLinks.jsp")
    link = tools[:tools.index("mapComparison.do?")].rstrip().split("<%")[-1]
    assert "Rank.FAMILY" in link, "the family page still offers the maps of its subfamilies (an empty page)"
    compare = read("web/mapComparison-body.jsp")
    assert 'id="map_too_large"' in compare, "mapComparison.do of the family shows a heading and nothing else"


def test_every_taxon_page_has_the_same_tabs():
    """Finding 8: the Map tab came and went from tab to tab (each page built its own row, each with its own rule), and
    the tool pages had a third header. One include draws the row; the actions say whether the taxon has a map."""
    tabs = read("web/common/taxonTabs.jsp")
    for tab in ("taxon_tab_overview", "taxon_tab_list", "taxon_tab_images", "taxon_tab_map"):
        assert 'id="%s"' % tab in tabs, tab
    assert "TaxonPages.HAS_MAP" in tabs
    for page in TAB_PAGES:
        body = read(page)
        assert '<%@ include file="/common/taxonTabs.jsp" %>' in body, page + " builds its own tab row"
        assert not re.search(r'<li><a[^>]*href="[^"]*(description|browse|images)\.do\?[^"]*">\s*(Overview|Images)</a></li>', body), \
            page + " still has a tab row of its own"
    for action in ("BrowseAction.java", "BigMapAction.java", "search/FieldGuideAction.java"):
        assert "TaxonPages.HAS_MAP" in read("src/org/calacademy/antweb/" + action), action + " does not say whether the taxon has a map"
    # the tool pages use the taxon title of the other tabs (status icon, author), not a header of their own
    for page in ("web/comparison-body.jsp", "web/search/fieldGuide-body.jsp"):
        assert '<%@ include file="/common/taxonTitle.jsp" %>' in read(page), page


def test_old_map_comparison_draws_a_map_when_it_scrolls_into_view():
    """Finding 10: mapComparison.do of Myrmicinae started 146 live maps at once."""
    inc = read("web/maps/googleMapInclude.jsp")
    lazy = inc[inc.index('if ("thirds".equals(object)) { %>\n<!-- One of many'):inc.index("<% } else { %>\n<!-- Run Leaflet")]
    assert "window.antwebLazyMap(" in lazy and "<%= googleMapFunction %>" in lazy, "the small maps of a comparison are drawn at page load"
    # the real script, with a stand-in for the browser: nothing is drawn until the map's box is seen, then once
    js = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
let seen = null; const drawn = [];
const sandbox = { console, setTimeout: (f) => { drawn.push("timer"); f(); },
  document: { readyState: "complete", addEventListener() {}, getElementById: (id) => ({ id }) },
  IntersectionObserver: function (cb) { this.observe = () => { seen = (hit) => cb([{ isIntersecting: hit }]); }; this.disconnect = () => { drawn.push("disconnect"); }; } };
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(process.argv[1], "web/maps/drawGoogleMap.js"), "utf8"), sandbox);
sandbox.antwebLazyMap("m1", () => drawn.push("draw"));
const atLoad = drawn.slice();
seen(false); const offScreen = drawn.slice();
seen(true); seen(true);
process.stdout.write(JSON.stringify({ atLoad, offScreen, after: drawn }));
"""
    out = subprocess.run([shutil.which("node"), "-e", js, ROOT], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    r = json.loads(out.stdout)
    assert r["atLoad"] == [] and r["offScreen"] == [], r
    assert r["after"].count("draw") == 1 and r["after"][:2] == ["disconnect", "draw"], r


def test_name_notes_replace_the_red_not_valid_note():
    """Finding 3: a synonym, a morphospecies and an "(indet)" name all showed a small red "Note: Not a Valid Taxon
    Name". Three plain notes at the top of the page instead (TaxonPages.nameNoteHtml), on the three tabs; no redirect."""
    note = read("web/common/nameNote.jsp")
    assert "TaxonPages.nameNoteHtml(" in note and "TaxonPages.nameKind(" in note
    for page in ("web/taxonPage-body.jsp", "web/showBrowse-body.jsp", "web/imagePage-body.jsp"):
        body = read(page)
        assert '<%@ include file="/common/nameNote.jsp" %>' in body, page
        assert body.index("/common/nameNote.jsp") < body.index("/common/taxonomicHierarchy.jsp"), page + ": the note is not at the top"
    flag = read("web/common/flagInclude.jsp")
    assert "taxon instanceof Specimen && taxon.addNotValidWarning()" in flag, "taxon pages show the note twice"
    # a specimen page has the same note, not the red one (26 Dec 2026, Joe MacGown's hybrids)
    assert '<%@ include file="/common/nameNote.jsp" %>' in flag and "color=red>Note</font>: Not a Valid Taxon Name" not in flag
    assert "TaxonPages.specimenNameNoteHtml(" in note
    overview = read("web/taxonPage-body.jsp")
    assert "<h2>Current Valid Name:</h2>" not in overview, "the current name is in the note at the top"
    assert "sendRedirect" not in note
    # old names without specimens offer no image or comparison tools; AntCat and Plazi links not on code names
    tools = read("web/common/pageToolLinks.jsp")
    assert "TaxonPages.hidesImageTools(" in tools
    assert "TaxonPages.inCatalogues(" in read("web/common/viewInAntCat.jsp")
    assert "TaxonPages.inCatalogues(" in read("web/common/siteNav.jsp")
    plazi = overview[overview.index("TreatmentBank search instead"):overview.index("tb.plazi.org")]
    assert "TaxonPages.inCatalogues(" in plazi


def test_overview_wording_and_order():
    """Findings 4, 14 and 15 on the Overview tab."""
    dist = read("web/distribution.jsp")
    assert "Not found on any curated Geolocale/Taxon lists" not in dist
    assert "Not on any country or region species list yet." in dist
    # only when true: no country list and no bioregion list has the name
    before = dist[:dist.index("Not on any country or region species list yet.")]
    assert "bioregions == null || bioregions.isEmpty()" in before[-500:], "the note is shown although a bioregion list has the name"
    assert "TaxonPages.regionLabel(region)" in dist, '"Antarctica_region" is printed as stored'
    page = read("web/taxonPage-body.jsp")
    # the long AntCat history is cut after its first lines, the rest behind a control
    assert "TaxonPages.splitHistory(" in page and 'id="taxonomic_history_more"' in page and "Show full taxonomic history" in page
    assert "TaxonPages.typeFieldLines(" in page
    # Homonyms come after the taxonomic history, not as the first content of the page
    assert page.index("<h3>Homonyms:</h3>") > page.index("TaxonPages.splitHistory("), "Homonyms still come first"
    # empty page-text fields show no heading to visitors
    field = read("web/common/descEdit/taxonEditFieldCK.jsp")
    assert "canEditDesc || org.calacademy.antweb.TaxonPages.hasText(" in field
    assert "TaxonPages.number(n)" in read("src/org/calacademy/antweb/PlaceTaxonNotes.java"), '"8584 specimens" has no separator'


def test_tool_names_are_one_set():
    """Finding 9: "View images", "Compare species" (opening a page titled "Compare images"), "Compare Images" (the old
    one), "Map Species", "Create Field Guide", "Download Data". No old tool is removed until its replacement does what
    it did: all stay, under names that differ and read as one set."""
    tools = read("web/common/pageToolLinks.jsp")
    for old in (">Compare species<", ">Compare Images<", ">Create Field Guide<", ">Download Data<", '>Map <bean:write name="taxon" property="nextRank"/>'):
        assert old not in tools, old
    for new in (">View images<", ">Compare images</a>", "TaxonPages.overviewOfAllLabel(", "TaxonPages.mapsByLabel(", ">Field guide<", ">Download<"):
        assert new in tools, new
    for kept in ('id="taxon_overview_of_all" href="images.do?', "mapComparison.do?", "fieldGuide.do", "getSpecimenList.do?", 'id="taxon_view_images"', 'id="taxon_compare_species"'):
        assert kept in tools, kept + " is gone"
    assert "TaxonPages.offersCompareSideBySide(" in tools, "a subfamily still lists every species to compare"
    # the page the button opens says the same
    # the tab title names the view and the search since the same day (SearchLinks.viewTitle); this one is the fallback
    assert '"Compare images - AntWeb"' in read("web/search/compareImages.jsp")
    assert '? "View images" : "Compare images";' in read("web/search/compareImages-body.jsp")   # the heading, through resultTop.jsp
    # "Image Search" listed every specimen, with and without images: removed (Brian Fisher, 26 Dec 2026, D-712)
    assert ">Image Search<" not in tools


def test_old_compare_keeps_the_dagger_and_ventral():
    """Finding 10: the old comparison's result dropped the dagger of fossil names and did not offer Ventral, which the
    page before it did."""
    result = read("web/oneView-body.jsp")
    assert "changeView('Ventral'" in result, "the result page does not offer Ventral"
    assert result.count("TaxonPages.daggerName(thisChild)") == 2, "the result page drops the dagger of fossil names"
    assert "TaxonPages.daggerName(child)" in read("web/comparison-body.jsp")


def test_images_tab_controls():
    """Findings 5 and 6: two controls both labelled "View:", the Caste label a link, menus narrower than their entries,
    the Subgenera menu cut and shown at species rank."""
    shot = read("web/common/imageViewsDisplay.jsp")
    assert '<div class="left">Shot:</div>' in shot and ">View:<" not in shot
    names = read("web/common/statusesDisplay.jsp")
    assert ">Names<" in names and ">View</a>:" not in names
    caste = read("web/common/casteViewsDisplay.jsp")
    assert 'id="caste_label"' in caste and 'id="caste_help"' in caste
    assert "casteDisplayPage.jsp' target=\"new\">Caste:</a>" not in caste, "the word Caste is still the help link"
    js = read("web/common/antweb.jquery.js")
    assert "$('#caste_label').click(" in js, "clicking the word Caste does not open the menu"
    sub = read("web/common/subgeneraDisplay.jsp")
    assert "Rank.GENUS.equals(taxon.getRank())" in sub, "the Subgenera menu is shown at species rank"
    assert '"by " + sDOrderBy' not in sub, 'the label still reads "Subgenera: By"'
    css = read("web/common/antweb.css")
    for menu in ("#change_thumbs #thumb_choices", "#change_caste #caste_choices", "#change_subgenera #subgenera_choices"):
        rule = css[css.index(menu + " {"):]
        rule = rule[:rule.index("}")]
        assert "white-space:nowrap" in rule and "px !important" not in rule, menu + " is narrower than its entries"
        assert "right:0" in rule, menu + " can run off the window"


def test_list_headings_reverse_and_show_the_direction():
    """Finding 12: a second click on a list heading reverses the sort, and an arrow shows the direction."""
    rows = read("web/taxonReportBody.jsp")
    assert not re.search(r'sortLink \+ "&orderBy=\w+"', rows), "a heading link never reverses"
    # One parameter and one implementation for browse.do and the place lists (combined branch, 2026-12-21):
    # ListSort with orderDir=rev (the place pages' fix); this review's own orderRev=true and TaxonPages.sortParams are gone.
    assert rows.count("ListSort.params(") >= 14
    for column in ("source", "taxonName", "authorDate", "specimens", "images"):
        assert 'ListSort.params("%s", orderBy, orderDir)' % column in rows, column + " is not a sort link"
        assert 'ListSort.arrow("%s", orderBy, orderDir)' % column in rows, column + " shows no direction"
    assert "ListSort.apply(children, orderDir)" in rows
    assert "orderRev" not in rows and "TaxonPages.sortParams" not in rows and "sortClass" not in rows
    assert "sortParams" not in read("src/org/calacademy/antweb/TaxonPages.java")
    # Map is plain text (it sorted by specimens, as the Specimens heading does); Source stays a sort link
    assert '<div class="list_extras map"><font size=2><b>Map</b></font></div>' in rows


def test_species_overview_shows_three_shots():
    """Finding 13: the species Overview showed one head image, cropped. Head, profile and dorsal of the picked or
    suggested specimen stand side by side, uncropped, each linked to its big image; a place without an imaged specimen
    of the name still shows the name's default one."""
    page = read("web/taxonPage-body.jsp")
    strip = page[page.index('id="overview_shots"'):]
    strip = strip[:strip.index("</div>")]
    assert "taxon.isSpeciesOrSubspecies() ? TaxonPages.overviewShots" not in page, "a genus or subfamily page shows one head image again (Brian Fisher, 2026-12-25)"
    assert 'request.getAttribute("overviewSpecimen")' in page, "a genus page no longer names the species and specimen shown"
    taxon = read("src/org/calacademy/antweb/Taxon.java")
    assert 'EXAMPLE_STATUSES = { "valid", "morphotaxon", "indetermined" }' in taxon, "a genus is no longer shown by a valid species first"
    assert "TaxonPages.overviewShots(" in page and "object-fit:contain" in strip and "bigPicture.do?name=" in strip
    # the column beside the text has 241 px: the page is 976 px wide, the text takes 735 (antweb.css #overview_data).
    # A strip of 245 px sent the whole column under the text (end-to-end run of 2026-12-21).
    import re
    assert int(re.search(r"width:(\d+)px; max-width:100%", strip).group(1)) <= 241, "the strip is wider than its column"
    action = read("src/org/calacademy/antweb/BrowseAction.java")
    fallback = action[action.index("taxon.setImages(connection, overview, caste);"):action.index("ImagedCastes.toHtml(")]
    assert "TaxonPages.overviewShots(taxon.getImages()).isEmpty()" in fallback and "Project.ALLANTWEBANTS" in fallback, \
        "a place filter still hides the species' default image"


def test_images_tab_is_paged_and_long_lists_can_be_narrowed():
    """Finding 11: Camponotus with all shots was one page of 5,198 images; "Species with no image in AntWeb (297): ..."
    ended in a dead "..."; the species list of a large genus (1,600 rows) had nothing to find a name with."""
    images = read("web/taxonChildImages.jsp")
    assert "TaxonPages.pageNumber(request.getParameter(\"imgPage\")" in images and "TaxonPages.letterPages(" in images
    assert images.count("TaxonPages.pagerHtml(") == 2, "Previous and Next at the top and at the bottom"
    unimaged = read("web/unImagedTaxa.jsp")
    assert '", ..."' not in unimaged and "unImagedCount > 50" not in unimaged, "the list still ends in a dead ..."
    assert "<details" in unimaged and "<summary" in unimaged
    rows = read("web/taxonReportBody.jsp")
    assert 'id="list_filter_box"' in rows and "/common/listFilter.js" in rows
    # the real script: a row is kept when its name holds what was typed; the letters are those of the species names
    js = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const sandbox = { document: { addEventListener() {}, getElementById: () => null, querySelectorAll: () => [] } };
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(process.argv[1], "web/common/listFilter.js"), "utf8"), sandbox);
const f = sandbox.antwebListFilter;
const names = ["Camponotus maculatus", "Camponotus aethiops", "\u2020Camponotus mengei", "Camponotus (indet)", "Camponotus zz01"];
process.stdout.write(JSON.stringify({
  kept: names.filter(n => f.matches(n, " MAC ")), all: names.filter(n => f.matches(n, "")).length,
  letters: f.letters(names), genera: f.letters(["Camponotus", "Polyrhachis", "Colobopsis"]),
  count: f.countText(12, 1600), whole: f.countText(1600, 1600) }));
"""
    out = subprocess.run([shutil.which("node"), "-e", js, ROOT], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    r = json.loads(out.stdout)
    assert r["kept"] == ["Camponotus maculatus"] and r["all"] == 5, r
    assert r["letters"] == ["A", "M", "Z"], r["letters"]       # the species names; "(indet)" has no letter
    assert r["genera"] == ["C", "P"], r["genera"]
    assert r["count"] == "12 of 1,600 shown" and r["whole"] == "", r


def test_family_header_counts_say_what_they_count():
    """Finding 7: in the Fossil view the family header read "19 subfamilies with fossil species (18 imaged) 532 Genera
    30,139 Species 901,193 Specimens": only the first number follows the view. The stored counts are labelled as of all
    names, with what Species counts; the Images column and the Images tab say in the Fossil view that the pictures
    are not narrowed to fossils."""
    for page in ("web/showBrowse-body.jsp", "web/taxonChildImages.jsp"):
        body = read(page)
        assert 'id="sub_taxon_note"' in body and "TaxonPages.subCountsNote(taxon.getRank())" in body, page
    rows = read("web/taxonReportBody.jsp")
    assert "Images (all names)" in rows and "StatusSet.LIST_FOSSIL" in rows.split("Images (all names)")[0][-900:], \
        "the Images column of subfamily rows does not say it is not narrowed to fossils"
    images = read("web/taxonChildImages.jsp")
    assert 'id="fossil_view_note"' in images and "StatusSet.LIST_FOSSIL" in images


def test_map_comparison_back_link_can_be_clicked():
    """2026-12-22 (visitor on staging): on "Map Comparison for Genus Mystrium" the link "Back to Genus Mystrium" at
    the top right could not be clicked. The heading floats left and the link right, and nothing cleared them, so the
    box that holds them had no height and #page_data (position:relative, painted above floats) lay over the link.
    The Overview page (comparison-body.jsp) clears the floats inside the box; so does the map comparison."""
    for page in ("web/mapComparison-body.jsp", "web/comparison-body.jsp"):
        body = read(page)
        tools = body[body.index('<div id="totals_and_tools">'):body.index('<div id="page_data">')]
        after = tools[tools.index('id="thumb_toggle"'):]
        assert '<div class="clear"></div>' in after, page + ": the floats above #page_data are not cleared"
    assert 'id="map_comparison_back"' in read("web/mapComparison-body.jsp")


def test_old_name_without_specimens_is_no_dead_end():
    """2026-12-22 (visitor on staging): "Subspecies: Ochetellus itoi abbotti" (a synonym of Ochetellus glaber) has a
    Specimens tab that said only "No Specimens". Under it: the specimens of the current name, and the type specimens
    of this name (the type search; always offered, no query to see whether there are any)."""
    body = read("web/showBrowse-body.jsp")
    assert "TaxonPages.oldNameSpecimenLinks(" in body
    call = body[body.index("TaxonPages.oldNameSpecimenLinks("):][:600]
    assert "taxon.getCurrentValidTaxonName()" in call and "taxon.getChildrenCount()" in call
    java = read("src/org/calacademy/antweb/TaxonPages.java")
    fn = java[java.index("public static String oldNameSpecimenLinks("):]
    fn = fn[:fn.index("\n    }\n")]
    assert "Specimens are filed under the current name: " in fn and "Type specimens of " in fn
    assert "typeOf=" in fn and "CleanName.clean(" in fn and "resultRank=specimen" in fn and "output=list" in fn
    assert "Connection" not in fn and "Db." not in fn, "no query decides whether the links are shown"


TESTS = [
    test_map_legend_lists_genera_on_a_subfamily_map_and_indet_last,
    test_map_popup_shows_locality_country_and_date,
    test_map_does_not_repeat_the_world,
    test_family_map_says_why_and_offers_the_subfamily_maps,
    test_every_taxon_page_has_the_same_tabs,
    test_old_map_comparison_draws_a_map_when_it_scrolls_into_view,
    test_name_notes_replace_the_red_not_valid_note,
    test_overview_wording_and_order,
    test_tool_names_are_one_set,
    test_old_compare_keeps_the_dagger_and_ventral,
    test_images_tab_controls,
    test_list_headings_reverse_and_show_the_direction,
    test_species_overview_shows_three_shots,
    test_images_tab_is_paged_and_long_lists_can_be_narrowed,
    test_family_header_counts_say_what_they_count,
    test_map_comparison_back_link_can_be_clicked,
    test_old_name_without_specimens_is_no_dead_end,
]

if __name__ == "__main__":
    for test in TESTS:
        test()
    print("taxon pages review: %d checks OK" % len(TESTS))
