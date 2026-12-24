<%-- Body of the API v3.1 documentation (apiV3.1.do): global parameters, licence and image-count notes, each route
     with its parameters and example links to https://antweb.org/v3.1 (http://localhost/v3.1 in dev mode).
     Administrators see the admin-only parameters, and the examples get &up=1. Docs: docs/flows/api.md,
     docs/numbers.md rows 100 to 118. The page does not know whether v4 is open (one switch in the API's own settings
     file, v4Open in etc/api-db.properties), so its status text and the section #v4 are written to be right in both
     states and point to the live status at /v4/ (2026-11-09). Access and terms of use under #terms (step 6, 2026-11-08), with the link to apiKey.do (register for a free API key). Tests: tests/e2e/test_api.py. --%> 
<%@ page import="org.calacademy.antweb.*" %> 
<%@ page import="org.calacademy.antweb.util.*" %>

<% 
  //String apiDomainApp  = "http://api.antweb.org/v3.1";
  //String apiDomainApp = "https://10.2.22.30/v3.1";
  String apiDomainApp = "https://antweb.org/v3.1";
  
  if (AntwebProps.isDevMode()) {
    apiDomainApp = "http://localhost/v3.1";  
  }
  Login accessLogin = LoginMgr.getAccessLogin(request);
  
  String appendStr = "";
  if (LoginMgr.isAdmin(accessLogin)) appendStr = "&up=1";  
  // A.log("apiV3_1-body.jsp appendStr:" + appendStr);  

%>
    <div class="container" id="api_doc">
        <br><br>
        <h1>AntWeb API</h1>
        <hr>
<!--        <img src='<%= AntwebProps.getDomainApp() %>/image/yellow-star-md.png' width=15> New version! Specimen API field names have changed. While in beta the api is potentially subject to change.
        <hr> -->

<%
   if (LoginMgr.isAdmin(accessLogin)) { %>
        <p><font color=red><b>Admin Note:</font></b> Urls must contain &up=1. Without it a request returns HTTP 503 with a JSON error message. Automatically added if user is logged in as an admin.</p>
<% }
   if (AntwebProps.isDevMode()) { %>
        <p><b>Dev Note:</b>On dev, the urls will contains localhost:5000 but on the live site, they will seamlessly redirect to the api server. To launch the dev server, go to the antweb/api/v3 directory and invoke: python3.6 api.py</p>
<% } %>

        <p>AntWeb.org is the world's largest online database of images, specimen records, and natural history information on ants. It is community driven and open to contribution from anyone with specimen records, natural history comments, or images.</p> 
        
        <p>This API allows for programmatic access to the AntWeb database, making the AntWeb data available to the public in a JSON format.</p>

        <h2 id="terms">Access and terms of use</h2>
        <p><b>Publisher:</b> AntWeb, California Academy of Sciences. <b>Contact:</b> antweb@antweb.org. <b>Last updated:</b> December 2026.</p>
        <h3>API status and access</h3>
        <p><b>Status (December 2026):</b> the AntWeb API is <a href="#v4"><b>version 4</b></a>, with free registered API keys and request limits. It opened on 12 November 2026, and since December 2026 every data request needs a key. The <a href="https://www.antweb.org/v4/">version 4 status endpoint</a> reports whether the API is <code>"open"</code> or <code>"closed"</code>; while it is closed, its data endpoints return <b>HTTP 503 (Service Unavailable)</b>. Version 3.1 has ended: requests to its data endpoints return <b>HTTP 410 (Gone)</b> with a link to version 4. The <a href="https://www.antweb.org/v3.1/">version 3.1 status endpoint</a> remains available and reports <code>"ended"</code>.</p>
        <p><b>API documentation:</b> <a href="https://www.antweb.org/api.do">https://www.antweb.org/api.do</a> (this page), including the version 4 changes described below. <b>Version 4 base URL:</b> <a href="https://www.antweb.org/v4/">https://www.antweb.org/v4/</a>.</p>
        <p><b>Free API keys:</b> register at <a href="<%= AntwebProps.getSecureDomainApp() %>/apiKey.do">https://www.antweb.org/apiKey.do</a> with your name, email address, and project description. Institution or affiliation is optional. Each key is assigned to an identified project or application. <b>Every data request needs a free API key</b>, sent in the <code>X-API-Key</code> header; it takes a minute to register. A data request without a key gets no data: the API answers <b>HTTP 401 (Unauthorized)</b> with a short message that says where to register. The <a href="https://www.antweb.org/v4/">version 4 status endpoint</a> stays open without a key. See the <a href="#v4">Version 4</a> section below for the request and record limits. For substantial research projects, including taxonomic revisions and regional or global analyses, we encourage early contact with the AntWeb scientific team at <a href="mailto:antweb@antweb.org">antweb@antweb.org</a> to discuss efficient access, data provenance, possible collaboration, and contributions of new specimen images or type information.</p>
        <p id="api-key-register"><a href="<%= AntwebProps.getSecureDomainApp() %>/apiKey.do"><b>Register for a free API key</b></a>.</p>
        <p>Keep API keys private. Respect the published limits and avoid many parallel requests. When a limit is reached the service returns <b>HTTP 429 (Too Many Requests)</b>; wait for the time given in the <code>Retry-After</code> header before trying again. AntWeb may restrict or revoke access that disrupts the service, compromises security, or repeatedly ignores the limits.</p>
        <p><b>HTTP 403 (Forbidden)</b> is different: your address has been blocked by the site's protection, not by the API limits. Stop the script and do not retry, because every retry extends the block. Write to antweb@antweb.org with your IP address and what you were running, and we will look into it.</p>
        <h3>Purpose and responsible data access</h3>
        <p>AntWeb is a community-supported scientific resource, developed since 2002 under the scientific leadership of <b>Brian L. Fisher</b> at the California Academy of Sciences. Its records and images reflect decades of fieldwork, specimen preparation, imaging, identification and curation by many contributors.</p>
        <p>AntWeb <b>welcomes research, education, conservation and responsible reuse</b> of its data. The API is designed to support queries and research workflows without overloading the service. Use the API rather than automated scraping of AntWeb's web pages, and follow <code>robots.txt</code>.</p>
        <p>Routine queries and targeted research downloads are welcome within the published limits. <b>Systematic extraction of the entire database, continuous mirroring, repeated full synchronization, or unusually high-volume requests must be arranged with the AntWeb team in advance.</b> Write to antweb@antweb.org to discuss efficient bulk access, attribution and provenance. The access limits govern use of AntWeb's servers; they do not remove the reuse rights granted by the CC BY 4.0 licence.</p>
        <h3>Scientific credit and citation</h3>
        <p>Give the attribution the CC BY 4.0 licence requires. <b>Publications and public research outputs substantially based on AntWeb should cite AntWeb</b>, give the version or access date, and keep enough information for readers to trace the underlying records.</p>
        <p><b>Citation:</b> AntWeb. Version [version shown on every AntWeb page]. California Academy of Sciences, online at https://www.antweb.org. Accessed [day month year].</p>
        <p>When you cite or publish specimen-level findings, keep <b>AntWeb's unique specimen codes</b> (for example CASENT codes) and the original record's provenance. For datasets that include AntWeb records, name AntWeb as a data source and keep record-level provenance where you reasonably can. A citation of a downstream aggregator alone does not identify the original specimen data.</p>
        <p>For reproduced images, give the <b>photographer, the specimen code, AntWeb, and a link or reference to the AntWeb record</b>, as the medium allows. More on reuse: <a href="https://www.antweb.org/citing_antweb.jsp">How to Cite AntWeb</a>.</p>
        <h3>Collaboration and contributing back</h3>
        <p>If you are planning a <b>country checklist, regional inventory, taxonomic revision, large-scale biodiversity analysis, or another publication that makes substantial use of AntWeb</b>, please contact the AntWeb scientific team early. AntWeb scientists and contributors may help with specimen verification, taxonomy, distribution, data quality and analysis. We welcome real research collaboration and recognition of scientific contributions, including coauthorship when warranted by actual contributions to the new study. Using openly licensed data does not by itself require collaboration or confer coauthorship.</p>
        <p>If you publish a taxonomic revision or new species descriptions using AntWeb specimens or images, please <b>contribute your new specimen photographs, improved identifications, type designations, type-locality information and publication links back to AntWeb</b>. Original high-resolution photographs of holotypes and other type specimens, with specimen codes and photographer, are especially valuable. Contributions are voluntary; photographers and contributors are credited. How to contribute: <a href="https://www.antweb.org/documentation.do">Participate</a>, or write to antweb@antweb.org.</p>
        <h3>Licence</h3>
        <p>AntWeb images and data are licensed <a href="https://creativecommons.org/licenses/by/4.0/"><b>CC BY 4.0</b></a>. These terms govern access to the API and explain scholarly expectations; they do not override the permissions the licence grants.</p>
        <h3>Identifications and taxonomic names</h3>
        <p>AntWeb holds valid names, morphospecies, provisional and historical identifications. Treat identifications as information about the specimen that may need verification. For accepted names, synonyms and nomenclatural history, use <a href="https://www.antcat.org"><b>AntCat</b></a>, the taxonomic catalog AntWeb follows.</p>
        <h3>Usage records and contact</h3>
        <p>AntWeb records key registration details and request information for security, reliability, abuse prevention, troubleshooting and capacity planning, under the California Academy of Sciences' privacy policy.</p>
        <p>Questions about access, bulk data, contributions, attribution or collaboration: <b>antweb@antweb.org</b>. Programs and AI agents: please also read <a href="https://www.antweb.org/llms.txt">antweb.org/llms.txt</a>.</p>

        <p><b>Global Parameters (available for all api, where applicable):</b>
        <table class="arguments">
            <tr>
                <td><b>Limit</b></td>
                <td>Limit the number of records returned (limit=100). Default and maximum is 500 records per request, for every endpoint and also with ndjson=true; use offset to page through more. A request that asks for more than 500 gets 500, with a notice in the reply's metaData ("limitNotice") and in the X-AntWeb-Limit-Notice header. For larger data needs contact antweb@antweb.org.</td>
            </tr>
            <tr>
                <td><b>Offset</b></td>
                <td>Used to paginate large requests when paired with the limit argument (limit=100&offset=300 would return records 301-400)</td>
            </tr>
            <tr>
                <td><b>Ndjson</b></td>
                <td>Results will be formatted in ndjson format for use with Elasticsearch (ndjson=true)</td>
            </tr>
