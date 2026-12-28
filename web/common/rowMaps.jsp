<%-- The small maps of the rows of an images page (fourth=map, fourth=specimen), at the end of the page: a place's Images
     tab (taxonomicPageImages-body.jsp) and a taxon's (taxonChildImages.jsp, 2026-12-27). Reads the request attributes
     rowMapsJson, rowMapsKind, rowMapsView and rowMapsAnywhere (no place: the maps are of all of AntWeb) that TaxaPageAction or
     BrowseAction set; draws nothing without them. Dynamic include. Tests: tests/unit/test_place_images_fourth_map.py,
     test_taxon_images_fourth_map.py. --%><%@ page language="java" %>
<%@ page import="org.calacademy.antweb.ImageRowMaps" %>
<%@ page import="org.calacademy.antweb.util.AntwebProps" %>
<%  // The small maps of the rows (fourth=map, fourth=specimen): the places of every row from one query (TaxaPageAction,
    // ImageRowMaps.load, loadSpecimens), drawn as each row scrolls into view (common/smallMap.js, as View images).
    String rowMapsJson = (String) request.getAttribute("rowMapsJson");
    String rowMapsView = (String) request.getAttribute("rowMapsView");   // numbers only (ImageRowMaps.placeViewJson)
    if (rowMapsJson != null) { %>
<script id="row_maps_data" type="application/json"><%= rowMapsJson %></script>
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.js") %>"></script>
<script>
(function () {
  var data = JSON.parse(document.getElementById('row_maps_data').textContent);
  var boxes = document.querySelectorAll('.row_map');
  var anywhere = <%= request.getAttribute("rowMapsAnywhere") != null %>;
  var ofSpecimen = <%= ImageRowMaps.SPECIMEN.equals(request.getAttribute("rowMapsKind")) %>;
  // a small place: its box, the one view of every map of the page (ImageRowMaps.placeView); null for a large place
  var placeView = <%= rowMapsView == null ? "null" : rowMapsView %>;
  // cut: the page has more map points than its maps hold; the rows left out say so, and one line above the first
  // row counts them (a map of the specimen is never cut)
  var rowKeys = [];
  for (var k = 0; k < boxes.length; k++) rowKeys.push(boxes[k].getAttribute('data-key'));
  var notShown = ofSpecimen ? [] : AntwebSmallMap.notShownKeys(data, rowKeys);
  var notice = document.getElementById('row_maps_notice');
  var noticeLine = AntwebSmallMap.notShownNotice(notShown.length, boxes.length);
  if (notice && noticeLine) { notice.textContent = noticeLine; notice.style.display = ''; }
  for (var i = 0; i < boxes.length; i++) {
    var box = boxes[i], key = box.getAttribute('data-key'), pts = (data.points || {})[key];
    // one place: its surroundings stay in view (a species' place zoom 8, as the small maps of taxon pages; a
    // specimen's place, which may be anywhere, zoom 6, as View images' map of the specimen). A page without a place:
    // zoom 5, so that the country can be read (27 Dec 2026: a species of one place in Mozambique showed only "Lugela").
    if (pts && pts.length && ofSpecimen) { AntwebSmallMap.draw(box, { points: [], marker: pts[0], markerTip: key.toUpperCase(), zoomOne: anywhere ? 5 : 6 }); continue; }
    if (pts && pts.length) { AntwebSmallMap.draw(box, { points: pts, zoomOne: anywhere ? 5 : 8, view: placeView }); continue; }
    var note = document.createElement('div');
    note.className = 'row_map_note';
    if (ofSpecimen) { note.textContent = 'No coordinates for this specimen'; box.appendChild(note); box.parentNode.className += ' row_map_none'; continue; }
    if (data.cut) {
      // the words, then the row's own Bigger map link
      var words = document.createElement('span');
      words.textContent = AntwebSmallMap.NOT_SHOWN + ' ';
      var rowBig = box.parentNode.querySelector('.row_map_link a');
      if (rowBig) {
        var big = document.createElement('a');
        big.rel = 'nofollow';
        big.href = rowBig.href;
        big.textContent = 'Bigger map';
        words.appendChild(big);
      }
      note.appendChild(words);
      box.parentNode.className += ' row_map_cut';
    } else note.textContent = <%= request.getAttribute("rowMapsAnywhere") == null ? "'No georeferenced specimens here'" : "'No georeferenced specimens'" %>;
    box.appendChild(note);
  }
})();
</script>
<%  } %>
