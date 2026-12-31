<%-- Body of documentation/howAntWebCounts.jsp (howAntWebCounts.do, and mapCounts.do, its first address): the public
     methodology of AntWeb's counts (Brian Fisher, 28 Dec 2026, D-732), with a version and an effective date (TaxonWords): taxa, species and subspecies,
     morphospecies, what each inventory includes, what is left out, image coverage, comparing and citing; then specimens, unique map points, specimens
     without coordinates, recorded localities and collections, as MapCounts and search/PlaceRows count them. No data is
     read. A change of a rule here is a decision: docs/definitions.md D-TAX-1, D-NUM-5, D-NUM-6, D-IMG-5, D-NUM-9, D-NUM-11,
     D-NUM-12. Tests: tests/unit/test_taxon_words.py, tests/unit/test_map_counts.py. --%><%@ page import="org.calacademy.antweb.util.AntwebProps" %><%@ page import="org.calacademy.antweb.util.TaxonWords" %>
<% String mcApp = AntwebProps.getDomainApp();
   String mcSearch = mcApp + "/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true&amp;familySearchType=equals&amp;family=Formicidae&amp;"; %>
<style>
#map_counts { max-width: 46em; font-size: 15px; line-height: 1.5; }
#map_counts h1, #map_counts h2, #map_counts h3 { float: none; }
#map_counts h2 { margin: 26px 0 4px; font-size: 20px; }
#map_counts h3 { margin: 16px 0 4px; font-size: 16px; }
#map_counts p, #map_counts ul { margin: 6px 0; }
#map_counts ul { padding-left: 22px; }
#map_counts li { list-style: disc outside; margin: 3px 0; }
#map_counts table { border-collapse: collapse; margin: 8px 0; }
#map_counts th, #map_counts td { border-bottom: 1px solid #ccc; padding: 5px 14px 5px 0; text-align: left; vertical-align: top; }
#map_counts .hc_scroll { overflow-x: auto; }
</style>
<div id="page_contents"><div id="map_counts">
<h1>How AntWeb counts</h1>
<p id="method-version">Version <%= TaxonWords.METHOD_VERSION %>, in effect since <%= TaxonWords.METHOD_DATE %>. A change of a counting rule gets a new version and date.</p>
<p>AntWeb summarizes specimen collections, lists of the ants known from a place, and searches. Its counts describe what is recorded in AntWeb. They are not estimates of how many species live in a place.</p>
<ul>
<li><a href="#taxa">Taxa</a>, <a href="#subspecies">species and subspecies</a>, <a href="#morphospecies">morphospecies</a></li>
<li><a href="#inventories">What each inventory includes</a> and <a href="#left-out">what is left out</a></li>
<li><a href="#richness">Species richness and comparisons</a></li>
<li><a href="#images">Image coverage</a></li>
<li><a href="#map">Numbers over a map</a>: specimens, map points, localities, collections</li>
<li><a href="#cite">Citing a count</a></li>
</ul>

<h2 id="taxa">Taxa</h2>
<p>The International Code of Zoological Nomenclature defines a taxon as &ldquo;a taxonomic unit, whether named or not&rdquo; (<a href="https://code.iczn.org/glossary/">ICZN glossary</a>). That is the biological meaning of the word.</p>
<p>A count needs a working rule as well. In a species list, AntWeb counts as taxa:</p>
<ul>
<li><b>valid species</b>: formally described species that <a href="https://www.antcat.org">AntCat</a> accepts as valid;</li>
<li><b>valid subspecies</b>: formally described subspecies that AntCat accepts as valid;</li>
<li><b>morphospecies</b>, where the inventory includes them (see <a href="#inventories">below</a>).</li>
</ul>
<p>Each is counted once and the three are given separately. The rule does not claim that every morphospecies code is a distinct biological species.</p>

<h2 id="subspecies">Species and subspecies</h2>
<p>A species and its subspecies are counted one by one, so an inventory can hold both a species and subspecies that belong to it. The number of subspecies is not the size of this overlap: some species are represented only by their subspecies.</p>
<p><b>An example.</b> On 28 December 2026 the collection of the California Academy of Sciences had 8,881 taxa: 4,168 species, 80 subspecies and 4,633 morphospecies. Of the 80 subspecies, 48 had their species in the list too. The other 32 belong to 28 species that were represented only by subspecies. The collection therefore held 4,196 described species, not 4,168 and not 4,248.</p>

