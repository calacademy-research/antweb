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
    return [re.sub(r"\s*\(\d[\d,]* sites?\)$", "", re.sub(r"<[^>]+>", "", row)).strip() for row in rows]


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
    assert "sp.localityname, sp.country, sp.datecollectedstart" in java, "the map's own query carries the detail"
    assert java.count('getStatement(connection, "Map.setPoints(taxon)")') == 1, "no second query for the popups"


def test_map_does_not_repeat_the_world():
    """Finding 2: at low zoom the world repeated sideways (a second Africa beside the first, without dots)."""
    r = run_maps({"genus": GENUS_MAP})["genus"]
    assert r["tiles"] and all(t.get("noWrap") is True for t in r["tiles"]), r["tiles"]
    assert r["mapOptions"] and r["mapOptions"][0].get("maxBounds"), r["mapOptions"]


TESTS = [
    test_map_legend_lists_genera_on_a_subfamily_map_and_indet_last,
    test_map_popup_shows_locality_country_and_date,
    test_map_does_not_repeat_the_world,
]

if __name__ == "__main__":
    for test in TESTS:
        test()
    print("taxon pages review: %d checks OK" % len(TESTS))
