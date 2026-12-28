"""Search maps colour each species (Lucas Ralambo, 2026-12-14: on a map of six Pheidole species every dot was the
same red, so the map could not tell them apart). Runs the real web/maps/sdk/drawMap.js under Node with a small
stand-in for Leaflet (in this file) and checks web/maps/sdk/drawMap.js's antwebMapColours:
  - one species: the usual red, no legend;
  - two to ten species: a colour each, the legend lists every species with its number of sites, most first;
  - more than ten: the nine with most sites get a colour, the rest one grey "other species" line;
  - the ten colours stay apart for readers with red-green colour blindness (review of #473: the two commonest
    species were a red and a green): every pair is compared as a protanope and as a deuteranope would see it
    (Machado, Oliveira and Fernandes 2009, full severity; distance in OKLab x 100).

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
// How far apart two colours are (OKLab distance x 100): as seen, and as seen without the red or the green cones.
const CVD = { protan: [[0.152286, 1.052583, -0.204868], [0.114503, 0.786281, 0.099216], [-0.003882, -0.048116, 1.051998]],
              deutan: [[0.367322, 0.860646, -0.227968], [0.280085, 0.672501, 0.047413], [-0.011820, 0.042940, 0.968881]] };
const lin = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16) / 255).map(v => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
const seen = (h, kind) => { const v = lin(h), M = CVD[kind]; return M ? M.map(r => Math.max(0, Math.min(1, r[0] * v[0] + r[1] * v[1] + r[2] * v[2]))) : v; };
const oklab = ([r, g, b]) => { const l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b),
  m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b), s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
  return [0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s, 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s, 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s]; };
const apart = (a, b, kind) => { const x = oklab(seen(a, kind)), y = oklab(seen(b, kind)); return 100 * Math.hypot(x[0] - y[0], x[1] - y[1], x[2] - y[2]); };
const ten = c(names(10).map((s, i) => Array(10 - i).fill(s)).flat());
const palette = ten.legend.map(l => l[1]), grey = c(many).legend[9][1], pairs = [];
palette.concat(grey).forEach((a, i, all) => all.slice(i + 1).forEach(b =>
  pairs.push([a, b, Math.round(apart(a, b)), Math.round(Math.min(apart(a, b, "protan"), apart(a, b, "deutan")))])));
process.stdout.write(JSON.stringify({ drawn, palette, pairs,
  one: c(["Pheidole ala", "Pheidole ala"]),
  two: c(["Pheidole ala", "Pheidole goavana", "Pheidole ala"]),
  shared: c(["Pheidole ala", "Pheidole goavana", "Pheidole ala"], "species", ["1,1", "1,1", "1,1"]),
  many: c(many),
  sci: ["Pheidole megacephala", "Pheidole (indet)", "Pheidole mg048", "Pheidole sikorae_group", "Camponotus (Myrmosericus) rufoglaucus", "A <b>"]
    .map(n => sandbox.antwebMapColours.sciNameHtml(n)),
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
    # a name counts each pair of coordinates once: two localities of a species at the same place are one map point (D-NUM-11)
    assert sorted((l[0], l[2]) for l in r["shared"]["legend"]) == [("Pheidole ala", 1), ("Pheidole goavana", 1)]
    # the rarer species is drawn last, so its dots stay on top (Brian Fisher, 2026-12-14)
    drawn = [d for d in r["drawn"] if not d.startswith("error")]   # the stand-in map cannot fit its bounds
    common, rare = drawn[0], drawn[-1]
    assert len(drawn) == 4 and drawn[:3] == [common] * 3 and rare != common, r["drawn"]
    many = r["many"]
    assert len(many["legend"]) == 10 and many["legend"][-1][0] == "other species (3)", many["legend"][-1]
    coloured = {many["colour"][n] for n in ["Pheidole sp%d" % i for i in range(9)]}
    assert len(coloured) == 9 and many["colour"]["Pheidole sp11"] == many["legend"][-1][1]
    # ten colours and the grey: every pair apart as seen (15) and as a protanope or deuteranope sees it (8)
    assert len(set(r["palette"])) == 10, r["palette"]
    close = [p for p in r["pairs"] if p[2] < 15 or p[3] < 8]
    assert not close, "colours too close [a, b, as seen, red-green colour-blind]: %s" % close


def test_names_that_are_not_names_are_upright():
    """Brian Fisher 2026-12-16: "(indet)" and morphospecies codes are not valid names and are not in italics, in
    the map legend, on Compare images and in the lists; the genus keeps its italics."""
    r = run()
    assert r["sci"] == ["<i>Pheidole megacephala</i>", "<i>Pheidole</i> (indet)", "<i>Pheidole</i> mg048",
                        "<i>Pheidole</i> sikorae_group", "<i>Camponotus (Myrmosericus) rufoglaucus</i>",
                        "A &lt;b&gt;"], r["sci"]
    read = lambda rel: open(os.path.join(ROOT, rel), encoding="utf-8").read()
    js = read("web/maps/sdk/drawMap.js")
    assert '"<i>" + esc(name) + "</i>"' not in js, "the legend still puts the whole name in italics"
    compare = read("web/search/compareImages-body.jsp")
    assert "font-style:italic" not in compare.split(".ci_head a {")[1].split("}")[0], "Compare images: column heads all italic"
    assert compare.count("sciNameInto(") >= 3, "Compare images: the species line and the column heads use sciNameInto"
    for page in ("web/endemic-body.jsp", "web/introduced-body.jsp"):
        assert "<i><%= prettyTaxonName %></i>" not in read(page) and "SciName.name(" in read(page), page


def test_small_maps_have_no_legend():
    """Brian Fisher 2026-12-20: the small map beside a taxon page (232 px) was covered by its legend. Maps narrower
    than 400 px (the small and thirds maps) get no legend; Enlarge Map and the search maps keep it."""
    with open(os.path.join(ROOT, "web/maps/sdk/drawMap.js"), encoding="utf-8") as f:
        js = f.read()
    start = js.index("function addLegend(")
    body = js[start:js.index("box.addTo(", start)]
    assert "getContainer()" in body and "400" in body, "addLegend does not skip small maps"


if __name__ == "__main__":
    test_species_colours()
    test_names_that_are_not_names_are_upright()
    test_small_maps_have_no_legend()
    print("map species colours: OK")
