<%-- Body of Compare images (SearchAction.doCompareImages, 2026-12-10, the ant team in Madagascar): the images of a
     few species side by side (the view "All three" shows head, profile and dorsal of each specimen side by side:
     an option for the team to judge, Brian Fisher 2026-12-10). One column a species, in the order the names were pasted; the images of ONE view
     (head, profile, dorsal) of ONE caste (worker, major or soldier, queen, male, or all) down each column, picked
     specimens first (Brian 2026-12-12), then types. The switches say how many specimens each choice has; a choice without images cannot be chosen.
     A slider sets the column width (wide columns load the high resolution files); a click enlarges an image, the
     arrow keys then step to the neighbouring species (left, right) or specimen (up, down). The view, caste and
     width are kept in the address after "#", so a comparison can be bookmarked or sent.
     Data: request attribute compareImagesJson (CompareImages.toJson: columns, specimens, shots, imgRoot, app),
     written into a script element of type application/json; the script below draws from it. No session state.
     Tests: tests/e2e/test_compare_images.py, test_browser.py (test_compare_images_switches), CompareImagesTest. --%>
<%@ page language="java" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%
  String compareImagesJson = (String) request.getAttribute("compareImagesJson");
  String compareImagesTitle = (String) request.getAttribute("compareImagesTitle");
  if (compareImagesJson == null) compareImagesJson = "{\"columns\":[]}";
%>
<style>
/* the heading, the count line (.result_count) and the row of controls (.result_controls) are styled by the top part
   every result view shares: search/resultTop.jsp */
#ci_controls .ci_group { display:flex; flex-wrap:wrap; gap:4px; align-items:center; max-width:100%; }
#ci_controls #ci_sorted:empty { display:none; }
#ci_controls .ci_label { font-weight:bold; margin-right:4px; min-width:48px; }
#ci_controls button { font:inherit; padding:5px 10px; border:1px solid #999; background:#fff; color:#222; border-radius:4px; cursor:pointer; }
/* The pressed switch, the rule under the names and the slider use the site's slate blue (its link colour). */
#ci_controls button[aria-pressed="true"] { background:#556b83; border-color:#556b83; color:#fff; }
#ci_controls button[disabled] { color:#aaa; border-color:#ddd; background:#f6f6f6; cursor:default; }
#ci_controls button .ci_n { opacity:.8; margin-left:4px; }
#ci_size { width:160px; vertical-align:middle; accent-color:#556b83; }
/* The pages of rows (View images, a pasted list of codes; the script sets ci_one_row): Show, From, Zoom all to one
   part, Image size and "Sorted by name" stand on ONE row of the page's column (976 px). With Zoom all to one part,
   new there on 22 Dec 2026, they were 1,091 px and "Sorted by name" took a row of its own (first result 23 px
   lower); closer together they are about 944 px. Not on a phone, whose controls are sized for a finger below.
   With All specimens the order reads "Sorted by name, then code" (23 Dec 2026), about 62 px more: the gap (10 px),
   the buttons (7 px each side) and the slider (80 px) give back about 38, about 968 px by the same estimate. The
   order takes the room that is left at the end of the row and is cut with "..." (its title says it whole) before
   it would take a row of its own; it does that only with less than 92 px left (Whole images shown, say). */
@media (min-width: 701px) {
  #ci_controls.ci_one_row { gap:4px 10px; }
  #ci_controls.ci_one_row .ci_label { min-width:0; }
  #ci_controls.ci_one_row button { padding:5px 7px; }
  #ci_controls.ci_one_row #ci_size { width:80px; }
  #ci_controls.ci_one_row #ci_sorted { flex:1 1 92px; min-width:0; margin-left:0; text-align:right; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
  /* with From and Caste together they need two rows: what is shown first, then the castes with the order at the right end */
  #ci_controls.ci_one_row:has(#ci_from:not([style*="none"])) #ci_castes { order:1; }
  #ci_controls.ci_one_row:has(#ci_from:not([style*="none"])) #ci_sorted { order:2; }
  #ci_controls.ci_one_row:has(#ci_from:not([style*="none"])) #ci_zoom_bar { order:3; }
}
/* The table is as wide as the window, not as the page column: with 4 or 5 species every pixel counts. It scrolls
   inside its own box, in both directions, so the species names stay in view at the top while the images scroll. */
#compare_images { outline:none; position:relative; left:50%; width:99vw; margin-left:-49.5vw; box-sizing:border-box; overflow:auto;
    max-height:calc(100vh - 20px); border-top:1px solid #ccc; border-bottom:1px solid #ccc; background:#fff;
    scrollbar-gutter:stable; box-shadow:inset 0 -12px 12px -12px rgba(0,0,0,.25); }   /* the shadow says: more below */
/* The box's own sideways scrollbar is at the bottom of the box: with large images that is below the window (a curator
   through Feedback, 23 Dec 2026: "No horizontal scroll slider upon Image size increase. View images does have
   scroll slider"). While it is out of view, a scrollbar at the bottom of the window, where View images has the
   window's, moves the columns (the script keeps the two together). It is drawn by the page, so it is in view also
   where the system hides scrollbars until something scrolls. Not on a phone: a finger moves the columns. */
#ci_hscroll { position:fixed; bottom:0; z-index:5; height:15px; box-sizing:border-box; overflow-x:scroll; overflow-y:hidden; background:#fff; border-top:1px solid #ccc; }
#ci_hscroll > div { height:1px; }
#ci_hscroll::-webkit-scrollbar { height:14px; background:#f1f1f1; }
#ci_hscroll::-webkit-scrollbar-thumb { background:#8a949e; border-radius:7px; border:3px solid #f1f1f1; }
#ci_hscroll::-webkit-scrollbar-thumb:hover { background:#556b83; }
#ci_hscroll[hidden] { display:none; }
/* View images (one row a specimen; 2026-12-21): no box of its own to scroll in (the page had two scrollbars), and no
   wider than the window: the rows scroll with the page, the head row stays at the top of the window, and the table
   sits in the page's column, or centred in the window when its columns need more (the script sets width and left). */
#compare_images.ci_view { left:auto; width:auto; margin-left:0; overflow:visible; max-height:none; box-shadow:none; scrollbar-gutter:auto; border-bottom:0; }
/* the maps' zoom control: small and bottom right, so it does not cover the specimen's marker; none at the smallest sizes */
#compare_images .ci_map .leaflet-control-zoom a { width:20px; height:20px; line-height:20px; font-size:14px; }
#compare_images .ci_map .leaflet-control-zoom { margin:0 4px 16px 0; }
#compare_images.ci_nozoom .leaflet-control-zoom { display:none; }
#compare_images .ci_grid { display:flex; align-items:flex-start; gap:0; padding:0 4px 6px; width:max-content; min-width:100%; box-sizing:border-box; }
#compare_images .ci_column { flex:0 0 auto; width:var(--ci-w, 300px); }
/* a thin line and room between species, so a species' three views (4 px apart) read as one group */
#compare_images .ci_column + .ci_column { margin-left:4px; padding-left:4px; border-left:1px solid #e4e4e4; }
#compare_images .ci_head { position:sticky; top:0; z-index:2; background:#fff; padding:6px 0 4px; border-bottom:2px solid #556b83; margin-bottom:4px; }
#compare_images .ci_head a { font-size:15px; font-weight:bold; color:#253035; }
#compare_images .ci_head a:hover { text-decoration:underline; }
#compare_images .ci_head .ci_count { display:block; color:#555; font-size:12px; }
#compare_images .ci_tile { margin:0 0 8px; }
#compare_images .ci_tile img { display:block; width:100%; height:auto; background:#eee; cursor:zoom-in; min-height:60px; }
#compare_images .ci_trio { display:grid; grid-template-columns:repeat(3, 1fr); gap:3px; align-items:start; }
#compare_images .ci_trio img { min-height:40px; }
#compare_images .ci_missing { background:#f3f3f3; color:#767676; font-size:12px; aspect-ratio:4/3; display:flex; align-items:center; justify-content:center; }
#compare_images .ci_tile figcaption { font-size:12px; padding:2px 0 0; color:#333; line-height:1.3; }
/* the only image of a species that is another view (ventral, field): as a tile, the view named first */
#compare_images .ci_other_view { margin:0 0 8px; }
#compare_images .ci_other_view img { display:block; width:100%; height:auto; background:#eee; min-height:60px; }
#compare_images .ci_other_view figcaption { font-size:12px; padding:2px 0 0; color:#333; line-height:1.3; }
#compare_images .ci_other_view .ci_other_name { font-weight:bold; }
/* a caption is two lines: the type label and the code; the caste and the country (no dot left dangling by a wrap) */
/* the labels and the code of the first line wrap inside the column: they are written without a space between them,
   so nothing could break and "suggested, in this search, CASENT0172026" ran under the next column where columns
   are narrow (final review, 24 Dec 2026: 8 species at 1440 px) */
#compare_images .ci_bit { display:block; overflow-wrap:anywhere; }
#compare_images .ci_bit.ci_marks { display:flex; flex-wrap:wrap; align-items:baseline; row-gap:2px; min-width:0; }
#compare_images .ci_bit + .ci_bit { color:#555; }
#compare_images .ci_picked { background:#2e7d32; color:#fff; border-radius:3px; padding:1px 6px; margin-right:4px; font-size:12px; }
#compare_images .ci_suggested { border:1px solid #2e7d32; color:#2e7d32; border-radius:3px; padding:0 5px; margin-right:4px; font-size:12px; }
#compare_images .ci_insearch { border:1px solid #556b83; color:#556b83; border-radius:3px; padding:0 5px; margin-right:4px; font-size:12px; white-space:nowrap; }
/* a red-flagged specimen a search shows (23 Dec 2026): the word, outlined in the red of the specimen page's Red Flag */
#compare_images .ci_red_flag { border:1px solid #b00020; color:#b00020; background:#fff; border-radius:3px; padding:0 5px; margin-right:4px; font-size:12px; white-space:nowrap; }
#compare_images .ci_type { background:#b00020; color:#fff; border-radius:3px; padding:1px 6px; margin-right:4px; font-size:12px; text-transform:capitalize; }
#compare_images .ci_none { color:#767676; background:#f3f3f3; padding:24px 8px; text-align:center; }
#compare_images .ci_other_caste { color:#555; background:#fff8dc; border-left:4px solid #c8a200; padding:4px 8px; margin:0 0 4px; font-size:12px; }
/* Zoom to an area (2026-12-15, two students of the Madagascar ant team): a box drawn on one image; every image of
   that view shows the same part of its frame, from the high JPEG; each can be dragged to adjust. */
