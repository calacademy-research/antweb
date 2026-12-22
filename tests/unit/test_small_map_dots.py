"""Small maps: dots that can be seen (visitor reviews, 22 Dec 2026).

On the small maps of a place's Images tab and of View images (web/common/smallMap.js) the places of a species or genus
were grey-blue circles of 3 px, hard to see against the map now that the maps zoom in. They are drawn in the red of
"Map of specimen" with a white 1 px outline, 4 px in radius: one style, AntwebSmallMap.DOT. The marker of the row's
own specimen (View images, map of the species) keeps its larger size and gets a dark outline among the dots, so it
still stands out. Runs the real script under Node with a stand-in for Leaflet.

Run: python3 tests/unit/test_small_map_dots.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
JS = os.path.join(ROOT, "web", "common", "smallMap.js")

HARNESS = r"""
const fs = require('fs');
const drawn = [];
const map = { attributionControl: { setPrefix() {} }, fitBounds() {}, setView() {}, invalidateSize() {} };
const layer = () => { const l = { addTo() { return l; }, bindTooltip() { return l; } }; return l; };
global.window = { L: {
  map: () => map, control: { zoom: () => layer() }, tileLayer: () => layer(),
  circleMarker: (ll, style) => { drawn.push({ at: ll, style: style }); return layer(); },
  latLngBounds: () => ({ extend() { return this; } }) } };
global.L = global.window.L;
global.setTimeout = () => 0;
const AntwebSmallMap = new Function('window', fs.readFileSync(process.argv[1], 'utf8') + '; return AntwebSmallMap;')(global.window);
const box = () => ({ clientWidth: 190, clientHeight: 190 });
const out = { DOT: AntwebSmallMap.DOT, MARKER: AntwebSmallMap.MARKER, cases: {} };
for (const [name, o] of Object.entries(JSON.parse(process.argv[2]))) {
  drawn.length = 0;
  AntwebSmallMap.draw(box(), o);
  out.cases[name] = drawn.slice();
}
console.log(JSON.stringify(out));
"""


def run(cases):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    out = subprocess.run([node, "-e", HARNESS, JS, json.dumps(cases)], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


CASES = {"species": {"points": [[-18.9, 47.5], [-19.1, 47.6], [-12.3, 49.3]], "zoomOne": 8},
         "specimen": {"points": [], "marker": [-18.9, 47.5], "markerTip": "CASENT0005960", "zoomOne": 6},
         "both": {"points": [[-18.9, 47.5], [-19.1, 47.6]], "marker": [-18.9, 47.5], "zoomOne": 5}}


def test_one_style_for_the_dots_the_red_of_map_of_specimen():
    r = run(CASES)
    dot = r["DOT"]
    assert dot == {"radius": 4, "weight": 1, "color": "#fff", "fillColor": "#c62828", "fillOpacity": 1}, dot
    assert dot["fillColor"] == r["MARKER"]["fillColor"], "the dots are not the red of Map of specimen"


def test_every_place_is_drawn_with_that_style():
    r = run(CASES)
    species = r["cases"]["species"]
    assert len(species) == 3 and all(d["style"] == r["DOT"] for d in species), species
    js = open(JS, encoding="utf-8").read()
    assert "#6b8fb3" not in js and "#33475b" not in js, "the grey-blue of the old dots is still in the script"
    assert js.count("fillColor: '#c62828'") == 1 or js.count("'#c62828'") == 1, "the red is written more than once"


def test_the_map_of_a_specimen_is_as_before():
    r = run(CASES)
    one, = r["cases"]["specimen"]
    assert one["style"] == {"radius": 5, "weight": 2, "color": "#fff", "fillColor": "#c62828", "fillOpacity": 1}, one


def test_the_rows_specimen_stands_out_among_the_dots_and_is_drawn_last():
    r = run(CASES)
    both = r["cases"]["both"]
    assert [d["style"] == r["DOT"] for d in both] == [True, True, False], both
    marker = both[-1]["style"]
    assert marker["radius"] > r["DOT"]["radius"] and marker["color"] != r["DOT"]["color"], marker
    assert marker["fillColor"] == "#c62828"


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
