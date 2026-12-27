"""Split dots on the map coloured by species (a tester and the review of #514, 23 Dec 2026: on a map of four Mystrium
names the commonest species, drawn first, lay completely under another species' dots wherever the two were found
together; the map showed three colours, the legend four).

Runs the real web/maps/sdk/drawMap.js under Node with a small stand-in for Leaflet (in this file) and checks:
  - a place (the same coordinates) that two or more species share is drawn as ONE marker with a colour per species,
    in the order of the legend; places of one species are drawn as before;
  - the segments are equal and start at the top; the marker paints them on the canvas with the white outline;
  - the popup of a split dot lists every species there with its colour, name and specimen link;
  - the legend says "Split dots: localities that species share." only when the map has one, and not where the
    page's count line says it already ("One dot per locality, split where species share it.");
  - the small maps beside a page (under 300 px) and maps of one species draw no split dot.

Run: python3 tests/unit/test_map_split_dots.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))

JS = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const chain = () => { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o }); return o; };
let width = 900, height = 0, legends = [], boxes = [], drawn = [], summary = "";
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "", className: "", innerHTML: "" });
const marker = (ll, style, split) => { const m = { ll, fill: style.fillColor, split: split ? style.splitColours : null, popup: "",
  bindPopup(html) { m.popup = html; return m; }, on() { return m; } }; drawn.push(m); return m; };
function CircleMarker(ll, style) { return marker(ll, style, true); }
CircleMarker.prototype._updatePath = function () {};
CircleMarker.extend = function (props) { function Split(ll, style) { return marker(ll, style, true); } Split.props = props; CircleMarker.last = props; return Split; };
const control = () => ({ addTo() { if (this.onAdd) { const d = this.onAdd(); legends.push(d.innerHTML); boxes.push(d.style.cssText || ""); } return this; } });
const L = { control, CircleMarker,
  map: () => ({ setView() { return this; }, fitBounds() {}, invalidateSize() {}, getContainer: () => ({ offsetWidth: width, offsetHeight: height }) }),
  tileLayer: () => chain(), layerGroup: () => ({ addTo() { return this; }, addLayer() {} }),
  featureGroup: () => ({ getBounds: () => null }),
  circleMarker: (ll, style) => marker(ll, style, false) };
L.control.layers = () => chain(); L.control.zoom = () => chain(); L.control.attribution = () => chain();
const sandbox = { L, console, setTimeout: () => 0,
  document: { createElement: element, head: { appendChild() {} }, body: { appendChild() {} }, getElementById: id => (id === "map_summary" && summary ? { textContent: summary } : element()), addEventListener() {} } };
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(process.argv[1], "web/maps/sdk/drawMap.js"), "utf8"), sandbox);
const S = sandbox.antwebMapSplit || {};
const out = { has: Object.keys(S) };
function map(div, w, lats, lons, names, codes, details, by, countNames, countValues, otherCount, dotPerName) {
  width = w; legends = []; boxes = []; drawn = [];
  let error = "";
  if (S) S.note = "";
  try { sandbox.drawMapSpecimens(div, lats, lons, names, codes, [], details, by, countNames, countValues, otherCount, dotPerName); } catch (e) { error = String(e && e.message); }
  return { error, legend: legends.join(""), box: boxes.join(""), note: (S && S.note) || "", dots: drawn.map(d => ({ ll: d.ll, fill: d.fill, split: d.split, popup: d.popup })) };
}
// rogeri at three places, mysticum at two of them (one given with trailing zeros), voeltzkowi at one of those
const lats = ["-18.9", "-18.9", "-18.90000", "-13.2", "-13.2", "-25.0"],
      lons = ["47.5", "47.5", "47.50", "49.0", "49.0", "46.9"],
      names = ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi", "Mystrium mysticum", "Mystrium rogeri", "Mystrium rogeri"],
      codes = ["c1", "c2", "c3", "c4", "c5", "c6"];
out.big = map("big", 900, lats, lons, names, codes);
out.small = map("small", 232, lats, lons, names, codes);
out.one = map("one", 900, ["1", "1"], ["2", "2"], ["Mystrium rogeri", "Mystrium rogeri"], ["a", "b"]);
out.apart = map("apart", 900, ["1", "1.001"], ["2", "2"], ["Mystrium rogeri", "Mystrium mysticum"], ["a", "b"]);
out.genus = map("genus", 900, ["1", "1", "1"], ["2", "2", "2"], ["Mystrium rogeri", "Mystrium mysticum", "Stigmatomma besucheti"], ["a", "b", "c"], ["d1", "d2", "d3"], "genus");
// a taxon's map (a genus page, Enlarge Map): ONE dot per pair of coordinates whatever the species (Map.setPoints),
// so the dots of a name are not its localities
// The server sends the localities of each name with the map (Map.LegendCounts): rogeri is at 3 places and mysticum at
// 2, though the dots show rogeri twice and mysticum once
out.taxon = map("taxon", 900, ["1", "2", "3"], ["2", "2", "2"], ["Mystrium rogeri", "Mystrium rogeri", "Mystrium mysticum"], ["a", "b", "c"], ["d1", "d2", "d3"], "species",
  ["Mystrium rogeri", "Mystrium mysticum"], [3, 2]);
out.taxonGenus = map("taxonGenus", 900, ["1", "2"], ["2", "2"], ["Mystrium rogeri", "Stigmatomma besucheti"], ["a", "b"], ["d1", "d2"], "genus", ["Mystrium", "Stigmatomma"], [1, 1]);
// eleven names, one dot each: nine have a colour, "Mystrium y" and "Mystrium z" are the grey line "other species (2)".
// The server counted y at 2 places and z at 2, one of them shared: 3 places, which it sends (Map.LegendCounts.otherLocalities)
const many = "abcdefghiyz".split("").map(c => "Mystrium " + c);
out.taxonOthers = map("taxonOthers", 900, many.map((_, i) => String(i + 1)), many.map(() => "2"), many, many.map((_, i) => "c" + i), many.map(() => "d"), "species",
  many, many.map(n => (/ [yz]$/.test(n) ? 2 : 1)), 3);
// the enlarged map of a genus (24 Dec 2026): a dot per species at each locality, as the map of a search has, and the
// server's counts (rogeri has 5 localities: the map is a sample and draws 3 of them)
const all5 = lats.map(() => "d");
out.enlarged = map("enlarged", 900, lats, lons, names, codes, all5, "species", ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi"], [5, 2, 1], -1, true);
out.enlargedApart = map("enlargedApart", 900, ["1", "2"], ["2", "2"], ["Mystrium rogeri", "Mystrium mysticum"], ["a", "b"], ["d1", "d2"], "species", ["Mystrium rogeri", "Mystrium mysticum"], [1, 1], -1, true);
// a page that does not send that number (a stored map): the sum, as before
out.taxonOthersOld = map("taxonOthersOld", 900, many.map((_, i) => String(i + 1)), many.map(() => "2"), many, many.map((_, i) => "c" + i), many.map(() => "d"), "species",
  many, many.map(n => (/ [yz]$/.test(n) ? 2 : 1)));
// a page that sends no counts (a stored map): the names without a number, as before
out.taxonOld = map("taxonOld", 900, ["1", "2", "3"], ["2", "2", "2"], ["Mystrium rogeri", "Mystrium rogeri", "Mystrium mysticum"], ["a", "b", "c"], ["d1", "d2", "d3"], "species");
// a phone: the legend is closed behind its heading, never cut
out.taxonPhone = map("taxonPhone", 370, ["1", "2", "3"], ["2", "2", "2"], ["Mystrium rogeri", "Mystrium rogeri", "Mystrium mysticum"], ["a", "b", "c"], ["d1", "d2", "d3"], "species",
  ["Mystrium rogeri", "Mystrium mysticum"], [3, 2]);
// the page's count line (#map_summary) already says what a split dot is: the legend does not say it again
summary = "4 species: 6 specimens at 3 localities. One dot per locality, split where species share it.";
out.told = map("told", 900, lats, lons, names, codes);
// the count line counts localities, the map draws a dot per pair of coordinates: six localities, three places
// (rogeri also has two localities at the same spot: one dot is seen there)
summary = "3 species: 7 specimens at 7 localities; 6 on the map, 1 without coordinates. One dot per locality, split where species share it.";
out.samePlace = map("samePlace", 900, lats.concat(["-25.0"]), lons.concat(["46.9"]), names.concat(["Mystrium rogeri"]), codes.concat(["c7"]));
summary = "3 species: 6 specimens at 3 localities; 3 on the map. One dot per locality, split where species share it.";
out.agree = map("agree", 900, lats, lons, names, codes);
summary = "";
height = 650;
out.tallMap = map("tallMap", 970, lats, lons, names, codes);
height = 300;
out.lowMap = map("lowMap", 970, lats, lons, names, codes);
height = 0;
if (S.pieSegments) {
  out.segments = [2, 3, 10].map(n => S.pieSegments(Array.from({ length: n }, (_, i) => "c" + i)).map(s => [s.colour, s.from, s.to]));
  const calls = [];
  const ctx = { beginPath() { calls.push(["begin"]); }, moveTo(x, y) { calls.push(["move", x, y]); }, lineTo() { calls.push(["line"]); },
    arc(x, y, r, a, b) { calls.push(["arc", x, y, r, a, b]); }, closePath() {}, setLineDash() {},
    fill() { calls.push(["fill", ctx.fillStyle]); }, stroke() { calls.push(["stroke", ctx.strokeStyle, ctx.lineWidth]); } };
  S.drawPie(ctx, 50, 60, 6, ["#0072b2", "#e69f00"], "#ffffff", 2);
  out.pie = calls.slice();
  // the marker paints itself through the canvas of the map
  const props = CircleMarker.last, painted = [];
  if (props) {
    const ctx2 = Object.assign({}, ctx, { fill() { painted.push(ctx2.fillStyle); }, stroke() {} });
    props._updatePath.call({ _renderer: { _ctx: ctx2, _drawing: true }, _point: { x: 1, y: 2 }, _radius: 6, _empty: () => false,
      options: { splitColours: ["#0072b2", "#e69f00", "#8b0000"], color: "#ffffff", weight: 2 } });
  }
  out.painted = painted;
  out.popup = S.splitPopupHtml([{ name: "Mystrium rogeri", colour: "#0072b2", code: "casent0001", detail: "Ranomafana" },
                                { name: "Mystrium <x>", colour: "#e69f00", code: "" }]);
}
process.stdout.write(JSON.stringify(out));
"""

