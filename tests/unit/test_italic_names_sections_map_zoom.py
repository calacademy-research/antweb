#!/usr/bin/env python3
"""Design review follow-ups of 2026-12-09 (no server needed; node for the map part).

- Design rule 8: scientific names of genus rank and below are in italics. The names listed on endemic.do and
  introduced.do (species and subspecies) and the name in the title of taxon and specimen pages
  (web/common/taxonTitle.jsp, through SciName) are wrapped in <i>.
- Empty rows (web/common/emptyRows.jsp): a section heading whose rows are all hidden is hidden with them; the
  toggle link says what it is to a screen reader (role, aria-expanded); a collection page without a locality
  ends early and still gets the script.
- Maps: a map of one point (a specimen's map) opened at the closest zoom, a green tile with a dot. A single point
  now opens at zoom 8; several points never closer than zoom 12. Runs the real web/maps/sdk/drawMap.js under node.

Run: python3 tests/unit/test_italic_names_sections_map_zoom.py
"""
import json
import os
import re
import shutil
import subprocess
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))

MAP_HARNESS = r"""
const fs = require("fs"), vm = require("vm");
const calls = [];
function chain() { const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : () => o), apply: () => o }); return o; }
const L = {
  map: () => ({ setView(c, z) { calls.push({ fn: "setView", center: c, zoom: z }); return this; },
                fitBounds(b, o) { calls.push({ fn: "fitBounds", bounds: b, options: o || {} }); return this; },
                invalidateSize() {} }),
  tileLayer: () => chain(),
  layerGroup: () => ({ addTo() { return this; }, addLayer() {} }),
  control: Object.assign(() => chain(), { layers: () => chain(), zoom: () => chain(), attribution: () => chain() }),
  featureGroup: (dots) => ({ getBounds: () => {
    const ys = dots.map(d => d.ll[0]), xs = dots.map(d => d.ll[1]);
    const sw = { lat: Math.min(...ys), lng: Math.min(...xs) }, ne = { lat: Math.max(...ys), lng: Math.max(...xs) };
    return { sw, ne, getSouthWest: () => sw, getNorthEast: () => ne,
             getCenter: () => ({ lat: (sw.lat + ne.lat) / 2, lng: (sw.lng + ne.lng) / 2 }),
             isValid: () => true, equals: () => false }; } }),
  circleMarker: (ll) => { const m = { ll, bindPopup() { return m; }, on() { return m; }, getLatLng: () => ({ lat: ll[0], lng: ll[1] }) }; return m; },
};
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "" });
const document = { createElement: element, head: { appendChild() {} }, body: { appendChild() {} },
                   getElementById: () => element(), addEventListener() {} };
const sandbox = { L, document, console, setTimeout: () => 0 };
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(process.argv[1], "utf8"), sandbox);
const out = {};
for (const [name, lat, lon] of JSON.parse(process.argv[2])) {
  calls.length = 0;
  sandbox.drawMap("map_" + name, lat, lon);
  out[name] = calls.slice(1);          // without initMap's first setView
}
process.stdout.write(JSON.stringify(out));
"""


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


def final_zoom(calls):
    """The closest zoom the map can end at: a setView's zoom, or a fitBounds' maxZoom (None = no limit)."""
    assert calls, "the map was neither fitted nor centred"
    last = calls[-1]
    return last["zoom"] if last["fn"] == "setView" else last["options"].get("maxZoom")


