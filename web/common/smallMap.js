/* The small maps of image rows: View images' last column (search/compareImages-body.jsp: a map of the specimen or of
   its species) and the Images tab of a place with "Fourth image: Map" (taxonomicPageImages-body.jsp: the species or
   genus within the place). Leaflet, as the site's other maps, loaded with the first map; each map is drawn when its
   row scrolls into view, without wheel zoom (the page scrolls) and without a key: a small map shows places only.
   AntwebSmallMap.draw(box, {points: [[lat, lon], ...], marker: [lat, lon] or null, markerTip: text, zoomOne: zoom
   level when there is one place, zoomMax: the closest fit of several places, POINTS_ZOOM_MAX when not given,
   view: [[south, west], [north, east]] or null: the place of the page, when it is small (ImageRowMaps.placeView);
   every map given the same view shows the same area, so the rows compare at a glance: the place with a small margin,
   not closer than PLACE_ZOOM_MAX, wider only for a map with a place outside it. Without a view nothing changes (View
   images, a large place, the map of the specimen)}). Leaflet's map is left on its box as box._antwebMap (for the
   browser tests and the console: box._antwebMap.getZoom(), getCenter()). The map takes the
   size of its box (set by the page's style) and follows it when the window changes; the fit keeps the places clear of
   the zoom buttons and the attribution (bottom right) and of a link laid over the top left. The dots: one style, DOT. Tests: tests/unit/test_place_images_fourth_map.py, test_small_map_dots.py. */
var AntwebSmallMap = (function () {
  var POINTS_ZOOM_MAX = 8;   // the fit of a row's own places: not closer, so the surroundings show
  var PLACE_ZOOM_MAX = 11;   // the fit of a small place (view): not closer, so a very small island keeps some sea
  // A place of the species or genus: the red of "Map of specimen", a white outline, large enough to see on a tile of
  // 190 px (2026-12-22; was grey-blue, 3 px, lost against the map once the maps zoomed in). Leaflet draws the dots
  // in its overlay pane, above the map tiles and their place names.
  var RED = '#c62828';
  var DOT = { radius: 4, weight: 1, color: '#fff', fillColor: RED, fillOpacity: 1 };
  // The specimen of the row (Map of specimen; on a map of the species, among its dots, with a dark outline).
  var MARKER = { radius: 5, weight: 2, color: '#fff', fillColor: RED, fillOpacity: 1 };
  var MARKER_AMONG_DOTS = { radius: 6, weight: 2, color: '#222', fillColor: RED, fillOpacity: 1 };
  var waiting = null;
  function withLeaflet(cb) {
    if (window.L && window.L.map) { cb(); return; }
    if (waiting) { waiting.push(cb); return; }
    waiting = [cb];
    var css = document.createElement('link');
    css.rel = 'stylesheet';
    css.href = 'https://unpkg.com/leaflet@1.9.4/dist/leaflet.css';
    document.head.appendChild(css);
    var js = document.createElement('script');
    js.src = 'https://unpkg.com/leaflet@1.9.4/dist/leaflet.js';
    js.onload = function () { var w8 = waiting; waiting = null; w8.forEach(function (f) { f(); }); };
    document.head.appendChild(js);
  }
  var watch = 'IntersectionObserver' in window ? new IntersectionObserver(function (seen) {
    seen.forEach(function (s) { if (s.isIntersecting) { watch.unobserve(s.target); s.target._draw(); } });
  }, { rootMargin: '300px' }) : null;
  function draw(box, o) {
    var pts = o.points || [];
    box._draw = function () { withLeaflet(function () {
      // the zoom control bottom right and small (the page's style): top left it covered a marker
      var map = L.map(box, { scrollWheelZoom: false, zoomControl: false, attributionControl: true });
      box._antwebMap = map;
      L.control.zoom({ position: 'bottomright' }).addTo(map);
      map.attributionControl.setPrefix(false);   // compact: the source of the map only
      L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 18, attribution: '\u00a9 OpenStreetMap' }).addTo(map);
      var b = [];
      pts.forEach(function (p) { L.circleMarker(p, DOT).addTo(map); b.push(p); });
      if (o.marker) {
        var m = L.circleMarker(o.marker, pts.length ? MARKER_AMONG_DOTS : MARKER).addTo(map);
        if (o.markerTip) m.bindTooltip(o.markerTip);
        b.push(o.marker);
      }
      if (!b.length) return;
      // one place: not closer than zoomOne, so its island or region is recognised; several: fitted with a margin
      // that leaves the corners with the controls free, not closer than zoom 8
      // a view: the place itself, the same in every row; a place of this row outside it widens this row's map
      function fit() {
        if (o.view) { map.fitBounds(L.latLngBounds(o.view).extend(L.latLngBounds(b)), { padding: [6, 6], maxZoom: PLACE_ZOOM_MAX }); return; }
        if (b.length === 1) map.setView(b[0], o.zoomOne || 5);
        else map.fitBounds(b, { paddingTopLeft: [14, 26], paddingBottomRight: [34, 20], maxZoom: o.zoomMax || POINTS_ZOOM_MAX });
      }
      fit();
      // the box is sized by the page (a tile that scales with the window): Leaflet reads it again after layout and
      // whenever it changes, and draws the whole area
      var seen = box.clientWidth + 'x' + box.clientHeight;
      function resized() {
        var now = box.clientWidth + 'x' + box.clientHeight;
        map.invalidateSize();
        if (now !== seen) { seen = now; fit(); }
      }
      setTimeout(resized, 0);
      if ('ResizeObserver' in window) new ResizeObserver(resized).observe(box);
    }); };
    if (watch) watch.observe(box); else box._draw();
  }
  // A page with more map points than its one query reads (ImageRowMaps.MAX_POINTS; Madagascar by species): the rows
  // left out say so, and one line above the first row counts them (taxonomicPageImages-body.jsp, 2026-12-22; was
  // "Map not loaded: this page has too many places for its small maps", which read as broken).
  // Test: tests/unit/test_small_map_not_shown.py.
  var NOT_SHOWN = 'Map not shown here: this page has too many map points to load at once.';
  // The rows (their keys, in page order) without a map on a page whose data was cut; none when nothing was cut:
  // a row without places then has no georeferenced specimens in the place.
  function notShownKeys(data, rowKeys) {
    if (!data || !data.cut) return [];
    var points = data.points || {};
    return (rowKeys || []).filter(function (k) { return !(points[k] && points[k].length); });
  }
  // "412 of the 1,219 maps on this page are not shown, because ..."; null when every map is shown
  function notShownNotice(n, m) {
    if (!(n > 0)) return null;
    function num(x) { return Number(x).toLocaleString('en-US'); }
    return num(n) + ' of the ' + num(m) + ' maps on this page ' + (n === 1 ? 'is' : 'are') + ' not shown, because the page has'
      + ' too many map points to load at once. Use Bigger map on ' + (n === 1 ? 'that row' : 'those rows')
      + ', or choose a smaller place or one genus.';
  }
  return { draw: draw, withLeaflet: withLeaflet, DOT: DOT, MARKER: MARKER,
    NOT_SHOWN: NOT_SHOWN, notShownKeys: notShownKeys, notShownNotice: notShownNotice };
})();