_result = None


def run():
    global _result
    if _result is None:
        node = shutil.which("node")
        assert node, "node is needed (it is on the GitHub runners)"
        out = subprocess.run([node, "-e", JS, ROOT], capture_output=True, text=True, timeout=60)
        assert out.returncode == 0, out.stderr
        _result = json.loads(out.stdout)
    return _result


BLUE, ORANGE, DARK_RED = "#0072b2", "#e69f00", "#8b0000"   # rogeri (3 dots), mysticum (2), voeltzkowi (1)


def test_shared_places_get_one_split_dot_in_legend_order():
    big = run()["big"]
    assert not big["error"], big["error"]
    split = [d for d in big["dots"] if d["split"]]
    plain = [d for d in big["dots"] if not d["split"]]
    assert len(split) == 2, big["dots"]
    by_place = {tuple(d["ll"]): d["split"] for d in split}
    # three species at -18.9, 47.5 ("-18.90000" is the same place); mysticum was listed before rogeri at -13.2
    assert by_place[(-18.9, 47.5)] == [BLUE, ORANGE, DARK_RED], by_place
    assert by_place[(-13.2, 49.0)] == [BLUE, ORANGE], by_place
    assert len(plain) == 1 and plain[0]["fill"] == BLUE and tuple(plain[0]["ll"]) == (-25.0, 46.9), plain
    assert "c6" in plain[0]["popup"]