class ItalicNamesSectionsMapZoomTest(unittest.TestCase):

    def test_endemic_and_introduced_names_are_in_italics(self):
        for body in ("web/endemic-body.jsp", "web/introduced-body.jsp"):
            row = re.search(r"<br><%= count %>\. <a href='[^']*'>(.*?)</a>", read(body))
            self.assertIsNotNone(row, body + ": the numbered row was not found")
            self.assertEqual("<%= SciName.name(prettyTaxonName) %>", row.group(1), body)   # italics by SciName (2026-12-16)

    def test_endemic_and_introduced_names_carry_author_and_year_outside_the_link(self):
        # Brian 2026-12-10: author and year after each name, not part of the link, in the page's text colour
        for body in ("web/endemic-body.jsp", "web/introduced-body.jsp"):
            src = read(body)
            self.assertRegex(src, r"<br><%= count %>\. <a href='[^']*'><%= SciName\.name\(prettyTaxonName\) %></a><%= author %>", body)
            self.assertIn("SciName.authorHtml(", src, body)
            self.assertIn("TaxonMgr.getTaxon(taxonName)", src, body)

    def test_taxon_and_specimen_titles_use_sciname(self):
        title = read("web/common/taxonTitle.jsp")
        self.assertIn("SciName.html(taxon.getRank(), taxon.getPrettyName())", title)
        self.assertIn("SciName.specimenHtml(specimenTaxon.getGenus(), specimenTaxon.getTaxonPrettyName())", title)
        # the fossil dagger stays outside the italics
        self.assertRegex(title, r"<%= dagger %><%= org\.calacademy\.antweb\.util\.SciName\.")

    def test_heading_of_a_section_with_only_hidden_rows_is_hidden(self):
        inc = read("web/common/emptyRows.jsp")
        self.assertIn("empty_section", inc)
        css = read("web/common/antweb.css")
        self.assertRegex(css, r"#overview_data:not\(\.show_empty_rows\) h3\.empty_section\s*\{\s*display:none;")

    def test_toggle_link_is_a_button_that_says_its_state(self):
        inc = read("web/common/emptyRows.jsp")
        self.assertIn('setAttribute("role", "button")', inc)
        self.assertIn('setAttribute("aria-expanded", "false")', inc)
        self.assertRegex(inc, r'setAttribute\("aria-expanded", showing \? "true" : "false"\)')

    def test_collection_page_without_a_locality_still_gets_the_script(self):
        body = read("web/collection-body.jsp")
        early = re.search(r"if \(locality == null\) \{(.*?)\n   \}", body, re.S)
        self.assertIsNotNone(early, "the early return for a collection without a locality was not found")
        self.assertIn('<%@ include file="/common/emptyRows.jsp" %>', early.group(1))
        self.assertLess(early.group(1).index("emptyRows.jsp"), early.group(1).index("return;"))
        self.assertEqual(2, body.count('<%@ include file="/common/emptyRows.jsp" %>'))

    def test_map_of_one_point_opens_with_its_surroundings(self):
        node = shutil.which("node")
        self.assertTrue(node, "node is needed (it is on the GitHub runners)")
        maps = [["one", [-18.9], [47.5]],
                ["same_place_twice", [-18.9, -18.9], [47.5, 47.5]],
                ["two_close", [-18.9, -18.9001], [47.5, 47.5001]],     # about 15 m apart: one place (review of 020ad41)
                ["two_near", [-18.9, -18.95], [47.5, 47.55]],          # about 7 km apart: fitted, not closer than 12
                ["two_far", [-18.9, 34.0], [47.5, -118.2]]]
        run = subprocess.run([node, "-e", MAP_HARNESS, os.path.join(ROOT, "web/maps/sdk/drawMap.js"), json.dumps(maps)],
                             capture_output=True, text=True, timeout=60)
        self.assertEqual(0, run.returncode, run.stderr)
        out = json.loads(run.stdout)
        self.assertEqual(8, final_zoom(out["one"]), out["one"])
        self.assertEqual(8, final_zoom(out["same_place_twice"]), out["same_place_twice"])
        self.assertEqual("setView", out["one"][-1]["fn"])
        self.assertEqual([-18.9, 47.5], [round(v, 4) for v in out["one"][-1]["center"]])
        self.assertEqual(8, final_zoom(out["two_close"]), out["two_close"])
        self.assertEqual("fitBounds", out["two_near"][-1]["fn"])
        self.assertEqual("fitBounds", out["two_far"][-1]["fn"])     # distant points are still fitted to their extent
        self.assertEqual(12, final_zoom(out["two_far"]))


if __name__ == "__main__":
    unittest.main()
