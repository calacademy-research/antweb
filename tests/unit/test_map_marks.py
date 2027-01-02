"""Red-flagged specimens and possible outliers marked on every map, for everyone (Brian Fisher, 27 Dec 2026, D-718).

Runs the real web/maps/sdk/drawMap.js under Node with a small stand-in for Leaflet: one marker per place and kind, the
popup's words, the legend with its numbers (none on a small map), and that the map's own dots stay as they are. Reads
the source for the places that make a map: each adds the marks.

Run: python3 tests/unit/test_map_marks.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import shutil
import subprocess
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))

JS = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const chain = () => { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o }); return o; };
let width = 900, legends = [], marks = [], dots = [], keys = [];
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "", className: "", innerHTML: "" });
const made = (list, ll, options) => { const m = { ll, options, popup: "", bindPopup(html) { m.popup = html; return m; }, on() { return m; } }; list.push(m); return m; };
const control = () => ({ addTo() { if (this.onAdd) legends.push(this.onAdd().innerHTML); return this; } });
const L = { control, divIcon: o => o, marker: (ll, o) => made(marks, ll, o), circleMarker: (ll, o) => made(dots, ll, o),
  map: () => ({ setView() { return this; }, fitBounds() {}, invalidateSize() {}, getContainer: () => ({ offsetWidth: width, offsetHeight: 650, insertAdjacentElement: (at, p) => { if (p.className === "antweb_map_marks_note") keys.push(p.innerHTML); } }) }),
  tileLayer: () => chain(), layerGroup: () => ({ addTo() { return this; }, addLayer() {} }), featureGroup: () => ({ getBounds: () => null }) };
L.control.layers = () => chain(); L.control.zoom = () => chain(); L.control.attribution = () => chain();
const box = { L, console, setTimeout: () => 0, document: { createElement: element, head: { appendChild() {} }, body: { appendChild() {} }, getElementById: () => element(), addEventListener() {} } };
box.window = box; vm.createContext(box);
vm.runInContext(fs.readFileSync(path.join(process.argv[1], "web/maps/sdk/drawMap.js"), "utf8"), box);
function map(div, w, names) {
  width = w; keys = []; legends = []; marks = []; dots = [];
  box.drawMapSpecimens(div, ["1", "2"], ["2", "3"], names, ["c1", "c2"], []);
  const before = dots.length;
  box.antwebMapMarks(div, [-32.26, 45.1, 45.1, 45.1], [57.95, 5.2, 5.2, 5.2], ["flagged", "outlier", "outlier", "flagged"],
    ["Eburopone afrc-za01", "Aa bb", "Aa <i>", "Aa bb"], ["f1", "o1", "o2", "f2"], ["Asante Sana, South Africa", "", "", ""]);
  return { key: keys.join(" "), dots: before, dotsAfter: dots.length, legend: legends.join(" || "), marks: marks.map(m => ({ ll: m.ll, title: m.options.title, html: m.options.icon.html, size: m.options.icon.iconSize[0], popup: m.popup })) };
}
const out = { big: map("big", 900, ["Aa bb", "Aa bb"]), two: map("two", 900, ["Aa bb", "Cc dd"]), small: map("small", 232, ["Aa bb", "Aa bb"]) };
marks = []; box.antwebMapMarks("no such map", [1], [2], ["flagged"], ["a"], ["b"], [""]); out.none = marks.length;
// a logged-in curator (the page's header has the link to the curators' tools): the popup of a possible outlier gets "Review"
box.document.querySelector = sel => (sel.indexOf("curate.do") >= 0 ? {} : null);
out.curator = map("cur", 900, ["Aa bb", "Aa bb"]);
box.document.querySelector = () => null;
out.visitor = map("vis", 900, ["Aa bb", "Aa bb"]);
// the legend's corner: Madagascar at the lower right hides under it; an empty map or dots everywhere: as before
const right = [[720, 400], [730, 450], [740, 500]], c = box.antwebLegendCorner;
out.corner = [c(970, 650, 276, 272, right), c(970, 650, 276, 272, []), c(970, 650, 276, 272, right.concat([[100, 400]])),
  c(970, 650, 276, 272, right.concat([[100, 400], [100, 410], [50, 50]]))];
console.log(JSON.stringify(out));
"""


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace") as f:
        return f.read()


def run():
    node = shutil.which("node")
    assert node, "node is needed"
    r = subprocess.run([node, "-e", JS, ROOT], capture_output=True, text=True, timeout=60)
    assert r.returncode == 0, r.stderr
    return json.loads(r.stdout)