def test_split_dot_popup_lists_every_species_there():
    big = run()["big"]
    popup = [d for d in big["dots"] if d["split"] and len(d["split"]) == 3][0]["popup"]
    order = [popup.index(n) for n in ("rogeri", "mysticum", "voeltzkowi")]
    assert order == sorted(order), popup
    for code, colour in (("c1", BLUE), ("c2", ORANGE), ("c3", DARK_RED)):
        assert "/specimen.do?name=" + code in popup and "background:" + colour in popup, popup
    r = run()
    assert "<b><i>Mystrium rogeri</i></b>" in r["popup"] and 'href="/specimen.do?name=casent0001"' in r["popup"]
    assert "Ranomafana" in r["popup"] and "&lt;x&gt;" in r["popup"] and "<x>" not in r["popup"]
    assert r["popup"].count("<a ") == 1, "no link without a code"


def test_legend_line_only_with_a_split_dot():
    r = run()
    line = "Split dots: localities that species share."
    assert line in r["big"]["legend"], r["big"]["legend"]
    assert "Mystrium" in r["apart"]["legend"] and "Split dots" not in r["apart"]["legend"]
    assert "Split dots: localities that genera share." in r["genus"]["legend"]


NEW_SENTENCE = "One dot per locality, split where species share it."


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8") as f:
        return f.read()