#compare_images.ci_picking .ci_tile img, #compare_images.ci_picking .ci_srow img[data-view] { cursor:crosshair; }
.ci_zoombox { position:fixed; border:2px solid #e6194b; background:rgba(230,25,75,.12); pointer-events:none; z-index:900; }
#compare_images .ci_zoom { position:relative; overflow:hidden; background:#eee; cursor:grab; touch-action:none; min-height:60px; }
#compare_images .ci_zoom:active { cursor:grabbing; }
#compare_images .ci_tile .ci_zoom img { position:absolute; display:block; width:auto; height:auto; max-width:none; min-height:0; cursor:inherit; }
/* the same on a page of rows (a pasted list of codes, View images): the images of one column zoom together */
#compare_images .ci_srow .ci_zoom img { position:absolute; display:block; width:auto; height:auto; max-width:none; min-height:0; cursor:inherit; }
#ci_unzoom[hidden] { display:none; }
/* nothing to put back until an image was moved by itself: not shown then (Michele Esposito, 28 Dec 2026: a greyed "Reset" read as broken) */
#ci_reset[disabled] { display:none; }
/* While images are zoomed (23 Dec 2026): a row of its own under the controls, so the row above stays as it is:
   Move: All together | One image, Put back in line (once an image was moved by itself), Whole images. With One image, + and - on each zoomed image zoom that
   image alone (the ants differ in size in the photos); the frame keeps its size. */
#ci_controls #ci_zoom_bar { flex:0 0 100%; }
#ci_controls #ci_zoom_bar[hidden] { display:none; }
/* on a phone "Put back in line" (when shown) and Whole images take the second line together (24 Dec 2026: "Whole images" wrapped alone; alone again while no image was moved by itself) */
#ci_zoom_bar .ci_break { display:none; }
@media (max-width: 700px) { #ci_zoom_bar .ci_break { display:block; flex:0 0 100%; height:0; } }
#ci_controls #ci_reset { margin-left:12px; }
#compare_images .ci_zoom .ci_zbtn { position:absolute; top:4px; z-index:1; width:26px; height:26px; padding:0; font:bold 17px/1 Arial, sans-serif; color:#222;
    background:rgba(255,255,255,.9); border:1px solid #777; border-radius:4px; cursor:pointer; touch-action:manipulation; }
#compare_images .ci_zoom .ci_zin { right:4px; }
#compare_images .ci_zoom .ci_zout { right:34px; }
#compare_images .ci_zoom .ci_zbtn[hidden] { display:none; }
/* a narrow image (the rows on a phone): small, in the two top corners, so the middle is left to move the image */
#compare_images .ci_zoom.ci_zsmall .ci_zbtn { top:2px; width:22px; height:22px; font-size:15px; }
#compare_images .ci_zoom.ci_zsmall .ci_zin { right:2px; }
#compare_images .ci_zoom.ci_zsmall .ci_zout { right:auto; left:2px; }
#ci_enlarged { position:fixed; inset:0; z-index:1000; background:rgba(0,0,0,.92); display:flex; flex-direction:column; align-items:center; justify-content:center; }
#ci_enlarged[hidden] { display:none; }
#ci_enlarged img { max-width:96vw; max-height:86vh; }
#ci_enlarged .ci_caption { color:#fff; padding:8px 12px; font-size:14px; text-align:center; }
#ci_enlarged .ci_caption a { color:#fff; text-decoration:underline; }
#ci_enlarged .ci_keys { color:#bbb; font-size:12px; }
#compare_images_page .ci_help { color:#555; margin:6px 0; }
#ci_from_line[hidden] { display:none; }
#ci_truncated { margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc; }
/* A pasted list of specimen codes (Michele Esposito 2026-12-18): one row a specimen, in the pasted order, its name and
   code on the left, its head, profile and dorsal images side by side. */
#compare_images .ci_rows { padding:0 6px 6px; }
#compare_images .ci_srow { display:grid; grid-template-columns:minmax(120px, 170px) repeat(var(--ci-n, 3), var(--ci-w, 240px)); gap:4px 6px; align-items:start; padding:6px 0; border-bottom:1px solid #e4e4e4; }
/* The fourth column (Brian Fisher 19 Dec): the label, a map of the specimen or a map of its species, switched in its head */
/* the switch's look (.fourth_switch) is shared with the Images tab of a place: common/smallMap.css */
#compare_images .ci_map { width:100%; aspect-ratio:4/3; background:#eef2f5; position:relative; z-index:0; }   /* z-index: the map stays under the head row */
#compare_images .ci_map .ci_mapnote { display:flex; height:100%; align-items:center; justify-content:center; color:#767676; font-size:12px; text-align:center; padding:4px; }
#compare_images_page .ci_quiet { font:inherit; font-size:12px; background:none; border:0; padding:0; color:#3b5f8a; text-decoration:underline; cursor:pointer; }
#compare_images_page .ci_quiet[aria-pressed="true"] { font-weight:bold; }
#compare_images .ci_srow img { display:block; width:100%; height:auto; background:#eee; cursor:zoom-in; min-height:40px; }
#compare_images .ci_sname { font-size:13px; line-height:1.35; overflow-wrap:anywhere; }
#compare_images .ci_sname a { color:#253035; }
#compare_images .ci_smaps { font-size:12px; }
#compare_images .ci_scap { font-size:11px; color:#555; line-height:1.3; padding-top:2px; }
#compare_images .ci_snav button { font:inherit; font-size:11px; padding:0 5px; margin-left:2px; border:1px solid #999; background:#fff; border-radius:3px; cursor:pointer; }
#compare_images .ci_snav button[aria-pressed="true"] { background:#556b83; border-color:#556b83; color:#fff; }
#compare_images .ci_sstatus { grid-column:2 / -1; aspect-ratio:auto; padding:10px; justify-content:flex-start; }
#compare_images .ci_shead { position:sticky; top:0; z-index:2; background:#fff; font-weight:bold; border-bottom:2px solid #556b83; padding:6px 0 4px; }
@media (max-width: 700px) { #compare_images .ci_srow { grid-template-columns:repeat(var(--ci-n, 3), minmax(0, 1fr)); } #compare_images .ci_sname { grid-column:1 / -1; } #compare_images .ci_shead > div:first-child { grid-column:1 / -1; } #compare_images .ci_shead > div:first-child, #compare_images .ci_shead > div:last-child { grid-row:1; } #compare_images .ci_shead > div:last-child { grid-column:1 / -1; justify-self:end; max-width:calc(100% - 84px); } }
#ci_chooser .ci_chooser_list { list-style:none; padding:0; columns:2 280px; margin:10px 0; }
#ci_chooser .ci_chooser_list li { break-inside:avoid; padding:3px 0; }
#ci_chooser #ci_compare_chosen, #ci_chooser #ci_compare_chosen_bottom { font:inherit; padding:6px 14px; margin-left:8px; border:1px solid #556b83; background:#556b83; color:#fff; border-radius:4px; cursor:pointer; }
#ci_chooser #ci_compare_chosen[disabled], #ci_chooser #ci_compare_chosen_bottom[disabled] { background:#ccc; border-color:#ccc; cursor:default; }
#ci_chooser #ci_filter { font:inherit; margin:10px 0 0; padding:5px 8px; width:min(100%, 360px); box-sizing:border-box; border:1px solid #8a9499; border-radius:4px; }
#ci_change_species { white-space:nowrap; }
#ci_chooser #ci_chosen_count { display:inline-block; margin:8px 0 0 12px; }
@media (hover: none) { .ci_keys { display:none; } }   /* no arrow keys on a touch screen */
#ci_enlarged button { position:absolute; top:10px; right:14px; font-size:16px; padding:6px 12px; }
/* Phones: switches and links a finger can hit (40 px, design rule 13). The table is lower than the screen
   (100dvh: the screen as it is with the browser's bars), so the page under it can still be reached; it snaps to
   a species when scrolled sideways. */
@media (max-width: 700px) {
  #ci_size { width:110px; min-height:40px; }
  #ci_controls { gap:8px 12px; }
  #ci_controls button { min-height:40px; padding:6px 12px; }
  /* not the width of the window by an offset from the middle of its column (a visitor at 390 px, 22 Dec 2026: the
     page scrolled sideways by 5 px and the left column was cut): the width of its column, scrolling in its own box */
  #compare_images { max-height:calc(100dvh - 72px); scroll-snap-type:x proximity; left:0; width:auto; margin-left:0; max-width:100%; }
  #compare_images .ci_grid { padding:0 3px 6px; }
  #compare_images .ci_column { scroll-snap-align:start; }
  #compare_images .ci_column + .ci_column { margin-left:3px; padding-left:3px; }
  #compare_images .ci_tile figcaption a { display:inline-block; padding:8px 0; }
  #ci_enlarged button { min-height:40px; }
  /* + and - of one zoomed image under a finger (23 Dec 2026; they were 36 px side by side and covered an eighth of
     the image): in the two top corners, the middle left to move the image; the part touched is larger than the
     part seen (the padding is not painted), 32 px for 26 seen, on a small image of the rows 24 px for 16 seen */
  #compare_images .ci_zoom .ci_zbtn { top:0; width:32px; height:32px; padding:3px; border:0; border-radius:7px; font-size:16px;
      background-clip:content-box; filter:drop-shadow(0 0 1px #333); }
  #compare_images .ci_zoom .ci_zin, #compare_images .ci_zoom.ci_zsmall .ci_zin { right:0; }
  #compare_images .ci_zoom .ci_zout, #compare_images .ci_zoom.ci_zsmall .ci_zout { right:auto; left:0; }
  #compare_images .ci_zoom.ci_zsmall .ci_zbtn { top:0; width:24px; height:24px; padding:4px; border-radius:8px; font-size:13px; }
}
</style>
<%-- the switch of the fourth column and its small maps, shared with the Images tab of a place (2026-12-22) --%>
<link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.css") %>">
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.js") %>"></script>

<div id="page_contents">
<div id="compare_images_page">
<%-- The top part every result view shares (search/resultTop.jsp, 22 Dec 2026): heading (the view's name only: View
     images' mode is said by its Show switch and its count line), Searched line with Feedback, the notice of ticked
     names, the tools. Then, in the same order as on every view: the count line, one row of controls, Tips. --%>
<%
  String rtHeading = request.getAttribute("viewImages") != null ? "View images" : "Compare images";
  // nothing to show (SearchAction: no specimen, or none with an image): the count line says so and nothing follows
  boolean ciEmpty = request.getAttribute("resultEmptyLine") != null;
  // a search with no specimens at all has no tools, as on the lists and the map (final review, 24 Dec 2026: these two
  // views kept the tool bar); a search whose specimens have no images keeps them, and so does one that has to wait
  boolean rtTools = !(ciEmpty && request.getAttribute("resultBusy") == null && Integer.valueOf(0).equals(request.getAttribute("resultSpecimenTotal")));
%>
<%@ include file="/search/resultTop.jsp" %>
<%-- Opened from the list of names of a place, museum, bioregion or project (Brian Fisher, 30 Dec 2026, D-747): which
     list, its taxa in the choice shown, and those of them without images (search.ResultCounts.listed); text only. --%>
<% if (request.getAttribute("listedLine") instanceof String) { %>
<p id="listed_line" style="clear:both; margin:6px 0;"><%= org.calacademy.antweb.util.Html.esc((String) request.getAttribute("listedLine")) %></p>
<% } %>
<% if (ciEmpty) { %>
<%@ include file="/search/searchNoResults.jsp" %>
<div style="clear:both; margin:8px 0;"><%@ include file="/search/namesSwitch.jsp" %></div>
<%   // From: This search with nothing to show (22 Dec 2026): the way back to the images from all of AntWeb, since
     // the row of controls with the From switch is not shown on an empty page
     if (request.getAttribute("resultEmptyFromAll") != null) {
       String ciAllFrom = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
       ciAllFrom = ciAllFrom == null ? "" : ciAllFrom.replaceAll("(^|&)(imagesFrom|page)=[^&]*", ""); %>
<p id="ci_empty_from_all" style="clear:both; margin:6px 0;"><a href="<%= org.calacademy.antweb.util.Html.escAttr(AntwebProps.getDomainApp() + "/advancedSearch.do?" + ciAllFrom.replaceFirst("^&", "")) %>">Show images of these taxa from all of AntWeb</a></p>
<%   }
     // One caste chosen that has no images here (an address kept or changed by hand): the way back to every caste
     if (request.getAttribute("resultEmptyAllCastes") != null) {
       String ciAllCastes = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
       ciAllCastes = (ciAllCastes == null ? "" : ciAllCastes.replaceAll("(^|&)(viewCaste|page)=[^&]*", "")).replaceFirst("^&", ""); %>
<p id="ci_empty_all_castes" style="clear:both; margin:6px 0;"><a rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(AntwebProps.getDomainApp() + "/advancedSearch.do?" + ciAllCastes) %>">Show every caste</a></p>
<%   }
     // One per species with no species to show, while specimens not identified to species have images (Brian Fisher,
     // 23 Dec 2026, item 5): the line above says so ("0 species · 37 specimens · 12 imaged specimens. All 37 are
     // identified only to genus."), and this link shows them: the same view with Show = All specimens
     if (request.getAttribute("resultEmptyShowAll") != null) {
       String ciShowAll = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
       ciShowAll = (ciShowAll == null ? "" : ciShowAll.replaceAll("(^|&)(one|page)=[^&]*", "")).replaceFirst("^&", "") + "&one=0"; %>
<p id="ci_empty_show_all" style="clear:both; margin:6px 0;"><a id="ci_show_all_link" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(AntwebProps.getDomainApp() + "/advancedSearch.do?" + ciShowAll) %>"><%= org.calacademy.antweb.search.ResultCounts.SHOW_ALL_SPECIMENS %></a></p>
<%   }
   } %>
<div id="ci_top_rows"<%= ciEmpty ? " hidden style=\"display:none\"" : "" %>>
<%-- The count line, written by the script from the page's data (countLine, countLines: search.ResultCounts through
     CompareImages.toJson): View images "13 species with images · 184 specimens with images · 1–300 shown" with the
     pager at its right end; Compare images "463 specimens · 21 workers with a head image", following the View and Caste switches,
     with Change species at its right end when the species were chosen here. --%>
<div class="result_count_row"><p id="result_count" class="result_count ci_search"></p><% if (!ciEmpty) { %><%@ include file="/search/namesSwitch.jsp" %><% } %><div id="ci_count_end" class="result_count_end"></div></div>
<%-- View images: the unidentified material of the search, said apart under the count line (Brian Fisher, 23 Dec 2026:
     "50 specimens identified only to genus (4 imaged): show them"; it is never among the species with images). The
     link: the same search, that material only, by specimen; when no criterion can say it, no link. --%>
<%-- and (the audit rows, item 4) the specimens of other families, which are not ants: "4 specimens in other families
     (not ants; 1 imaged)"; the Species list names them with their family. --%>
<% if (request.getAttribute("unidentifiedLine") instanceof String || request.getAttribute("otherFamiliesLine") instanceof String) {
     boolean ciMoreFirst = true; %>
<p id="result_count_more" class="result_count_more" style="clear:both; margin:-2px 0 8px; font-size:14px; color:#253035;"><%
     if (request.getAttribute("unidentifiedLine") instanceof String) { ciMoreFirst = false; %><span id="unidentified_count"><%= org.calacademy.antweb.util.Html.esc((String) request.getAttribute("unidentifiedLine")) %></span><%
     if (request.getAttribute("unidentifiedHref") instanceof String) { %>: <a id="unidentified_show" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr((String) request.getAttribute("unidentifiedHref")) %>"><%= org.calacademy.antweb.util.Html.esc(String.valueOf(request.getAttribute("unidentifiedShow"))) %></a><% } }
     if (request.getAttribute("otherFamiliesLine") instanceof String) { %><%= ciMoreFirst ? "" : org.calacademy.antweb.util.Html.esc(org.calacademy.antweb.search.ResultCounts.DOT) %><span id="other_families_count"><%= org.calacademy.antweb.util.Html.esc((String) request.getAttribute("otherFamiliesLine")) %></span><% } %></p>
<% } %>
<%@ include file="/search/listNotFound.jsp" %>
<p id="ci_truncated" class="search_list_not_found" hidden>This search has more images than one page shows (<%= org.calacademy.antweb.search.CompareImages.MAX_IMAGES %>); some specimens are left out. Add criteria to the search to see them all.</p>

<%-- One row of controls, in the order every view keeps: Show, View, Caste, From, Zoom all to one part, Image size. --%>
<div id="ci_controls" class="result_controls">
  <%-- Show: One per species | All specimens. View images (Brian Fisher 2026-12-22): one specimen per species is the
       default (a pasted list of codes: all specimens, and the switch when it has more imaged specimens than species,
       23 Dec 2026); the choice is the address parameter one (0 all specimens, 1 one per species), so the page is read
       again; shown when data.oneOffered. Compare images (22 Dec 2026: the same switch in place of its lone "One per
       species" button): all specimens is the default, the choice redraws the page and is kept after "#" (one=1). --%>
  <div class="ci_group" id="ci_show" role="group" aria-label="Show" style="display:none"><span class="ci_label">Show</span><button type="button" id="ci_show_one" data-show="one" aria-pressed="false" title="One specimen of each taxon (species, subspecies or morphospecies): the one picked to stand for it, or the one AntWeb suggests (a minor worker where there is one)">One per taxon</button><button type="button" id="ci_show_all" data-show="all" aria-pressed="false" title="Every imaged specimen: of this search, or of all of AntWeb, as chosen under From">All specimens</button></div>
  <div class="ci_group" id="ci_views" role="group" aria-label="View"><span class="ci_label">View</span></div>
  <div class="ci_group" id="ci_castes" role="group" aria-label="Caste"><span class="ci_label">Caste</span></div>
  <%-- Images from (Brian Fisher, 2026-12-22): shown when the search has a place (data.imagesFrom); the choice is the
       address parameter imagesFrom (search; All of AntWeb, the default, is not written), so the page is read again.
       Label "From", the choices "This search | All of AntWeb" in that order, the second pressed by default (wording
       review, 22 Dec 2026; before "Images from: All AntWeb | This search only"). What "All of AntWeb" means is said
       by the tooltips and in Tips; it had a line of its own under the heading. --%>
  <div class="ci_group" id="ci_from" role="group" aria-label="Images from" style="display:none"><span class="ci_label">From</span><button type="button" id="ci_from_search" data-from="search" aria-pressed="false" title="Images of the specimens this search finds.">This search</button><button type="button" id="ci_from_all" data-from="all" aria-pressed="false" title="Images from all of AntWeb; a specimen this search finds is marked &quot;in this search&quot;.">All of AntWeb</button></div>
  <div class="ci_group" id="ci_zoom_group"><button type="button" id="ci_zoom" aria-pressed="false" title="Draw a box on one image (around the eye, say): every image of that view zooms to the same part">Zoom all to one part</button></div>
  <div class="ci_group" id="ci_size_group"><label class="ci_label" for="ci_size">Image size</label><input type="range" id="ci_size" min="140" max="1200" step="20"></div>
  <span id="ci_sorted" class="result_controls_end"></span>
  <%-- The row of the zoom, shown while images are zoomed (Brian Fisher, 23 Dec 2026: "moving one image alone is part
       of getting the search tools right"). All together is the default; Shift and drag is the shortcut for One image.
       Whole images is a plain button here (a reviewer the same day: shown pressed it read as a switch that was on). --%>
  <div class="ci_group" id="ci_zoom_bar" role="group" aria-label="Zoomed images" hidden><span class="ci_label">Move</span><button type="button" id="ci_move_all" data-move="all" aria-pressed="true" title="A drag on a zoomed image moves every image of that view. Hold Shift to move only that image.">All together</button><button type="button" id="ci_move_one" data-move="one" aria-pressed="false" title="A drag moves only that image, and + and - on it zoom only that image: to line up a part in a photo that is framed differently.">One image</button><span class="ci_break" aria-hidden="true"></span><button type="button" id="ci_reset" disabled title="Put the images you moved one by one back in line with the others">Put back in line</button><button type="button" id="ci_unzoom" title="Show the whole images again">Whole images</button></div>
</div>

<%-- The help, closed behind "Tips" (the pattern of "How to search" on the search form); the script writes View
     images' paragraph in place of this one, and the sentence on where the images come from. --%>
<details id="ci_tips" class="result_tips">
<summary>Tips</summary>
<p class="ci_help">Click an image to enlarge it<span class="ci_keys">; the arrow keys then step to the next taxon or specimen</span>. To compare one part (the eye, say), press Zoom all to one part and draw a box on any image: every image of that view zooms. Zoom all to one part zooms to the same place in each picture; to line up a part, choose Move: One image and drag that image. The specimens picked to stand for each taxon come first in each column; where none was picked, AntWeb suggests one (a full set of views, not a type where possible). Then type specimens.</p>
<p id="ci_from_line" class="ci_help" hidden></p>
</details>
</div>

<%-- Nothing to show, whatever the reason: no empty gallery; the count line above says what the search has and links
     the way on (23 Dec 2026 for One per species and one caste; every empty view since 27 Dec 2026: under "No specimens
     match this search." stood the headings Head, Profile, Dorsal and "No specimen found."). --%>
<% if (ciEmpty) { %><style>#compare_images { display:none; }</style><% } %>
<div id="compare_images" tabindex="0"><div class="ci_grid"></div></div>
<div id="ci_hscroll" hidden aria-hidden="true"><div></div></div>
<div id="ci_enlarged" hidden role="dialog" aria-label="Enlarged image">
  <button type="button" id="ci_close">Close</button>
  <img alt="">
  <div class="ci_caption"></div>
  <div class="ci_keys">Arrow keys: left and right change taxon, up and down change specimen. Esc closes.</div>
</div>

<script id="compare_images_data" type="application/json"><%= compareImagesJson %></script>
<script>
(function () {
  var data = JSON.parse(document.getElementById('compare_images_data').textContent);
  var RED_FLAGGED = 'Red-flagged';   // the mark of a red-flagged specimen a search shows (search.ResultCounts.RED_FLAGGED)
  // --- Zoom all to one part: what the rows (View images, a pasted list) and the columns (Compare images) share.
  // The box of the zoom is the same part of every photo. An image framed differently can be moved alone (Move: One
  // image, or Shift and drag) and zoomed alone (+ and - on it): move.nudge[code] = {dx, dy, s}, dx and dy in parts of
  // its photo from the box's place, s its own zoom (1: as the others; the part shown is the box's divided by s,
  // about the box's middle). The address keeps them after z=:  &n=code:dx:dy[:s],code:dx:dy  (dx, dy in thousandths
  // as z=, s in percent, left out at 100); a link without n= is as before. tests/unit/test_compare_images_move_one.py
  var ZOOM_STEP = 1.25;
  var move = { one: false, nudge: {} };
  function held(v, most) { return Math.max(0, Math.min(Math.max(0, most), v)); }
  function within(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }
  function nudgeOf(code) { return move.nudge[code] || { dx: 0, dy: 0, s: 1 }; }
  function nudgeRead(hash) {
    var out = {}, m = /(^|[#&])n=([^&]*)/.exec(hash || '');
    if (!m) return out;
    m[2].split(',').forEach(function (part) {
      var f = part.split(':'), code;
      if (f.length < 3 || f.length > 4 || !f[0] || !/^-?\d+$/.test(f[1]) || !/^-?\d+$/.test(f[2]) || (f.length === 4 && !/^\d+$/.test(f[3]))) return;
      try { code = decodeURIComponent(f[0]); } catch (e) { return; }
      var n = { dx: within(+f[1], -1000, 1000) / 1000, dy: within(+f[2], -1000, 1000) / 1000, s: f.length === 4 ? within(+f[3], 25, 800) / 100 : 1 };
      if (n.dx || n.dy || n.s !== 1) out[code] = n;
    });
    return out;
  }
  function nudgeWrite() {
    var parts = [];
    Object.keys(move.nudge).forEach(function (code) {
      var n = move.nudge[code], dx = Math.round(n.dx * 1000), dy = Math.round(n.dy * 1000), s = Math.round(n.s * 100);
      if (dx || dy || s !== 100) parts.push(encodeURIComponent(code) + ':' + (dx || 0) + ':' + (dy || 0) + (s !== 100 ? ':' + s : ''));
    });
    return parts.length ? '&n=' + parts.join(',') : '';
  }
  // What is shown is what the address keeps (thousandths of the photo, percent of zoom): the box and every image's
  // own place are rounded as nudgeWrite and z= write them, so a link opens each image exactly where it was.
  function zoomSnap(z) {
    ['x', 'y', 'w', 'h'].forEach(function (k) { z[k] = Math.round(z[k] * 1000) / 1000; });
    Object.keys(move.nudge).forEach(function (code) {
      var n = move.nudge[code];
      move.nudge[code] = { dx: Math.round(n.dx * 1000) / 1000, dy: Math.round(n.dy * 1000) / 1000, s: Math.round(n.s * 100) / 100 };
    });
  }
  // The part of the photo an image shows: the box z, moved and zoomed by the image's own nudge, held on the photo.
  function zoomPart(z, n) {
    var s = Math.max(n.s, z.w, z.h), vw = z.w / s, vh = z.h / s, ox = (z.w - vw) / 2, oy = (z.h - vh) / 2;
    return { w: vw, h: vh, ox: ox, oy: oy, x: held(z.x + n.dx + ox, 1 - vw), y: held(z.y + n.dy + oy, 1 - vh) };
  }
  // The frame shows that part at the column's width; the frame's height is the box's, whatever the image's own zoom.
  function zoomPlace(frame, img, z, code) {
    var nw = img.naturalWidth, nh = img.naturalHeight, fw = frame.clientWidth;
    if (!z || !nw || !nh || !fw) return;
    var p = zoomPart(z, nudgeOf(code)), sc = fw / (p.w * nw);
    frame.classList.toggle('ci_zsmall', fw < 130);
    frame.style.height = Math.round(z.h * nh * fw / (z.w * nw)) + 'px';
    img.style.width = Math.round(nw * sc) + 'px';
    img.style.height = Math.round(nh * sc) + 'px';
    img.style.left = Math.round(-p.x * nw * sc) + 'px';
    img.style.top = Math.round(-p.y * nh * sc) + 'px';
  }
  // A zoomed image's frame: a drag moves the box (every image of the view), or this image alone with Move: One image
  // or Shift; a press without a drag enlarges; + and - zoom this image alone. Mouse, pen and finger alike (pointer
  // events; the style's touch-action keeps the page from scrolling under a finger on the frame).
  // o: { zoom(): the box, code, all(): every image laid out again, click(), changed(): the address and the buttons }
  function zoomFrame(frame, img, o) {
    var start = null;
    function lay() { zoomPlace(frame, img, o.zoom(), o.code); }
    [['ci_zout', '\u2212', 'Zoom this image out', 1 / ZOOM_STEP], ['ci_zin', '+', 'Zoom this image in', ZOOM_STEP]].forEach(function (b) {
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'ci_zbtn ' + b[0];
      btn.textContent = b[1];
      btn.title = b[2];
      btn.setAttribute('aria-label', b[2]);
      btn.hidden = !move.one;
      btn.addEventListener('pointerdown', function (e) { e.stopPropagation(); });
      btn.addEventListener('click', function (e) {
        e.stopPropagation();
        var z = o.zoom(), n = nudgeOf(o.code);
        var s = within(Math.round(Math.max(n.s, z.w, z.h) * b[3] * 100) / 100, Math.max(z.w, z.h, 0.25), 8);
        var p = zoomPart(z, { dx: n.dx, dy: n.dy, s: s });   // held on the photo at its new size
        move.nudge[o.code] = { dx: p.x - z.x - p.ox, dy: p.y - z.y - p.oy, s: s };
        zoomSnap(z);
        o.all();
        o.changed();
      });
      frame.appendChild(btn);
    });
    frame.addEventListener('pointerdown', function (e) {
      var z = o.zoom();
      start = { x: e.clientX, y: e.clientY, n: nudgeOf(o.code), zx: z.x, zy: z.y, one: move.one || !!e.shiftKey, moved: false };
      if (frame.setPointerCapture) frame.setPointerCapture(e.pointerId);
      e.preventDefault();
    });
    frame.addEventListener('pointermove', function (e) {
      if (!start || !img.clientWidth) return;
      var dx = e.clientX - start.x, dy = e.clientY - start.y, z = o.zoom();
      if (Math.abs(dx) + Math.abs(dy) > 4) start.moved = true;
      if (!start.moved) return;
      if (start.one) {
        var p = zoomPart(z, { dx: start.n.dx - dx / img.clientWidth, dy: start.n.dy - dy / img.clientHeight, s: start.n.s });
        move.nudge[o.code] = { dx: p.x - z.x - p.ox, dy: p.y - z.y - p.oy, s: start.n.s };
        lay();
      } else {
        z.x = held(start.zx - dx / img.clientWidth, 1 - z.w);
        z.y = held(start.zy - dy / img.clientHeight, 1 - z.h);
        o.all();
      }
    });
    frame.addEventListener('pointerup', function () {
      if (start && !start.moved) o.click();
      else if (start) { zoomSnap(o.zoom()); o.all(); o.changed(); }   // the address follows: a reload or a shared link shows the same
      start = null;
    });
    frame.addEventListener('pointercancel', function () { if (start && start.moved) { zoomSnap(o.zoom()); o.all(); o.changed(); } start = null; });
    return lay;
  }
  // The row of the zoom. o: { all(): every image laid out again, write(): the address }. Returns what shows its state.
  function zoomBar(o) {
    var bar = document.getElementById('ci_zoom_bar'), allBtn = document.getElementById('ci_move_all'),
      oneBtn = document.getElementById('ci_move_one'), resetBtn = document.getElementById('ci_reset');
    var grid = document.getElementById('compare_images');
    function show(zoomed) {
      bar.hidden = !zoomed;
      allBtn.setAttribute('aria-pressed', move.one ? 'false' : 'true');
      oneBtn.setAttribute('aria-pressed', move.one ? 'true' : 'false');
      resetBtn.disabled = nudgeWrite() === '';
      Array.prototype.forEach.call(grid.querySelectorAll('.ci_zbtn'), function (b) { b.hidden = !move.one; });
    }
    allBtn.addEventListener('click', function () { move.one = false; show(true); });
    oneBtn.addEventListener('click', function () { move.one = true; show(true); });
    resetBtn.addEventListener('click', function () { move.nudge = {}; o.all(); o.write(); show(true); });
    return show;
  }
  if (data.imagesFrom) fromSwitch();
  // From: This search | All of AntWeb (Brian Fisher, 2026-12-22: "if you are trying to ID a species known
  // from Mayotte you would want to see all images for those species ... that should be the default"). The server
  // reads the images, so a choice opens the same address with imagesFrom=search, or without it (All of AntWeb); what
  // stands after "#" (view, caste, size) is kept. The tooltips of the two choices and a line in Tips say which.
  function fromSwitch() {
    var all = data.imagesFrom === 'all';
    var group = document.getElementById('ci_from');
    group.style.display = '';
    Array.prototype.forEach.call(group.querySelectorAll('button'), function (b) {
      var mine = b.getAttribute('data-from');
      b.setAttribute('aria-pressed', (mine === 'all') === all ? 'true' : 'false');
      b.addEventListener('click', function () {
        if ((mine === 'all') === all) return;
        var q = location.search.replace(/([?&])(imagesFrom|page)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
        // View images of all specimens: This search is the default there, so either choice is written (22 Dec 2026)
        if (mine === 'search' || data.imagesFromExplicit) q += (q ? '&' : '?') + 'imagesFrom=' + mine;
        location.href = location.pathname + q + location.hash;
      });
    });
    var said = document.getElementById('ci_from_line');
    said.textContent = !all ? 'Images of the specimens this search finds.'
      : data.chooser ? 'Images from all of AntWeb.'   // the chooser shows no specimen, so no mark
      : 'Images from all of AntWeb; a specimen this search finds is marked "in this search".';
    said.hidden = false;
  }
  if (data.chooser) { chooserPage(); return; }
  // Over 10 species (reviews of 18 Dec: a limit leads on): choose up to data.chooserMax species to compare, most
  // imaged specimens first, or see every image of the search in View images. The choice becomes a pasted list of
  // names (searchType=equals), the search's other criteria kept.
  function chooserPage() {
    // by name (2026-12-21: it came most specimens first, and a name was hard to find among 60), the count beside each
    var max = data.chooserMax || 10;
    var list = data.chooser.slice().sort(function (a, b) {
      var x = a.name.toLowerCase(), y = b.name.toLowerCase();
      return x < y ? -1 : x > y ? 1 : 0;
    });
    // Change species (from a comparison made here) comes back with its species in the address: they are ticked again
    var pm = /(^|[#&])pick=([^&]*)/.exec(location.hash), picked = [];
    try { if (pm) picked = decodeURIComponent(pm[2]).split('|'); } catch (e) { }
    document.getElementById('compare_images').style.display = 'none';
    // the controls of a comparison are not shown; Images from stays (it decides which species have images to choose)
    Array.prototype.forEach.call(document.querySelectorAll('#ci_controls .ci_group'), function (g) { if (g.id !== 'ci_from') g.style.display = 'none'; });
    var help = document.querySelector('#compare_images_page .ci_help'); if (help) help.style.display = 'none';
    if (!data.imagesFrom) { var tips = document.getElementById('ci_tips'); if (tips) tips.style.display = 'none'; }   // nothing to say
    var line = document.querySelector('#compare_images_page .ci_search');
    line.textContent = data.countLine || '';   // "4,565 specimens \u00b7 27 species with images"
    var box = document.createElement('div');
    box.id = 'ci_chooser';
    var p = document.createElement('p');
    // with images from all of AntWeb the counts are of AntWeb's specimens of each species, not of the search's
    var fromAll = data.imagesFrom === 'all';
    // what the number beside each name counts (a visitor, 22 Dec 2026: "19 specimens" here, "Imaged 20" on the
    // Species list, which then counted a specimen with a label image only too; since 23 Dec 2026 the Species list
    // and View images count as here: CompareImages.imagedByNameSql)
    // short (Brian Fisher, 27 Dec 2026: "a question if we need 'in rows' here"): the count line has said how many
    // species, the button what it opens; no second line under the buttons on rows and columns
    p.textContent = 'Tick up to ' + max + ' taxa to compare side by side. The number beside each name: its specimens with an image of the ant'
      + (fromAll ? ' in all of AntWeb' : '') + ' (label images do not count).';
    box.appendChild(p);
    var all = document.createElement('a');
    // To View images, Show = All specimens (one=0): the button promises all images, and its number is what that
    // page counts (a tester, 22 Dec 2026: it opened one specimen per species). The words say where it goes
    // (ResultCounts.viewAll): rows, one a specimen, with Zoom all to one part; columns are for up to 10.
    var q = location.search.replace(/([?&])(output|one|page)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
    // The next page keeps the chooser's From (23 Dec 2026: the chooser said "14 species with images", counting all
    // of AntWeb, and View images, whose default with all specimens is This search, "13 species with images").
    var keepFrom = data.imagesFrom === 'all' && !/[?&]imagesFrom=/.test(q) ? '&imagesFrom=all' : '';
    all.href = location.pathname + q + (q ? '&' : '?') + 'output=viewImages&one=0' + keepFrom;
    all.className = 'compare_images_button';
    all.id = 'ci_view_all';
    all.textContent = data.viewAllLabel || 'View all images';
    all.title = data.viewAllTitle || '';
    box.appendChild(all);
    var counter = document.createElement('p');
    counter.id = 'ci_chosen_count';
    var go = document.createElement('button');
    go.type = 'button';
    go.id = 'ci_compare_chosen';
    go.textContent = 'Compare the chosen taxa';
    var ul = document.createElement('ul');
    ul.className = 'ci_chooser_list';
    list.forEach(function (c, i) {
      var li = document.createElement('li');
      var lab = document.createElement('label');
      var cb = document.createElement('input');
      cb.type = 'checkbox';
      cb.value = c.name;
      cb.checked = picked.indexOf(c.name) >= 0;
      cb.addEventListener('change', update);
      lab.appendChild(cb);
      lab.appendChild(document.createTextNode(' '));
      var nm = document.createElement('span');
      sciNameInto(nm, c.name);
      lab.appendChild(nm);
      lab.appendChild(document.createTextNode(' \u00b7 ' + c.specimens.toLocaleString('en-US') + (c.specimens === 1 ? ' specimen' : ' specimens')));
      li.appendChild(lab);
      ul.appendChild(li);
    });
    function chosen() { return Array.prototype.slice.call(ul.querySelectorAll('input:checked')).map(function (i) { return i.value; }); }
    // the same button under the list: with 60 species the one above is out of sight
    var goBottom = go.cloneNode(true);
    goBottom.id = 'ci_compare_chosen_bottom';
    var counterBottom = document.createElement('span');
    counterBottom.id = 'ci_chosen_count_bottom';
    function update() {
      var n = chosen().length;
      counter.textContent = n + ' of ' + max + ' chosen';
      counterBottom.textContent = counter.textContent + ' ';
      Array.prototype.forEach.call(ul.querySelectorAll('input[type=checkbox]'), function (i) { i.disabled = !i.checked && n >= max; });
      go.disabled = goBottom.disabled = n === 0;
    }
    function compare() {
      // the chosen names replace the search's own name box; ciBack keeps what that box held, so that Change
      // species on the comparison can reopen this chooser
      // Choosing species here is ticking them on the Species list (a visitor, 22 Dec 2026: the chosen names stood in
      // the Searched line, with no bar "Only the 3 ticked names" and no way back to all species): the address says
      // ticked=1 and keeps the search's own name criterion as allName, allSearchType, as the tool bar does
      // (tbWithTicked, compareImagesLink.jsp); on a page of ticked names the names in the address are ticks already.
      var raw = location.search, before = '';
      if (!/[?&]allName=/.test(raw) && !/[?&]ticked=1(&|$)/.test(raw)) {
        var n0 = raw.match(/[?&]name=([^&]*)/), t0 = raw.match(/[?&]searchType=([^&]*)/);
        if (n0 && n0[1]) before = '&allName=' + n0[1] + (t0 && t0[1] ? '&allSearchType=' + t0[1] : '');
      }
      var q = raw.replace(/([?&])(name|searchType|ticked|ciBack|page)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
      q += (q ? '&' : '?') + 'searchType=equals&name=' + encodeURIComponent(chosen().join('\n')) + '&ticked=1' + before;
      location.href = location.pathname + q;
    }
    go.addEventListener('click', compare);
    goBottom.addEventListener('click', compare);
    // a box to narrow the list by typing; a ticked species stays in view
    var filter = document.createElement('input');
    filter.type = 'search';
    filter.id = 'ci_filter';
    filter.placeholder = 'Type to narrow the list, e.g. a genus or part of a name';
    filter.setAttribute('aria-label', 'Narrow the list of taxa');
    filter.addEventListener('input', function () {
      var t = filter.value.trim().toLowerCase();
      Array.prototype.forEach.call(ul.children, function (li) {
        var cb = li.querySelector('input');
        li.style.display = !t || cb.checked || cb.value.toLowerCase().indexOf(t) >= 0 ? '' : 'none';
      });
    });
    box.appendChild(counter);
    box.appendChild(go);
    box.appendChild(document.createElement('br'));
    box.appendChild(filter);
    box.appendChild(ul);
    var foot = document.createElement('p');
    foot.appendChild(counterBottom);
    foot.appendChild(goBottom);
    box.appendChild(foot);
    var countRow = line.closest('.result_count_row') || line;   // under the count line
    countRow.parentNode.insertBefore(box, countRow.nextSibling);
    update();
  }
  var CASTES = [['worker', 'Worker'], ['major', 'Major / soldier'], ['queen', 'Queen'], ['male', 'Male'], ['all', 'All']];
  if (data.bySpecimen && data.truncated) document.getElementById('ci_truncated').hidden = false;   // review of #489
  if (data.bySpecimen) { bySpecimenPage(); return; }   // the title names the view already (compareImages.jsp)
  // A pasted list of specimen codes (Michele Esposito 2026-12-18): one row a specimen, in the pasted order; its first
  // head, profile and dorsal image side by side. The caste and view switches are for comparing species and are not
  // shown; the slider sets the image size; a click enlarges, the arrow keys then step (up, down: specimen;
  // left, right: view). Tests: CompareImagesTest, tests/e2e/test_compare_images.py.
  // Zoom all to one part is offered here too (a curator through Feedback, 22 Dec 2026: "The Zoom tool in Compare
  // images is not available with the list of specimen codes pasted in Advanced search"): a box drawn on one image
  // zooms every image of that view, that is of that column. And nothing a visitor does to one image draws the rows
  // again (the same curator: a click on shot 2 or 3 "takes you to top of page"): rows drawn again are for a moment
  // short rows without images, the page is lower than the place it was scrolled to, and the browser puts the window
  // back up. A shot number, the zoom and the slider change the images in place (tests/unit/test_compare_images_feedback.py).
  function bySpecimenPage() {
    var rows = data.rows || [];
    var byCode = {};
    rows.forEach(function (r) { byCode[r.code.toLowerCase()] = r; });   // codes joined without regard to case
    // every pasted code once, in pasted order (review of 18 Dec): imaged, without images, or no match
    var entries = data.entries || rows.map(function (r) { return { code: r.code, status: 'imaged' }; });
    var report = data.report || null;
    // A pasted list of codes with Show = One per species (Brian Fisher, 23 Dec 2026; one=1 in the address, offered
    // when the list has more imaged specimens than species): each species keeps one row, the specimen of the list
    // that stands for it (the row's stand: CompareImages.listStands), at the place where the species first appears
    // in the list. A code without images or without a match keeps its row, so the list can still be checked.
    var listOne = data.fromList !== false && !!data.oneOffered && !!data.onePerSpecies;
    if (listOne) {
      var kept = {}, keptEntries = [];
      entries.forEach(function (e) {
        var r = byCode[String(e.code).toLowerCase()];
        if (!r) { keptEntries.push(e); return; }
        var code = String(r.stand || r.code).toLowerCase();
        if (kept[code] || !byCode[code]) return;
        kept[code] = 1;
        keptEntries.push({ code: byCode[code].code, status: e.status });
      });
      entries = keptEntries;
      rows = rows.filter(function (r) { return kept[r.code.toLowerCase()]; });
    }
    // only the codes without images, or missing a view (or the label, when labels are shown); kept in the address (m=1)
    var onlyMissing = /(^|[#&])m=1\b/.test(location.hash);
    var VIEWS3 = [['h', 'head'], ['p', 'profile'], ['d', 'dorsal']];
    var SH = VIEWS3;
    // the fourth column (Brian Fisher 19 Dec): l the label (the default), ms a map of the specimen, mt a map of its
    // species; kept in the address (x=); the old label=1 is the label
    var EXTRAS = [['l', 'Label'], ['ms', 'Map of specimen'], ['mt', 'Map of species']];
    var xm = /(^|[#&])x=(l|ms|mt)\b/.exec(location.hash);
    var extra = xm ? xm[2] : 'l';
    var showLabel = extra === 'l';
    // other views any specimen of the list has (ventral, and any other shot type), after head, profile, dorsal; the
    // label last, on request. Every shot is shown, as in the old comparison this replaces (Brian Fisher 18 Dec).
    // their names come with the page's data (CompareImages.toJson viewNames, from ImageShots; 23 Dec 2026: a field
    // image was "view f"); a letter AntWeb has no name for is "other view"
    var OTHER_NAMES = data.viewNames || {};
    var others = [];
    rows.forEach(function (r) { Object.keys(r.shots).forEach(function (k) {
      if ('hpdl'.indexOf(k) < 0 && others.indexOf(k) < 0) others.push(k);
    }); });
    others.sort();
    var BASE = VIEWS3.concat(others.map(function (k) { return [k, OTHER_NAMES[k] || 'other view']; }));
    function setViews() { SH = showLabel ? BASE.concat([['l', 'label']]) : BASE; }
    setViews();
    var box = document.getElementById('compare_images');
    var grid = box.querySelector('.ci_grid');
    var slider = document.getElementById('ci_size');
    box.classList.add('ci_view');
    document.getElementById('ci_controls').classList.add('ci_one_row');   // its controls on one row (the style above)
    // Zoom all to one part: offered when some view has two or more images to compare. zoom: the box, in parts of
    // the photo, of one view {v, x, y, w, h}, kept in the address (z=, in thousandths, as on a comparison of species).
    var zoom = null, picking = false;
    var cells = [];    // the images drawn: {r, v, name, i, k, img, frame, nav}, so one can change without the others
    var perView = {};
    rows.forEach(function (r) { Object.keys(r.shots).forEach(function (k) { perView[k] = (perView[k] || 0) + 1; }); });
    var zoomOffered = Object.keys(perView).some(function (k) { return perView[k] > 1; });
    var zoomBtn = document.getElementById('ci_zoom'), unzoomBtn = document.getElementById('ci_unzoom');
    if (!zoomOffered) document.getElementById('ci_zoom_group').style.display = 'none';
    var zm = /(^|[#&])z=([a-z0-9]+)_(\d+)_(\d+)_(\d+)_(\d+)/.exec(location.hash);
    if (zm && zoomOffered && perView[zm[2]]) {
      var zf = [3, 4, 5, 6].map(function (n) { return Math.max(0, Math.min(1000, +zm[n])) / 1000; });
      if (zf[2] > 0.01 && zf[3] > 0.01) zoom = { v: zm[2], x: zf[0], y: zf[1], w: zf[2], h: zf[3] };
      if (zoom) move.nudge = nudgeRead(location.hash);   // images moved or zoomed alone
    }
    // The head row sticks to the top of the window while the page scrolls: the site's style makes body a scrolling
    // box of its own (overflow-x), which would hold the head row in place; this page lets the window scroll.
    document.body.style.overflowX = 'visible';
    ['ci_views', 'ci_castes'].forEach(function (id) {
      // the style hides it: #ci_controls .ci_group sets display, which outranks the hidden attribute (eye check 18 Dec)
      var e = document.getElementById(id); if (e) (e.closest('.ci_group') || e).style.display = 'none';
    });
    // Show: One per species | All specimens (Brian Fisher, 2026-12-22: "should View images be one per species, which
    // I think is what most people want to see first, and then give the option for all specimens?"). One per species
    // is the default; the server chooses the specimens (the curator's pick, else the one AntWeb suggests; a minor
    // worker where there is one), so a choice is the address parameter one (1, or 0 for all specimens) and the page
    // is read again, from its first page. Not for a search of one species, which opens with all its specimens
    // (data.oneOffered). The switch and the count line say which.
    // A pasted list of codes (23 Dec 2026) opens with all its specimens, as before, and has the switch when it has
    // more imaged specimens than species (data.oneOffered); its page is kept, since the choice is made within it.
    if (data.oneOffered) {
      var shown = data.onePerSpecies ? 'one' : 'all';
      var ofList = data.fromList !== false;
      var showGroup = document.getElementById('ci_show');
      showGroup.style.display = '';
      Array.prototype.forEach.call(showGroup.querySelectorAll('button'), function (b) {
        var mine = b.getAttribute('data-show');
        b.setAttribute('aria-pressed', mine === shown ? 'true' : 'false');
        if (ofList) b.title = mine === 'one'
          ? 'One specimen of each taxon of your list: the one a curator picked to stand for it, else the one with the fullest set of views (a minor worker where there is one)'
          : 'Every specimen of your list, in its order';
        b.addEventListener('click', function () {
          if (mine === shown) return;
          // a new choice starts at the first page; a pasted list keeps its page (the choice is made within it)
          var q = ofList ? location.search.replace(/([?&])one=[^&]*/g, '$1') : location.search.replace(/([?&])(one|page)=[^&]*/g, '$1');
          q = q.replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
          // From across Show: a choice the visitor made stands in the address (imagesFrom=...) and goes with it, so
          // Show does not change it. Without one each view opens with its own default: One per species with all of
          // AntWeb (Brian Fisher, 22 Dec 2026), All specimens with This search (22 Dec 2026: the specimens of the
          // search stay the specimens of the search). The count line says "from all of AntWeb" wherever a number
          // is counted there, so two different numbers are never read as the same one (production review of
          // 9.5.0, 23 Dec 2026: 140 species under One per species, 122 under All specimens, nothing said).
          q += (q ? '&' : '?') + 'one=' + (mine === 'one' ? '1' : '0');
          location.href = location.pathname + q + location.hash;
        });
      });
    }
    // Caste (Brian Fisher, 25 Dec 2026, D-699: "don't we want a way to just view one caste?"): the buttons of Compare
    // images, for the castes that have images here, with the number of rows each would show (species when one each).
    // The choice is the address parameter viewCaste, so the page is read again, from its first page; All, the
    // default, is not written. Show stays as it is (one= is written, or a caste with one species would change it).
    if (data.casteCounts) {
      var casteGroup = document.getElementById('ci_castes');
      var offered = CASTES.filter(function (c) { return c[0] === 'all' || data.casteCounts[c[0]] > 0 || c[0] === data.viewCaste; });
      if (offered.length > 2 || data.viewCaste !== 'all') {
        casteGroup.style.display = '';
        offered.forEach(function (c) {
          var b = document.createElement('button');
          b.type = 'button';
          b.setAttribute('data-caste', c[0]);
          b.setAttribute('aria-pressed', c[0] === data.viewCaste ? 'true' : 'false');
          b.title = c[0] === 'all' ? 'Images of every caste' : 'Only images of this caste';
          b.appendChild(document.createTextNode(c[1] + ' '));
          var n = document.createElement('span');
          n.className = 'ci_n';
          n.textContent = Number(data.casteCounts[c[0]] || 0).toLocaleString('en-US');
          b.appendChild(n);
          b.addEventListener('click', function () {
            if (c[0] === data.viewCaste) return;
            var q = location.search.replace(/([?&])(viewCaste|page|one)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
            var given = /[?&]one=([01])/.exec(location.search);
            if (given || data.oneOffered) q += (q ? '&' : '?') + 'one=' + (data.onePerSpecies ? '1' : '0');
            if (c[0] !== 'all') q += (q ? '&' : '?') + 'viewCaste=' + c[0];
            location.href = location.pathname + q + location.hash;
          });
          casteGroup.appendChild(b);
        });
      }
    }
    // species only (23 Dec 2026, the audit rows): a row that is not of a species ("(indet)", a name AntCat does not
    // recognize, another family: notSpecies, CompareImages.specimenRows) stays in the list and is no species
    var species = {};
    rows.forEach(function (r) { if (!r.notSpecies) species[r.name] = 1; });
    var line = document.querySelector('#compare_images_page .ci_search');
    if (line) {
      line.title = line.textContent;
      var nsp = Object.keys(species).length;
      var f = function (n) { return Number(n).toLocaleString('en-US'); };
      if (data.fromList === false) {
        // the count line of a search (ResultCounts.viewImages): "13 species with images \u00b7 184 specimens with images",
        // one per species "13 species with images, one specimen each", paged "\u00b7 1\u2013300 shown"; the order is said
        // at the right end of the row of controls
        line.textContent = data.countLine || '';
        var sorted = document.getElementById('ci_sorted');
        // "then code" (23 Dec 2026: with "specimen" in it the order took a second row at 1,280 px); the title says it whole
        if (sorted) { sorted.textContent = data.onePerSpecies ? 'Sorted by name' : 'Sorted by name, then code'; sorted.title = sorted.textContent; }
      } else if (report) {
        var bits = [f(report.pasted) + (report.pasted === 1 ? ' code pasted' : ' codes pasted')];
        if (report.repeated) bits.push(f(report.repeated) + ' repeated');
        if (report.unmatched) bits.push(f(report.unmatched) + ' with no match in this search');
        if (report.labelOnly) bits.push(f(report.labelOnly) + ' with a label image only');
        if (report.noImages) bits.push(f(report.noImages) + ' found without images');
        // pasted and repeated count the whole list; the others this page's codes (review of #489: say so)
        var head = [f(report.pasted) + (report.pasted === 1 ? ' code pasted' : ' codes pasted')].concat(bits.slice(1, report.repeated ? 2 : 1));
        // One per species (23 Dec 2026): "6 codes pasted. 5 species with images, one specimen each. In the order of
        // your list." (data.oneLine: ResultCounts.listOne)
        // "5 species, 1 specimen identified only to genus" (23 Dec 2026, the audit rows): species only, counted by
        // the server; the specimens that are not of a species have their own parts (report.others, ResultCounts)
        var pageBits = (listOne ? [data.oneLine] : [f(report.imaged) + (report.imaged === 1 ? ' specimen' : ' specimens') + ' with images', f(report.species) + (report.species === 1 ? ' taxon' : ' taxa')]
          .concat(report.others || []))
          .concat(bits.slice(report.repeated ? 2 : 1));
        // A list narrowed by ticks (ticked=1) shows some of the pasted codes: its line starts with what is shown,
        // "4 specimens with images \u00b7 2 species, of the 14 codes pasted." (23 Dec 2026: it started "14 codes pasted.")
        line.textContent = /[?&]ticked=1(&|$)/.test(location.search)
          ? (data.pages > 1 ? 'On this page: ' : '') + pageBits.join(' \u00b7 ') + ', of the ' + head.join(' \u00b7 ') + '. In the order of your list.'
          : head.join(' \u00b7 ') + '. ' + (data.pages > 1 ? 'On this page: ' : '') + pageBits.join(' \u00b7 ') + '. In the order of your list.';
        var ps = data.pageSize || 300;
        if (data.pages > 1) line.textContent += ' Codes ' + f((data.page - 1) * ps + 1) + ' to ' + f(Math.min(data.page * ps, data.total)) + ' of ' + f(data.total) + '.';
      } else {
        var notSp = rows.filter(function (r) { return r.notSpecies; }).length;
        line.textContent = f(rows.length) + ' specimens with images \u00b7 ' + f(nsp) + (nsp === 1 ? ' taxon' : ' taxa')
          + (notSp ? ' \u00b7 ' + f(notSp) + (notSp === 1 ? ' specimen' : ' specimens') + ' not identified to species' : '') + ', in the order of the list.';
      }
      // Michele Esposito 18 Dec: after an imaging upload, look only at what is still missing. A quiet link, not a
      // big button (Brian Fisher 19 Dec: few use it), at the end of the help line.
      var tg = el('button', 'ci_quiet', 'Checking an upload? Show only rows with something missing');
      tg.type = 'button';
      tg.id = 'ci_only_missing';
      var baseLine = line.textContent;   // the counts of every row; with only the rows missing something, theirs
      var showMissing = function (shownRows) {
        tg.setAttribute('aria-pressed', onlyMissing ? 'true' : 'false');
        tg.textContent = onlyMissing ? 'Show every row' : 'Checking an upload? Show only rows with something missing';
        // the link stands in Tips, closed at first: with the choice on (also from a link with m=1), Tips is open,
        // so the way back is in view
        if (onlyMissing) { var missingTips = document.getElementById('ci_tips'); if (missingTips) missingTips.open = true; }
        line.textContent = !onlyMissing ? baseLine
          : f(shownRows) + ' of ' + f(entries.length) + (entries.length === 1 ? ' specimen' : ' specimens') + (data.pages > 1 ? ' on this page' : '')
            + ' have something missing: a head, profile or dorsal image' + (showLabel ? ', or the label' : '') + '.';
      };
      tg.addEventListener('click', function () {
        onlyMissing = !onlyMissing;
        writeW();
        draw();
      });
    }
    // pages (300 specimens each): a limit leads on, never stops (Brian Fisher 18 Dec)
    if (data.pages > 1 && line) {
      var pager = el('p', 'ci_pager');
      function pageLink(n, label) {
        var q = location.search.replace(/([?&])page=\d+&?/, '$1').replace(/[?&]$/, '');
        var a = el('a', null, label);
        a.href = location.pathname + q + (q ? '&' : '?') + 'page=' + n + location.hash;
        return a;
      }
      if (data.page > 1) { pager.appendChild(pageLink(data.page - 1, '\u2039 Previous')); pager.appendChild(document.createTextNode('  ')); }
      pager.appendChild(document.createTextNode('Page ' + data.page + ' of ' + data.pages));
      if (data.page < data.pages) { pager.appendChild(document.createTextNode('  ')); pager.appendChild(pageLink(data.page + 1, 'Next \u203a')); }
      // at the right end of the count line
      var countEnd = document.getElementById('ci_count_end');
      if (countEnd) countEnd.appendChild(pager); else line.parentNode.insertBefore(pager, line.nextSibling);
      // the same under the rows (2026-12-21): after 300 specimens nobody scrolls back up for Next
      var below = pager.cloneNode(true);
      below.classList.add('ci_pager_bottom');
      box.parentNode.insertBefore(below, box.nextSibling);
    }
    var help = document.querySelector('#compare_images_page .ci_help');
    if (help) {
      help.textContent = (listOne ? 'One row a taxon: of the specimens of your list, the one a curator picked to stand for it or, where none was picked, the one with the fullest set of views (a minor worker where there is one). Specimens not identified to species each keep their row. '
        : data.onePerSpecies ? 'One row a taxon: the specimen picked to stand for it or, where none was picked, the one AntWeb suggests (a minor worker where there is one). Specimens not identified to species are left out. ' : 'One row per specimen. ')
        + 'Click an image to enlarge it; the arrow keys then step to the next specimen (up, down) or view (left, right). '
        + (zoomOffered ? 'To compare one part (the eye, say), press Zoom all to one part and draw a box on any image: every image of that view zooms. Zoom all to one part zooms to the same place in each picture; to line up a part, choose Move: One image and drag that image. ' : '')
        + 'The last column shows the label, a map of the specimen or a map of its species. ';
      if (tg) help.appendChild(tg);
    }
    function hashW() { var m = /w=(\d+)/.exec(location.hash); return m && +m[1] >= 140 && +m[1] <= 1200 ? +m[1] : 0; }
    // The image size that puts every column (the last one too: label or map, after a ventral column when there is
    // one) inside the window; the slider can make them bigger, the page then scrolls sideways.
    var NAME_W = 170, COL_GAP = 6, SIDE = 12;
    function columns() { return BASE.length + 1; }
    function fitW() {
      var room = document.documentElement.clientWidth - 24 - NAME_W - SIDE - columns() * COL_GAP;
      return Math.max(140, Math.min(360, Math.floor(room / columns() / 20) * 20));
    }
    var chosenW = hashW();   // a size from the address or the slider; none: the size follows the window
    var w = chosenW || fitW();
    // In the page's column when the columns fit there; else as wide as they need, centred in the window.
    function place() {
      var holder = box.parentNode, need = NAME_W + SIDE + columns() * (w + COL_GAP);
      box.style.width = '';
      box.style.left = '';
      box.classList.toggle('ci_nozoom', w < 180);   // the two smallest sizes (140, 160)
      var win = document.documentElement.clientWidth;
      if (need <= holder.clientWidth || win <= 700) return;   // a phone: the style shares the screen among the columns
      box.style.width = need + 'px';
      box.style.left = Math.round(Math.max(4, (win - need) / 2) - holder.getBoundingClientRect().left) + 'px';
    }
    function shotOf(r, v) { return (r.pick && r.pick[v]) || r.shots[v][0]; }   // the shot of a view on show
    function src(r, v, size) {
      var n = shotOf(r, v);
      return data.imgRoot + '/images/' + encodeURIComponent(r.code) + '/' + encodeURIComponent(r.code) + '_' + v + '_' + n + '_' + size + '.jpg';
    }
    function el(tag, cls, txt) { var e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; }
    grid.className = 'ci_rows';
    function writeW() {
      var z = zoom;
      if (history.replaceState) history.replaceState(null, '', location.pathname + location.search + '#' + (chosenW ? 'w=' + w + '&' : '') + 'x=' + extra + (onlyMissing ? '&m=1' : '')
        + (z ? '&z=' + z.v + '_' + [z.x, z.y, z.w, z.h].map(function (f) { return Math.round(f * 1000); }).join('_') + nudgeWrite() : ''));
    }
    function sizeNow() { return w > 520 ? 'high' : 'med'; }
    function credit(c) { return (c.r.credits || {})[c.v + '_' + shotOf(c.r, c.v)] || ''; }
    // One image of a row: plain, or zoomed to the box of its view (from the high JPEG; dragged to adjust). The
    // photographer and date are on hover and in the enlarged image, not under it (Brian Fisher 19 Dec: the space is
    // for the images; the specimen page has them too).
    function picture(c) {
      var img = document.createElement('img');
      img.loading = 'lazy';
      img.alt = c.r.name + ' ' + c.r.code + ' ' + c.name;
      img.dataset.view = c.v;
      img.title = credit(c);
      c.img = img;
      c.frame = null;
      if (!zoom || zoom.v !== c.v) {
        img.src = src(c.r, c.v, sizeNow());
        img.addEventListener('click', function () { if (!picking) enlarge(c.i, c.k); });
        return img;
      }
      var frame = el('div', 'ci_zoom');
      c.frame = frame;
      img.style.width = '100%';   // a size until the photo is read (layoutZoom then sets the real one), so that
      img.style.height = '60px';  // the browser sees the image in the window and reads it
      img.addEventListener('load', function () { layoutZoom(c); });
      img.src = src(c.r, c.v, 'high');
      frame.appendChild(img);
      zoomFrame(frame, img, { zoom: function () { return zoom; }, code: c.r.code, all: relayoutZoom,
        click: function () { enlarge(c.i, c.k); }, changed: function () { writeW(); zoomButtons(); } });
      return frame;
    }
    function layoutZoom(c) { if (zoom && c.frame) zoomPlace(c.frame, c.img, zoom, c.r.code); }
    function relayoutZoom() { cells.forEach(layoutZoom); }
    var showZoomBar = zoomBar({ all: relayoutZoom, write: writeW });
    // The images of one view drawn again, each in its place: the rows and the other images stay as they are.
    function redrawView(v) {
      cells.forEach(function (c) {
        if (c.v !== v) return;
        var old = c.frame || c.img;
        if (!old.parentNode) return;
        var h = old.offsetHeight, neu = picture(c);
        if (h) {   // the place keeps its height until the new photo is read, so nothing under it moves
          neu.style.minHeight = h + 'px';
          var free = function () { neu.style.minHeight = ''; };
          c.img.addEventListener('load', free);
          c.img.addEventListener('error', free);
        }
        old.parentNode.replaceChild(neu, old);
      });
    }
    // Another shot of a view (the numbers under an image): that image changes, the page stays where it is.
    function showShot(c, n) {
      c.r.pick = c.r.pick || {};
      c.r.pick[c.v] = n;
      c.img.src = src(c.r, c.v, c.frame ? 'high' : sizeNow());
      c.img.title = credit(c);
      if (c.nav) Array.prototype.forEach.call(c.nav.querySelectorAll('button'), function (b) {
        b.setAttribute('aria-pressed', b.getAttribute('data-shot') === String(n) ? 'true' : 'false');
      });
    }
    function zoomButtons() {
      zoomBtn.setAttribute('aria-pressed', picking ? 'true' : 'false');
      zoomBtn.textContent = picking ? 'Draw a box on an image\u2026' : 'Zoom all to one part';
      unzoomBtn.hidden = !zoom;
      showZoomBar(!!zoom);
      box.classList.toggle('ci_picking', picking);
    }
    function setZoom(z) {
      var was = zoom ? zoom.v : null;
      zoom = z;
      picking = false;
      move.nudge = {};
      if (was) redrawView(was);
      if (z && z.v !== was) redrawView(z.v);
      zoomButtons();
      writeW();
    }
    zoomBtn.addEventListener('click', function () { picking = !picking; zoomButtons(); });
    unzoomBtn.addEventListener('click', function () { setZoom(null); });
    // Drawing the box: press Zoom all to one part, then drag on any image (not on a map's tiles: data-view).
    box.addEventListener('pointerdown', function (e) {
      if (!picking) return;
      var img = e.target.closest && e.target.closest('.ci_srow img[data-view]');
      if (!img || img.closest('.ci_zoom')) return;
      e.preventDefault();
      var r = img.getBoundingClientRect(), x0 = e.clientX, y0 = e.clientY;
      var mark = el('div', 'ci_zoombox');
      document.body.appendChild(mark);
      function clamp(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }
      function rect(e2) {
        var x1 = clamp(e2.clientX, r.left, r.right), y1 = clamp(e2.clientY, r.top, r.bottom);
        return { l: Math.min(x0, x1), t: Math.min(y0, y1), w: Math.abs(x1 - x0), h: Math.abs(y1 - y0) };
      }
      function move(e2) {
        var b = rect(e2);
        mark.style.left = b.l + 'px'; mark.style.top = b.t + 'px'; mark.style.width = b.w + 'px'; mark.style.height = b.h + 'px';
      }
      function up(e2) {
        document.removeEventListener('pointermove', move);
        document.removeEventListener('pointerup', up);
        mark.remove();
        var b = rect(e2);
        if (b.w < 8 || b.h < 8) return;   // a click, not a box: keep drawing
        setZoom({ v: img.dataset.view, x: (b.l - r.left) / r.width, y: (b.t - r.top) / r.height, w: b.w / r.width, h: b.h / r.height });
      }
      document.addEventListener('pointermove', move);
      document.addEventListener('pointerup', up);
    });
    function draw() {
      box.style.setProperty('--ci-n', SH.length + (showLabel ? 0 : 1));
      box.style.setProperty('--ci-w', w + 'px');
      slider.value = w;
      grid.textContent = '';
      cells = [];
      var head = el('div', 'ci_srow ci_shead');
      head.appendChild(el('div', null, 'Specimen'));
      (showLabel ? SH.slice(0, -1) : SH).forEach(function (v) { head.appendChild(el('div', null, v[1].charAt(0).toUpperCase() + v[1].slice(1))); });
      var xh = el('div', null);
      var sw = el('div', null);
      sw.id = 'ci_extra';
      sw.className = 'fourth_switch';
      sw.setAttribute('role', 'group');
      sw.setAttribute('aria-label', 'Last column');
      EXTRAS.forEach(function (x) {
        var b = el('button', null, x[1]);
        b.type = 'button';
        b.setAttribute('data-extra', x[0]);
        b.setAttribute('aria-pressed', x[0] === extra ? 'true' : 'false');
        b.addEventListener('click', function () {
          if (extra === x[0]) return;
          extra = x[0];
          showLabel = extra === 'l';
          setViews();
          writeW();
          draw();
        });
        sw.appendChild(b);
      });
      xh.appendChild(sw);
      head.appendChild(xh);
      grid.appendChild(head);
      place();
      if (!entries.length) { grid.appendChild(el('div', 'ci_none', 'No specimen found.')); return; }
      var shownRows = 0;
      entries.forEach(function (e) {
        var r = byCode[String(e.code).toLowerCase()];
        if (!r) {   // a pasted code without images, or with no match: its row stays, so the list can be checked
          var empty = el('div', 'ci_srow ci_sempty');
          var nm = el('div', 'ci_sname');
          if (e.status === 'noImages') {
            var lk = el('a', null, e.code.toUpperCase());
            lk.href = data.app + '/specimen.do?code=' + encodeURIComponent(e.code);
            nm.appendChild(lk);
          } else nm.appendChild(document.createTextNode(e.code));
          empty.appendChild(nm);
          empty.appendChild(el('div', 'ci_missing ci_sstatus', e.status === 'noImages' ? 'No images'
            : e.status === 'notShown' ? 'Not shown: this page reached its limit of images; open the specimen' : 'No match in this search'));
          grid.appendChild(empty);
          ++shownRows;
          return;
        }
        if (onlyMissing && VIEWS3.concat(showLabel ? [['l']] : []).every(function (v) { return r.shots[v[0]]; })) return;   // complete (head, profile, dorsal, and the label when shown): hidden
        var i = rows.indexOf(r);
        var row = el('div', 'ci_srow');
        var name = el('div', 'ci_sname');
        var a = el('a', null, '');
        sciNameInto(a, r.name);
        a.href = data.app + '/' + r.url;
        name.appendChild(a);
        name.appendChild(document.createElement('br'));
        var c = el('a', null, r.code.toUpperCase());
        c.href = data.app + '/specimen.do?code=' + encodeURIComponent(r.code);
        name.appendChild(c);
        if (r.type) { name.appendChild(document.createTextNode(' ')); name.appendChild(el('span', 'ci_type', r.type)); }
        // a red-flagged specimen the search shows is marked (Brian Fisher, 23 Dec 2026; the word: ResultCounts.RED_FLAGGED)
        if (r.redFlagged) { name.appendChild(document.createTextNode(' ')); name.appendChild(el('span', 'ci_red_flag', RED_FLAGGED)); }
        name.appendChild(document.createElement('br'));
        if (data.onePerSpecies) {   // how the one specimen was chosen, and whether the search itself finds it
          var marks = 0;
          if (r.picked) { name.appendChild(el('span', 'ci_picked', 'picked')); ++marks; }
          else if (r.suggested) { name.appendChild(el('span', 'ci_suggested', 'suggested')); ++marks; }
          if (data.imagesFrom === 'all' && r.inSearch) { name.appendChild(el('span', 'ci_insearch', 'in this search')); ++marks; }
          if (marks) name.appendChild(document.createElement('br'));
        }
        name.appendChild(document.createTextNode((r.caste === 'other' ? 'caste not given' : r.caste) + (r.country ? ' \u00b7 ' + r.country : '')));
        row.appendChild(name);
        SH.forEach(function (v, k) {
          if (!r.shots[v[0]]) { row.appendChild(el('div', 'ci_missing', 'no ' + v[1])); return; }
          // how many shots of this view the specimen has (Michele Esposito 18 Dec: checking an imaging upload)
          var cell = el('div', 'ci_scell');
          var c = { r: r, v: v[0], name: v[1], i: i, k: k, img: null, frame: null, nav: null };
          cell.appendChild(picture(c));
          cells.push(c);
          var shots = r.shots[v[0]];
          var cur = shotOf(r, v[0]);
          var cap = el('div', 'ci_scap', '');
          if (shots.length > 1) {   // every shot of the view: a button for each, the one on show pressed
            var nav = el('span', 'ci_snav');
            c.nav = nav;
            nav.appendChild(document.createTextNode(v[1] + ' shot '));
            shots.forEach(function (n) {
              var b = el('button', null, String(n));
              b.type = 'button';
              b.setAttribute('data-shot', n);
              b.setAttribute('aria-pressed', n === cur ? 'true' : 'false');
              b.title = v[1] + ' shot ' + n;
              b.addEventListener('click', function () { showShot(c, n); });
              nav.appendChild(b);
            });
            cap.appendChild(nav);
          }
          if (cap.textContent) cell.appendChild(cap);
          row.appendChild(cell);
        });
        if (!showLabel) row.appendChild(mapCell(r));
        grid.appendChild(row);
        ++shownRows;
      });
      if (typeof showMissing === 'function') showMissing(shownRows);
      zoomButtons();
    }
    // The maps of the fourth column: Leaflet (as the site's other maps), loaded on the first map; each map is drawn
    // when its row scrolls into view, without wheel zoom (the page scrolls). A link under it opens the big map.
    // Drawn by common/smallMap.js (AntwebSmallMap), shared with the Images tab of a place (2026-12-22).
    function mapCell(r) {
      var cell = el('div', 'ci_scell');
      var m = el('div', 'ci_map');
      cell.appendChild(m);
      var pts = extra === 'mt' ? ((data.speciesPoints || {})[r.taxonName] || []) : [];
      var note = extra === 'ms' ? (r.point ? null : 'Not georeferenced')
        : (!r.taxonName ? 'No species name' : pts.length ? null : 'No georeferenced specimens of this species');
      if (note) m.appendChild(el('div', 'ci_mapnote', note));
      else AntwebSmallMap.draw(m, { points: pts, marker: r.point || null, markerTip: r.code.toUpperCase(), zoomOne: extra === 'ms' ? 6 : 5 });
      var link = el('div', 'ci_scap');
      var big = el('a', null, 'Bigger map');
      big.href = data.app + (extra === 'ms' ? '/bigMap.do?specimen=' + encodeURIComponent(r.code)
        : '/bigMap.do?taxonName=' + encodeURIComponent(r.taxonName || '')) + '&from=viewImages';   // not counted as a Map use
      if (extra === 'ms' || r.taxonName) link.appendChild(big);
      cell.appendChild(link);
      return cell;
    }
    var overlay = document.getElementById('ci_enlarged'), at = null;
    var keys = overlay.querySelector('.ci_keys');
    if (keys) keys.textContent = 'Arrow keys: up and down change specimen, left and right change view. Esc closes.';
    function enlarge(i, k) {
      if (i < 0 || i >= rows.length) return;
      var r = rows[i];
      if (!r.shots[SH[k][0]]) { k = SH.findIndex(function (v) { return r.shots[v[0]]; }); if (k < 0) return; }
      at = { i: i, k: k };
      var img = overlay.querySelector('img');
      img.src = src(r, SH[k][0], 'high');
      img.alt = r.name + ' ' + r.code;
      var cap = overlay.querySelector('.ci_caption');
      cap.textContent = '';
      cap.appendChild(el('i', null, r.name));
      cap.appendChild(document.createTextNode(' \u00b7 '));
      var a = el('a', null, r.code.toUpperCase());
      a.href = data.app + '/specimen.do?code=' + encodeURIComponent(r.code);
      cap.appendChild(a);
      var ecr = (r.credits || {})[SH[k][0] + '_' + shotOf(r, SH[k][0])];
      cap.appendChild(document.createTextNode(' \u00b7 ' + SH[k][1] + (ecr ? ' \u00b7 ' + ecr : '') + ' \u00b7 ' + (i + 1) + ' of ' + rows.length));
      overlay.hidden = false;
    }
    function close() { overlay.hidden = true; at = null; }
    overlay.addEventListener('click', function (e) { if (e.target === overlay || e.target.id === 'ci_close') close(); });
    document.addEventListener('keydown', function (e) {
      if (!at) return;
      if (e.key === 'Escape') close();
      else if (e.key === 'ArrowDown') enlarge(at.i + 1, at.k);
      else if (e.key === 'ArrowUp') enlarge(at.i - 1, at.k);
      else if (e.key === 'ArrowRight') { for (var k = at.k + 1; k < SH.length; k++) if (rows[at.i].shots[SH[k][0]]) { enlarge(at.i, k); break; } }
      else if (e.key === 'ArrowLeft') { for (var k2 = at.k - 1; k2 >= 0; k2--) if (rows[at.i].shots[SH[k2][0]]) { enlarge(at.i, k2); break; } }
      else return;
      e.preventDefault();
    });
    slider.addEventListener('input', function () {
      var before = sizeNow();
      w = +slider.value;
      chosenW = w;
      box.style.setProperty('--ci-w', w + 'px');
      place();
      // other files (the high resolution ones over 520 px): each image reads its new file in place; the rows stay
      if (sizeNow() !== before) cells.forEach(function (c) { if (!c.frame) c.img.src = src(c.r, c.v, sizeNow()); });
      relayoutZoom();
      writeW();
    });
    window.addEventListener('resize', function () {
      if (chosenW) { place(); relayoutZoom(); return; }
      var fitted = fitW();
      if (fitted !== w) { w = fitted; draw(); } else place();
      relayoutZoom();
    });
    draw();
  }
  // The species compared are named by the notice of the ticked names or by the heads of the columns; the line
  // "3 species: A, B, C" under the title is gone (22 Dec 2026). A comparison made in the chooser (its address has
  // ciBack: what the search's name box held) keeps its way back to the chooser of that search, these species
  // ticked: "Change species", a link at the right end of the count line.
  function changeSpeciesLink(cols) {
    var end = document.getElementById('ci_count_end');
    if (!end || !cols.length) return;
    // Any comparison of ticked names has it (ticked=1; a visitor, 22 Dec 2026: it was gone after a visit to the
    // Species list, since only the chooser's own address carried ciBack): Compare images of the whole search, whose
    // name criterion is allName, allSearchType. An older link from the chooser (ciBack) keeps its way back.
    var back = null, ticked = /[?&]ticked=1(&|$)/.test(location.search);
    try { back = new URLSearchParams(location.search).get('ciBack'); } catch (e) { }
    if (ticked || back) {
      var q = location.search.replace(/([?&])(name|searchType|ciBack|page|ticked|allName|allSearchType)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?').replace(/[?&]$/, '');
      if (ticked) {
        var an = location.search.match(/[?&]allName=([^&]*)/), at = location.search.match(/[?&]allSearchType=([^&]*)/);
        if (an && an[1]) q += (q ? '&' : '?') + 'name=' + an[1] + (at && at[1] ? '&searchType=' + at[1] : '');
      } else if (back !== '-') q += (q ? '&' : '?') + back;
      var a = document.createElement('a');
      a.id = 'ci_change_species';
      a.textContent = 'Change taxa';
      a.href = location.pathname + q + '#pick=' + encodeURIComponent(cols.map(function (c) { return c.name; }).join('|'));
      end.appendChild(a);
    }
  }
  // A name: italics for the words that are names, upright for "(indet)" and morphospecies codes (Brian Fisher
  // 2026-12-16). The same rule as SciName.isNameWord (Java) and sciNameHtml (web/maps/sdk/drawMap.js).
  function sciNameInto(parent, name) {
    var notAName = ['indet', 'undet', 'sp', 'spp', 'cf', 'nr', 'aff', 'group', 'complex'];
    var run = null;
    String(name == null ? '' : name).replace('_x_', ' x ').split(' ').forEach(function (word, i) {
      var w = /^\(.+\)$/.test(word) ? word.slice(1, -1) : word;
      var italic = /^[A-Za-z]{2,}$/.test(w) && notAName.indexOf(w.toLowerCase()) < 0;
      if (!italic) run = null;
      var space = i ? ' ' : '';
      if (italic) {
        if (run) { run.textContent += space + word; return; }
        if (space) parent.appendChild(document.createTextNode(space));
        run = document.createElement('i');
        run.textContent = word;
        parent.appendChild(run);
      } else {
        parent.appendChild(document.createTextNode(space + word));
      }
    });
  }
  changeSpeciesLink(data.columns || []);
  var countLine = document.getElementById('result_count');
  var VIEWS = [['h', 'Head'], ['p', 'Profile'], ['d', 'Dorsal'], ['all', 'All three']];
  var SHOTS = ['h', 'p', 'd'];
  var ALL_FACTOR = 1.5;  // "All three": a column is this many times as wide, for three images side by side
  var HIGH_FROM = 520;   // columns wider than this load the high resolution file
  var box = document.getElementById('compare_images');
  var grid = box.querySelector('.ci_grid');
  var slider = document.getElementById('ci_size');
  var FIT_LEAST = 150;   // the narrowest column the fit chooses by itself (the slider goes down to 140)
  var GAP = 9;           // between two columns: margin, line, padding (the style block)
  var state = { view: 'h', caste: null, w: 0, fit: true, one: false, zoom: null, picking: false };
  var zoomFrames = [];   // [frame, img, zoom, key] of the zoomed images drawn   // one: one specimen per species and caste (2026-12-14)   // fit: the columns fill the window until the slider is moved
  var shown = [];        // per column, the tiles shown: {col, row, code, n, sp, name}
  var open = null;       // the enlarged tile: {col, row}

  if (data.truncated) document.getElementById('ci_truncated').hidden = false;
  // Show: One per species | All specimens, the switch View images has, in place of the lone button "One per species"
  // (22 Dec 2026). Here it chooses among the specimens read: all of them (the default), or the first of each species
  // and caste; the choice is kept after "#" (one=1).
  var showOne = document.getElementById('ci_show_one'), showAll = document.getElementById('ci_show_all');
  document.getElementById('ci_show').style.display = '';
  showOne.title = 'Only the specimen picked for each taxon and caste (or the one AntWeb suggests), so the columns line up';
  showAll.title = 'Every specimen with an image of the view and caste chosen';

  function has(sp, view, caste) {
    return (view === 'all' || sp.shots[view]) && (caste === 'all' || sp.caste === caste);
  }
  function count(view, caste) {
    var n = 0;
    data.columns.forEach(function (c) { c.specimens.forEach(function (sp) { if (has(sp, view, caste)) n++; }); });
    return n;
  }
  // The View buttons count images of that view (several shots of a specimen count each); "All three" counts specimens.
  function countImages(view, caste) {
    if (view === 'all') return count(view, caste);
    var n = 0;
    data.columns.forEach(function (c) { c.specimens.forEach(function (sp) { if (has(sp, view, caste)) n += sp.shots[view].length; }); });
    return n;
  }
  var CASTE_ORDER = { worker: 0, major: 1, queen: 2, male: 3 };
  function casteRank(c) { return c in CASTE_ORDER ? CASTE_ORDER[c] : 4; }
  // The specimens of a column to show: under "All" castes grouped (minor workers, then majors, queens, males), each
  // in the page's order (picked, suggested, types); with "One per species", the first of each caste only.
  function chosen(c) {
    var list = c.specimens.filter(function (sp) { return has(sp, state.view, state.caste); });
    if (state.caste === 'all') list = list.map(function (sp, i) { return [sp, i]; })
      .sort(function (a, b) { return casteRank(a[0].caste) - casteRank(b[0].caste) || a[1] - b[1]; })
      .map(function (x) { return x[0]; });
    if (!state.one) return list;
    var seen = {};
    return list.filter(function (sp) { if (seen[sp.caste]) return false; seen[sp.caste] = 1; return true; });
  }
  // A column without an image of the chosen caste and view (2026-12-21: a species with images showed "No head image
  // of a worker" because the page opens on Worker): its first specimen of another caste that has the view, castes in
  // their usual order; null when the species has no image of the view at all, or every caste is shown.
  function otherCaste(c) {
    if (state.caste === 'all') return null;
    var list = c.specimens.filter(function (sp) { return has(sp, state.view, 'all'); }).map(function (sp, i) { return [sp, i]; })
      .sort(function (a, b) { return casteRank(a[0].caste) - casteRank(b[0].caste) || a[1] - b[1]; });
    return list.length ? list[0][0] : null;
  }
  // The line under a column's name. shown: its specimens shown for the caste and view chosen (0 when a specimen of
  // another caste stands in); imagedAll: its imaged specimens. A tester, 22 Dec 2026: with Caste = Worker a species
  // whose only imaged specimen is a male said "no image". Now "no worker of 1 imaged specimen" ("no queen of 3
  // imaged specimens"); where it has workers, but none with an image of the view chosen, "no head image of 2
  // workers"; "no image" only for a species without any imaged specimen.
  function columnLine(c, shown, imagedAll, shownText, imagedText) {
    if (!imagedAll) return 'no image';
    if (shown === 0) {
      if (state.caste === 'all') return 'no ' + viewName(state.view) + ' image of ' + imagedText;
      var ofCaste = c.specimens.filter(function (sp) { return sp.caste === state.caste; }).length;
      if (!ofCaste) return 'no ' + casteName(state.caste) + ' of ' + imagedText;
      return 'no ' + (state.view === 'all' ? '' : viewName(state.view) + ' ') + 'image of ' + ofCaste.toLocaleString('en-US') + ' ' + castePlural(state.caste, ofCaste);
    }
    // the number is of the specimens with an image of the view shown, and says so (final review, 24 Dec 2026:
    // "55 workers of 103 imaged specimens" under Head, where 56 workers are imaged): "55 workers with a head image of
    // 103 imaged specimens", "98 with a head image of 103 imaged specimens"; with every view nothing is added
    var ofView = state.view === 'all' ? '' : ' with a ' + viewName(state.view) + ' image';
    if (state.caste !== 'all') return shownText + ' ' + castePlural(state.caste, shown) + ofView + ' of ' + imagedText;
    return shown < imagedAll ? shownText + ofView + ' of ' + imagedText : imagedText;
  }
  // With "One per species" under "All": the castes any column shows, so every column has a row for each.
  function oneRows() {
    var present = {};
    data.columns.forEach(function (c) { chosen(c).forEach(function (sp) { present[sp.caste] = 1; }); });
    return Object.keys(present).sort(function (a, b) { return casteRank(a) - casteRank(b); });
  }
  function firstCaste(view) {
    for (var i = 0; i < CASTES.length; i++) if (count(view, CASTES[i][0]) > 0) return CASTES[i][0];
    return 'all';
  }
  function readHash() {
    var m, re = /(view|caste|w|one|z)=([a-z0-9_]+)/g, h = location.hash;
    while ((m = re.exec(h))) {
      if (m[1] === 'view' && VIEWS.some(function (v) { return v[0] === m[2]; })) state.view = m[2];
      if (m[1] === 'caste' && CASTES.some(function (c) { return c[0] === m[2]; })) state.caste = m[2];
      if (m[1] === 'w' && +m[2] >= 140 && +m[2] <= 1200) { state.w = +m[2]; state.fit = false; }
      if (m[1] === 'one') state.one = m[2] === '1';
      if (m[1] === 'z') {
        var zp = m[2].split('_');
        if (zp.length === 5 && SHOTS.indexOf(zp[0]) >= 0) {
          var f = zp.slice(1).map(function (x) { return Math.max(0, Math.min(1000, +x)) / 1000; });
          if (f[2] > 0.01 && f[3] > 0.01) state.zoom = { v: zp[0], x: f[0], y: f[1], w: f[2], h: f[3] };
        }
      }
    }
    move.nudge = state.zoom ? nudgeRead(h) : {};   // images moved or zoomed alone
  }
  function writeHash() {
    var z = state.zoom;
    var h = '#view=' + state.view + '&caste=' + state.caste + (state.fit ? '' : '&w=' + state.w) + (state.one ? '&one=1' : '')
      + (z ? '&z=' + z.v + '_' + [z.x, z.y, z.w, z.h].map(function (f) { return Math.round(f * 1000); }).join('_') + nudgeWrite() : '');
    // The site's pages have a <base>: a bare "#..." would replace the address of the search with the base's.
    if (history.replaceState) history.replaceState(null, '', location.pathname + location.search + h); else location.hash = h;
  }
  // The width at which every column is in view, between a smallest and a largest (on a phone: two columns in view).
  function fitWidth(smallest, largest) {
    var n = Math.max(data.columns.length, 1);
    var gap = box.clientWidth < 700 ? 7 : GAP;
    var w = Math.floor((box.clientWidth - 10 - (n - 1) * gap) / n);
    // on a wide window a column may be as narrow as FIT_LEAST when that brings every column in view (final review,
    // 24 Dec 2026: eight species at 1440 px need 169 px each; at the smallest of 180 the last column was cut)
    if (box.clientWidth >= 700 && w < smallest && w >= FIT_LEAST) return w;
    return Math.max(Math.min(smallest, Math.floor((box.clientWidth - 30) / 2)), Math.min(w, largest));
  }
  // "All three" shows head, profile and dorsal of a specimen side by side. While the columns fit the window they
  // all stay in view (not narrower than 270 px: three images of 88 px); after the slider is moved a column is
  // ALL_FACTOR times the chosen width, each image a third of it.
  function columnWidth() {
    if (state.view !== 'all') return state.w;
    return state.fit ? Math.max(Math.min(270, box.clientWidth - 30), fitWidth(270, 1500)) : state.w * ALL_FACTOR;
  }
  function imageSize() { return (state.view === 'all' ? columnWidth() / 3 : state.w) > HIGH_FROM ? 'high' : 'med'; }
  function src(code, view, n, size) {
    return data.imgRoot + '/images/' + encodeURIComponent(code) + '/' + encodeURIComponent(code) + '_' + view + '_' + n + '_' + size + '.jpg';
  }
  function text(tag, cls, value) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    if (value != null) e.textContent = value;
    return e;
  }
  function casteName(key) {
    for (var i = 0; i < CASTES.length; i++) if (CASTES[i][0] === key) return CASTES[i][1].toLowerCase();
    return key === 'other' ? 'caste not given' : key;
  }
  function viewName(key) {
    for (var i = 0; i < VIEWS.length; i++) if (VIEWS[i][0] === key) return VIEWS[i][1].toLowerCase();
    return key;
  }

  // "workers", "queens", "males", "majors / soldiers"; a specimen whose caste is not given: "specimens without a caste"
  function castePlural(key, n) {
    if (key === 'other') return n === 1 ? 'specimen without a caste' : 'specimens without a caste';
    var name = casteName(key);
    return n === 1 ? name : name.split(' / ').map(function (w) { return w + 's'; }).join(' / ');
  }
  // What the number on a Caste button counts: "21 worker specimens with images"; All: "40 specimens with images"
  function casteCountTitle(key, n) {
    // with one view chosen the number is of the specimens with an image of that view (a visitor, 22 Dec 2026:
    // "All 40" beside "41 imaged specimens" under the columns, which count a specimen with any view)
    return n.toLocaleString('en-US') + (key === 'all' ? '' : ' ' + casteName(key)) + (n === 1 ? ' specimen' : ' specimens')
      + (state.view === 'all' ? ' with images' : ' with a ' + viewName(state.view) + ' image');
  }
  // numbered: the button shows its count (Caste, with a tooltip that says what it counts); View shows the word alone
  // (wording review, 22 Dec 2026: "Head 21 Profile 21 Dorsal 21" said the same number three times)
  function buttons(holder, list, attr, current, numbered, counter, choose) {
    Array.prototype.slice.call(holder.querySelectorAll('button')).forEach(function (b) { holder.removeChild(b); });
    list.forEach(function (item) {
      var n = counter(item[0]);
      // design review 2026-12-10: no button for a choice with no images, except the one chosen
      if (n === 0 && item[0] !== current) return;
      var b = document.createElement('button');
      b.type = 'button';
      b.setAttribute('data-' + attr, item[0]);
      b.setAttribute('aria-pressed', item[0] === current ? 'true' : 'false');
      if (numbered) {
        b.appendChild(document.createTextNode(item[1] + ' '));
        b.appendChild(text('span', 'ci_n', n.toLocaleString('en-US')));
        b.title = casteCountTitle(item[0], n);
      } else {
        b.appendChild(document.createTextNode(item[1]));
      }
      if (n === 0) b.disabled = true;
      b.addEventListener('click', function () { choose(item[0]); });
      holder.appendChild(b);
    });
  }

  function draw() {
    zoomFrames = [];
    if (!state.caste || (count(state.view, state.caste) === 0 && count(state.view, 'all') > 0)) state.caste = firstCaste(state.view);
    buttons(document.getElementById('ci_views'), VIEWS, 'view', state.view, false,
      function (v) { return countImages(v, state.caste); },
      function (v) { state.view = v; draw(); });
    buttons(document.getElementById('ci_castes'), CASTES, 'caste', state.caste, true,
      function (c) { return count(state.view, c); },
      function (c) { state.caste = c; draw(); });
    var all = state.view === 'all';
    var size = imageSize();
    // the count line follows the Caste and View chosen: "463 specimens \u00b7 21 workers with a head image" (ResultCounts)
    // the line follows Show too (a visitor, 22 Dec 2026: "8 queens with images" stayed with 3 shown): one per
    // species "463 specimens \u00b7 3 species with images, one queen each" (ResultCounts.compareImagesOne)
    var lines = state.one && data.countLinesOne ? data.countLinesOne : data.countLines;
    if (countLine && lines) countLine.textContent = lines[state.view + '|' + state.caste] || '';
    showOne.setAttribute('aria-pressed', state.one ? 'true' : 'false');
    showAll.setAttribute('aria-pressed', state.one ? 'false' : 'true');
    var rows = state.one && state.caste === 'all' ? oneRows() : null;
    box.style.setProperty('--ci-w', columnWidth() + 'px');
    slider.value = state.w;
    grid.textContent = '';
    shown = [];
    data.columns.forEach(function (c, ci) {
      var col = text('div', 'ci_column');
      var head = text('div', 'ci_head');
      var a = text('a', null, '');
      sciNameInto(a, c.name);
      a.href = data.app + '/' + c.url;
      head.appendChild(a);
      var tiles = [];
      var list = chosen(c);
      var other = list.length ? null : otherCaste(c);   // shown instead of nothing, with its caste named
      if (other) list = [other];
      var gaps = {};   // "One per species" under "All": the caste of a row this column has no specimen for
      if (rows) list = rows.map(function (caste) {
        for (var i = 0; i < list.length; i++) if (list[i].caste === caste) return list[i];
        gaps[caste] = 1;
        return { caste: caste, missing: true };
      });
      list.forEach(function (sp) {
        if (sp.missing) { tiles.push({ col: ci, row: tiles.length, sp: sp, views: {}, name: c.name, missing: true }); return; }
        if (all) {   // one row a specimen: its first head, profile and dorsal image
          var views = {};
          SHOTS.forEach(function (v) { if (sp.shots[v]) views[v] = sp.shots[v][0]; });
          tiles.push({ col: ci, row: tiles.length, sp: sp, views: views, name: c.name });
        } else {
          var shots = sp.shots[state.view];
          (state.one ? shots.slice(0, 1) : shots).forEach(function (n, k) {
            var views = {};
            views[state.view] = n;
            tiles.push({ col: ci, row: tiles.length, sp: sp, views: views, name: c.name, of: shots.length > 1 ? (k + 1) + ' of ' + shots.length : null });
          });
        }
      });
      var specimens = {};
      tiles.forEach(function (t) { if (!t.missing) specimens[t.sp.code] = 1; });
      var ns = Object.keys(specimens).length;
      // the chooser counted every specimen with images: say when the caste or view chosen shows fewer of them
      // ("7 worker specimens of 13", 2026-12-21; "7 workers of 13 imaged specimens", "1 worker of 1 imaged specimen",
      // and under caste All "13 imaged specimens", wording review of 22 Dec 2026)
      var all13 = c.specimens.length, n13 = ns.toLocaleString('en-US');
      // the imaged specimens of the column: every specimen with an image of the ant (c.imaged, the Species list's
      // Imaged number), also one with only a ventral or field image, which has no tile here (23 Dec 2026: the head
      // said 1 where the Species list said 2)
      var imagedN = Math.max(all13, c.imaged || 0);
      var imaged13 = imagedN.toLocaleString('en-US') + (imagedN === 1 ? ' imaged specimen' : ' imaged specimens');
      // a species with only another view of the ant (ventral, field): that image is shown below, the view named
      var otherView = !all13 && c.other ? c.other : null;
      head.appendChild(text('span', 'ci_count', otherView ? 'no head, profile or dorsal image' : columnLine(c, other ? 0 : ns, imagedN, n13, imaged13)));
      col.appendChild(head);
      if (other) {
        col.appendChild(text('div', 'ci_other_caste', 'No ' + (all ? '' : viewName(state.view) + ' ') + 'image of a ' + casteName(state.caste)
          + ': a ' + casteName(other.caste).replace(/^caste not given$/, 'specimen without a caste') + ' is shown.'));
      }
      if (otherView) {
        // Brian Fisher, 23 Dec 2026: "show that image in its column with the view named, in place of an empty
        // column". Not a tile: it is another view, so Zoom all to one part, the view switch and the arrow keys
        // leave it alone (no data-view, not .ci_tile); a click opens the specimen.
        var ofig = text('figure', 'ci_other_view');
        var olink = text('a', null, '');
        olink.href = data.app + '/specimen.do?code=' + encodeURIComponent(otherView.code);
        var oimg = document.createElement('img');
        oimg.loading = 'lazy';
        oimg.alt = c.name + ' ' + otherView.code + ' ' + otherView.view;
        oimg.src = src(otherView.code, otherView.shot, otherView.number, size);
        olink.appendChild(oimg);
        ofig.appendChild(olink);
        var ocap = document.createElement('figcaption');
        ocap.appendChild(text('span', 'ci_bit ci_other_name', otherView.view === 'other view' ? 'Other view' : otherView.view.charAt(0).toUpperCase() + otherView.view.slice(1) + ' view'));
        var ocode = text('a', null, String(otherView.code).toUpperCase());
        ocode.href = olink.href;
        var obit = text('span', 'ci_bit');
        if (otherView.redFlagged) obit.appendChild(text('span', 'ci_red_flag', RED_FLAGGED));   // when shown, marked
        obit.appendChild(ocode);
        ocap.appendChild(obit);
        ocap.appendChild(text('span', 'ci_bit', (otherView.caste ? casteName(otherView.caste) : '') + (otherView.country ? ' \u00b7 ' + otherView.country : '')));
        ocap.appendChild(text('span', 'ci_bit', 'The only image of the ant of this species here: no head, profile or dorsal image.'));
        ofig.appendChild(ocap);
        col.appendChild(ofig);
      } else if (!tiles.length) {
        col.appendChild(text('div', 'ci_none', 'No ' + (all ? '' : viewName(state.view) + ' ') + 'image' + (state.caste === 'all' ? '' : ' of a ' + casteName(state.caste)) + '.'));
      }
      tiles.forEach(function (t) {
        if (t.missing) {   // keeps the row, so the castes line up across the columns
          col.appendChild(text('div', 'ci_none ci_gap', 'No ' + casteName(t.sp.caste) + '.'));
          return;
        }
        var fig = text('figure', 'ci_tile');
        var holder = all ? text('div', 'ci_trio') : fig;
        (all ? SHOTS : [state.view]).forEach(function (v) {
          if (!t.views[v]) {   // "All three": the place of a missing view stays, so the views line up down the column
            holder.appendChild(text('div', 'ci_missing', 'no ' + viewName(v)));
            return;
          }
          holder.appendChild(picture(t, v, size, c.name));
        });
        if (all) fig.appendChild(holder);
        var cap = document.createElement('figcaption');
        if (t.sp.redFlagged) cap.appendChild(text('span', 'ci_red_flag', RED_FLAGGED));
        if (t.sp.picked) cap.appendChild(text('span', 'ci_picked', 'picked'));
        else if (t.sp.suggested) cap.appendChild(text('span', 'ci_suggested', 'suggested'));
        // images from all of AntWeb: the specimens the search itself finds are marked
        if (data.imagesFrom === 'all' && t.sp.inSearch) cap.appendChild(text('span', 'ci_insearch', 'in this search'));
        if (t.sp.type) cap.appendChild(text('span', 'ci_type', t.sp.type));
        var link = text('a', null, t.sp.code.toUpperCase());
        link.href = data.app + '/specimen.do?code=' + encodeURIComponent(t.sp.code);
        var first = text('span', 'ci_bit ci_marks');
        while (cap.firstChild) first.appendChild(cap.firstChild);   // the type label, if any
        first.appendChild(link);
        cap.appendChild(first);
        cap.appendChild(text('span', 'ci_bit', casteName(t.sp.caste) + (t.sp.country ? ' \u00b7 ' + t.sp.country : '')));
        if (t.of) cap.appendChild(text('span', 'ci_bit ci_shot_of', viewName(state.view) + ' ' + t.of));
        fig.appendChild(cap);
        col.appendChild(fig);
      });
      shown.push(tiles);
      grid.appendChild(col);
    });
    zoomButtons();
    writeHash();
  }

  // One image of a tile: plain, or zoomed to the box of its view (drawn on the high JPEG, dragged to adjust).
  function picture(t, v, size, name) {
    var img = document.createElement('img');
    img.alt = name + ' ' + t.sp.code + ' ' + viewName(v);
    img.dataset.view = v;
    var z = state.zoom && state.zoom.v === v ? state.zoom : null;
    if (!z) {
      img.loading = 'lazy';
      img.src = src(t.sp.code, v, t.views[v], size);
      img.addEventListener('click', function () { if (!state.picking) enlarge(t.col, t.row, v); });
      return img;
    }
    var key = t.sp.code;
    var frame = text('div', 'ci_zoom');
    img.addEventListener('load', function () { layoutZoom(frame, img, z, key); });
    img.src = src(t.sp.code, v, t.views[v], 'high');
    frame.appendChild(img);
    // z is state.zoom itself: a drag that moves the box moves every image of the view
    zoomFrame(frame, img, { zoom: function () { return z; }, code: key, all: relayoutZoom,
      click: function () { enlarge(t.col, t.row, v); }, changed: function () { writeHash(); zoomButtons(); } });
    zoomFrames.push([frame, img, z, key]);
    return frame;
  }
  function layoutZoom(frame, img, z, key) { zoomPlace(frame, img, z, key); }
  function relayoutZoom() { zoomFrames.forEach(function (f) { layoutZoom(f[0], f[1], f[2], f[3]); }); }
  var showZoomBar = zoomBar({ all: relayoutZoom, write: writeHash });

  // Drawing the box: press Zoom all to one part, then drag on any image.
  var zoomBtn = document.getElementById('ci_zoom'), unzoomBtn = document.getElementById('ci_unzoom');
  function zoomButtons() {
    zoomBtn.setAttribute('aria-pressed', state.picking ? 'true' : 'false');
    zoomBtn.textContent = state.picking ? 'Draw a box on an image\u2026' : 'Zoom all to one part';
    unzoomBtn.hidden = !state.zoom;
    showZoomBar(!!state.zoom);
    box.classList.toggle('ci_picking', state.picking);
  }
  zoomBtn.addEventListener('click', function () { state.picking = !state.picking; zoomButtons(); });
  unzoomBtn.addEventListener('click', function () { state.zoom = null; state.picking = false; move.nudge = {}; draw(); });
  box.addEventListener('pointerdown', function (e) {
    if (!state.picking) return;
    var img = e.target.closest && e.target.closest('.ci_tile img');
    if (!img || img.closest('.ci_zoom')) return;
    e.preventDefault();
    var r = img.getBoundingClientRect(), x0 = e.clientX, y0 = e.clientY;
    var mark = text('div', 'ci_zoombox');
    document.body.appendChild(mark);
    function clamp(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }
    function rect(e2) {
      var x1 = clamp(e2.clientX, r.left, r.right), y1 = clamp(e2.clientY, r.top, r.bottom);
      return { l: Math.min(x0, x1), t: Math.min(y0, y1), w: Math.abs(x1 - x0), h: Math.abs(y1 - y0) };
    }
    function move(e2) {
      var b = rect(e2);
      mark.style.left = b.l + 'px'; mark.style.top = b.t + 'px'; mark.style.width = b.w + 'px'; mark.style.height = b.h + 'px';
    }
    function up(e2) {
      document.removeEventListener('pointermove', move);
      document.removeEventListener('pointerup', up);
      mark.remove();
      var b = rect(e2);
      if (b.w < 8 || b.h < 8) return;   // a click, not a box: keep drawing
      state.zoom = { v: img.dataset.view, x: (b.l - r.left) / r.width, y: (b.t - r.top) / r.height, w: b.w / r.width, h: b.h / r.height };
      state.picking = false;
      move.nudge = {};
      draw();
    }
    document.addEventListener('pointermove', move);
    document.addEventListener('pointerup', up);
  });

  var overlay = document.getElementById('ci_enlarged');
  function enlarge(col, row, view) {
    var tiles = shown[col];
    if (!tiles || !tiles.length) return false;
    var t = tiles[Math.min(row, tiles.length - 1)];
    if (t.missing) return false;
    if (!t.views[view]) view = SHOTS.filter(function (v) { return t.views[v]; })[0];   // this specimen lacks that view
    open = { col: col, row: t.row, view: view };
    // The photo and its caption change together, once the new photo has loaded (Lucas Ralambo 2026-12-14: for a
    // moment the old photo sat under the next species' name).
    var token = (enlarge.token = (enlarge.token || 0) + 1);
    var next = new Image();
    var url = src(t.sp.code, view, t.views[view], 'high');
    function show() {
      if (token !== enlarge.token) return;   // a later step won
      var img = overlay.querySelector('img');
      img.src = url;
      img.alt = t.name + ' ' + t.sp.code;
      caption(t, view, tiles);
      overlay.hidden = false;
    }
    next.onload = show;
    next.onerror = show;
    next.src = url;
    if (next.complete) show();
    return true;
  }
  function caption(t, view, tiles) {
    var cap = overlay.querySelector('.ci_caption');
    cap.textContent = '';
    var name = text('i', null, t.name);
    cap.appendChild(name);
    cap.appendChild(document.createTextNode(' \u00b7 '));
    var link = text('a', null, t.sp.code.toUpperCase());
    link.href = data.app + '/specimen.do?code=' + encodeURIComponent(t.sp.code);
    cap.appendChild(link);
    cap.appendChild(document.createTextNode((t.sp.redFlagged ? ' \u00b7 ' + RED_FLAGGED : '') + (t.sp.picked ? ' \u00b7 picked' : t.sp.suggested ? ' \u00b7 suggested' : '') + (t.sp.type ? ' \u00b7 ' + t.sp.type : '') + ' \u00b7 ' + casteName(t.sp.caste) + (t.sp.country ? ' \u00b7 ' + t.sp.country : '')
      + ' \u00b7 ' + viewName(view) + ' \u00b7 ' + (t.row + 1) + ' of ' + tiles.length));
  }
  // closing cancels a photo still loading (it would open the view again when it arrives)
  function close() { overlay.hidden = true; open = null; enlarge.token = (enlarge.token || 0) + 1; }
  function step(dc, dr) {
    if (!open) return;
    if (dr) {
      var r = open.row + dr;
      if (r >= 0 && r < shown[open.col].length) enlarge(open.col, r, open.view);
      return;
    }
    for (var c = open.col + dc; c >= 0 && c < shown.length; c += dc) {   // skip species without an image
      if (enlarge(c, open.row, open.view)) return;
    }
  }
  overlay.addEventListener('click', function (e) { if (e.target === overlay || e.target.id === 'ci_close') close(); });
  document.addEventListener('keydown', function (e) {
    if (!open) return;
    if (e.key === 'Escape') close();
    else if (e.key === 'ArrowRight') step(1, 0);
    else if (e.key === 'ArrowLeft') step(-1, 0);
    else if (e.key === 'ArrowDown') step(0, 1);
    else if (e.key === 'ArrowUp') step(0, -1);
    else return;
    e.preventDefault();
  });
  showOne.addEventListener('click', function () { if (!state.one) { state.one = true; draw(); } });
  showAll.addEventListener('click', function () { if (state.one) { state.one = false; draw(); } });
  slider.addEventListener('input', function () {
    var before = imageSize();
    state.w = +slider.value;
    state.fit = false;
    if (imageSize() !== before) { draw(); return; }   // other files: draw again; else only the width changes
    box.style.setProperty('--ci-w', columnWidth() + 'px');
    relayoutZoom();
    writeHash();
  });
  window.addEventListener('hashchange', function () { var before = JSON.stringify(state); readHash(); if (JSON.stringify(state) !== before) draw(); else { relayoutZoom(); zoomButtons(); } });
  // The sideways scrollbar at the bottom of the window (the style block says why): shown while the columns are wider
  // than their box and the box's own scrollbar is below the window; as wide as the box, and the two move together.
  var hbar = document.getElementById('ci_hscroll');
  function placeHbar() {
    var r = box.getBoundingClientRect(), winH = window.innerHeight;
    var show = box.scrollWidth > box.clientWidth + 1 && r.bottom > winH + 1 && r.top < winH - 60 && window.innerWidth > 700;
    if (show) {
      hbar.style.left = r.left + 'px';
      hbar.style.width = box.clientWidth + 'px';
      hbar.firstChild.style.width = box.scrollWidth + 'px';
      hbar.hidden = false;
      if (hbar.scrollLeft !== box.scrollLeft) hbar.scrollLeft = box.scrollLeft;
    }
    hbar.hidden = !show;
  }
  hbar.addEventListener('scroll', function () { if (!hbar.hidden && box.scrollLeft !== hbar.scrollLeft) box.scrollLeft = hbar.scrollLeft; });
  box.addEventListener('scroll', function () { if (!hbar.hidden && hbar.scrollLeft !== box.scrollLeft) hbar.scrollLeft = box.scrollLeft; });
  window.addEventListener('scroll', placeHbar, { passive: true });
  window.addEventListener('resize', placeHbar);
  if (window.ResizeObserver) new ResizeObserver(placeHbar).observe(grid);   // images load, the slider, another view

  readHash();
  if (!state.w) state.w = fitWidth(180, 500);
  draw();
  window.addEventListener('resize', function () {   // while fitting, the columns follow the window
    if (!state.fit) return;
    var before = imageSize();
    state.w = fitWidth(180, 500);
    if (imageSize() !== before) { draw(); return; }   // wider columns may need the high resolution files
    box.style.setProperty('--ci-w', columnWidth() + 'px');
    slider.value = state.w;
    relayoutZoom();
  });
})();
</script>
</div>
</div>