<% if (LoginMgr.isAdmin(accessLogin)) { %>
            <tr>
                <td><b>Log</b></td>
                <td>Admin only - create output in the apache server log at /var/log/httpd/error_log. (log=true)</td>
            </tr>
            <tr>
                <td><b>Up</b></td>
                <td>Admin only - API is currently down by default: without the up parameter a request returns HTTP 503 with a JSON error message. Include the up parameter to access. (up=1)</td>
            </tr>            
<% } %>
        </table>
        <p><b>Parameter names:</b> parameter names are case sensitive. A request with a parameter the function does not know (for example a misspelt name) is answered with HTTP 400 and a JSON message listing the accepted parameters, instead of ignoring it. When a close name exists, the message suggests it ("did you mean").</p>
        <p id="license"><b>Licence</b> (since 2026-10-29): <jsp:include page="/common/licenseStatement.jsp" flush="true"/> Every reply has the HTTP header <code>Link: &lt;https://creativecommons.org/licenses/by/4.0/&gt;; rel="license"</code>, and every JSON reply with data has a top-level <b>license</b> object: <code>{"name": "CC BY 4.0", "url": "https://creativecommons.org/licenses/by/4.0/", "citation": "..."}</code>. ndjson replies and error replies carry the header only.</p>
        <p id="image-counts"><b>Image counts</b> (since 2026-10-27): on AntWeb "Images" means images of the ant (head, profile, dorsal and other views); label images are counted separately. <b>imageCount</b> keeps its meaning (every image file, label images included) so existing programs keep working. <b>antImageCount</b> and <b>labelImageCount</b> are added: on /specimens and /geoSpecimens the specimen's images of the ant and label images; on /taxa the images of the specimens filed under the name (imageCount there also counts the names under it); in the metaData of /images and /taxaImages the images of the ant and label images of the reply. On /geolocales, /bioregions, /geolocaleTaxa and /bioregionTaxa, imageCount is the place's number: every image file of a place (imagedSpecimenCount counts specimens with an image of the ant), and on the lists' rows the images of the ant. Since 2026-11-09 the numbers of a name or a place (not of one specimen) leave out the images of red-flagged specimens.</p>
        <h2 id="v4">Version 4</h2>
        <p><b>Base URL:</b> <a href="https://www.antweb.org/v4/">https://www.antweb.org/v4/</a></p>
        <p>Version 4 retains the routes, query parameters, and response structure documented for version 3.1, except for the changes listed here. The examples on this page were written for version 3.1, which has ended and returns <b>HTTP 410 (Gone)</b>; to use them, replace <code>/v3.1/</code> with <code>/v4/</code>, apply the field-name changes below and send your key.</p>
        <ul>
            <li><b>API key:</b> include your free registered key in the <code>X-API-Key</code> HTTP request header, <b>not</b> in the URL. Requests that include a key in the URL are rejected with <b>HTTP 400 (Bad Request)</b>. <a href="<%= AntwebProps.getSecureDomainApp() %>/apiKey.do">Register for an API key</a>.<br><code>curl -H "X-API-Key: YOUR_KEY" "https://www.antweb.org/v4/specimens?genus=camponotus&amp;limit=5"</code></li>
            <li><b>Field names:</b> <code>specimenCode</code> identifies an individual specimen (formerly <code>code</code> in <code>/taxaImages</code>); <code>collectingEventCode</code> replaces <code>collectionCode</code>; and <code>localityCode</code> is a new field returned by <code>/specimens</code> and <code>/geoSpecimens</code>. The <code>/specimens</code> endpoint also accepts <code>collectingEventCode</code> and <code>localityCode</code> as query filters. <code>collectionCode</code> is no longer accepted: a request that uses it is answered with HTTP 400 and the new name.</li>
            <li><b>Totals:</b> <code>/specimens</code>, <code>/geoSpecimens</code>, <code>/taxa</code> and <code>/measurements</code> (page with <code>offset</code>) report the number of records that match the query in <code>metaData.total</code> (not only the number in the response), the number of records in the response in <code>metaData.returned</code>, and whether the response reaches the end of the results in <code>metaData.complete</code>. <code>metaData.total</code> is reported on the first page; add <code>total=true</code> to receive it on later pages. A <code>/specimens</code> request without a filter reports no total unless it says <code>total=true</code> (counting every specimen record takes long); <code>metaData.totalNotGiven</code> then says so. A count that takes longer than 20 seconds is not reported either, and <code>metaData.totalNotGiven</code> says so; read on with <code>afterCode</code> (with <code>offset</code> on <code>/taxa</code>, <code>/measurements</code> and the <code>distinct</code> lists of <code>/geoSpecimens</code>) until <code>metaData.complete</code> is true. <code>total=true</code> is counted to the end, except on <code>/measurements</code>, where the 20-second limit stays. Compare the number of records you received with <code>metaData.total</code> to confirm that a download is complete.</li>
            <li><b>Paging with afterCode:</b> on <code>/specimens</code> and <code>/geoSpecimens</code>, <code>afterCode</code> returns the records that follow the given specimen code (records are ordered by specimen code). Each response reports the value for the next request in <code>metaData.nextAfterCode</code>; repeat until <code>metaData.complete</code> is <code>true</code>. Unlike <code>offset</code>, this neither skips nor repeats records when AntWeb is updated between requests. A request that includes both <code>afterCode</code> and <code>offset</code> is rejected with <b>HTTP 400 (Bad Request)</b>.<br><code>curl -H "X-API-Key: YOUR_KEY" "https://www.antweb.org/v4/specimens?country=Madagascar&amp;limit=500&amp;afterCode=CASENT0001234"</code></li>
            <li id="v4-families"><b>Ants only by default:</b> the routes that read specimen records by place, <code>/specimens</code>, <code>/geoSpecimens</code>, <code>/geoSpeciesStats</code>, <code>/distinctTaxa</code> and <code>/measurements</code>, answer from the records of ants unless you ask for more: family Formicidae, and the records with no family given. That holds for the records, for <code>metaData.total</code>, for the name lists (<code>/distinctTaxa</code>, <code>/geoSpecimens</code> with <code>distinct</code>) and for the counts of <code>/geoSpeciesStats</code>. AntWeb also holds beetles, wasps, spiders and other animals found with ants; add <code>allFamilies=true</code> for the records of every family, or on <code>/specimens</code> name one family (<code>family=vespidae</code>). <code>metaData.families</code> reports which was used: <code>antsOnly</code>, <code>allFamilies</code> or <code>family</code> (with <code>ndjson=true</code>, the header <code>X-AntWeb-Families</code>). An empty <code>/specimens</code> answer for the <code>specimenCode</code> of a specimen of another family says so in <code>metaData.familiesNote</code>. Version 3.1 returned every family. The other routes have no family rule.</li>
            <li id="v4-names"><b>Lists of names</b> (since 2026-12-24): <code>/taxa</code>, <code>/distinctTaxa</code>, <code>/geoSpecimens</code> with <code>distinct</code>, <code>/geolocaleTaxa</code>, <code>/bioregionTaxa</code> and <code>/unimagedGeolocaleTaxa</code> return only names identified to their rank: a species list holds no "(indet)" name (morphospecies stay), a genus list no placeholder such as "(myrmicinae)", a subfamily list no "(formicidae)", and none holds a name AntCat calls unidentifiable or unrecognized.<br><b>Previous behavior:</b> To retain the previous name-selection behavior of each endpoint, add <code>allNames=true</code> to your request. Example: <code>https://www.antweb.org/v4/taxa?taxarank=species&amp;genus=pheidole&amp;allNames=true</code> (<code>allNames=false</code> is the default; the species list of <code>/distinctTaxa</code> never held names not identified to genus).<br><b>Status filters:</b> Use <code>status=valid</code> for valid names only. This excludes morphospecies. Use <code>status=valid,morphotaxon</code> to include both valid names and recognized morphospecies. Several statuses separated by commas are accepted by <code>/taxa</code>, <code>/distinctTaxa</code>, <code>/geolocaleTaxa</code>, <code>/bioregionTaxa</code> and <code>/unimagedGeolocaleTaxa</code>; <code>/specimens</code> takes one status; <code>/geoSpecimens</code> takes no status at all, with or without <code>distinct=</code> (<code>status</code> is an unknown parameter there, HTTP 400). <code>status=indetermined</code>, <code>status=unidentifiable</code> and <code>status=unrecognized</code> return those names. <code>metaData.names</code> reports <code>identified</code> or <code>allNames</code>.<br><b>Species richness:</b> These endpoints return taxonomic names as recorded in AntWeb. Synonyms are not automatically resolved to their currently accepted names when generating these lists. Filtering by valid status excludes synonyms rather than converting them to their accepted names. Consequently, the number of names returned should not be interpreted directly as species richness. A count can be wrong in both directions: counting all names can overestimate species richness (several names can be one species), and counting valid names only can underestimate it (a locality whose only specimen is filed under an old synonym drops out of a <code>status=valid</code> list, although the accepted species is there).<br><b>Totals:</b> On <code>/v4/taxa</code> and <code>/v4/geoSpecimens</code> when using <code>distinct=</code>, <code>metaData.total</code> reports the total number of names matching the requested filters across all pages. The other four endpoints report only the number of names in the current response. Specimen records do not change: <code>/specimens</code> and <code>/geoSpecimens</code> return every specimen with the name it has.</li>
            <li id="v4-countries"><b>Countries and islands:</b> <code>country</code> returns the specimen records whose country in AntWeb is that country (the whole name, in any case). An oceanic island or archipelago with its own ant fauna is its own country in AntWeb (Hawaii, Galapagos Islands): request it by its own name (<code>country=Hawaii</code>). Its records are never part of its political parent: <code>country=United States</code> returns no records of Hawaii. A record with no country is in no country search.</li>
            <li><b>Status and available routes:</b> the <a href="https://www.antweb.org/v4/">version 4 status endpoint</a> reports the API's current status (<code>"open"</code> or <code>"closed"</code>), available routes, request limits, and field names.</li>
        </ul>
        <h3 id="v4-limits">Request and record limits</h3>
        <table class="arguments">
            <tr><th>Limit</th><th>With a free registered key</th></tr>
            <tr><td>Requests per minute</td><td>60</td></tr>
            <tr><td>Requests per day</td><td>5,000</td></tr>
            <tr><td>Records per response</td><td>500</td></tr>
            <tr><td>Records per day</td><td>50,000</td></tr>
        </table>
        <p id="v4-key-needed">Without a key there is no data: the API answers <b>HTTP 401 (Unauthorized)</b> with <code>"error": "api_key_required"</code> and the address of the <a href="<%= AntwebProps.getSecureDomainApp() %>/apiKey.do">registration page</a>. An unknown or revoked key is answered with HTTP 401 too.</p>
        <p>Daily allowances reset at <b>00:00 UTC</b>. Use the <code>offset</code> parameter to retrieve additional pages, subject to the request and record limits. When a limit is reached, the API returns <b>HTTP 429 (Too Many Requests)</b> with a <code>Retry-After</code> header indicating how many seconds to wait. Data responses report the remaining daily record allowance in <code>metaData.recordsLeftToday</code> and the <code>X-AntWeb-Records-Left-Today</code> response header.</p>
        <p>AntWeb records are updated regularly, typically daily; the contents of a query may therefore change between requests. For large datasets or projects that would exceed these limits, contact <a href="mailto:antweb@antweb.org">antweb@antweb.org</a> rather than repeatedly requesting the full database. Please follow the scientific-use, attribution, collaboration, and licensing terms on this page.</p>

        <p><p>
        <p>There are the different ways to access the api, documented below...
           <br>&nbsp;&nbsp;<a href="#specimens">Specimens</a>
           <br>&nbsp;&nbsp;<a href="#geoSpecimens">Specimens (with Geolocation)</a>

           <br>&nbsp;&nbsp;<a href="#taxa">Taxa</a>
           <br>&nbsp;&nbsp;<a href="#distinctTaxa">Distinct Taxa</a>

           <br>&nbsp;&nbsp;<a href="#images">Images</a>
           <br>&nbsp;&nbsp;<a href="#taxaImages">Taxa Images</a>

           <br>&nbsp;&nbsp;<a href="#geolocales">Geolocales</a>
           <br>&nbsp;&nbsp;<a href="#geolocaleTaxa">Geolocale Taxa</a>
