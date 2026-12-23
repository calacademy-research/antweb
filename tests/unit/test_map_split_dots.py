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
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))

JS = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const chain = () => { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o }); return o; };
let width = 900, legends = [], drawn = [], summary = "";
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "", className: "", innerHTML: "" });
const marker = (ll, style, split) => { const m = { ll, fill: style.fillColor, split: split ? style.splitColours : null, popup: "",
  bindPopup(html) { m.popup = html; return m; }, on() { return m; } }; drawn.push(m); return m; };
function CircleMarker(ll, style) { return marker(ll, style, true); }
CircleMarker.prototype._updatePath = function () {};
CircleMarker.extend = function (props) { function Split(ll, style) { return marker(ll, style, true); } Split.props = props; CircleMarker.last = props; return Split; };
const control = () => ({ addTo() { if (this.onAdd) legends.push(this.onAdd().innerHTML); return this; } });
const L = { control, CircleMarker,
  map: () => ({ setView() { return this; }, fitBounds() {}, invalidateSize() {}, getContainer: () => ({ offsetWidth: width }) }),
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
function map(div, w, lats, lons, names, codes, details, by) {
  width = w; legends = []; drawn = [];
  let error = "";
  try { sandbox.drawMapSpecimens(div, lats, lons, names, codes, [], details, by); } catch (e) { error = String(e && e.message); }
  return { error, legend: legends.join(""), dots: drawn.map(d => ({ ll: d.ll, fill: d.fill, split: d.split, popup: d.popup })) };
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
out.taxon = map("taxon", 900, ["1", "2", "3"], ["2", "2", "2"], ["Mystrium rogeri", "Mystrium rogeri", "Mystrium mysticum"], ["a", "b", "c"], ["d1", "d2", "d3"], "species");
out.taxonGenus = map("taxonGenus", 900, ["1", "2"], ["2", "2"], ["Mystrium rogeri", "Stigmatomma besucheti"], ["a", "b"], ["d1", "d2"], "genus");
// the page's count line (#map_summary) already says what a split dot is: the legend does not say it again
summary = "4 species: 6 specimens at 3 localities. One dot per locality, split where species share it.";
out.told = map("told", 900, lats, lons, names, codes);
summary = "";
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


def test_taxon_map_legend_does_not_count_localities_per_species():
    """A reviewer on staging, 23 Dec 2026: the enlarged map of a genus said "Mystrium rogeri (78 localities)" where
    the map of the same search said 149. A taxon's map sends one dot per pair of coordinates, whatever the species
    (Map.setPoints keeps the first row read there), so the dots of a name are not its localities, and the page has
    nothing else to count them from. Its legend lists the names with their colours and says what a dot is; the map
    of a search, which has a dot per species at each locality, keeps its counts."""
    r = run()
    for key, noun in (("taxon", "species"), ("taxonGenus", "genera")):
        legend = r[key]["legend"]
        assert not r[key]["error"], r[key]["error"]
        assert "Mystrium" in legend, legend
        assert "localities)" not in legend and "locality)" not in legend, "a taxon's map counts localities per name: " + legend
        assert "One dot per locality; where several " + noun + " share a locality the dot shows one of them." in legend, legend
        assert "Split dots" not in legend, legend
    assert "(1 locality)" in r["apart"]["legend"], "the map of a search keeps its counts: " + r["apart"]["legend"]
    assert "the dot shows one of them" not in r["apart"]["legend"] and "the dot shows one of them" not in r["big"]["legend"]


def test_small_maps_one_species_and_places_apart_are_untouched():
    r = run()
    assert len(r["small"]["dots"]) == 6 and not any(d["split"] for d in r["small"]["dots"]), "small map: a dot each"
    assert len(r["one"]["dots"]) == 2 and not any(d["split"] for d in r["one"]["dots"])
    assert len(r["apart"]["dots"]) == 2 and not any(d["split"] for d in r["apart"]["dots"]), "100 m apart: two dots"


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