def test_count_line_does_not_contradict_split_dots():
    """A reviewer on staging, 23 Dec 2026: the count line ended "One dot per species at each locality." directly
    above the legend's "Split dots: species found at the same locality."; since split dots, species that share a
    locality share one dot. The count line says so, in one place of each class."""
    for path in (("src", "org", "calacademy", "antweb", "Map.java"), ("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")):
        java = read(*path)
        assert "One dot per species at each locality" not in java, path[-1] + " still says one dot per species at each locality"
    assert NEW_SENTENCE in read("src", "org", "calacademy", "antweb", "Map.java")
    assert "One dot per species at each locality" not in read("web", "maps", "sdk", "drawMap.js")


def test_legend_does_not_repeat_the_count_line():
    """Where the page's count line (#map_summary) says it, the legend has no line about split dots; a map without
    that line (a taxon's map, a map by genus) keeps the legend's line, in the same words."""
    r = run()
    told = r["told"]
    assert not told["error"], told["error"]
    assert any(d["split"] for d in told["dots"]), "the split dots are still drawn"
    assert "Mystrium" in told["legend"] and "Split dots" not in told["legend"], told["legend"]
    assert "Split dots: localities that species share." in r["big"]["legend"], r["big"]["legend"]
    assert "Split dots: localities that genera share." in r["genus"]["legend"], r["genus"]["legend"]


def test_legend_says_that_a_shared_locality_counts_for_each_species():
    """Final review, 24 Dec 2026 (a map of 4 species): the legend's numbers added up to 331 localities for 322 on the
    map, and nothing said why. A shared locality is one dot and counts for each of its species: the legend says so,
    with the difference, and the legend's sum less that difference is the number of dots on the map."""
    r = run()
    for key in ("big", "told", "genus"):
        legend = r[key]["legend"]
        m = re.search(r'class="antweb_map_legend_sum"[^>]*>A shared locality counts for each of its (species|genera): '
                      r'these numbers add up to (\d+) more than the (\d+) dots? on the map\.<', legend)
        assert m, (key, legend)
        total = sum(int(n) for n in re.findall(r"\((\d+) localit(?:y|ies)\)", legend))
        assert total - int(m.group(2)) == int(m.group(3)) == len(r[key]["dots"]), (key, total, m.groups(), len(r[key]["dots"]))
        assert m.group(1) == ("genera" if key == "genus" else "species")
    # no shared locality: nothing to explain
    assert "antweb_map_legend_sum" not in r["apart"]["legend"] and "antweb_map_legend_sum" not in r["taxon"]["legend"]


def test_legend_says_why_the_map_has_fewer_dots_than_localities():
    """Production review, 26 Dec 2026 (four Mystrium names): the count line said "321 on the map", the legend "the 292
    dots on the map", and nothing said why. Localities at the same coordinates are one dot; the legend says so with
    both numbers, and the dots are those one can see: one per pair of coordinates."""
    r = run()
    legend = r["samePlace"]["legend"]
    assert not r["samePlace"]["error"], r["samePlace"]["error"]
    assert "The 6 localities on the map are 3 dots: localities at the same coordinates share one." in legend, legend
    m = re.search(r"these numbers add up to (\d+) more than the (\d+) dots", legend)
    total = sum(int(n) for n in re.findall(r"\((\d+) localit(?:y|ies)\)", legend))
    assert m and int(m.group(2)) == 3 and total - int(m.group(1)) == 3, (total, legend)
    # as many dots as localities, or a page that does not say how many are on the map: no such sentence
    for key in ("agree", "big", "told", "enlarged"):
        assert "share one." not in r[key]["legend"], (key, r[key]["legend"])


def test_the_legend_is_not_cut_on_a_tall_map():
    """Production review, 26 Dec 2026: on the enlarged map of Adetomyrma (650 px high) the legend was held at 240 px and
    its last sentence was cut in the middle ("add up to 35 more than the 98"). It may take half of the map's height;
    on a low map it keeps to 240 px and scrolls, as before."""
    r = run()
    assert "max-height:325px" in r["tallMap"]["box"] and "overflow:auto" in r["tallMap"]["box"], r["tallMap"]["box"]
    assert "max-height:240px" in r["lowMap"]["box"], r["lowMap"]["box"]
    assert "max-height:240px" in r["big"]["box"], r["big"]["box"]