<% if (LoginMgr.isAdmin(accessLogin)) { %>
           <br>&nbsp;&nbsp;<a href="#geolocaleSpeciesStats">Geolocale Species Stats</a>
<% } %>
           <br>&nbsp;&nbsp;<a href="#bioregions">Bioregions</a>
           <br>&nbsp;&nbsp;<a href="#bioregionTaxa">Bioregion Taxa</a>

           <br>&nbsp;&nbsp;<a href="#measurements">Measurements</a>

           <br>&nbsp;&nbsp;<a href="#unimagedGeolocaleTaxa">Unimaged Geolocale Taxa</a>
           
<br>
<a name="specimens"></a><br><hr><br>

        <h2>Specimens</h2>
            <br>        
         	<b>Function:</b> Query for a specific supset of specimens.
            <p><b>Parameters:</b>

        <table class="arguments">
            <tr>
                <td><b>family</b></td>
                <td>Return only specimens of a specific family.</td>
            </tr>
            <tr>
                <td><b>Subfamily</b></td>
                <td>Return only specimens of a specific subfamily.</td>
            </tr>
            <tr>
                <td><b>Genus</b></td>
                <td>Return only specimens of a specific genus.</td>
            </tr>
            <tr>
                <td><b>Species</b></td>
                <td>Return only specimens of a specific species.</td>
            </tr>
            <tr>
                <td><b>Specimen Code</b></td>
                <td>The unique identifier of a particular specimen on AntWeb (ex: specimenCode=inb0003695883)</td>
            </tr>
            
            <tr>
                <td><b>Region</b></td>
                <td>Return only specimens of a specific region</td>
            </tr>
            <tr>
                <td><b>Subregion</b></td>
                <td>Return only specimens of a specific subregion</td>
            </tr>
            <tr>
                <td><b>Country</b></td>
                <td>The whole country name, in any case (country=Niger returns Niger, not Nigeria; country=madagascar works). Since 2026-10-27; before, any country containing the text matched. An old name of a country that AntWeb knows (country=USA) gives the records of the current country (United States), and metaData.countryName in the answer names both. An oceanic island that is its own country in AntWeb (Hawaii, Galapagos Islands) is asked for by its own name (country=Hawaii); its specimens are not part of its political parent (country=United States).</td>
            </tr>
            <tr>
                <td><b>Adm1</b></td>
                <td>Return only specimens of a specific adm1</td>
            </tr> 
            <tr>
                <td><b>Bioregion</b></td>
                <td>Return only specimens of a specific bioregion</td>
            </tr>      
                        
            <tr>
                <td><b>Habitat</b></td>
                <td>This uses a wildcard so a query for ?habitat=sand will return any habitat containing the word sand (ex: habitat=sandstone)</td>
            </tr>
            <tr>
                <td><b>Type</b></td>
                <td>(e.g. holotype), this is a wildcard</td>
            </tr>
            <tr>
                <td><b>Georeferenced</b></td>
                <td>true: only specimens with coordinates; false: only specimens without coordinates (ex: georeferenced=true). Any other value of this or another true/false filter, an elevation that is not a whole number or a date not written yyyy-mm-dd is refused (HTTP 400)</td>
            </tr>
            <tr>
                <td><b>Bbox</b></td>
                <td>This is a bounded box of decimal coordinates in the format ?bbox=x1,y1,x2,y2</td>
            </tr>
            <tr>
                <td><b>Min Date</b></td>
                <td>Query for specimen collected on or after a single date, that date included (ex: minDate=yyyy-mm-dd)</td>
            </tr>
             <tr>
                <td><b>Max Date</b></td>
                <td>Query for specimen collected on or before a single date, that whole day included (ex: maxDate=yyyy-mm-dd)</td>
            </tr>
            <tr>
                <td><b>Min Elevation</b></td>
                <td>This is measured in meters.  Query on specimen found at or above a specific elevation, that elevation included (ex: minElevation=1200)</td>
            </tr>
            <tr>
                <td><b>Max Elevation</b></td>
                <td>This is measured in meters.  Query on specimen found at or below a specific elevation, that elevation included (ex: maxElevation=1200)</td>
            </tr>
            <tr>
                <td><b>Museum</b></td>
                <td>Return only specimens of a specific museum (ex: museum=CASC)</td>
            </tr>
            <tr>
                <td><b>Owned By</b></td>
                <td>Return only specimens of a specific Owner (ex: ownedby=NHMW, Vienna, Austria)</td>
            </tr>
            <tr>
                <td><b>Located At</b></td>
                <td>Return only specimen of a specific location (ex: locatedat=JTLC)</td>
            </tr>
            <tr>
                <td><b>Collected By</b></td>
                <td>Return only specimen collected by (ex: collectedby=J. Longino)</td>
            </tr>
            <tr>
                <td><b>Life Stage/Sex</b></td>
                <td>Return specimens with life Stage/Sex notes that contain the value (ex: lifeStageSex=ergatogyne)</td>
            </tr>
            <tr>
                <td><b>Caste</b></td>
                <td>Return only specimen of specified caste (ex: caste=[male | worker | queen])</td>
            </tr>   
            <tr>
                <td><b>Subcaste</b></td>
                <td>Return only specimen of specified subcaste (ex: subcaste=[minor | normal])</td>
            </tr>   
            <tr>
                <td><b>Fossil</b></td>
                <td>Return only specimen that are fossils (ex: fossil=[true | false])</td>
            </tr>   
            <tr>
                <td><b>Status</b></td>
                <td>Return only specimen that are of taxa that match the status (ex: status=[valid | morphotaxon | ...])</td>
            </tr>              
            <tr>
                <td><b>Valid Subfamily</b></td>
                <td>Return only specimen that are of taxa that are in valid subfamilies (ex: validSubfamily=true)</td>
            </tr>              
            <tr>
                <td><b>Valid Genus</b></td>
                <td>Return only specimen that are of taxa that are in valid genera (ex: validGenus=true)</td>
            </tr>   
            <tr>
                <td><b>Has Image</b></td>
                <td>Return only specimens that have images (ex: hasImage=true)</td>
            </tr>
            <tr>
                <td><b>Geolocale Name</b></td>
                <td>Return only specimens that are on the given geolocale species list (ex: geolocaleName=Madagascar)</td>
            </tr>
        </table>
            <p><b>Examples:</b>
        <p class="link">A query for the specimen with a specien code of casent0922626:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?specimenCode=casent0922626<%= appendStr %>"><%= apiDomainApp %>/specimens?specimenCode=casent0922626</a></p>
           
        <p class="link">A query for all specimen of the genus Tetramorium that were identified in the 1970's:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?minDate=1970-01-01&maxDate=1979-12-31&genus=Tetramorium<%= appendStr %>"><%= apiDomainApp %>/specimens?minDate=1970-01-01&maxDate=1979-12-31&genus=Tetramorium</a></p>

        <p class="link">A query for all queens of the genus Tetramorium:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?caste=queen&genus=Tetramorium<%= appendStr %>"><%= apiDomainApp %>/specimens?caste=queen&genus=Tetramorium</a></p>

        <p class="link">A query for all of the soldier ants of Camponotus:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?caste=worker&subcaste=normal&genus=Camponotus<%= appendStr %>"><%= apiDomainApp %>/specimens?caste=worker&subcaste=normal&genus=Camponotus</a></p>
        
        <p class="link">A query for all holotypes in the database that have geo data:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?type=holotype&georeferenced=true<%= appendStr %>"><%= apiDomainApp %>/specimens?type=holotype&georeferenced=true</a></p>
                        
		<p class="link">A query for all specimen of genus Acanthognathus with a limit of 100 records returned and an offset of 200 records (meaning records 201 &ndash; 300 were returned):
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?genus=acanthognathus&limit=100&offset=200<%= appendStr %>"><%= apiDomainApp %>/specimens?genus=acanthognathus&limit=100&offset=200</a></p>
            
        <p class="link">A query for the specimens at 0 to 100 m elevation, in Australian rainforest, that are holotypes, are georeferenced and were collected in the 1970's:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?minElevation=0&maxElevation=100&country=Australia&habitat=rainforest&type=holotype&georeferenced=true&minDate=1970-01-01&maxDate=1979-12-31<%= appendStr %>"><%= apiDomainApp %>/specimens?minElevation=0&maxElevation=100&country=Australia&habitat=rainforest&type=holotype&georeferenced=true&minDate=1970-01-01&maxDate=1979-12-31</a></p>            

		<p class="link">A query for the Technomyrmex within the bounding box (w, s, e, n):
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?bbox=37.77,-122.46,37.76,-122.47&genus=Technomyrmex<%= appendStr %>"><%= apiDomainApp %>/specimens?bbox=37.77,-122.46,37.76,-122.47&genus=Technomyrmex</a></p>

        <p class="link">A query for some queens of the genus Tetramorium in ndjson format (for use with Elasticsearch):
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?caste=queen&genus=Tetramorium&limit=10&ndjson=true<%= appendStr %>"><%= apiDomainApp %>/specimens?caste=queen&genus=Tetramorium&limit=10&ndjson=true</a></p>

        <p class="link">A query that returns the queens of the genus Cataulacus that are of species found in Madagascar:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?genus=Cataulacus&caste=queen&geolocaleName=Madagascar<%= appendStr %>"><%= apiDomainApp %>/specimens?genus=Cataulacus&caste=queen&geolocaleName=Madagascar</a></p>

