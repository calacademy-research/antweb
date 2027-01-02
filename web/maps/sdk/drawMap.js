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

    // One world only (2026-12-21): at low zoom the map showed the continents again to the left and right, without
    // the dots. The tiles do not repeat (noWrap) and the view stays within the one world (maxBounds).
    const map = L.map(el, {
      preferCanvas: true,
      zoomControl: false,
      attributionControl: false,
      maxBounds: [[-85, -180], [85, 180]],
      maxBoundsViscosity: 1.0
    }).setView([parseFloat(lat) || 0, parseFloat(lon) || 0], zoom || 2);

    // --- Base layers ---
    const mapLayer = L.tileLayer(
        "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",
        { maxZoom: 19, noWrap: true, attribution: "© OpenStreetMap contributors" }
    );
    const terrainLayer = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Terrain_Base/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 13, noWrap: true, attribution: "Terrain © Esri" }
    );
    const satelliteLayer = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 19, noWrap: true, attribution: "Imagery © Esri, Maxar, Earthstar Geographics" }
    );
    const labelOverlay = L.tileLayer(
        "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}",
        { maxZoom: 19, noWrap: true, attribution: "Labels © Esri" }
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

  function addDot(bucket, lat, lon, html, fill) {
    if (!bucket) return null;
    const y = parseFloat(lat), x = parseFloat(lon);
    if (isNaN(y) || isNaN(x)) return null;

    const marker = L.circleMarker([y, x], fill ? Object.assign({}, DOT_STYLE, { fillColor: fill }) : DOT_STYLE);
    if (html) marker.bindPopup(html, { autoClose: true, closeButton: true, maxHeight: 260 });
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
  // detail (taxon maps, 2026-12-21): a plain line under the code, "Ranomafana, Madagascar. Collected 2019-03-04".
  function popupHtml(kind, name, code, img, detail) {
    const encoded = kind === "locality" || kind === "collection";
    const n = present(encoded ? formDecode(name) : name);
    const c = present(encoded ? formDecode(code) : code);
    const title = n || c;
    let html = title ? `<b>${esc(title)}</b>` : "";
    // No link without a code: "locality.do?code=" or "?code=null" only finds "Locality not found".
    if (c) html += `${html ? "<br>" : ""}<a href="${esc(LINKS[kind] + encodeURIComponent(c))}" target="_blank">${esc(kind === "specimen" ? c.toUpperCase() : c)}</a>`;
    if (present(detail)) html += `${html ? "<br>" : ""}<span class="antweb_map_detail">${esc(present(detail))}</span>`;
    if (present(img)) html += `<br><img src="${esc(img)}" alt="${esc(n)}">`;
    return `<div>${html}</div>`;
  }
  // --- A locality on the map of a search (2026-12-21, Brian Fisher) ---
  // The popup says how many specimens and species of the search are at the locality and links them: the same
  // search, narrowed to that locality code, as a specimen list. search is the page's own query (location.search);
  // a page that is not a search's (a stored map of a museum, group or place) gets the counts without the link.
  function searchLocalityHref(path, search, code) {
    const q = String(search || "").replace(/^\?/, "");
    if (!code || !/(^|&)searchMethod=advancedSearch(&|$)/.test(q)) return "";
    const drop = { output: 1, resultRank: 1, page: 1, sorted: 1, t: 1, x: 1, y: 1, ticked: 1, ciBack: 1, localityCode: 1, localityCodeSearchType: 1 };
    const kept = q.split("&").filter(p => p && !drop[p.split("=")[0]]);
    return (path || "/advancedSearch.do") + "?" + kept.join("&")
      + "&localityCodeSearchType=equals&localityCode=" + encodeURIComponent(code) + "&resultRank=specimen&output=list";
  }
  function localityCountsHtml(code, nSpecimens, nSpecies, path, search) {
    const n = parseInt(nSpecimens, 10), k = parseInt(nSpecies, 10);
    if (!(n > 0)) return "";
    const c = present(formDecode(code));
    const href = searchLocalityHref(path, search, c);
    let html = `<br>${n.toLocaleString("en-US")} ${n === 1 ? "specimen" : "specimens"}`
      + (k > 0 ? ` of ${k.toLocaleString("en-US")} species` : "")
      + (/(^|[?&])searchMethod=advancedSearch(&|$)/.test(String(search || "")) ? " in this search" : " here");
    if (href) html += `<br><a href="${esc(href)}">List ${n === 1 ? "this specimen" : "these specimens"}</a>`;
    return html;
  }
  global.antwebMapPopup = { popupHtml, formDecode, searchLocalityHref, localityCountsHtml };

  // The popup of a map point: its one locality, or "3 recorded localities here:" and each of the first ten.
  const LOCALITIES_IN_POPUP = 10;
  // The same locality sent more than once (a map stored before 27 Dec 2026 has it once per species) is one; collections
  // are named without a number (D-NUM-9).
  function placePopupHtml(all, kind) {
    const parts = [...new Set(all)];
    if (parts.length < 2) return parts[0] || "";
    const more = parts.length - LOCALITIES_IN_POPUP;
    return `<div class="antweb_map_places"><b>${kind === "collection" ? "Collections" : parts.length.toLocaleString("en-US") + " recorded localities"} here:</b>`
      + parts.slice(0, LOCALITIES_IN_POPUP).map(html => `<div style="margin-top:6px">${html}</div>`).join("")
      + (more > 0 ? `<div style="margin-top:6px">and ${more.toLocaleString("en-US")} more</div>` : "") + `</div>`;
  }
  global.antwebMapPopup.placePopupHtml = placePopupHtml;

  // --- Localities (and collections: kind "collection") ---
  // counts (optional): { specimens: [...], species: [...] } of the search at each locality (Map.java, 2026-12-21)
  global.drawMapLocalities = function (divName, latArray, lonArray, nameArray, codeArray, kind, counts) {
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 5);
    const k = kind === "collection" ? "collection" : "locality";
    const at = global.location || {};
    // One dot per map point (Brian Fisher, 27 Dec 2026, D-719): the localities recorded at the same coordinates are one
    // dot, and its popup names each of them (they were dots exactly on top of each other: only the last could be read).
    const places = new Map();
    for (let i = 0; i < latArray.length; i++) {
      let html = popupHtml(k, nameArray?.[i], codeArray?.[i]);
      if (counts && k === "locality") {
        const more = localityCountsHtml(codeArray?.[i], counts.specimens?.[i], counts.species?.[i], at.pathname, at.search);
        if (more) html = html.replace(/<\/div>$/, more + "</div>");
      }
      const key = placeKey(latArray[i], lonArray[i]) || "row" + i;
      if (!places.has(key)) places.set(key, { lat: latArray[i], lon: lonArray[i], html: [] });
      places.get(key).html.push(html);
    }
    places.forEach(p => addDot(bucket, p.lat, p.lon, placePopupHtml(p.html, k)));
    fitToDots(bucket);
  };

  // --- Species colours (Lucas Ralambo, 2026-12-14: a map of six Pheidole species was all one red) ---
  // One species: the usual red, no legend. Two to ten: a colour each. More than ten: the nine with most sites get a
  // colour, the rest one grey line "other species (N)".
  // Each entry of names is one dot (one site: the map draws a species once per place). Returns
  // { colour: {name: colour}, legend: [[label, colour, sites]] }, most sites first.
  // The colours (blue, orange, dark red, green, dark purple, light purple, black, dark teal, red, magenta) were
  // chosen and ordered by measurement, so that every pair, and each with the grey, stays apart as a protanope and
  // as a deuteranope see them (they differ in lightness, not only in hue); the commonest species get the colours
  // furthest apart. tests/unit/test_map_species_colours.py measures it: change a colour only with that test.
  const SPECIES_PALETTE = ["#0072b2", "#e69f00", "#8b0000", "#008a17", "#490092", "#b66dff", "#000000", "#004949",
                           "#ec4647", "#aa3377"];
  const OTHER_COLOUR = "#9e9e9e";
  // what: "species" (the default) or "genera" (a subfamily's map), for the grey line "other genera (N)".
  // Names that are not identified to species ("Pheidole (indet)") come last in the legend, whatever their number of
  // sites, just before the grey line (2026-12-21).
  function isIndetName(name) { return /\((indet|undet)\)/i.test(name); }
  // places (optional): the placeKey of each dot; a name counts each of its places once (a map point is one pair of
  // coordinates, D-NUM-11: two localities of a species at the same coordinates are one).
  function speciesColours(names, what, places) {
    const counts = new Map(), seen = new Set();
    (names || []).forEach((n, i) => {
      const k = present(n) || "(no name)", place = places && places[i] ? k + "\t" + places[i] : "";
      if (place && seen.has(place)) return;
      if (place) seen.add(place);
      counts.set(k, (counts.get(k) || 0) + 1);
    });
    const order = [...counts.entries()].sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1));
    const colour = {}, legend = [];
    if (order.length < 2) {
      order.forEach(([n]) => { colour[n] = DOT_STYLE.fillColor; });
      return { colour, legend };
    }
    const own = order.length <= SPECIES_PALETTE.length ? order : order.slice(0, SPECIES_PALETTE.length - 1);
    own.forEach(([n, k], i) => { colour[n] = SPECIES_PALETTE[i]; legend.push([n, SPECIES_PALETTE[i], k]); });
    legend.sort((a, b) => isIndetName(a[0]) - isIndetName(b[0]));   // a stable sort: the others keep their order
    const rest = order.slice(own.length);
    if (rest.length) {
      rest.forEach(([n]) => { colour[n] = OTHER_COLOUR; });
      legend.push(["other " + (what || "species") + " (" + rest.length + ")", OTHER_COLOUR, rest.reduce((t, [, k]) => t + k, 0)]);
    }
    return { colour, legend };
  }
  // A name in the legend: italics for the words that are names, upright for "(indet)" and morphospecies codes
  // (Brian Fisher 2026-12-16). The same rule as SciName.isNameWord (Java) and sciNameInto (Compare images).
  const NOT_A_NAME = ["indet", "undet", "sp", "spp", "cf", "nr", "aff", "group", "complex"];
  function isNameWord(word) {
    const w = /^\(.+\)$/.test(word) ? word.slice(1, -1) : word;
    return /^[A-Za-z]{2,}$/.test(w) && !NOT_A_NAME.includes(w.toLowerCase());
  }
  function sciNameHtml(name) {
    let html = "", open = false;
    String(name == null ? "" : name).replace("_x_", " x ").split(" ").forEach((word, i) => {
      const italic = isNameWord(word);
      if (open && !italic) { html += "</i>"; open = false; }
      if (i) html += " ";
      if (italic && !open) { html += "<i>"; open = true; }
      html += esc(word);
    });
    return html + (open ? "</i>" : "");
  }
  global.antwebMapColours = { speciesColours, sciNameHtml };

  const OTHER_LINE = /^other (species|genera) \(/;

  // --- Split dots: every species at a shared locality stays visible (a tester and the review of #514, 23 Dec 2026) ---
  // On a map of four Mystrium names the commonest (149 localities, blue) was drawn first and lay completely under the
  // dots of another species wherever the two were found together: three colours on the map, four in the legend.
  // Where two or more of the legend's species (or genera) have a dot at the same coordinates, ONE marker is drawn,
  // split into equal segments, one per colour, in the order of the legend, clockwise from the top: the same pair
  // always looks the same. Same size and white outline as a plain dot. Its popup lists every species there.
  // "The same coordinates" is to five decimals (about a metre). Dots at different coordinates that overlap at the
  // zoom shown are NOT joined: there the rarest is still drawn last.
  // The small maps beside a page (under 300 px, isSmallMap) and maps of one colour draw as they always did.
  function isSmallMap(bucket) {
    const box = bucket && bucket.map && bucket.map.getContainer ? bucket.map.getContainer() : null;
    return !!(box && box.offsetWidth && box.offsetWidth < 300);
  }
  function placeKey(lat, lon) {
    const y = parseFloat(lat), x = parseFloat(lon);
    return isNaN(y) || isNaN(x) ? "" : y.toFixed(5) + "," + x.toFixed(5);
  }
  // groups[i]: the legend's name of dot i (a species, or a genus); colour: {name: colour}; legend: [[label, colour, n]].
  // Returns { shared: [{ lat, lon, colours: [...], members: [{ i, group, colour }] }], joined: {i: true} }:
  // shared lists the places with two or more names, each name once (its first dot there), in the order of the
  // legend (the grey "other" names last, by name); joined marks every dot that a split marker stands for.
  function splitPlaces(latArray, lonArray, groups, colour, legend) {
    const rank = {};
    (legend || []).forEach(([name], i) => { rank[name] = i; });
    const last = (legend || []).length;
    const places = new Map();
    (latArray || []).forEach((lat, i) => {
      const key = placeKey(lat, lonArray?.[i]);
      if (!key) return;
      let place = places.get(key);
      if (!place) places.set(key, place = { lat: parseFloat(lat), lon: parseFloat(lonArray[i]), all: [], seen: {}, members: [] });
      place.all.push(i);
      const group = groups[i];
      if (place.seen[group]) return;
      place.seen[group] = true;
      place.members.push({ i, group, colour: colour[group] });
    });
    const shared = [], joined = {};
    places.forEach(place => {
      if (place.members.length < 2) return;
      place.members.sort((a, b) => (rank[a.group] ?? last) - (rank[b.group] ?? last) || (a.group < b.group ? -1 : a.group > b.group ? 1 : 0));
      const colours = [];
      place.members.forEach(m => { if (!colours.includes(m.colour)) colours.push(m.colour); });
      place.all.forEach(i => { joined[i] = true; });
      shared.push({ lat: place.lat, lon: place.lon, colours, members: place.members });
    });
    return { shared, joined };
  }
  // Equal segments, clockwise from 12 o'clock: [{ colour, from, to }] in radians as canvas arc() takes them.
  function pieSegments(colours) {
    const n = colours.length, top = -Math.PI / 2, step = 2 * Math.PI / n;
    return colours.map((c, i) => ({ colour: c, from: top + i * step, to: top + (i + 1) * step }));
  }
  // Draws one split dot on a canvas: the segments, a thin line of the outline's colour between them, the outline.
  function drawPie(ctx, x, y, r, colours, outline, weight) {
    const segments = pieSegments(colours);
    ctx.globalAlpha = 1;
    if (ctx.setLineDash) ctx.setLineDash([]);
    segments.forEach(s => {
      ctx.beginPath();
      ctx.moveTo(x, y);
      ctx.arc(x, y, r, s.from, s.to, false);
      ctx.closePath();
      ctx.fillStyle = s.colour;
      ctx.fill();
    });
    ctx.strokeStyle = outline;
    if (segments.length > 1) {
      ctx.lineWidth = 1;
      ctx.beginPath();
      segments.forEach(s => { ctx.moveTo(x, y); ctx.lineTo(x + r * Math.cos(s.from), y + r * Math.sin(s.from)); });
      ctx.stroke();
    }
    ctx.lineWidth = weight;
    ctx.beginPath();
    ctx.arc(x, y, r, 0, 2 * Math.PI, false);
    ctx.stroke();
  }
  // The maps draw their dots on one canvas (preferCanvas): a split dot is a circle marker that paints itself as
  // segments on that canvas, so 5,000 dots cost what they did (no element per dot, the same click area). Where the
  // map is not drawn on a canvas, or Leaflet has no CircleMarker to extend, it is a plain dot of its first colour;
  // the popup still lists every species.
  let SplitMarker = null;
  function splitMarker(latlng, colours) {
    const style = Object.assign({}, DOT_STYLE, { fillColor: colours[0], splitColours: colours });
    if (SplitMarker === null) {
      SplitMarker = L.CircleMarker && L.CircleMarker.extend ? L.CircleMarker.extend({
        _updatePath: function () {
          const renderer = this._renderer, ctx = renderer && renderer._ctx;
          if (!ctx || !this._point || typeof this._empty !== "function") {
            return L.CircleMarker.prototype._updatePath.call(this);
          }
          if (!renderer._drawing || this._empty()) return;
          drawPie(ctx, this._point.x, this._point.y, Math.max(Math.round(this._radius), 1),
                  this.options.splitColours, this.options.color, this.options.weight);
        }
      }) : false;
    }
    return SplitMarker ? new SplitMarker(latlng, style) : L.circleMarker(latlng, style);
  }
  // The popup of a split dot: a line per species with its colour, its name and the specimen that stands for it there
  // (the link a plain dot's popup has), and the line of detail where the map has one.
  // entries: [{ name, colour, code, detail }]
  function splitPopupHtml(entries) {
    return `<div class="antweb_map_split">` + entries.map(e => {
      const c = present(e.code);
      return `<div style="margin:2px 0"><span style="display:inline-block;width:10px;height:10px;border-radius:50%;`
        + `background:${esc(e.colour)};margin-right:6px;vertical-align:-1px"></span><b>${sciNameHtml(present(e.name))}</b>`
        + (c ? ` <a href="${esc(LINKS.specimen + encodeURIComponent(c))}" target="_blank">${esc(c.toUpperCase())}</a>` : "")
        + (present(e.detail) ? `<br><span class="antweb_map_detail">${esc(present(e.detail))}</span>` : "") + `</div>`;
    }).join("") + `</div>`;
  }
  // markers: the split dots drawn on this page (they are painted on a canvas, so a browser test finds them here)
  // The legend's line about split dots. The count line over the map of a search says it already ("One dot per
  // map point, split where species share it.", Map.DOT_PER_POINT; a reviewer on staging, 23 Dec 2026: the two lines
  // contradicted each other): there the legend does not repeat it. A map without that line (a taxon's map, a map
  // by genus) keeps the legend's line, in the same words.
  function splitNote(byGenus, countLine) {
    if (!byGenus && /split where species share it/.test(countLine || "")) return "";
    return "Split dots: map points that " + (byGenus ? "genera" : "species") + " share.";
  }

  // The legend of a taxon's map (a genus or subfamily page and its Enlarge Map; a reviewer on staging, 23 Dec 2026:
  // "Mystrium rogeri (78 localities)" there, 149 on the map of the search). A taxon's map has ONE dot per pair of
  // coordinates, whatever the species: the server keeps the first specimen read there (Map.setPoints). The dots of a
  // name are then not its localities, and the page has no other data to count them from: its legend lists the names
  // with their colours, without a number, and says what a dot is. The map of a search has a dot per species at each
  // locality (split where they share it) and keeps its counts. So has the enlarged map of a genus since 24 Dec 2026
  // (dotPerName; Brian Fisher: "use the same rule as the search map, the split dot"): no such sentence there.
  function onePerPlaceNote(byGenus) {
    return "One dot per map point; where several " + (byGenus ? "genera" : "species") + " share a map point the dot shows one of them.";
  }

  // Why the legend's numbers add up to more than the dots (final review, 24 Dec 2026: 331 localities in the legend
  // of a map of 322): a shared locality is one dot and counts for each of its species. sum: the legend's numbers
  // together; dots: the dots on the map. Nothing to say when they agree.
  function sharedNote(byGenus, sum, dots) {
    const more = sum - dots;
    if (!(more > 0) || !(dots > 0)) return "";
    return "A shared map point counts for each of its " + (byGenus ? "genera" : "species") + ": these numbers add up to " + more
      + " more than the " + dots + (dots === 1 ? " dot" : " dots") + " on the map.";
  }
  global.antwebMapSplit = { placeKey, splitPlaces, pieSegments, drawPie, splitPopupHtml, splitNote, onePerPlaceNote, sharedNote, markers: [] };

  // note: the legend's last line; counts false: the names without "(N map points)" (a taxon's map whose page sent
  // no counts). what: "species" or "genera", for the heading of a narrow map's legend.
  // The box keeps a width (production review of 9.5.0, 23 Dec 2026: a long line stretched it over the dots). On a
  // narrow map (a phone) it is closed behind its heading, "Legend (10 names)", and open its list scrolls inside:
  // it was 96 px tall and looked cut off after 7 of 10 names.
  // sumNote: a second last line, why the numbers add up to more than the dots (sharedNote).
  function addLegend(bucket, legend, splitNote, counts, what, sumNote) {
    if (!bucket || !legend.length || !L.control) return;
    bucket.hasLegend = true;
    // No legend on the small maps beside a page (232 and 262 px): it covered the dots (Brian Fisher, 2026-12-20).
    // Enlarge Map and the search maps keep it.
    const box0 = bucket.map.getContainer ? bucket.map.getContainer() : null;
    // (under 300 px: isSmallMap; it was 400, which also took the legend off the map of a search on a phone, about 370 px wide:
    // a visitor, 22 Dec 2026. There the legend is kept low, so the dots stay in view.)
    if (isSmallMap(bucket)) return;
    const narrow = box0 && box0.offsetWidth && box0.offsetWidth < 500;
    const box = L.control({ position: "bottomright" });
    box.onAdd = function () {
      const div = document.createElement("div");
      div.className = "antweb_map_legend";
      // up to half of the map's height (production review, 26 Dec 2026: at 240 px the last sentence was cut on a map of 650)
      const high = Math.max(240, Math.floor((box0 && box0.offsetHeight ? box0.offsetHeight : 0) / 2));
      div.style.cssText = "background:#fff;padding:6px 8px;border-radius:4px;box-shadow:0 1px 4px rgba(0,0,0,.3);"
        + "font:12px/1.5 sans-serif;max-width:" + (narrow ? "70vw" : "260px");
      const rows = legend.map(([name, c, k]) => `<div><span style="display:inline-block;width:10px;height:10px;`
        + `border-radius:50%;background:${c};margin-right:6px;vertical-align:-1px"></span>`
        + `${OTHER_LINE.test(name) ? esc(name) : sciNameHtml(name)}`
        + (counts === false ? "" : ` <span style="color:#666">(${k} ${k === 1 ? "map point" : "map points"})</span>`) + `</div>`).join("")
        + (splitNote ? `<div class="antweb_map_legend_split" style="margin-top:4px;color:#444">${esc(splitNote)}</div>` : "")
        + (sumNote && counts !== false ? `<div class="antweb_map_legend_sum" style="margin-top:4px;color:#444">${esc(sumNote)}</div>` : "");
      const names = legend.filter(([name]) => !OTHER_LINE.test(name)).length + (legend.length && OTHER_LINE.test(legend[legend.length - 1][0])
        ? Number((/\((\d+)\)/.exec(legend[legend.length - 1][0]) || [0, 0])[1]) : 0);
      const tall = !narrow ? high : box0 && box0.offsetHeight ? Math.max(96, Math.round(box0.offsetHeight * 0.45)) : 200;
      // closed at first on every large map; a click opens and closes it (Brian Fisher, 27 Dec 2026, D-721: "I think it
      // should be toggled off and if someone wants to see it they toggle it on"; on a phone since 23 Dec)
      div.innerHTML = `<details><summary style="cursor:pointer;font-weight:bold;padding:4px 2px">Legend (${names} ${what || "names"})</summary>`
        + `<div class="antweb_map_legend_list" style="max-height:${tall}px;overflow:auto">${rows}</div></details>`;
      // a tap or a scroll in the legend is not one on the map
      if (L.DomEvent && L.DomEvent.disableClickPropagation) { L.DomEvent.disableClickPropagation(div); L.DomEvent.disableScrollPropagation(div); }
      return div;
    };
    box.addTo(bucket.map);
    if (!narrow) bucket.legendBox = box;
  }

  // The corner where the legend hides the fewest dots (the reviewers of 27 Dec 2026: on the map of Eburopone it lay over
  // Madagascar, where most of the dots are, beside an empty ocean). Lower right as before when no corner is better.
  // corners: [[position, x, y]], the upper left point of the box in the map; dots: [[x, y]] in the map.
  // taken: the heights of what stands in the lower corners already (the zoom buttons; the marks' own legend).
  function legendCorner(width, height, boxWidth, boxHeight, dots, taken) {
    const { right = 75, left = 75 } = taken || {};
    const corners = [["bottomright", width - boxWidth - 10, height - boxHeight - right - 10],
                     ["bottomleft", 10, height - boxHeight - left - 10],
                     ["topleft", 10, 10]];
    let best = null;
    for (const [position, x, y] of corners) {
      const hidden = dots.filter(d => d[0] > x - 6 && d[0] < x + boxWidth + 6 && d[1] > y - 6 && d[1] < y + boxHeight + 6).length;
      if (!best || hidden < best.hidden) best = { position, hidden };
    }
    return best.position;
  }
  global.antwebLegendCorner = legendCorner;
  function placeLegend(bucket) {
    if (bucket && bucket.legendTouched) return;   // it has its place
    const map = bucket && bucket.map, box = bucket && bucket.legendBox;
    if (!box || !box.getContainer || !map.latLngToContainerPoint || !map.getSize) return;
    const div = box.getContainer(), size = map.getSize();
    if (!div || !div.offsetWidth || !size || !size.x) return;
    // the dots, and the marks of red-flagged specimens and possible outliers (antwebMapMarks)
    const dots = bucket.dots.filter(d => d.getLatLng).map(d => d.getLatLng()).concat(bucket.marksAt || [])
      .map(at => { const p = map.latLngToContainerPoint(at); return [p.x, p.y]; });
    const inCorner = side => {
      const corner = map.getContainer().querySelector ? map.getContainer().querySelector(".leaflet-bottom.leaflet-" + side) : null;
      return corner ? corner.offsetHeight - (corner.contains(div) ? div.offsetHeight + 10 : 0) : 75;
    };
    // the corner is chosen for the open legend, so it does not move when it is opened
    const details = div.querySelector ? div.querySelector("details") : null, wasOpen = details && details.open;
    if (details) details.open = true;
    const position = legendCorner(size.x, size.y, div.offsetWidth, div.offsetHeight, dots, { right: inCorner("right"), left: inCorner("left") });
    if (details) details.open = wasOpen;
    if (box.getPosition ? box.getPosition() !== position : position !== "bottomright") box.setPosition(position);
  }

  // What a dot of a taxon's map is, said under the map (it stood in the legend and stretched it, 23 Dec 2026).
  function noteUnderMap(bucket, text) {
    global.antwebMapSplit.note = text;
    const box = bucket && bucket.map.getContainer ? bucket.map.getContainer() : null;
    if (!box || !box.insertAdjacentElement) return;
    let p = document.getElementById("map_dot_note");
    if (!p || !p.parentNode) {
      p = document.createElement("p");
      p.id = "map_dot_note";
      // as wide as the map, adding no width of its own: on a genus page the line stretched the floating box of the small
      // map to 500 px, and the image and the map dropped below the text (production review, 24 Dec 2026)
      p.style.cssText = "margin:4px 0 0;font-size:13px;color:#444;width:0;min-width:100%";
      box.insertAdjacentElement("afterend", p);
    }
    p.textContent = text;
  }

  // --- Specimens ---
  // detailArray and legendBy: taxon maps only (2026-12-21). legendBy "genus": the colours and the legend go by genus
  // (the first word of each name), as on a subfamily's map; else by species.
  // countNames, countValues: a taxon's map, the localities of each name of its legend as the server counted them
  // (Map.LegendCounts); without them a taxon's legend has no numbers.
  // otherCount: the localities of the grey line "other species (N)", each place once, as the server counted them
  // (Map.LegendCounts.otherLocalities; Brian Fisher, 23 Dec 2026: "count a shared locality once"); without it the
  // numbers of those names are added up, as before.
  // dotPerName: the enlarged map of a genus (Map.enlarged): the server sent a dot per species at each locality.
  global.drawMapSpecimens = function (divName, latArray, lonArray, nameArray, codeArray, imageArray, detailArray, legendBy, countNames, countValues, otherCount, dotPerName) {
    const bucket = initMap(divName, latArray?.[0] || 0, lonArray?.[0] || 0, 5);
    const byGenus = legendBy === "genus";
    const groupArray = byGenus ? (nameArray || []).map(n => present(n).split(" ")[0]) : nameArray;
    const species = speciesColours(groupArray, byGenus ? "genera" : "species", latArray.map((lat, i) => placeKey(lat, lonArray[i])));
    // The species with fewest sites are drawn last, so a rare one is not hidden under a common one's dots (Brian
    // Fisher, 2026-12-14); the grey "other species" first of all.
    const rank = {};
    [...species.legend].sort((a, b) => b[2] - a[2]).forEach(([name], i) => { rank[name] = OTHER_LINE.test(name) ? -1 : i; });
    const sitesOf = i => present(groupArray?.[i]) || "(no name)";
    const order = latArray.map((_, i) => i).sort((a, b) =>
      (rank[sitesOf(a)] ?? -1) - (rank[sitesOf(b)] ?? -1) || a - b);
    // Places that two or more of the legend's names share get one split dot (see Split dots above); not on a map of
    // one colour, nor on the small maps.
    const split = species.legend.length > 1 && !isSmallMap(bucket)
      ? splitPlaces(latArray, lonArray, latArray.map((_, i) => sitesOf(i)), species.colour, species.legend)
      : { shared: [], joined: {} };
    for (const i of order) {
      if (split.joined[i]) continue;
      addDot(bucket, latArray[i], lonArray[i], popupHtml("specimen", nameArray?.[i], codeArray?.[i], imageArray?.[i], detailArray?.[i]),
             species.colour[sitesOf(i)]);
    }
    // the split dots last, on top: each shows every colour of its place
    for (const place of split.shared) {
      const marker = splitMarker([place.lat, place.lon], place.colours);
      marker.bindPopup(splitPopupHtml(place.members.map(m => ({
        name: byGenus ? m.group : nameArray?.[m.i], colour: m.colour, code: codeArray?.[m.i], detail: detailArray?.[m.i] }))),
        { autoClose: true, closeButton: true, maxHeight: 260 });
      marker.on("click", () => marker.openPopup());
      bucket.layer.addLayer(marker);
      bucket.dots.push(marker);
      global.antwebMapSplit.markers.push(marker);
    }
    const summary = document.getElementById("map_summary");
    // a taxon's map (it alone passes legendBy) with several names and no dot that names share: one dot per
    // locality, of one of its species; no count per name
    const onePerPlace = !!legendBy && !dotPerName && species.legend.length > 1 && !split.shared.length;
    let legend = species.legend, counted = !onePerPlace;
    if ((onePerPlace || dotPerName) && countNames && countValues && countNames.length) {
      // the server's count of each name's localities in place of the number of its dots; "other species (N)": the
      // localities of the names without a colour of their own, each place once (otherCount)
      const sent = {};
      countNames.forEach((n, i) => { sent[present(n)] = Number(countValues[i]) || 0; });
      const own = legend.filter(([name]) => !OTHER_LINE.test(name)).map(([name]) => name);
      const rest = typeof otherCount === "number" && otherCount >= 0 ? otherCount
        : Object.keys(sent).filter(n => !own.includes(n)).reduce((t, n) => t + sent[n], 0);
      legend = legend.map(([name, c, k]) => [name, c, OTHER_LINE.test(name) ? rest : (name in sent ? sent[name] : k)]);
      counted = true;
    }
    // the dots one can see: one per pair of coordinates (two localities of one species at one spot are one)
    const seen = new Set(order.map(i => placeKey(latArray[i], lonArray[i])).filter(k => k)).size;
    const sums = onePerPlace ? "" : sharedNote(byGenus,
      split.shared.length ? legend.reduce((t, row) => t + (Number(row[2]) || 0), 0) : 0, seen);
    addLegend(bucket, legend, !onePerPlace && split.shared.length ? splitNote(byGenus, summary && summary.textContent) : "",
              counted, byGenus ? "genera" : "names",   // "names": "(indet)" is one of them and is not a species
              sums);
    if (onePerPlace) noteUnderMap(bucket, onePerPlaceNote(byGenus));
    // once the map stands still on its dots (the fit can be animated), and a last time when its size was corrected
    // (below); then the legend stays where it is, whatever the reader does with the map
    if (bucket.map.once) bucket.map.once("moveend", () => placeLegend(bucket));
    fitToDots(bucket);
    setTimeout(() => { placeLegend(bucket); bucket.legendTouched = true; }, 1200);
  };

  // --- Single Point ---
  global.drawMapSinglePoint = function (divName, lat, lon, name, code, img) {
    const bucket = initMap(divName, lat, lon, 8);
    addDot(bucket, lat, lon, popupHtml("specimen", name, code, img));
  };

  // --- Marked specimens (Brian Fisher, 27 Dec 2026, D-718; MapMarks.java) ---
  // Red-flagged specimens (a black dot with a white cross; on no list and in no count) and possible distribution
  // outliers (a yellow dot with a dark ring), over the dots of the map, for everyone. Each differs from the dots of the
  // species in shape too, not in colour alone. The map is fitted to its own dots: one wrong coordinate would show half
  // the world on every small map; the legend's line takes the map to the marks. The small maps have no legend.
  const MARKS = {
    outlier: { words: "possible outlier", popup: "Possible outlier: far from the other records of this name",
      svg: '<circle cx="10" cy="10" r="7.5" fill="#ffd400" stroke="#111" stroke-width="2.5"/>' },
    flagged: { words: "red-flagged, not counted", popup: "Red-flagged: not counted",
      svg: '<circle cx="10" cy="10" r="8.5" fill="#111" stroke="#fff" stroke-width="2"/><path d="M6.6 6.6L13.4 13.4M13.4 6.6L6.6 13.4" stroke="#fff" stroke-width="2.2"/>' }
  };
  const MARKS_IN_POPUP = 8;
  // A curator gets from a possible outlier to the form that answers it (Brian Fisher, 1 Jan 2027: "now that I see the
  // yellow circles everywhere there has to be a quick way to go to the form to see they are fine"). The map is the same
  // for everyone (D-718): the dots and their words do not change, only this link is added for a logged-in curator,
  // whom the page shows by the link to the curators' tools in its header (common/loginPanel.jsp). The form lists the
  // species of that specimen (possibleOutliers.do?code=) and checks the login itself.
  const REVIEW = "/possibleOutliers.do?code=";
  function curatorOnPage() {
    try { return !!(global.document && global.document.querySelector && global.document.querySelector('a[href*="/curate.do"]')); } catch (e) { return false; }
  }
  function markSvg(kind, size) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 20 20" aria-hidden="true" style="display:block">${MARKS[kind].svg}</svg>`;
  }
  // marks: [{ kind, name, code, detail }] at one place
  function markPopupHtml(marks) {
    const review = curatorOnPage();
    const rows = marks.slice(0, MARKS_IN_POPUP).map(m => `<div style="margin:2px 0"><b>${sciNameHtml(present(m.name))}</b>`
      + ` <a href="${esc(LINKS.specimen + encodeURIComponent(present(m.code)))}" target="_blank">${esc(present(m.code).toUpperCase())}</a>`
      + (present(m.detail) ? `<br><span class="antweb_map_detail">${esc(present(m.detail))}</span>` : "")
      + (m.kind === "outlier" && review ? ` <a class="antweb_map_review" href="${esc(REVIEW + encodeURIComponent(present(m.code)))}" target="_blank">Review</a>` : "")
      + `</div>`).join("");
    const more = marks.length - MARKS_IN_POPUP;
    return `<div class="antweb_map_mark">${rows}${more > 0 ? `<div>and ${more} more</div>` : ""}`
      + `<div style="margin-top:3px"><b>${esc(MARKS[marks[0].kind].popup)}</b></div></div>`;
  }
  // The small maps beside a page have no legend: a line under the map says what its marks are (the reviewers of 27 Dec
  // 2026). One mark alone (a specimen's own map): the words of its popup.
  function keyUnderMap(bucket, all) {
    const kinds = ["outlier", "flagged"].filter(k => all[k].length);
    const box = bucket.map.getContainer ? bucket.map.getContainer() : null;
    if (!kinds.length || !box || !box.insertAdjacentElement) return;
    const one = kinds.length === 1 && all[kinds[0]].length === 1 && bucket.dots.length <= 1;
    const old = box.nextElementSibling;
    if (old && old.className === "antweb_map_marks_note") old.remove();
    const p = document.createElement("p");
    p.className = "antweb_map_marks_note";
    p.style.cssText = "margin:4px 0 0;font-size:12px;line-height:1.4;color:#444;width:0;min-width:100%";
    p.innerHTML = kinds.map(k => `<span style="display:inline-block;width:12px;margin-right:4px;vertical-align:-2px">${markSvg(k, 12)}</span>`
      + esc(one ? MARKS[k].popup : MARKS[k].words)).join("<br>");
    box.insertAdjacentElement("afterend", p);
  }
  global.antwebMapMarks = function (divName, latArray, lonArray, kinds, names, codes, details) {
    const bucket = mapRegistry[divName];
    if (!bucket || !L.divIcon || !L.marker) return;
    const small = isSmallMap(bucket), size = small ? 14 : 20;
    const places = {}, all = { outlier: [], flagged: [] };
    latArray.forEach((lat, i) => {
      const kind = kinds[i], y = parseFloat(lat), x = parseFloat(lonArray[i]);
      if (!MARKS[kind] || isNaN(y) || isNaN(x)) return;
      const key = kind + ":" + placeKey(y, x);
      (places[key] = places[key] || { kind, at: [y, x], marks: [] }).marks.push({ kind, name: names[i], code: codes[i], detail: details[i] });
      all[kind].push([y, x]);
      (bucket.marksAt = bucket.marksAt || []).push([y, x]);
    });
    Object.values(places).forEach(p => {
      const marker = L.marker(p.at, { title: MARKS[p.kind].words, alt: MARKS[p.kind].words, zIndexOffset: p.kind === "flagged" ? 1000 : 500,
        icon: L.divIcon({ className: "antweb_map_" + p.kind, html: markSvg(p.kind, size), iconSize: [size, size], iconAnchor: [size / 2, size / 2] }) });
      marker.bindPopup(markPopupHtml(p.marks), { autoClose: true, closeButton: true, maxHeight: 260 });
      bucket.layer.addLayer(marker);
    });
    if (small) { keyUnderMap(bucket, all); return; }
    if (!L.control || !(all.outlier.length + all.flagged.length)) return;
    const box = L.control({ position: "bottomleft" });
    box.onAdd = function () {
      const div = document.createElement("div");
      div.className = "antweb_map_marks_legend";
      div.style.cssText = "background:#fff;padding:6px 8px;border-radius:4px;box-shadow:0 1px 4px rgba(0,0,0,.3);font:12px/1.6 sans-serif";
      const line = (svg, words) => `<span style="display:inline-block;width:14px;margin-right:6px;vertical-align:-2px">${svg}</span>${words}`;
      div.innerHTML = (bucket.hasLegend ? "" : `<div>${line(`<svg width="14" height="14" viewBox="0 0 20 20" aria-hidden="true"><circle cx="10" cy="10" r="7" fill="${DOT_STYLE.fillColor}"/></svg>`, "map point")}</div>`)
        + ["outlier", "flagged"].filter(k => all[k].length).map(k => `<div><button type="button" data-mark="${k}" title="Show on the map"`
          + ` style="background:none;border:0;padding:0;font:inherit;color:inherit;cursor:pointer;text-align:left">${line(markSvg(k, 14), esc(MARKS[k].words) + ` <span style="color:#666">(${all[k].length} ${all[k].length === 1 ? "specimen" : "specimens"})</span>`)}</button></div>`).join("");
      if (div.querySelectorAll) div.querySelectorAll("button[data-mark]").forEach(b => b.addEventListener("click", () => {
        const at = all[b.getAttribute("data-mark")];
        if (at.length === 1) bucket.map.setView(at[0], 4); else bucket.map.fitBounds(at, { padding: [40, 40], maxZoom: 6 });
      }));
      if (L.DomEvent && L.DomEvent.disableClickPropagation) { L.DomEvent.disableClickPropagation(div); L.DomEvent.disableScrollPropagation(div); }
      return div;
    };
    box.addTo(bucket.map);
  };
  global.antwebMapMarks.popupHtml = markPopupHtml;

  // --- Resize all maps on load ---
  document.addEventListener("DOMContentLoaded", () => {
    setTimeout(() => {
      Object.values(mapRegistry).forEach(b => b.map.invalidateSize());
    }, 800);
  });
})(window);