def test_taxon_map_legend_counts_localities_from_the_server_and_keeps_the_sentence_out():
    """A reviewer on staging, 23 Dec 2026: the enlarged map of a genus said "Mystrium rogeri (78 localities)" where
    the map of the same search said 149, because the legend counted the dots (one per pair of coordinates, of the
    first specimen read there). The counts were taken out; the production review of 9.5.0 the same day: the legend
    had LOST its counts and the sentence "One dot per locality; where several species share a locality the dot shows
    one of them." stretched it over the dots. Now the server counts the localities of each name (Map.LegendCounts)
    and the legend shows those numbers; the sentence stands under the map, not in the legend."""
    r = run()
    for key, noun in (("taxon", "species"), ("taxonGenus", "genera")):
        legend = r[key]["legend"]
        assert not r[key]["error"], r[key]["error"]
        assert "Mystrium" in legend, legend
        sentence = "One dot per locality; where several " + noun + " share a locality the dot shows one of them."
        assert sentence not in legend and "the dot shows one of them" not in legend, "the sentence is in the legend box: " + legend
        assert r[key]["note"] == sentence, r[key]["note"]
        assert "Split dots" not in legend, legend
    legend = r["taxon"]["legend"]
    assert "(3 localities)" in legend and "(2 localities)" in legend, "the legend does not show the server's counts: " + legend
    assert legend.index("Mystrium rogeri") < legend.index("(3 localities)") < legend.index("Mystrium mysticum") < legend.index("(2 localities)"), legend
    assert "(1 locality)" in r["taxonGenus"]["legend"], r["taxonGenus"]["legend"]
    # no counts sent: no number (never the number of dots), the sentence still out of the box
    old = r["taxonOld"]
    assert "localities)" not in old["legend"] and "locality)" not in old["legend"] and "the dot shows one of them" not in old["legend"], old["legend"]
    assert old["note"].startswith("One dot per locality;"), old["note"]
    assert "(1 locality)" in r["apart"]["legend"], "the map of a search keeps its counts: " + r["apart"]["legend"]
    assert "the dot shows one of them" not in r["apart"]["legend"] and "the dot shows one of them" not in r["big"]["legend"]
    assert r["apart"]["note"] == "" and r["big"]["note"] == "", "the map of a search has the sentence of a taxon's map"


def test_the_enlarged_map_of_a_genus_splits_its_dots_as_the_map_of_a_search():
    """Brian Fisher, 24 Dec 2026 (D-655): "Genus page map: use the same rule as the search map, the split dot." The
    enlarged map of a genus gets a dot per species at each locality; where species share a locality the dot is split,
    by the code of the search's map. The legend keeps the server's counts (all localities, also of a map that is an
    even sample), says what a split dot is, and nothing says that a dot shows one of them."""
    r = run()
    big, search = r["enlarged"], r["big"]
    assert not big["error"], big["error"]
    assert [(d["ll"], d["fill"], d["split"]) for d in big["dots"]] == [(d["ll"], d["fill"], d["split"]) for d in search["dots"]], big["dots"]
    legend = big["legend"]
    assert "(5 localities)" in legend and "(2 localities)" in legend and "(1 locality)" in legend, legend
    assert "Split dots: localities that species share." in legend, legend
    assert big["note"] == "", big["note"]
    # a genus whose species share no locality: no split dot, no line about them, and no sentence that is not true
    apart = r["enlargedApart"]
    assert not apart["error"] and len(apart["dots"]) == 2 and not any(d["split"] for d in apart["dots"])
    assert apart["note"] == "" and "Split dots" not in apart["legend"] and "(1 locality)" in apart["legend"], apart
    relay = read("web", "maps", "drawGoogleMap.js")
    assert "dotPerName" in relay, "drawGoogleMap.js does not pass it on"


def test_other_species_count_a_shared_locality_once():
    """Brian Fisher, 23 Dec 2026, the audit rows: "Map legend, "other species": count a shared locality once." The
    grey line added up the localities of each name without a colour, so a place two of them share was counted twice
    ("other species (2) (4 localities)" for 3 places). The server sends the number (Map.LegendCounts.otherLocalities)
    and the legend shows it."""
    r = run()
    legend = r["taxonOthers"]["legend"]
    assert not r["taxonOthers"]["error"], r["taxonOthers"]["error"]
    assert "other species (2)" in legend, legend
    tail = legend[legend.index("other species (2)"):]
    assert "(3 localities)" in tail and "(4 localities)" not in tail, "a shared locality is counted twice: " + tail
    old = r["taxonOthersOld"]["legend"]
    assert "(4 localities)" in old[old.index("other species (2)"):], old
    java = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "Map.java"), encoding="utf-8", errors="replace").read()
    assert "legendCounts.otherLocalities(" in java, "the page is not sent the localities of the other species"
    relay = open(os.path.join(ROOT, "web", "maps", "drawGoogleMap.js"), encoding="utf-8").read()
    assert "otherCount" in relay, "drawGoogleMap.js does not pass the number on"