<% if (LoginMgr.isAdmin(accessLogin)) { %>
        <p class="link"><b>-- Admin Only --</b>
        <p class="link">A query for all non-fossil, valid genera ants in ndjson format (for use with Elasticsearch):
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/specimens?family=Formicidae&fossil=false&validGenus=true&limit=500&offset=0&ndjson=true<%= appendStr %>"><%= apiDomainApp %>/specimens?family=Formicidae&fossil=false&validGenus=true&limit=500&offset=0&ndjson=true</a> (500 per request: page with offset)</p>
<% } %>
            
<a name="geoSpecimens"></a><br><hr><br>
 
        <h2>Specimens (by Geolocation)</h2>
            <br>
         	<b>Function:</b> Query for specimen near a coordinate point.         	
            <p><b>Parameters:</b>

        <table class="arguments">
            <tr>
                <td><b>Coords</b></td>
                <td>Return a list of specimens by decimal coordinates. (coords=lat,lon)</td>
            </tr>
            <tr>
                <td><b>Radius</td>
                <td>Define a specific radius in kilometers (if radius is not defined it will default to 5km). (coord=latitude,longitude&radius=3)</td>
            </tr>
            <tr>
                <td><b>Distinct</b></td>
                <td>You can select a list of distinct species, genus or subfamilies in the area. (coord=latitude,longitude&r=radius&distinct=rank)</td>
            </tr>
        </table>            
        <p><b>Examples:</b>
        
        <p class="link">Query for all specimen of genus Technomyrmex found within two kilometers of The California Academy of Sciences:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geoSpecimens?coords=37,%20-122&limit=500&radius=2<%= appendStr %>"><%= apiDomainApp %>/geoSpecimens?coords=37,%20-122&limit=500&radius=2</a></p>


