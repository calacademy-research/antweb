// Runs AntWeb's real map scripts (web/maps/sdk/drawMap.js and web/maps/drawGoogleMap.js) under Node with a
// stand-in for Leaflet and the page, runs map functions the way a page does and prints, for each call, every dot
// (place, style, popup) and every legend put on the map. Used by tests/unit/test_map_species_colours.py.
//
// Usage: node map_species_harness.js <repo root> <file with one map function call per line>
"use strict";
const fs = require("fs");
const path = require("path");
const vm = require("vm");

const [root, callsFile] = process.argv.slice(2);
let dots = [], legends = [];

function chain() {
  const o = new Proxy(function () {}, { get: (t, k) => (k === "then" ? undefined : (...a) => o), apply: () => o });
  return o;
}
const element = () => ({ style: {}, appendChild() {}, set textContent(v) {}, id: "", className: "", innerHTML: "" });

const L = {
  map: () => ({ setView() { return this; }, fitBounds() {}, invalidateSize() {} }),
  tileLayer: () => chain(),
  layerGroup: () => ({ addTo() { return this; }, addLayer() {} }),
  // A control made by the page (the legend) is asked for its element when it is added, as Leaflet does.
  control: Object.assign((options) => ({
    options: options || {},
    addTo(map) {
      if (typeof this.onAdd === "function") {
        const el = this.onAdd(map);
        legends.push({ position: this.options.position || "", className: el.className, html: el.innerHTML });
      }
      return this;
    },
  }), { layers: () => chain(), zoom: () => chain(), attribution: () => chain() }),
  featureGroup: () => ({ getBounds: () => null }),
  DomEvent: { disableClickPropagation() {}, disableScrollPropagation() {} },
  circleMarker: (latlng, style) => {
    const dot = { lat: latlng[0], lon: latlng[1], style: Object.assign({}, style), popup: null };
    dots.push(dot);
    const m = { bindPopup(html) { dot.popup = html; return m; }, on() { return m; } };
    return m;
  },
};

const document = {
  createElement: element,
  head: { appendChild() {} },
  body: { appendChild() {} },
  getElementById: () => element(),
  addEventListener() {},
};

const sandbox = { L, document, console, setTimeout: () => 0 };
sandbox.window = sandbox;
vm.createContext(sandbox);
for (const f of ["web/maps/sdk/drawMap.js", "web/maps/drawGoogleMap.js"]) {
  vm.runInContext(fs.readFileSync(path.join(root, f), "utf8"), sandbox, { filename: f });
}

const out = [];
for (const line of fs.readFileSync(callsFile, "utf8").split("\n")) {
  if (!line.trim()) continue;
  dots = []; legends = [];
  vm.runInContext(line, sandbox);
  out.push({ dots, legends });
}
process.stdout.write(JSON.stringify(out));