<h2 id="morphospecies">Morphospecies</h2>
<p>A morphospecies is a provisional taxonomic hypothesis: specimens that an investigator separated on their morphology and gave a code, such as <i>Pheidole</i> mg001. Morphospecies allow information about possibly undescribed diversity to be documented, shared and reassessed as knowledge advances. In AntWeb they are tied to specimens that can be examined again and, where available, to images, localities and other records.</p>
<p>How well they are resolved varies among investigators and projects:</p>
<ul>
<li>different morphospecies may prove to be the same species;</li>
<li>one morphospecies may contain several species;</li>
<li>AntWeb counts by the name, so one code used by two projects counts as one morphospecies, and two codes for one ant count as two.</li>
</ul>
<p>Sorting to morphospecies has known limits; Krell (2004, <a href="https://doi.org/10.1023/B:BIOC.0000011727.53780.63">Biodiversity and Conservation 13: 795&ndash;812</a>) reviews them and shows that the error differs widely with the group, the sorter and the material. His figures are not an error rate for AntWeb. Leaving morphospecies out has a cost too: it can underestimate the diversity of poorly studied faunas.</p>
<p>Codes with <b>_cf</b> (close to the named species or the same) and <b>_nr</b> (close to the named species but not the same) are at present counted as morphospecies. How to treat them is under discussion.</p>

<h2 id="inventories">What each inventory includes</h2>
<div class="hc_scroll"><table id="inventory-scope">
<tr><th>Inventory</th><th>What it documents</th><th>Morphospecies</th></tr>
<tr><td>Museum</td><td>The collection: every taxon with a specimen of the museum in AntWeb</td><td>All</td></tr>
<tr><td>Country, island, adm1, region, subregion</td><td>The ants known from the place: specimens, published records (literature), AntCat type localities and entries by curators</td><td>Those a curator has added to a list</td></tr>
<tr><td>Bioregion</td><td>The ants known from the bioregion: specimens and AntCat type localities</td><td>Those a curator has added to a list</td></tr>
<tr><td>Project</td><td>The list its curators keep</td><td>Those a curator has added to a list</td></tr>
<tr><td>Specimen search, field guide of a search</td><td>The specimens that match the search</td><td>All that match</td></tr>
</table></div>
<p>A place can therefore list a species that is known there only from the literature, with no specimen in AntWeb; the list marks the source of each entry. The other morphospecies of a place are listed under All specimen names. The list of a place, museum or project can also be switched to Valid (species and subspecies only).</p>

<h2 id="left-out">What is left out</h2>
<ul>
<li><b>Synonyms.</b> A specimen recorded under a synonym counts under the valid name. A synonym is never counted as a taxon of its own.</li>
<li><b>Specimens not identified to species.</b> A specimen counts up to the finest rank it is identified to. <i>Pheidole</i> (indet) counts as a specimen, for the genus <i>Pheidole</i> and for its subfamily, never as a species-level taxon.</li>
<li><b>Genera of a place.</b> Countries, bioregions and projects leave out a genus that is known there only from specimens without a species-level identification. Museums and searches include it.</li>
<li><b>Unidentifiable and unrecognized names.</b> Names that AntCat calls unidentifiable or does not have are listed apart. Their specimens count as specimens.</li>
<li><b>Hybrids</b> count as specimens and for their genus, not as a species.</li>
<li><b>Fossils</b> are not in the totals of places. Museums include them and say how many there are.</li>
<li><b>Red-flagged specimens</b>, whose record failed a check (for example, coordinates outside the country), are left out of every count of specimens, taxa and images on lists, place pages and searches until the record is corrected. A search can ask for them. One exception: <a href="<%= mcApp %>/imagingProgress.do">Imaging progress</a> counts them where it says which species without an image have a specimen that could be photographed.</li>
</ul>

<h2 id="richness">Species richness and comparisons</h2>
<p>Species richness is the number of distinct species in a place or sample. A count of taxa is not that number. Richness needs subspecies counted under their species and a judgement on which morphospecies are distinct. AntWeb does not yet offer a richness calculation.</p>
<p>When you compare inventories, report how you treated morphospecies, and consider differences in sampling, taxonomic resolution and curation. A country whose morphospecies have been curated shows more taxa than one where that work is still to be done. Comparisons based on described species alone may underestimate the diversity of poorly studied faunas. Choose the inclusion rule that fits your question and state it.</p>