<a name="taxa"></a><br><hr><br>

        <h2>Taxa</h2>
            <br>
         	<b>Function:</b> Query for taxa (subfamily, genus, species, subspecies).
            <p><b>Parameters:</b>
        <table class="arguments">

            <tr>
                <td><b>Taxon Name</b></td>
                <td>AntWeb unique identifier for a particular taxon (&taxonName= )</td>
            </tr>
             <tr>
                <td><b>taxarank</b></td>
                <td>Query on a particular rank (taxarank=[subfamily, genus, species, subspecies])</td>
            </tr>
            <tr>
                <td><b>Subfamily</b></td>
                <td>Query on a particular subfamily</td>
            </tr>
            <tr>
                <td><b>Genus</b></td>
                <td>Query on a particular genus</td>
            </tr>
             <tr>
                <td><b>Species</b></td>
                <td>Query on a particular species</td>
            </tr>
             <tr>
                <td><b>Subspecies</b></td>
                <td>Query on a particular subspecies</td>
            </tr>
            <!-- tr>
                <td><b>Parent</b></td>
                <td>Query on a parent</td>
            </tr -->
            <tr>
                <td><b>Status</b></td>
                <td>Taxon status (&status=[valid, morphotaxon, ...])</td>
            </tr>            
            <tr>
                <td><b>currentValidName</b></td>
                <td>The names whose current valid name this is: its synonyms, obsolete combinations etc. (&amp;currentValidName=formicinaecamponotus inaequalis)</td>
            </tr>
            <tr>
                <td><b>All Names</b></td>
                <td>allNames=true also returns the names a list leaves out by default; see <a href="#v4-names">Lists of names</a></td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxa?taxonName=myrmicinaecrematogaster modiglianii<%= appendStr %>"><%= apiDomainApp %>/taxa?taxonName=myrmicinaecrematogaster modiglianii</a>                  	
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxa?subfamily=myrmicinae&taxarank=subfamily<%= appendStr %>"><%= apiDomainApp %>/taxa?subfamily=myrmicinae&taxarank=subfamily</a>   	
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxa?genus=camponotus&taxarank=genus<%= appendStr %>"><%= apiDomainApp %>/taxa?genus=camponotus&taxarank=genus</a>
            <p class="link">This Query will return multiple species from different genera:
              <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxa?species=aberrans&taxarank=species&status=valid<%= appendStr %>"><%= apiDomainApp %>/taxa?species=aberrans&taxarank=species&status=valid</a>
            </p>          
           

