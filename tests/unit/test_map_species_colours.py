"""Search maps colour each species (Lucas Ralambo, 2026-12-14: on a map of six Pheidole species every dot was the
same red, so the map could not tell them apart). Runs the real web/maps/sdk/drawMap.js under Node with the stand-in
for Leaflet of tests/unit/map_popups_harness.js and checks web/maps/sdk/drawMap.js's antwebMapColours:
  - one species: the usual red, no legend;
  - two to ten species: a colour each, the legend lists every species with its number of specimens, most first;
  - more than ten: the nine with most specimens get a colour, the rest one grey "other species" line.

Run: python3 tests/unit/test_map_species_colours.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))

JS = r"""
const fs = require("fs"), vm = require("vm"), path = require("path");
const chain = () => { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o }); return o; };
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "" });
const drawn = [];
const marker = () => { const m = { bindPopup() { return m; }, on() { return m; } }; return m; };
const L = { control: () => chain(), map: () => ({ setView() { return this; }, fitBounds() {}, invalidateSize() {}, setZoom() {} }),
  tileLayer: () => chain(), layerGroup: () => ({ addTo() { return this; }, addLayer() {} }),
  featureGroup: () => ({ getBounds: () => ({ isValid: () => false }) }),
  circleMarker: (ll, style) => { drawn.push(style.fillColor); return marker(); } };
L.control.layers = () => chain(); L.control.zoom = () => chain(); L.control.attribution = () => chain();
const sandbox = { L, console, setTimeout: () => 0,
  document: { createElement: element, head: { appendChild() {} }, body: { appendChild() {} }, getElementById: () => element(), addEventListener() {} } };
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(process.argv[1], "web/maps/sdk/drawMap.js"), "utf8"), sandbox);
const c = sandbox.antwebMapColours.speciesColours;
const names = n => Array.from({ length: n }, (_, i) => "Pheidole sp" + i);
const many = [].concat(...names(12).map((s, i) => Array(12 - i).fill(s)));
try { sandbox.drawMapSpecimens("m", [1, 2, 3, 4], [1, 2, 3, 4], ["Pheidole rare", "Pheidole common", "Pheidole common", "Pheidole common"], ["a", "b", "c", "d"], []); } catch (e) { drawn.push("error " + e.message); }
process.stdout.write(JSON.stringify({ drawn,
  one: c(["Pheidole ala", "Pheidole ala"]),
  two: c(["Pheidole ala", "Pheidole goavana", "Pheidole ala"]),
  many: c(many),
}));
"""


def run():
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    out = subprocess.run([node, "-e", JS, ROOT], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_species_colours():
    r = run()
    assert r["one"]["legend"] == [], "one species: no legend"
    assert r["one"]["colour"]["Pheidole ala"] == "#ff3b3b"
    two = r["two"]
    assert [l[0] for l in two["legend"]] == ["Pheidole ala", "Pheidole goavana"] and two["legend"][0][2] == 2
    assert two["colour"]["Pheidole ala"] != two["colour"]["Pheidole goavana"]
    # the rarer species is drawn last, so its dots stay on top (Brian Fisher, 2026-12-14)
    drawn = [d for d in r["drawn"] if not d.startswith("error")]   # the stand-in map cannot fit its bounds
    common, rare = drawn[0], drawn[-1]
    assert len(drawn) == 4 and drawn[:3] == [common] * 3 and rare != common, r["drawn"]
    many = r["many"]
    assert len(many["legend"]) == 10 and many["legend"][-1][0] == "other species (3)", many["legend"][-1]
    coloured = {many["colour"][n] for n in ["Pheidole sp%d" % i for i in range(9)]}
    assert len(coloured) == 9 and many["colour"]["Pheidole sp11"] == many["legend"][-1][1]


if __name__ == "__main__":
    test_species_colours()
    print("map species colours: OK")
