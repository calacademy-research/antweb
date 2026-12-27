<%-- Body of documentation/mapCounts.jsp (mapCounts.do): plain words for readers on specimens, unique map points, specimens
     without coordinates, recorded localities and collections, as MapCounts and search/PlaceRows count them. No data is
     read. Docs: docs/definitions.md D-NUM-9, D-NUM-11, D-NUM-12. Tests: tests/unit/test_map_counts.py. --%><%@ page import="org.calacademy.antweb.util.AntwebProps" %>
<% String mcApp = AntwebProps.getDomainApp();
   String mcSearch = mcApp + "/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true&amp;familySearchType=equals&amp;family=Formicidae&amp;"; %>
<style>
#map_counts { max-width: 46em; font-size: 15px; line-height: 1.5; }
#map_counts h1 { float: none; }
#map_counts h2 { margin: 22px 0 4px; font-size: 18px; }
#map_counts p, #map_counts ul { margin: 6px 0; }
#map_counts ul { padding-left: 22px; }
#map_counts li { list-style: disc outside; margin: 3px 0; }
</style>
<div id="page_contents"><div id="map_counts">
<h1>How the numbers over a map are counted</h1>
<p>A large map says, for example: <b>1,404 specimens &middot; 302 unique map points &middot; 17 specimens without coordinates</b>, and under it <b>333 recorded localities</b>. Each number counts something different.</p>
<h2>Specimens</h2>
<p>One specimen record is one catalogued specimen, with its own specimen code. Red-flagged specimens are not counted, although the map marks them, unless your search asks for them.</p>
<h2>Unique map points</h2>
<p>A map point is one pair of latitude and longitude. Specimens with exactly the same coordinates share one point, whatever locality they were recorded under. This is the number of different places you can see on the map. In the legend, the number behind a name is its map points.</p>
<h2>Specimens without coordinates</h2>
<p>These specimens are in the numbers but cannot be drawn. On most maps the number is a link that lists them.</p>
<h2>Recorded localities</h2>
<p>A recorded locality is a place as the collector or the museum recorded it. AntWeb counts it by its locality code:</p>
<ul>
<li><b>Different codes are different localities</b>, also when their names or coordinates are the same. AntWeb never merges them.</li>
<li><b>No code, but coordinates:</b> when the data are uploaded, AntWeb makes a code from the coordinates (it begins with &ldquo;loc&rdquo;), so specimens from the same coordinates are one locality.</li>
<li><b>No code and no coordinates:</b> the locality name is used, within its country and province.</li>
<li><b>Neither code nor name:</b> the specimen has no recorded locality and adds none to the number.</li>
<li><b>One code used by several institutions:</b> it counts as one locality, because AntWeb cannot tell from the code whether the same place is meant.</li>
<li><b>One code with different coordinates:</b> it is one locality and has several map points.</li>
</ul>
<p>So the two numbers differ. Several localities can share one point, and some localities have no coordinates.</p>
<p><b>An example.</b> The specimens of <i>Eburopone</i> from the forest of Ankerana in Madagascar were recorded under three locality codes, at 855, 865 and 1035 m. They are three recorded localities, not one. <a rel="nofollow" href="<%= mcSearch %>genusSearchType=equals&amp;genus=Eburopone&amp;localityNameSearchType=contains&amp;localityName=Ankerana&amp;resultRank=specimen&amp;output=localities">See them in a list</a>.</p>
<h2>Collections</h2>
<p>A collection, or collecting event, is one sampling at one locality and time, with its own collection code. Two methods used on the same day at the same locality can be two collections. View collections lists the collection codes. Specimens without a code are counted apart there.</p>
<h2>When a number looks wrong</h2>
<p>The numbers come from the records as their curators uploaded them. A locality recorded under two codes counts twice until its curator corrects the records.</p>
</div></div>