<a name="distinctTaxa"></a><br><hr><br>

        <h2>Distinct Taxa</h2>
            <br>        
         	<b>Function:</b> Query for a list of distinct names for a taxonomic rank.
            <p><b>Parameters:</b>

        <table class="arguments">
            <tr>
                <td><b>taxarank</b></td>
                <td>Return a list of unique names for a given rank: subfamily, genus or species (taxarank=genus). For species each name is the full name, "Genus species" (Pheidole megacephala), under the key taxarank. Since 2026-10-27; before, only the species epithet was given. Names not identified to genus (a genus in brackets such as "(formicidae)", or indet or undet) are not species and are left out of the species list.</td>
            </tr>
            <tr>
                <td><b>Country</b></td>
                <td>The whole country name, in any case (country=Niger returns Niger, not Nigeria). Since 2026-10-27; before, any country containing the text matched. An old name of a country that AntWeb knows (country=USA) gives the records of the current country (United States), and metaData.countryName in the answer names both.</td>
            </tr>
            <tr>
                <td><b>Habitat</b></td>
                <td>This uses a wildcard so a query for ?habitat=sand will return any habitat containing the word sand (e.g. sandstone)</td>
            </tr>
            <tr>
                <td><b>Min Date</b></td>
                <td>Query for specimen collected on or after a single date, that date included (minDate=yyyy-mm-dd)</td>
            </tr>
             <tr>
                <td><b>Max Date</b></td>
                <td>Query for specimen collected on or before a single date, that whole day included (maxDate=yyyy-mm-dd)</td>
            </tr>
            <tr>
                <td><b>Min Elevation</b></td>
                <td>This is measured in meters.  Query on specimen found at or above a specific elevation, that elevation included (minElevation=1200)</td>
            </tr>
            <tr>
                <td><b>Max Elevation</b></td>
                <td>This is measured in meters.  Query on specimen found at or below a specific elevation, that elevation included (maxElevation=1200)</td>
            </tr>
            <tr>
                <td><b>Status</b></td>
                <td>Taxon status (&status=[valid, morphotaxon, ...])</td>
            </tr>
            <tr>
                <td><b>All Names</b></td>
                <td>allNames=true also returns the names a list leaves out by default; see <a href="#v4-names">Lists of names</a></td>
            </tr>
        </table>
            <p><b>Examples:</b>
		<p class="link">Query for 20 genera in the set of all genera:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/distinctTaxa?taxarank=genus&limit=20<%= appendStr %>"><%= apiDomainApp %>/distinctTaxa?taxarank=genus&limit=20</a></P>
		<p class="link">Query for 20 species in the set of all valid species:
        <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/distinctTaxa?taxarank=species&status=valid&limit=20<%= appendStr %>"><%= apiDomainApp %>/distinctTaxa?taxarank=species&status=valid&limit=20</a></P>