def test_a_small_map_has_a_line_that_says_what_its_marks_are():
    out = run()
    assert "possible outlier" in out["small"]["key"] and "red-flagged, not counted" in out["small"]["key"], out["small"]["key"]
    assert out["big"]["key"] == "", "the large map has the legend"


def test_the_legend_takes_the_corner_with_the_fewest_dots():
    assert run()["corner"] == ["bottomleft", "bottomright", "topleft", "topleft"]


def test_marks_popups_and_legend():
    out = run()
    big = out["big"]
    assert big["dots"] == big["dotsAfter"] == 2, "the map's own dots changed"
    assert [(m["title"], m["ll"]) for m in big["marks"]] == [("red-flagged, not counted", [-32.26, 57.95]), ("possible outlier", [45.1, 5.2]),
                                                           ("red-flagged, not counted", [45.1, 5.2])], big["marks"]
    flagged, outlier = big["marks"][0], big["marks"][1]
    assert "Red-flagged: not counted" in flagged["popup"] and "Asante Sana, South Africa" in flagged["popup"] and "f1" in flagged["popup"]
    assert "Possible outlier" in outlier["popup"] and "o1" in outlier["popup"] and "o2" in outlier["popup"], "specimens of one place share a mark"
    assert "<i>\"" not in outlier["popup"] and "Aa <i>" not in outlier["popup"], "a name is not escaped"
    assert 'd="M' in flagged["html"] and 'd="M' not in outlier["html"] and flagged["html"] != outlier["html"], "the two differ in shape"
    assert "map point" in big["legend"] and "possible outlier" in big["legend"] and big["legend"].count("(2 specimens)") == 2, big["legend"]
    # with a legend of species there is no line "map point"; the small maps have the marks, smaller, and no legend
    marks_legend = out["two"]["legend"].split(" || ")[-1]
    assert "possible outlier" in marks_legend and ">map point<" not in marks_legend and not marks_legend.rstrip().endswith("map point</div>")
    assert out["small"]["legend"] == "" and len(out["small"]["marks"]) == 3 and out["small"]["marks"][0]["size"] < flagged["size"]
    assert out["none"] == 0


def test_a_curator_gets_from_a_possible_outlier_to_the_form():
    """Brian Fisher, 1 Jan 2027: "now that I see the yellow circles everywhere there has to be a quick way to go to the
    form to see they are fine". The map stays the same for everyone (D-718): only the link is added, for a curator."""
    out = run()
    cur_flagged, cur_outlier = out["curator"]["marks"][0], out["curator"]["marks"][1]
    assert cur_outlier["popup"].count('href="/possibleOutliers.do?code=o1"') == 1 and cur_outlier["popup"].count(">Review</a>") == 2, cur_outlier["popup"]
    assert "Review" not in cur_flagged["popup"], "a red-flagged specimen has no open proposal"
    for who in ("visitor", "big"):
        assert all("possibleOutliers" not in m["popup"] and "Review" not in m["popup"] for m in out[who]["marks"]), who
    # the same dots, titles and shapes for both
    strip = lambda marks: [(m["ll"], m["title"], m["html"]) for m in marks]
    assert strip(out["curator"]["marks"]) == strip(out["visitor"]["marks"])
    # the form takes the code and checks the login itself
    action = read("src", "org", "calacademy", "antweb", "curate", "OutlierReviewAction.java")
    assert 'db.speciesOfCode(cleanText(request.getParameter("code")))' in action
    assert action.index("Check.curator(request, mapping)") < action.index("speciesOfCode(")


def test_every_kind_of_map_adds_them():
    java = read("src", "org", "calacademy", "antweb", "Map.java")
    assert java.count("addMarks(MapMarks.read(") == 2, "a taxon's map and a map of specimen codes"
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearchAction.java")
    assert search.count("return withMarks(getGoogleMap(") == 3, "the stored maps of places, museums and groups"
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    # the ticked rows, and with a choice of the switch Names the names shown (D-748)
    assert "AdvancedSearch marksSearch = AdvancedSearchAction.tickedView(" in action
    assert "map.addMarks(marksSearch.mapMarks());" in action
    # the public page says nothing of an answer or a curator
    marks = read("src", "org", "calacademy", "antweb", "MapMarks.java")
    assert "a.note" not in marks and "login_id" not in marks


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError) as e:
                failed += 1
                print("FAIL", name, "-", str(e)[:400])
    sys.exit(1 if failed else 0)