<h2 id="images">Image coverage</h2>
<p>A taxon has an image when a specimen filed under it has at least one image of the ant (head, profile, dorsal or another view). Photographs of labels do not count, nor do images of red-flagged specimens. AntWeb gives two measures:</p>
<ul>
<li><b>Image coverage, worldwide:</b> the share of the taxa of an inventory represented by specimen images from anywhere in AntWeb. It tells you whether you can see what the ant looks like.</li>
<li><b>Image coverage, specimens from a place or a collection:</b> the share represented by images of specimens collected in that place, or held by that museum. It is counted for valid species and subspecies.</li>
</ul>
<p>The two can differ widely. On 27 December 2026, 833 of the 1,175 valid species and subspecies of China had an image from anywhere (71%), and 329 had an image of a specimen from China (28%). <a href="<%= mcApp %>/imagingProgress.do">Imaging progress</a> gives both for every country, bioregion and museum, for valid species and subspecies only; the pages of places and museums give the first measure for all their taxa, morphospecies included, so the two pages can show different shares.</p>

<h2 id="map">Numbers over a map</h2>
<p>A large map says, for example: <b>1,404 specimens &middot; 302 unique map points &middot; 17 specimens without coordinates</b>, and under it <b>333 recorded localities</b>. Each number counts something different.</p>
<h3 id="specimens">Specimens</h3>
<p>One specimen record is one catalogued specimen, with its own specimen code. Red-flagged specimens are not counted, although the map marks them, unless your search asks for them.</p>
<h3>Unique map points</h3>
<p>A map point is one pair of latitude and longitude. Specimens with exactly the same coordinates share one point, whatever locality they were recorded under. A very large map draws an even sample of its points and says so. In the legend, the number behind a name is its map points.</p>
<h3>Specimens without coordinates</h3>
<p>These specimens are in the numbers but cannot be drawn. On most maps the number is a link that lists them.</p>
<h3 id="localities">Recorded localities</h3>
<p>A recorded locality is a place as the collector or the museum recorded it. AntWeb counts it by its locality code:</p>
<ul>
<li><b>Different codes are different localities</b>, also when their names or coordinates are the same. AntWeb never merges them.</li>
<li><b>No code, but coordinates:</b> when the data are uploaded, AntWeb makes a code from the coordinates (it begins with &ldquo;loc&rdquo;), so specimens from the same coordinates are one locality.</li>
<li><b>No code:</b> the locality name is used, within its country and adm1.</li>
<li><b>Neither code nor name:</b> the specimen has no recorded locality and adds none to the number.</li>
<li><b>One code used by several institutions:</b> it counts as one locality, because AntWeb cannot tell from the code whether the same place is meant.</li>
<li><b>One code with different coordinates:</b> it is one locality and has several map points.</li>
</ul>
<p>So the two numbers differ. Several localities can share one point, and some localities have no coordinates.</p>
<p><b>An example.</b> The specimens of <i>Eburopone</i> from the forest of Ankerana in Madagascar were recorded under three locality codes, at 855, 865 and 1035 m. They are three recorded localities, not one. <a rel="nofollow" href="<%= mcSearch %>genusSearchType=equals&amp;genus=Eburopone&amp;localityNameSearchType=contains&amp;localityName=Ankerana&amp;resultRank=specimen&amp;output=localities">See them in a list</a>.</p>
<h3 id="collections">Collections</h3>
<p>A collection, or collecting event, is one sampling at one locality and time, with its own collection code. Two methods used on the same day at the same locality can be two collections. View collections lists the collection codes. Specimens without a code are counted apart there.</p>

<h2 id="cite">Citing a count</h2>
<p>AntWeb changes every day, as specimens, identifications and names are corrected. Give the inventory and view you used, the AntWeb version, the date of the AntCat names and the day you read the page. &ldquo;Cite this page&rdquo; at the top right of the pages of places, museums and taxa gives all four. For a search, name what you searched for as well (the line &ldquo;Searched&rdquo; over the result). Keep a download of the list if you need to reproduce a count: an access date alone does not preserve it.</p>

<h2 id="wrong">When a number looks wrong</h2>
<p>The numbers come from the records as their curators uploaded them. A locality recorded under two codes counts twice until its curator corrects the records.</p>
</div></div>