<a name="images"></a><br><hr><br>

        <h2>Images</h2>
            <br>
         	<b>Function:</b> Query for images in the antweb database.
            <p>Each image gives its four sizes (urls: low, med, high, thumbview, on static.antweb.org since 2026-11-16) and, for crediting it, <b>photographer</b>, <b>photographerId</b> and <b>photographerUrl</b> (the photographer's AntWeb page), and <b>uploader</b>, <b>uploaderId</b> and <b>uploaderUrl</b> (the collection that uploaded it), as the image page shows them; empty (null) where the image has none. Images and data are CC BY 4.0: credit the photographer, AntWeb and the specimen code.</p>
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Since</b></td>
                <td>Return a list of images recently added to antweb, measured in days. (?since=7 returns all images added in the last 7 days)</td>
            </tr>
            <tr>
                <td><b>Specimen Code</b></td>
                <td>The unique identifier of a particular specimen on AntWeb (specimenCode=inb0003695883)</td>
            </tr>
            <tr>
                <td><b>Shot Type</b></td>
                <td>Specify which images you would like to see.  H = head shots, D = dorsal shots, P = profile shots and L = labels. (?since=7&shotType=h returns all head shots added in the last 7 days)</td>
            </tr>
            <tr>
                <td><b>Shot Number</b></td>
                <td>Specify which images you would like returned. (shotNumber=1)</td>
            </tr>
            <tr>
                <td><b>Has Tiff</b></td>
                <td>Specify if images should have tiffs. (hasTiff=true or hasTiff=false)</td>
            </tr>            
        </table>
            <p><b>Examples:</b>  
            <p class="link">Query for all images uploaded in the last 60 days of shotType p, list only 400:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/images?limit=400&since=60&shotType=p<%= appendStr %>"><%= apiDomainApp %>/images?limit=400&since=60&shotType=p</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/images?shotType=P&shotNumber=11&hasTiff=true<%= appendStr %>"><%= apiDomainApp %>/images?shotType=P&shotNumber=11&hasTiff=true</a>

            </p>
            

<a name="taxaImages"></a><br><hr><br>

        <h2>Taxa Images</h2>
            <br>
         	<b>Function:</b> Query for images of specified taxa.
            <p><b>Parameters:</b>
        <table class="arguments">    
            <tr>
                <td><b>Taxon Name</b></td>
                <td>Show all images of taxa using AntWeb specific unique identifier for a given taxon (taxonName= )</td>
            </tr>
            <tr>
                <td><b>Subfamily</b></td>
                <td>Query for images for a given subfamily.</td>
            </tr>
            <tr>
                <td><b>Genus</b></td>
                <td>Query for images for a given genus.</td>
            </tr>
            <tr>
                <td><b>Species</b></td>
                <td>Query for images for a given species.</td>
            </tr>
            <tr>
                <td><b>Subspecies</b></td>
                <td>Query for images for a given subspecies.</td>
            </tr>
            <tr>
                <td><b>Specimen Code</b></td>
                <td>The unique identifier of a particular specimen on AntWeb (specimenCode=inb0003695883)</td>
            </tr>
            <tr>
                <td><b>Image ID</b></td>
                <td>AntWeb specific unique identifier of a given image (imageId= )</td>
            </tr>
            <!-- tr>
                <td><b>Upload Date</b></td>
                <td>See images uploaded on a given date.</td>
            </tr -->
            <tr>
                <td><b>Shot Type</b></td>
                <td>Specify which images you would like returned.  H = head shots, D = dorsal shots, P = profile shots and L = labels.</td>
            </tr>

            <tr>
                <td><b>Shot Number</b></td>
                <td>Specify which images you would like returned. (shotNumber=1)</td>
            </tr>
            <tr>
                <td><b>Has Tiff</b></td>
                <td>Specify if images should have tiffs. (hasTiff=true or hasTiff=false)</td>
            </tr>
            
        </table>
            <p><b>Examples:</b>  
            
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?taxonName=myrmicinaecataulacus oberthueri<%= appendStr %>"><%= apiDomainApp %>/taxaImages?taxonName=myrmicinaecataulacus oberthueri</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?subfamily=Myrmicinae&limit=500<%= appendStr %>"><%= apiDomainApp %>/taxaImages?subfamily=Myrmicinae&limit=500</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?genus=Cataulacus<%= appendStr %>"><%= apiDomainApp %>/taxaImages?genus=Cataulacus&limit=50</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?species=oberthueri<%= appendStr %>"><%= apiDomainApp %>/taxaImages?species=oberthueri&limit=50</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?imageId=22777<%= appendStr %>"><%= apiDomainApp %>/taxaImages?imageId=22777</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?specimenCode=casent0435930<%= appendStr %>"><%= apiDomainApp %>/taxaImages?specimenCode=casent0435930</a>
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/taxaImages?shotType=P&shotNumber=11&hasTiff=true<%= appendStr %>"><%= apiDomainApp %>/taxaImages?shotType=P&shotNumber=11&hasTiff=true</a>
            </p>


<a name="geolocales"></a><br><hr><br>

        <h2>Geolocales</h2>
            <br>
         	<b>Function:</b> Query for Geolocales (Region, subregion, country, adm1).
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Geolocale ID</b></td>
                <td>AntWeb unique identifier for a particular geolocale (&geolocaleId= )</td>
            </tr>
            <tr>
                <td><b>Geolocale Name</b></td>
                <td>Name of the particular geolocale (geolocaleName="California")</td>
            </tr>
            <tr>
                <td><b>Parent</b></td>
                <td>The name of the geolocale's parent (parent=United States)</td>
            </tr>
             <tr>
                <td><b>Georank</b></td>
                <td>Query according to georank (region, subregion, country, adm1 [state/province], adm2 [county]) (georank=adm1)</td>
            </tr>
        </table>
            <p><b>Examples:</b>  
            <p class="link">Query for California:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocales?geolocaleName=California&parent=United States<%= appendStr %>"><%= apiDomainApp %>/geolocales?geolocaleName=California&parent=United States</a>                  	
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocales?geolocaleId=392<%= appendStr %>"><%= apiDomainApp %>/geolocales?geolocaleId=392</a>
            </p>                  	

            <p class="link">Query for all Adm1 of a particular country:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocales?georank=adm1&parent=United States<%= appendStr %>"><%= apiDomainApp %>/geolocales?georank=adm1&parent=United States</a>
            </p>                  	

            <p class="link">Query for all countries in a given subregion:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocales?parent=Central America&georank=country<%= appendStr %>"><%= apiDomainApp %>/geolocales?parent=Central America&georank=country</a>
            </p>                  	
        	

<% if (true || AntwebProps.isDevMode()) { %>

<a name="geolocaleTaxa"></a><br><hr><br>

        <h2>Geolocale Taxa</h2>
            <br>
         	<b>Function:</b> Query for taxa (subfamily, genus, species, subspecies) found in given geolocations (region, subregion, country, adm1, adm2).
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Geolocale ID</b></td>
                <td>AntWeb unique identifier for a particular geolocale (geolocaleId= )</td>            
            </tr>
            <tr>
                <td><b>Geolocale Name</b></td>
                <td>Query on the antweb unique name for geolocale (geolocaleName="California")</td>
            </tr>
            <tr>
                <td><b>Geolocale Rank</b></td>
                <td>Query on the antweb unique geolocale rank (&georank=[region, subregion, country, adm1])</td>
            </tr>
            <tr>
                <td><b>Region</b></td>
                <td>Query on the region (&amp;region=[Africa, Americas, Asia, Europe, Oceania, Antarctica_region])</td>
            </tr>
            <tr>
                <td><b>Subregion</b></td>
                <td>Query on the subregion</td>
            </tr>            
            <tr>
                <td><b>Country</b></td>
                <td>Query on the country: the whole country name, in any case. An old name of a country that AntWeb knows (country=USA) gives the records of the current country (United States), and metaData.countryName in the answer names both.</td>
            </tr>
            <tr>
                <td><b>Adm1</b></td>
                <td>Query on the adm1</td>
            </tr>
            <tr>
                <td><b>Taxon Name</b></td>
                <td>AntWeb unique identifier for a particular taxon (&taxonName= )</td>
            </tr>
            <tr>
                <td><b>taxarank</b></td>
                <td>Query on the taxon rank (&taxarank=[subfamily, genus, species [will return species and subspecies], subspecies])</td>
            </tr>         
            <tr>
                <td><b>Subfamily</b></td>
                <td>Query on a particular subfamily</td>
            </tr>
            <tr>
                <td><b>Genus</b></td>
                <td>Query on a particular genus</td>
            </tr>
             <tr>
                <td><b>Species</b></td>
                <td>Query on a particular species</td>
            </tr>
             <tr>
                <td><b>Status</b></td>
                <td>Query on a particular taxon status (valid, morphotaxon, ...)</td>
            </tr>
            <tr>
                <td><b>All Names</b></td>
                <td>allNames=true also returns the names a list leaves out by default; see <a href="#v4-names">Lists of names</a></td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <p class="link">All valid species in the country of Comoros:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocaleTaxa?taxarank=species&country=Comoros&status=valid<%= appendStr %>"><%= apiDomainApp %>/geolocaleTaxa?taxarank=species&country=Comoros&status=valid</a>   
            </p>
            <p class="link">All countries that contain the species: Crematogaster modiglianii:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&genus=crematogaster&species=modiglianii&georank=country<%= appendStr %>"><%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&genus=crematogaster&species=modiglianii&georank=country</a>                  	
            </p>
            <p class="link">All countries that have species in the Myrmicinae subfamily:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&taxarank=subfamily&georank=country<%= appendStr %>"><%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&taxarank=subfamily&georank=country</a>   	
            </p>      
            <p class="link">All subregions that have species in the Myrmicinae subfamily:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&taxarank=subfamily&georank=subregion<%= appendStr %>"><%= apiDomainApp %>/geolocaleTaxa?subfamily=myrmicinae&taxarank=subfamily&georank=subregion </a>   	
            </p>              
                       
            </p>   

<% } %>


<% if (LoginMgr.isAdmin(accessLogin)) { %>
 
<a name="geolocaleSpeciesStats"></a><br><hr><br>

        <h2>Geolocale Species Stats</h2>
            <br>
         	<b>Function:</b> Query for the statistics of species (species and subspecies) found in given geolocations (country or adm1). Each subcaste count counts only specimens of its caste (for example queenAlateDealateCount counts queens, workerNormalCount workers, maleAlateCount males).
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Geolocale ID</b></td>
                <td>AntWeb unique identifier for a particular geolocale (geolocaleId= )</td>            
            </tr>
            <tr>
                <td><b>Geolocale Name</b></td>
                <td>Query on the antweb unique name for geolocale (geolocaleName="California")</td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <p class="link">Counts of all species in the species list of Comoros:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/geoSpeciesStats?geolocaleName=Comoros<%= appendStr %>"><%= apiDomainApp %>/geoSpeciesStats?geolocaleName=Comoros</a>   
            </p>                       
            </p>   

<% } %>


<a name="bioregions"></a><br><hr><br>

        <h2>Bioregions</h2>
            <br>
         	<b>Function:</b> Query for Bioregions.
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Bioregion Name</b></td>
                <td>Name of the particular bioregion (&bioregionName=[Afrotropical, Antarctica, Australasia, Indomalaya, Malagasy, Nearctic, Neotropical, Oceania, Palearctic])</td>
            </tr>
        </table>
            <p><b>Examples:</b>  
            <p class="link">Query for Nearctic:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/bioregions?bioregionName=Nearctic<%= appendStr %>"><%= apiDomainApp %>/bioregions?bioregionName=Nearctic</a>                  	
            </p>                  	          	
            <p class="link">Query for all bioregions:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/bioregions?<%= appendStr %>"><%= apiDomainApp %>/bioregions?</a>                  	
            </p>                  	          	


<a name="bioregionTaxa"></a><br><hr><br>

        <h2>Bioregion Taxa</h2>
            <br>
         	<b>Function:</b> Query for taxa (subfamily, genus, species, subspecies) found in given bioregion.
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Bioregion Name</b></td>
                <td>Query on the antweb unique name for bioregion</td>
            </tr>
            <tr>
                <td><b>Taxon Name</b></td>
                <td>AntWeb unique identifier for a particular taxon</td>
            </tr>
            <tr>
                <td><b>taxarank</b></td>
                <td>Query on the taxon rank (subfamily, genus, species [will return species and subspecies], subspecies)</td>
            </tr>         
            <tr>
                <td><b>Subfamily</b></td>
                <td>Query on a particular subfamily</td>
            </tr>
            <tr>
                <td><b>Genus</b></td>
                <td>Query on a particular genus</td>
            </tr>
             <tr>
                <td><b>Species</b></td>
                <td>Query on a particular species</td>
            </tr>
            <tr>
                <td><b>Status</b></td>
                <td>Query on a particular taxon status (valid, morphotaxon, ...); several separated by commas</td>
            </tr>
            <tr>
                <td><b>All Names</b></td>
                <td>allNames=true also returns the names a list leaves out by default; see <a href="#v4-names">Lists of names</a></td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <p class="link">All valid species (the first 100) in the Nearctic bioregion:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/bioregionTaxa?taxarank=species&bioregionName=nearctic&status=valid&limit=100<%= appendStr %>"><%= apiDomainApp %>/bioregionTaxa?taxarank=species&bioregionName=nearctic&status=valid&limit=100</a>   
            </p>                       
            <p class="link">All valid genera (the first 100) in the Nearctic bioregion:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/bioregionTaxa?taxarank=genus&bioregionName=nearctic&status=valid&limit=100<%= appendStr %>"><%= apiDomainApp %>/bioregionTaxa?taxarank=genus&bioregionName=nearctic&status=valid&limit=100</a>   
            </p>                       
            </p>   



<a name="measurements"></a><br><hr><br>

        <h2>Measurements</h2>
            <br>
         	<b>Function:</b> Query for trait measurements made on specimen images (the ant body-size dataset). One record per image, trait and data release, with the measured value, the scale, the keypoints, quality checks and review status, and the specimen's taxonomy, caste and locality from its AntWeb record (specimen is null when the specimen is no longer on AntWeb). Sorted by record, so pages follow on with offset.
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>release</b></td>
                <td>The data release (release=1.0)</td>
            </tr>
            <tr>
                <td><b>trait</b></td>
                <td>Trait code, or several separated by commas (trait=WL or trait=WL,HW)</td>
            </tr>
            <tr>
                <td><b>view</b></td>
                <td>The image view the measurement was made on, as written in the data release</td>
            </tr>
            <tr>
                <td><b>status</b></td>
                <td>Review status, or several separated by commas (status=reviewed)</td>
            </tr>
            <tr>
                <td><b>hasValue</b></td>
                <td>Only records with a value (hasValue=true) or without one (hasValue=false)</td>
            </tr>
            <tr>
                <td><b>specimenCode</b></td>
                <td>The measurements of one specimen (specimenCode=inb0003695883)</td>
            </tr>
            <tr>
                <td><b>subfamily, genus, species</b></td>
                <td>Taxon of the specimen (genus=pheidole)</td>
            </tr>
            <tr>
                <td><b>country, adm1, bioregion</b></td>
                <td>Place of the specimen. country is the whole country name, in any case (country=Madagascar)</td>
            </tr>
            <tr>
                <td><b>caste</b></td>
                <td>Caste of the specimen (caste=worker)</td>
            </tr>
            <tr>
                <td><b>taxonStatus</b></td>
                <td>Status of the specimen's name (taxonStatus=valid)</td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <p class="link">Reviewed WL measurements of Pheidole in release 1.0:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/measurements?genus=pheidole&trait=WL&release=1.0&status=reviewed<%= appendStr %>"><%= apiDomainApp %>/measurements?genus=pheidole&trait=WL&release=1.0&status=reviewed</a>
            </p>

<a name="unimagedGeolocaleTaxa"></a><br><hr><br>

        <h2>Unimaged Geolocale Taxa</h2>
            <br>
         	<b>Function:</b> Query for taxa (subfamily, genus, species, subspecies) found in given geolocale that are not imaged.
            <br><b>Unimaged</b> means no photo of the ant anywhere in AntWeb, from any place: no specimen filed under the name has an image other than a label photo. A name whose specimens have only label photos is unimaged, and so is a name whose only photos are of red-flagged specimens (since 2026-11-09). With byCaste=1, the same for each caste (worker, queen, male).
            <p><b>Parameters:</b>
        <table class="arguments">
            <tr>
                <td><b>Geolocale Name</b></td>
                <td>Query on the antweb unique name for geolocale</td>
            </tr>
            <tr>
                <td><b>taxarank</b></td>
                <td>Query on the taxon rank (subfamily, genus, species [will return species and subspecies], subspecies)</td>
            </tr>         
            <tr>
                <td><b>byCaste</b></td>
                <td>Show the castes that are not imaged. (&byCaste=1)</td>
            </tr>
            <tr>
                <td><b>Status</b></td>
                <td>Query on a particular taxon status (valid, morphotaxon, ...); several separated by commas</td>
            </tr>
            <tr>
                <td><b>All Names</b></td>
                <td>allNames=true also returns the names a list leaves out by default; see <a href="#v4-names">Lists of names</a></td>
            </tr>
        </table>
            <p><b>Examples:</b>
            <p class="link">Show all unimaged taxa (and which castes are unimaged) for species and subspecies in the California geolocale:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1<%= appendStr %>"><%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1</a>   
            </p>                       
            <p class="link">Show all unimaged taxa (and which castes are unimaged) for subspecies in the California geolocale:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1&taxarank=subspecies<%= appendStr %>"><%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1&taxarank=subspecies</a>   
            </p>                       
            <p class="link">Show all unimaged taxa (and which castes are unimaged) for morphotaxa in the California geolocale:
            <br>&nbsp;&nbsp;&nbsp;<a href="<%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1&status=morphotaxon<%= appendStr %>"><%= apiDomainApp %>/unimagedGeolocaleTaxa?geolocaleName=California&byCaste=1&status=morphotaxon</a>   
            </p>                       
            </p>    



<% if (true || AntwebProps.isDevMode()) { %>
<% } %>


    </div>        
<br><hr><br>

