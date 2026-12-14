(function (global) {
  const DOT_STYLE = {
    radius: 6,
    color: "#ffffff",
    weight: 2,
    fillColor: "#ff3b3b",
    fillOpacity: 1
  };
  const ONE_PLACE_ZOOM = 8;      // a map of one place opens with its surroundings (about 150 km around it)
  const CLOSEST_FIT_ZOOM = 12;   // several places close together are not fitted closer than this

  const style = document.createElement("style");
  style.textContent = `
    .leaflet-container { position: relative !important; z-index: 0 !important; }
    .leaflet-popup-content a {
      color: #0074d9;
      text-decoration: none;
      font-weight: 600;
    }
    .leaflet-popup-content a:hover { text-decoration: underline; }
    .leaflet-popup-content img { 
      max-width: 160px; 
      margin-top: 4px; 
      border-radius: 6px; 
      display: block;
    }
    .antweb-map-legend {
      background: rgba(255, 255, 255, 0.94);
      border: 1px solid #b9b9b9;
      border-radius: 4px;
      padding: 6px 9px;
      font-size: 12px;
      line-height: 1.5;
      color: #222;
      max-width: 250px;
      max-height: 300px;
      overflow-y: auto;
    }
    .antweb-map-legend ul { list-style: none; margin: 2px 0 0; padding: 0; }
    .antweb-map-legend li { display: flex; align-items: center; gap: 6px; margin: 0; padding: 0; }
    .antweb-map-legend-dot {
      flex: none; width: 10px; height: 10px; border-radius: 50%;
      border: 1px solid #ffffff; box-shadow: 0 0 0 1px #777;
    }
    .antweb-map-legend-name { flex: 1; overflow-wrap: anywhere; }
    .antweb-map-legend-n { flex: none; color: #555; font-variant-numeric: tabular-nums; }
  `;
  document.head.appendChild(style);

  const mapRegistry = {};

  function initMap(divName, lat, lon, zoom) {
    if (mapRegistry[divName]) return mapRegistry[divName];

    let el = document.getElementById(divName) ||
        document.getElementById("map") ||
        document.getElementById("map-canvas");

    if (!el) {
      el = document.createElement("div");
      el.id = divName || "map";
      el.style.height = "500px";
      el.style.width = "100%";
      document.body.appendChild(el);
    }

    const map = L.map(el, {
      preferCanvas: true,
      zoomControl: false,
      attributionControl: false
    }).setView([parseFloat(lat) || 0, parseFloat(lon) || 0], zoom || 2);

    // --- Base layers ---
    const mapLayer = L.tileLayer(
        "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",
        { maxZoom: 19, attribution: "© OpenStreetMap contributors" }
    );
    const terrainLayer = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Terrain_Base/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 13, attribution: "Terrain © Esri" }
    );
    const satelliteLayer = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 19, attribution: "Imagery © Esri, Maxar, Earthstar Geographics" }
    );
    const labelOverlay = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 19, attribution: "Labels © Esri" }
    );
    const hybridLayer = L.layerGroup([satelliteLayer, labelOverlay]);

    mapLayer.addTo(map);
    L.control.layers(
        { "Map": mapLayer, "Terrain": terrainLayer, "Satellite": hybridLayer },
        null,
        { position: "topright" }
    ).addTo(map);

    L.control.zoom({ position: "bottomright" }).addTo(map);
    L.control.attribution({ prefix: "", position: "bottomleft" }).addTo(map);
    if (L.control.fullscreen) L.control.fullscreen({ position: "topright" }).addTo(map);

    // --- No clustering: show all dots directly ---
    const layer = L.layerGroup().addTo(map);

    mapRegistry[divName] = { map, layer, dots: [] };

    // Fix sizing for hidden grid cells
    setTimeout(() => map.invalidateSize(), 400);
    return mapRegistry[divName];
  }

  // style: what differs from DOT_STYLE (a species' colour, a larger ring); none for the usual red dot
  function addDot(bucket, lat, lon, html, style) {
    if (!bucket) return null;
    const y = parseFloat(lat), x = parseFloat(lon);
    if (isNaN(y) || isNaN(x)) return null;

    const marker = L.circleMarker([y, x], style ? Object.assign({}, DOT_STYLE, style) : DOT_STYLE);
    if (html) marker.bindPopup(html, { autoClose: true, closeButton: true });
    marker.on("click", () => marker.openPopup());
    bucket.layer.addLayer(marker);
    bucket.dots.push(marker);
    return marker;
  }

  function fitToDots(bucket) {
    if (!bucket || !bucket.dots.length) return;
    const bounds = L.featureGroup(bucket.dots).getBounds();
    // One place (a specimen's map, or several records at one spot): fitting it gave the closest zoom, a green
    // tile with a dot (2026-12-09). Show the surroundings instead; several places are never fitted closer than
    // zoom 12.
    const sw = bounds && bounds.getSouthWest(), ne = bounds && bounds.getNorthEast();
    // records a few metres apart count as one place too (review of 020ad41): about 100 m
    if (sw && ne && Math.abs(ne.lat - sw.lat) < 0.001 && Math.abs(ne.lng - sw.lng) < 0.001) {
      bucket.map.setView([sw.lat, sw.lng], ONE_PLACE_ZOOM);
    } else {
      bucket.map.fitBounds(bounds, { padding: [30, 30], maxZoom: CLOSEST_FIT_ZOOM });
    }
  }

  // --- Basic dot map ---
  global.drawMap = function (divName, latArray, lonArray) {
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 4);
    for (let i = 0; i < latArray.length; i++) {
      addDot(bucket, latArray[i], lonArray[i]);
    }
    fitToDots(bucket);
  };

  // --- Popup text and links (antwebMapPopup is also used by tests/unit/test_map_popups.py) ---
  // Locality names and codes, and collection codes, arrive form-encoded ("West+Bengal%2C+India",
  // "loc22.8%2C88.3"): Map.java writes them that way and the maps stored in object_map hold them so.
  // Decode once, then build the link with one encodeURIComponent. Showing them undecoded and encoding
  // them again gave "locality.do?code=loc22.8%252C88.3" (Locality not found), 2026-10-22.
  function formDecode(value) {
    const s = value == null ? "" : String(value);
    try { return decodeURIComponent(s.replace(/\+/g, " ")); } catch (e) { return s; }
  }
  function present(value) {
    const s = value == null ? "" : String(value).trim();
    return s && s !== "null" && s !== "undefined" ? s : "";
  }
  function esc(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, c =>
        ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
  }
  // kind: "locality" (locality.do?code=), "collection" (collection.do?name=) or "specimen" (specimen.do?name=).
  const LINKS = { locality: "/locality.do?code=", collection: "/collection.do?name=", specimen: "/specimen.do?name=" };
  function popupHtml(kind, name, code, img) {
    const encoded = kind === "locality" || kind === "collection";
    const n = present(encoded ? formDecode(name) : name);
    const c = present(encoded ? formDecode(code) : code);
    const title = n || c;
    let html = title ? `<b>${esc(title)}</b>` : "";
    // No link without a code: "locality.do?code=" or "?code=null" only finds "Locality not found".
    if (c) html += `${html ? "<br>" : ""}<a href="${esc(LINKS[kind] + encodeURIComponent(c))}" target="_blank">${esc(c)}</a>`;
    if (present(img)) html += `<br><img src="${esc(img)}" alt="${esc(n)}">`;
    return `<div>${html}</div>`;
  }
  global.antwebMapPopup = { popupHtml, formDecode };

  // --- Localities (and collections: kind "collection") ---
  global.drawMapLocalities = function (divName, latArray, lonArray, nameArray, codeArray, kind) {
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 5);
    const k = kind === "collection" ? "collection" : "locality";
    for (let i = 0; i < latArray.length; i++) {
      addDot(bucket, latArray[i], lonArray[i], popupHtml(k, nameArray?.[i], codeArray?.[i]));
    }
    fitToDots(bucket);
  };

  // --- Specimens ---
  global.drawMapSpecimens = function (divName, latArray, lonArray, nameArray, codeArray, imageArray) {
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 5);
    for (let i = 0; i < latArray.length; i++) {
      addDot(bucket, latArray[i], lonArray[i], popupHtml("specimen", nameArray?.[i], codeArray?.[i], imageArray?.[i]));
    }
    fitToDots(bucket);
  };

  // --- Specimens of a search, one colour per species (Lucas Ralambo, 2026-12-14: six Pheidole species on one map,
  // every dot the same red). Only the search's map asks for this (Map.specimenMapFunction); the maps of taxon,
  // place and field guide pages stay red. Tests: tests/unit/test_map_species_colours.py.
  // Colours told apart with the common forms of colour blindness (Okabe and Ito's set without its yellow, which is
  // lost on the map, and a dark red for the eighth); the dots keep their white edge.
  const SPECIES_COLOURS = ["#0072b2", "#d55e00", "#009e73", "#cc79a7", "#e69f00", "#56b4e9", "#000000", "#882255"];
  const OTHER_SPECIES_COLOUR = "#8a8a8a";
  const RING_STEP = 4, MAX_RINGS = 4;   // several species at one place: each earlier dot 4 px wider, up to 4 rings

  // names: the species of each dot. Gives each dot's row and the legend's rows, the species with most dots first;
  // with more species than colours the last row is "N other species" in grey.
  function speciesRows(names) {
    const count = new Map();
    names.forEach(n => count.set(n, (count.get(n) || 0) + 1));
    const order = Array.from(count.keys()).sort((a, b) => count.get(b) - count.get(a) || (a < b ? -1 : a > b ? 1 : 0));
    const own = order.length <= SPECIES_COLOURS.length ? order.length : SPECIES_COLOURS.length - 1;
    const rows = order.slice(0, own).map((name, i) => ({ name, n: count.get(name), colour: SPECIES_COLOURS[i], species: true }));
    if (own < order.length) {
      const rest = order.slice(own);
      rows.push({ name: rest.length + " other species", n: rest.reduce((sum, name) => sum + count.get(name), 0),
                  colour: OTHER_SPECIES_COLOUR, species: false });
    }
    const rowOf = new Map();
    order.forEach((name, i) => rowOf.set(name, Math.min(i, rows.length - 1)));
    return { rows, rowOf };
  }

  function legendHtml(rows) {
    const items = rows.map(r => {
      const tag = r.species ? "i" : "span";   // a species name in italics; "4 other species" is not a name
      return `<li><span class="antweb-map-legend-dot" style="background:${r.colour}"></span>`
          + `<${tag} class="antweb-map-legend-name">${esc(r.name)}</${tag}>`
          + `<span class="antweb-map-legend-n">${r.n.toLocaleString("en-US")}</span></li>`;
    });
    return `<b title="The number after a name is its dots on this map: one for each place where the species was collected">`
        + `Species</b><ul>${items.join("")}</ul>`;
  }
  global.antwebMapSpecies = { speciesRows, legendHtml };

  global.drawMapSpeciesSpecimens = function (divName, latArray, lonArray, nameArray, codeArray, imageArray) {
    const names = [];
    for (let i = 0; i < latArray.length; i++) names.push(present(nameArray?.[i]) || "(no name)");
    const { rows, rowOf } = speciesRows(names);
    if (rows.length < 2) {   // one species: nothing to tell apart, the usual red map
      return global.drawMapSpecimens(divName, latArray, lonArray, nameArray, codeArray, imageArray);
    }
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 5);

    // Two species collected at the same coordinates would hide each other: the dot drawn first is wider, so it
    // shows as a ring around the next one (the species with more dots outside).
    const places = new Map();
    for (let i = 0; i < latArray.length; i++) {
      const key = latArray[i] + ":" + lonArray[i];
      if (!places.has(key)) places.set(key, []);
      places.get(key).push(i);
    }
    const dots = [];
    places.forEach(list => {
      list.sort((a, b) => rowOf.get(names[a]) - rowOf.get(names[b]));
      list.forEach((i, at) => {
        const rings = Math.min(list.length - 1 - at, MAX_RINGS);
        dots.push({ i, radius: DOT_STYLE.radius + RING_STEP * rings });
      });
    });
    dots.sort((a, b) => b.radius - a.radius);   // wide dots first: a ring never covers a neighbour's dot
    dots.forEach(d => {
      addDot(bucket, latArray[d.i], lonArray[d.i],
          popupHtml("specimen", nameArray?.[d.i], codeArray?.[d.i], imageArray?.[d.i]),
          { fillColor: rows[rowOf.get(names[d.i])].colour, radius: d.radius });
    });
    fitToDots(bucket);

    const legend = L.control({ position: "topleft" });
    legend.onAdd = function () {
      const div = document.createElement("div");
      div.className = "antweb-map-legend";
      div.innerHTML = legendHtml(rows);
      if (L.DomEvent) {   // scrolling or clicking the legend does not move the map
        L.DomEvent.disableClickPropagation(div);
        L.DomEvent.disableScrollPropagation(div);
      }
      return div;
    };
    legend.addTo(bucket.map);
  };

  // --- Single Point ---
  global.drawMapSinglePoint = function (divName, lat, lon, name, code, img) {
    const bucket = initMap(divName, lat, lon, 8);
    addDot(bucket, lat, lon, popupHtml("specimen", name, code, img));
  };

  // --- Resize all maps on load ---
  document.addEventListener("DOMContentLoaded", () => {
    setTimeout(() => {
      Object.values(mapRegistry).forEach(b => b.map.invalidateSize());
    }, 800);
  });
})(window);