def test_legend_is_narrow_and_on_a_phone_closed_behind_its_heading():
    """Production review of 9.5.0, 23 Dec 2026: the legend was stretched wide and covered dots; at phone width it was
    cut off after 7 of 10 names. It keeps a width (max-width), and on a narrow map it is a closed disclosure "Legend
    (2 species)" whose list scrolls inside when open."""
    r = run()
    js = read("web", "maps", "sdk", "drawMap.js")
    add = js[js.index("function addLegend("):js.index("// --- Specimens ---")]
    assert "max-width:260px" in add, "the legend of a wide map has no width limit"
    phone = r["taxonPhone"]["legend"]
    assert not r["taxonPhone"]["error"], r["taxonPhone"]["error"]
    assert phone.startswith("<details") and " open" not in phone[:phone.index(">")], "on a phone the legend is not closed behind its heading: " + phone[:200]
    assert "<summary" in phone and "Legend (2 names)" in phone, phone[:300]
    assert "overflow:auto" in phone and "max-height" in phone, "the open legend does not scroll inside"
    assert "(3 localities)" in phone
    assert not r["taxon"]["legend"].startswith("<details"), "the legend of a wide map is closed"


def test_small_maps_one_species_and_places_apart_are_untouched():
    r = run()
    assert len(r["small"]["dots"]) == 6 and not any(d["split"] for d in r["small"]["dots"]), "small map: a dot each"
    assert len(r["one"]["dots"]) == 2 and not any(d["split"] for d in r["one"]["dots"])
    assert len(r["apart"]["dots"]) == 2 and not any(d["split"] for d in r["apart"]["dots"]), "100 m apart: two dots"


def test_the_line_under_a_small_map_does_not_widen_its_box():
    """Production review of 24 Dec 2026: on the genus and subfamily pages the head image and the small map had dropped
    below all the text. The line under the map ("One dot per locality; ...") had no width, so it stretched the floating
    box round the 232 px map to 500 px and the column no longer fitted beside the text. The line takes the width of the
    map and adds none of its own (width:0;min-width:100%). The page itself: tests/e2e/test_browser.py,
    test_genus_page_keeps_its_image_and_small_map_beside_the_text."""
    src = read("web", "maps", "sdk", "drawMap.js")
    body = src[src.index("function noteUnderMap"):]
    body = body[:body.index("box.insertAdjacentElement(\"afterend\", p)")].replace(" ", "")
    assert "width:0;min-width:100%" in body, "the line under the map can stretch the box of a small map"


def test_genus_map_splits_by_genus():
    genus = run()["genus"]
    split = [d for d in genus["dots"] if d["split"]]
    assert len(genus["dots"]) == 1 and len(split) == 1 and len(split[0]["split"]) == 2, genus["dots"]
    assert "Mystrium" in split[0]["popup"] and "Stigmatomma" in split[0]["popup"] and "d1" in split[0]["popup"]
    assert "mysticum" not in split[0]["popup"], "one line per genus"


def test_segments_are_equal_from_the_top_and_painted_with_the_outline():
    import math
    r = run()
    assert set(r["has"]) >= {"splitPlaces", "pieSegments", "drawPie", "splitPopupHtml"}, r["has"]
    for segs in r["segments"]:
        n = len(segs)
        assert abs(segs[0][1] + math.pi / 2) < 1e-9, "starts at 12 o'clock"
        for i, (_, a, b) in enumerate(segs):
            assert abs((b - a) - 2 * math.pi / n) < 1e-9
            if i: assert abs(a - segs[i - 1][2]) < 1e-9
    fills = [c[1] for c in r["pie"] if c[0] == "fill"]
    assert fills == [BLUE, ORANGE]
    strokes = [c for c in r["pie"] if c[0] == "stroke"]
    assert strokes[-1] == ["stroke", "#ffffff", 2], "the white outline of a plain dot, drawn last"
    arcs = [c for c in r["pie"] if c[0] == "arc"]
    assert all(c[1:4] == [50, 60, 6] for c in arcs), "the size of a plain dot"
    assert r["painted"] == [BLUE, ORANGE, DARK_RED], "the marker paints its segments on the map's canvas"


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print(len(tests), "tests passed")
