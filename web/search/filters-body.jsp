<%-- Body of the All filters page (filters.do, SearchPageAction; wrapper search/filters.jsp), 2026-12-19: option B of
     the search design (claude/search-and-tools-design-brief.md). The smart box on top (search/smartBox.jsp) for one
     name, place or code; below it every filter at once, grouped by what it describes (Taxon, Place, Collecting,
     Specimen), and the view the result opens in. One GET to advancedSearch.do with the classic form's field names, so
     results, links and tool bar are the same. Empty fields are not sent. The classic form stays at advSearch.do.
     Tests: tests/unit/test_filters_page.py (every field is read by the search), tests/e2e/test_filters_page.py.
     2026-12-21 (reviewers): "Paste a list" (specimen codes, taxon names, as the classic form's boxes), "More filters",
     stored values suggested under Collector, Method, Habitat and Owned by, a year alone as a date, the place check.
     Helpers: search/searchForm.js (loaded by common/searchBar.jsp). Tests: tests/unit/test_search_form_lists.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%
    String domainApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
    Object bioregionSelect = request.getAttribute("bioregionGenInc");
    Object countrySelect = request.getAttribute("countryGenInc");
    Object adm1Select = request.getAttribute("adm1GenInc");
%>
<style>
#af_page{max-width:980px;padding:0 0 24px}
#af_page h1{font-size:22px;margin:4px 0 4px}
#af_page .af_intro{margin:0 0 12px;color:#555}
#af_form{margin:0}
#af_howto{margin:6px 0 0;padding:6px 10px;font-size:13px;color:#333;background:#f6f8fa;border-left:3px solid #9fb3c4}
#af_examples{display:flex;flex-wrap:wrap;gap:6px 8px;align-items:center;margin:4px 0 6px;font-size:13px}
#af_examples .af_example{padding:4px 10px;border:1px solid #9fb3c4;border-radius:14px;background:#f4f7fa;color:#1d4f80;font:inherit;font-size:13px;cursor:pointer}
#af_examples .af_example:hover{background:#e3ecf4}
.af_filled{box-shadow:0 0 0 3px #ffd75e !important;transition:box-shadow .3s}
#af_groups{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px;margin:14px 0}
#af_groups fieldset{border:1px solid #cfd6d9;border-radius:6px;padding:10px 14px 12px;margin:0;min-width:0}
#af_groups legend{font-weight:bold;padding:0 6px;font-size:14px}
.af_row{display:grid;grid-template-columns:150px minmax(0,1fr);gap:6px 10px;align-items:center;margin:5px 0}
.af_row label{font-size:13px;color:#333}
.af_row input[type=text],.af_row select{width:100%;max-width:320px;box-sizing:border-box;height:26px;font-size:13px}
.af_row input[type=text]{border:1px solid #8a9499;border-radius:3px;padding:0 6px;background:#fff;color:#222}
.af_row input[type=text]:focus{outline:2px solid #2a6db0;outline-offset:0;border-color:#2a6db0}
.af_row input::placeholder,.af_row textarea::placeholder{color:#8a9499}
.af_row textarea{width:100%;max-width:320px;box-sizing:border-box;font:inherit;font-size:13px;border:1px solid #8a9499;border-radius:3px;padding:4px 6px;resize:vertical}
#af_page .af_row select{color:#222 !important;background-color:#fff;border:1px solid #8a9499;border-radius:3px}
.af_pair{display:flex;gap:6px;min-width:0}
.af_pair select{flex:0 0 auto;width:auto;max-width:150px}
.af_pair input{flex:1 1 auto;min-width:0}
.af_check{display:flex;gap:6px;align-items:center;font-size:13px;margin:6px 0 0}
#af_views{display:flex;flex-wrap:wrap;gap:8px 14px;align-items:center;margin:8px 0 12px}
#af_views label{display:flex;gap:4px;align-items:center;font-size:13px}
#af_submit{height:32px;padding:0 18px;font-size:14px;font-weight:bold}
#af_clear{height:32px;padding:0 14px;margin-left:10px;font-size:14px;border:1px solid #9fb3c4;border-radius:4px;background:#fff;color:#1d4f80;cursor:pointer}
.af_quiet{font-size:12px;color:#666}
.af_quiet a{color:#3b5f8a}
#af_groups .af_wide{grid-column:1/-1}
#af_paste_grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:6px 28px}
#af_paste_grid label{display:block;font-size:13px;font-weight:bold;margin:0 0 3px}
#af_paste_grid textarea{display:block;width:100%;box-sizing:border-box;font:13px/1.35 Menlo,Consolas,"Courier New",monospace;color:#222;border:1px solid #8a9499;border-radius:3px;padding:4px 6px;resize:vertical}
.af_list_count{font-size:12px;color:#1d4f80;font-weight:bold;min-height:1em}
.af_hint{font-size:12px;color:#555}
.af_row .af_hint{grid-column:2}
.af_msg{grid-column:1/-1;font-size:13px;color:#8a1f11;margin:2px 0 0}
.af_msg button{font:inherit;font-size:13px;margin:2px 2px;padding:1px 8px;border:1px solid #9fb3c4;border-radius:12px;background:#f4f7fa;color:#1d4f80;cursor:pointer}
#af_more{border:1px solid #cfd6d9;border-radius:6px;padding:8px 14px}
#af_more summary{font-weight:bold;font-size:14px;cursor:pointer}
#af_more_grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 28px;margin-top:6px}
#af_caste{flex:1 1 auto;width:100%;max-width:320px}
.af_pair{position:relative}
.af_suggest{position:absolute;z-index:20;left:0;right:0;top:100%;background:#fff;border:1px solid #8a9499;border-radius:3px;box-shadow:0 4px 10px rgba(0,0,0,.2);max-height:300px;overflow:auto}
.af_suggest_item{display:flex;justify-content:space-between;gap:12px;padding:4px 8px;font-size:13px;cursor:pointer;color:#222}
.af_suggest_item:hover,.af_suggest_item[aria-selected=true]{background:#e3ecf4}
.af_suggest_count{color:#666;white-space:nowrap}
@media (max-width:700px){#af_groups,#af_paste_grid,#af_more_grid{grid-template-columns:minmax(0,1fr)}.af_row{grid-template-columns:minmax(0,1fr)}.af_row .af_hint{grid-column:1}}
</style>

<div id="af_page">
  <%-- The Feedback button at the right end of the heading row (a curator, 22 Dec 2026: the search page had none; it was
       only on the result views). Outside the search form: its dialog has a form of its own. --%>
  <div id="af_heading_row" style="display:flex; flex-wrap:wrap; align-items:baseline; gap:4px 16px;"><h1>Search AntWeb</h1><span id="af_feedback" style="margin-left:auto;"><%@ include file="/common/feedbackButton.jsp" %></span></div>
  <p class="af_intro">Type a name, place or specimen code, or fill in any filters below. Fields left empty are ignored.
     <span id="af_classic_note"><a href="<%= domainApp %>/advSearch.do" id="af_classic">Use the classic form</a>
     (statuses, list boxes for collection codes and more fields).</span></p>

  <% pageContext.setAttribute("smartBoxClass", "smart_box_filters_page"); %>
  <%@ include file="/search/smartBox.jsp" %>

  <%-- Example searches (Brian 2026-12-20: "examples quickly show how the data is to be entered"): a click fills in the
       form below and highlights the fields it used; the user then presses Search. --%>
  <div id="af_examples"><strong>Try an example:</strong>
    <button type="button" class="af_example" data-fill='{"places":"Comoros\nMayotte","output":"speciesList"}'>Species of Comoros and Mayotte</button>
    <button type="button" class="af_example" data-fill='{"genus":"Mystrium","country":"Madagascar","output":"viewImages"}'>Images of Mystrium in Madagascar</button>
    <button type="button" class="af_example" data-fill='{"genus":"Strumigenys","types":true,"output":"list"}'>Type specimens of Strumigenys</button>
    <%-- the type search finds a type under the name it was described with (Brian 2026-12-26, D-709) --%>
    <button type="button" class="af_example" id="af_example_synonym" data-fill='{"typeOf":"Iridomyrmex itoi","output":"list"}'>Type specimen of a junior synonym: Iridomyrmex itoi, now Ochetellus glaber</button>
    <button type="button" class="af_example" data-fill='{"collectedBy":"Fisher","dateCollectedSearchType":"greaterThanOrEqual","dateCollected":"2020-01-01","places":"Madagascar","output":"mapSpecimen"}'>Collected by Fisher in Madagascar since 2020, on a map</button>
    <button type="button" class="af_example" id="af_example_codes" data-fill='{"specimenCode":"CASENT0005966\nCASENT0101240\nCASENT0101670\nCASENT0104561\nCASENT0103190","output":"viewImages"}'>Images of five specimens by code</button>
    <button type="button" class="af_example" id="af_example_names" data-fill='{"name":"Mystrium rogeri\nMystrium mysticum\nMystrium camillae\nMystrium voeltzkowi","output":"compareImages"}'>Compare four Mystrium species</button>
  </div>

  <form id="af_form" method="GET" action="<%= domainApp %>/advancedSearch.do">
    <input type="hidden" name="searchMethod" value="advancedSearch">
    <input type="hidden" name="advanced" value="true">
    <input type="hidden" name="resultRank" value="specimen">
    <%-- Red-flagged specimens are left out (Brian Fisher, 23 Dec 2026, 09:54: "the new search page leaves out
         red-flagged specimens by default, in every view, count, suggestion number, map and download"): the classic
         form's own option and default. A result view says when some were left out and links to the same search with
         them shown (search/resultTop.jsp); the suggestion numbers are counted the same way (FieldValues.formSearch). --%>
    <input type="hidden" name="redFlagOption" value="<%= org.calacademy.antweb.search.FieldValues.FORM_RED_FLAG %>" data-default="<%= org.calacademy.antweb.search.FieldValues.FORM_RED_FLAG %>">

    <%-- How to enter (Brian 2026-12-20 04:49: "without guidance the user does not know what to do"): the rules of
         GenericSearch, as search/instruct.jsp says them for the classic form. --%>
    <p id="af_howto">Every text box takes several entries separated by commas, and finds specimens that match any of
      them (e.g. Method: <i>Malaise, sifted litter</i>). "contains" finds the entry anywhere in the field; "is exactly"
      only the whole field. Places also take one per line.</p>
    <div id="af_groups">
      <fieldset>
        <legend>Taxon</legend>
        <div class="af_row"><label for="af_subfamily">Subfamily</label>
          <span class="af_pair"><input type="hidden" name="subfamilySearchType" value="equals"><input type="text" id="af_subfamily" name="subfamily" placeholder="e.g. Myrmicinae"></span></div>
        <div class="af_row"><label for="af_genus">Genus</label>
          <span class="af_pair"><select name="genusSearchType" aria-label="Genus match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_genus" name="genus" placeholder="e.g. Strumigenys"></span></div>
        <div class="af_row"><label for="af_species">Species</label>
          <span class="af_pair"><select name="speciesSearchType" aria-label="Species match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_species" name="species" placeholder="e.g. rogeri"></span></div>
        <div class="af_row"><label for="af_type">Type status</label>
          <input type="text" id="af_type" name="type" placeholder="e.g. holotype"></div>
        <%-- Type of (protonym), 2026-12-21 (Brian Fisher): the type specimens of a name as first described, whatever
             name they carry today (TypeOf). Several names: separated by commas. --%>
        <div class="af_row"><label for="af_typeof">Type of (protonym)</label>
          <input type="text" id="af_typeof" name="typeOf" placeholder="e.g. Cataulacus regularis" aria-describedby="af_typeof_hint">
          <span class="af_hint" id="af_typeof_hint">The name as first described, or a later combination of it, without subgenus, var. or subsp.</span></div>
        <label class="af_check"><input type="checkbox" name="types" value="on"> Type specimens only</label>
        <%-- Type category, 2026-12-24 (Brian Fisher): the categories of a type status as written (TypeStatus),
             worked out from the text; the third is the species page's "Type status requires review"; the fourth, 2026-12-26 (D-704), is found here only. --%>
        <div class="af_row"><label for="af_typecategory">Type category</label>
          <select id="af_typecategory" name="typeCategory" aria-describedby="af_typecategory_hint">
            <option value="">Any</option>
            <option value="A">Name-bearing type (holotype, lectotype, neotype, syntype)</option>
            <option value="B">Other type material (paratype, paralectotype)</option>
            <option value="C">Type status requires review (historical or uncertain designation)</option>
            <option value="D">Historical type label &#8212; not type material</option>
          </select>
          <span class="af_hint" id="af_typecategory_hint">Counted as type specimen records: name-bearing types and other type material.</span></div>
      </fieldset>

      <fieldset>
        <legend>Place</legend>
        <div class="af_row"><label>Bioregion</label><span><%= bioregionSelect == null ? "" : bioregionSelect %></span></div>
        <div class="af_row"><label>Country or island</label><span><%= countrySelect == null ? "" : countrySelect %></span></div>
        <div class="af_row"><label>Adm1 (state, province)</label><span><%= adm1Select == null ? "" : adm1Select %></span></div>
        <div class="af_row"><label for="af_places">Places</label>
          <textarea id="af_places" name="places" rows="3" placeholder="one per line or separated by commas, e.g.&#10;Comoros&#10;Mayotte"></textarea>
          <div id="af_places_msg" class="af_msg" role="alert" hidden></div></div>
        <div class="af_row"><label for="af_loc">Locality code</label>
          <span class="af_pair"><select name="localityCodeSearchType" aria-label="Locality code match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_loc" name="localityCode"></span></div>
      </fieldset>

      <fieldset>
        <legend>Collecting</legend>
        <div class="af_row"><label for="af_coll">Collector</label>
          <span class="af_pair"><select name="collectedBySearchType" aria-label="Collector match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_coll" name="collectedBy" placeholder="e.g. Fisher, or Fisher, Rakotonirina"></span></div>
        <%-- Collection code (a curator, 22 Dec 2026: "under Collecting there is no place to add a collection code"; only
             the classic form had it): the classic form's parameters and match types. Several codes: commas or spaces. --%>
        <div class="af_row"><label for="af_ccode">Collection code</label>
          <span class="af_pair"><select name="collectionCodeSearchType" aria-label="Collection code match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_ccode" name="collectionCode" placeholder="e.g. BLF01234"></span></div>
        <div class="af_row"><label for="af_date">Date collected</label>
          <span class="af_pair"><select name="dateCollectedSearchType" aria-label="Date match"><option value="equals">on</option><option value="greaterThanOrEqual">on or after</option><option value="lessThanOrEqual">on or before</option></select><input type="text" id="af_date" name="dateCollected" placeholder="yyyy-mm-dd" inputmode="numeric"></span>
          <span class="af_hint" id="af_date_hint">(yyyy-mm-dd, or a year)</span>
          <div id="af_date_msg" class="af_msg" role="alert" hidden></div></div>
        <div class="af_row"><label for="af_elev">Elevation (m)</label>
          <span class="af_pair"><select name="elevationSearchType" aria-label="Elevation match"><option value="equals">is</option><option value="greaterThanOrEqual">at least</option><option value="lessThanOrEqual">at most</option></select><input type="text" id="af_elev" name="elevation" inputmode="numeric"></span>
          <div id="af_elev_msg" class="af_msg" role="alert" hidden></div></div>
        <div class="af_row"><label for="af_hab">Habitat</label>
          <span class="af_pair"><select name="habitatSearchType" aria-label="Habitat match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_hab" name="habitat" placeholder="e.g. rainforest, or rainforest, montane"></span></div>
        <div class="af_row"><label for="af_meth">Method</label>
          <span class="af_pair"><select name="methodSearchType" aria-label="Method match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_meth" name="method" placeholder="e.g. sifted litter, or Malaise, sifted litter"></span></div>
      </fieldset>

      <fieldset>
        <legend>Specimen</legend>
        <div class="af_row"><label for="af_caste">Caste</label>
          <span class="af_pair"><input type="hidden" name="casteSearchType" value="contains"><select id="af_caste" name="caste">
            <option value="">Any</option><option value="worker">worker</option><option value="queen">queen</option>
            <option value="male">male</option><option value="other">other</option></select></span></div>
        <div class="af_row"><label for="af_museum">Museum</label>
          <select id="af_museum" name="museumCode"><option value="">Any</option><%
            java.util.List<org.calacademy.antweb.Museum> museumList = org.calacademy.antweb.util.MuseumMgr.getMuseums();
            if (museumList != null) for (org.calacademy.antweb.Museum museum : museumList) { %>
            <option value="<%= org.calacademy.antweb.util.Html.escAttr(museum.getCode()) %>"><%= org.calacademy.antweb.util.Html.esc(museum.getCode()) %></option><% } %>
          </select></div>
        <div class="af_row"><label for="af_owner">Owned by</label>
          <span class="af_pair"><select name="ownedBySearchType" aria-label="Owned by match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_owner" name="ownedBy" placeholder="e.g. CAS"></span></div>
        <div class="af_row"><label for="af_group">Upload group</label>
          <select id="af_group" name="groupName"><option value="">Any</option><%
            java.util.List<org.calacademy.antweb.Group> groupList = org.calacademy.antweb.util.GroupMgr.getUploadGroups();
            if (groupList != null) for (org.calacademy.antweb.Group group : groupList) { %>
            <option value="<%= org.calacademy.antweb.util.Html.escAttr(group.getName()) %>"><%= org.calacademy.antweb.util.Html.esc(group.getName()) %></option><% } %>
          </select></div>
        <label class="af_check"><input type="checkbox" name="imagesOnly" value="on"> With images only</label>
      </fieldset>

      <%-- Pasted lists (reviewers 2026-12-21): the classic form's Specimen code and Taxonomic name boxes, with the same
           parameters (specimenCode, name; GenericSearch.searchEntries reads the lists), so results keep the pasted
           order and View images reports the codes. A list is matched exactly, as on the classic form. --%>
      <fieldset class="af_wide" id="af_paste">
        <legend>Paste a list</legend>
        <div id="af_paste_grid">
          <div>
            <label for="af_codes">Specimen codes</label>
            <input type="hidden" name="specimenCodeSearchType" value="equals">
            <textarea id="af_codes" name="specimenCode" rows="5" placeholder="CASENT0101670&#10;CASENT0104561"></textarea>
            <div class="af_hint">One per line, or separated by commas, spaces or tabs (as pasted from a spreadsheet).</div>
            <div class="af_list_count" id="af_codes_count" data-for="af_codes" data-unit="codes" aria-live="polite"></div>
          </div>
          <div>
            <label for="af_names">Taxon names</label>
            <input type="hidden" name="searchType" value="equals">
            <textarea id="af_names" name="name" rows="5" placeholder="Mystrium rogeri&#10;Mystrium mysticum"></textarea>
            <div class="af_hint">One per line or separated by commas: genus and species (a tab between them is fine; an author and year are ignored).</div>
            <div class="af_list_count" id="af_names_count" data-for="af_names" data-unit="names" aria-live="polite"></div>
          </div>
        </div>
      </fieldset>

      <%-- More filters (reviewers 2026-12-21): fields of the classic form the page lacked, with its parameter names
           and comparisons. Closed at first; opens by itself when one of its fields is filled. Statuses and Red Flag
           stay on the classic form. --%>
      <details class="af_wide" id="af_more">
        <summary>More filters</summary>
        <div id="af_more_grid">
          <div>
            <%-- Family (Brian Fisher, 23 Dec 2026): the page sent family=formicidae in a hidden field, so it found ants
                 only and never said so. Filled in "Formicidae (ants)"; another family can be typed, and empty searches
                 every family (sent as "family=", so the result says "Any family"). The value sent for the default
                 stays formicidae (searchForm.js familyValue; search.OtherFamilies.family reads the same). --%>
            <div class="af_row"><label for="af_family">Family</label>
              <span class="af_pair"><input type="hidden" name="familySearchType" value="equals"><input type="text" id="af_family" name="family" value="<%= org.calacademy.antweb.search.OtherFamilies.ANTS_SHOWN %>" data-default="<%= org.calacademy.antweb.search.OtherFamilies.ANTS_SHOWN %>" placeholder="every family"></span>
              <span class="af_hint" id="af_family_hint">Ants unless you change it, e.g. Apidae. Empty: every family.</span></div>
            <div class="af_row"><label for="af_locname">Locality name</label>
              <span class="af_pair"><select name="localityNameSearchType" aria-label="Locality name match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_locname" name="localityName"></span></div>
            <div class="af_row"><label for="af_adm2">Adm2 (county, district)</label>
              <span class="af_pair"><select name="adm2SearchType" aria-label="Adm2 match"><option value="equals">is exactly</option><option value="contains">contains</option></select><input type="text" id="af_adm2" name="adm2" placeholder="e.g. Marin"></span></div>
            <div class="af_row"><label for="af_micro">Microhabitat</label>
              <span class="af_pair"><select name="microhabitatSearchType" aria-label="Microhabitat match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_micro" name="microhabitat"></span></div>
            <div class="af_row"><label for="af_stage">Life stage</label>
              <span class="af_pair"><input type="hidden" name="lifeStageSearchType" value="contains"><input type="text" id="af_stage" name="lifeStage" placeholder="contains, e.g. larva"></span></div>
            <div class="af_row"><label for="af_medium">Medium</label>
              <span class="af_pair"><select name="mediumSearchType" aria-label="Medium match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_medium" name="medium" placeholder="e.g. pin"></span></div>
          </div>
          <div>
            <div class="af_row"><label for="af_located">Located at</label>
              <span class="af_pair"><select name="locatedAtSearchType" aria-label="Located at match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_located" name="locatedAt" placeholder="e.g. CASC"></span></div>
            <div class="af_row"><label for="af_notes">Specimen notes</label>
              <span class="af_pair"><input type="hidden" name="specimenNotesSearchType" value="contains"><input type="text" id="af_notes" name="specimenNotes" placeholder="contains"></span></div>
            <div class="af_row"><label for="af_dna">DNA notes</label>
              <span class="af_pair"><input type="hidden" name="dnaExtractionNotesSearchType" value="contains"><input type="text" id="af_dna" name="dnaExtractionNotes" placeholder="contains"></span></div>
            <div class="af_row"><label for="af_created">Date uploaded</label>
              <span class="af_pair"><select name="createdSearchType" aria-label="Date uploaded match"><option value="equals">on</option><option value="greaterThanOrEqual">on or after</option><option value="lessThanOrEqual">on or before</option></select><input type="text" id="af_created" name="created" placeholder="yyyy-mm-dd" inputmode="numeric"></span>
              <span class="af_hint">(yyyy-mm-dd, or a year)</span>
              <div id="af_created_msg" class="af_msg" role="alert" hidden></div></div>
          </div>
        </div>
      </details>
    </div>

<%-- Edit search of a view opened from a list of names (D-747): the form finds specimens, so the list is left; said here (D-SYS-1) --%><%
    String afList = org.calacademy.antweb.search.Inventory.listName(request.getParameter(org.calacademy.antweb.search.Inventory.PARAM));
    if (afList != null) { %>    <p id="af_list_note" class="af_quiet">You came from the list of names of <%= org.calacademy.antweb.util.Html.esc(afList) %>. A search from this form is a specimen search, not that list: it finds specimens that match, and a taxon of the list without a matching specimen is left out.</p>
<%  } %>    <p id="af_kept_note" class="af_quiet" hidden></p>
    <div id="af_views" role="radiogroup" aria-label="Open the result as">
      <strong>Open the result as</strong>
      <label><input type="radio" name="output" value="list" checked> Specimens</label>
      <label><input type="radio" name="output" value="speciesList"> Species list</label>
      <label><input type="radio" name="output" value="genusList"> Genus list</label>
      <label><input type="radio" name="output" value="viewImages"> View images</label>
      <label><input type="radio" name="output" value="mapSpecimen"> Map</label>
      <label><input type="radio" name="output" value="compareImages"> Compare images</label>
      <span class="af_quiet">(you can switch after the search)</span>
    </div>
    <button type="submit" id="af_submit">Search</button>
    <%-- 2026-12-21 (reviewers): a visible way to empty the form, also of what an example or Edit search filled in --%>
    <button type="button" id="af_clear" title="Empty every field of this form">Clear form</button>
  </form>
</div>

<script>
// The place lists come ready-made from the action (bioregionGenInc and the others) without an id: name each list by its
// row's label so a screen reader says what it is for (reviewer 2026-12-19).
(function () {
    var rows = document.querySelectorAll("#af_form .af_row");
    for (var i = 0; i < rows.length; i++) {
        var label = rows[i].querySelector("label"), sel = rows[i].querySelector("select");
        if (label && sel && !label.htmlFor && !sel.getAttribute("aria-label")) sel.setAttribute("aria-label", label.textContent.trim());
    }
})();
// Clear form (2026-12-21): every field empty, also those filled from the address (Edit search), by an example or kept
// without a field of their own; the match lists and the view go back to their first choice.
function afClear(form) {
    form.reset();
    [].forEach.call(form.querySelectorAll("input[type=text], textarea"), function (el) { el.value = ""; });
    [].forEach.call(form.querySelectorAll("input[type=checkbox]"), function (el) { el.checked = false; });
    [].forEach.call(form.querySelectorAll("select"), function (el) { el.selectedIndex = 0; el.dispatchEvent(new Event("change")); });
    [].forEach.call(form.querySelectorAll("input.af_kept"), function (h) { h.parentNode.removeChild(h); });
    [].forEach.call(form.querySelectorAll(".af_filled"), function (el) { el.classList.remove("af_filled"); });
    [].forEach.call(form.querySelectorAll(".af_msg, #af_kept_note, #af_list_note"), function (el) { el.hidden = true; });
    // a field with a default of its own (Family: "Formicidae (ants)") goes back to it
    [].forEach.call(form.querySelectorAll("input[data-default]"), function (el) { el.value = el.getAttribute("data-default"); });
    var list = form.querySelector("input[name='output'][value='list']");
    if (list) list.checked = true;
    form.dispatchEvent(new Event("input"));
}
(function () {
    var form = document.getElementById("af_form"), clear = document.getElementById("af_clear");
    if (clear) clear.addEventListener("click", function () {
        afClear(form);
        var first = form.querySelector("input[type=text]");
        if (first) first.focus();
    });
})();
// Example searches: clear the form, fill in the example's fields, mark them, and show the first of them (2026-12-21:
// the page moved to the Search button, away from the fields filled); the Search button has the focus.
(function () {
    var form = document.getElementById("af_form");
    var buttons = document.querySelectorAll("#af_examples .af_example");
    for (var b = 0; b < buttons.length; b++) buttons[b].addEventListener("click", function () {
        var fill = JSON.parse(this.getAttribute("data-fill"));
        form.reset();
        var marked = form.querySelectorAll(".af_filled");
        for (var m = 0; m < marked.length; m++) marked[m].classList.remove("af_filled");
        var firstFilled = null;
        Object.keys(fill).forEach(function (name) {
            if (name === "output") {
                var r = form.querySelector("input[name='output'][value='" + fill.output + "']");
                if (r) r.checked = true;
                return;
            }
            var el = form.querySelector("[name='" + name + "']");
            if (!el) return;
            if (el.type === "checkbox") el.checked = !!fill[name]; else el.value = fill[name];
            (el.type === "checkbox" ? el.parentNode : el).classList.add("af_filled");
            // the first in the order of the page, not of the example
            if (!firstFilled || (el.compareDocumentPosition(firstFilled) & Node.DOCUMENT_POSITION_FOLLOWING)) firstFilled = el;
        });
        var go = document.getElementById("af_submit");
        go.focus({preventScroll: true});
        if (firstFilled) {
            var more = document.getElementById("af_more");
            if (more && more.contains(firstFilled)) more.open = true;
            firstFilled.scrollIntoView({block: "center", behavior: "smooth"});
        }
    });
})();
// Edit search (2026-12-21, Brian Fisher): a result view links here with its own parameters (search/searchSummary.jsp);
// the form opens filled in from the address: text boxes, the match lists, the places box, the tick boxes and the view
// to open, and also the pasted lists (specimen codes, taxon names with their match type) and the More filters fields,
// which are found by their name like every other field (More filters opens by itself when one is filled, see the end
// of this script). A criterion this page has no field for (statuses) is kept
// and named in a note, with a button to drop it. Runs before the adm1 list is narrowed to the country (below).
function afPrefill(form, search, noteBox) {
    var skip = {searchMethod: 1, advanced: 1, output: 1, resultRank: 1, sortBy: 1, sortOrder: 1, page: 1, sorted: 1, t: 1, x: 1, y: 1,
                isIgnoreInsufficientCriteria: 1, collGroupOpen: 1, specGroupOpen: 1, geoGroupOpen: 1, typeGroupOpen: 1,
                // how a view shows things and the marks of a ticked view are never criteria (22 Dec 2026: "This search
                // also has: one = 1" forced the next search to one per species)
                one: 1, imagesFrom: 1, fourth: 1, imgView: 1, fgNames: 1, fgImaged: 1, fgCaste: 1, ticked: 1, allName: 1, allSearchType: 1, ciBack: 1, imagesPage: 1, namesView: 1, viewCaste: 1, inventory: 1};
    var params = new URLSearchParams(search), values = {}, filled = 0, kept = [];
    params.forEach(function (v, k) { if (v !== "" && !(k in values)) values[k] = v; });
    // a criterion without a field goes along hidden, and the note says it in these words (null: it is not named)
    function keep(name, v, words) {
        var hidden = document.createElement("input");
        hidden.type = "hidden"; hidden.name = name; hidden.value = v; hidden.className = "af_kept";
        form.appendChild(hidden);
        if (words !== null) kept.push([name, words]);
    }
    function baseOf(name) { return name === "searchType" ? "name" : name.replace(/SearchType$/, ""); }
    // a list of codes from the classic form's boxes or a link (one a line) in a one-line field: a text field drops the
    // line breaks (two codes became one), so they become commas, which the search reads as the same list
    var oneLineLists = {collectionCode: 1, localityCode: 1};
    Object.keys(values).forEach(function (name) {
        var v = values[name];
        // "none" is a criterion here (the link "specimens without coordinates" of a map, D-719), not an empty value
        if (name === "coordinates" && v === "none") { keep(name, v, "only specimens without coordinates"); return; }
        // the species itself (the type links of a species page, AdvancedSearch.buildWhere)
        if (name === "subspecies" && v === "none") { keep(name, v, "the species itself, without its subspecies"); return; }
        if (skip[name] || v === "off" || v === "none" || (name === "statusSet" && v === "all") || (name === "uploadId" && v === "0")) return;
        var isType = name === "searchType" || /SearchType$/.test(name);
        if (isType && !values[baseOf(name)]) return;   // a match type without its value says nothing
        var el = form.querySelector("[name='" + name.replace(/'/g, "") + "']");
        // the Family box: the default in its own words ("Formicidae (ants)"), and it is no filter the person filled in
        if (el && name === "family") {
            // (an address carries formicidae for the default; search/searchForm.js is not loaded yet here)
            var isDefault = /^formicidae$/i.test(v.trim());
            el.value = isDefault ? el.getAttribute("data-default") : v;
            if (!isDefault) filled++;
            return;
        }
        if (name === "familySearchType" && v === "equals") return;
        // Red-flagged specimens (23 Dec 2026): a search edited here starts from the page's default again (left out;
        // its result offers "show them" once more). "Only red-flagged" (the classic form's choice) is kept and named
        // in the note, as a criterion this page has no field for; Remove puts the default back.
        if (el && name === "redFlagOption") {
            if (v === "only") { el.value = v; kept.push(["red flag", "only red-flagged specimens"]); }
            return;
        }
        if (el && el.type === "text" && oneLineLists[name]) v = v.trim().split(/\s*[\r\n]+\s*/).join(", ");
        if (el && el.type === "checkbox") { el.checked = v === "on"; if (el.checked) filled++; return; }
        if (el && el.tagName === "SELECT") {
            el.value = v;
            if (el.value !== v) { el.add(new Option(v, v)); el.value = v; }   // a choice this list does not offer is kept
            if (!isType) filled++;
            return;
        }
        if (el) { el.value = v; if (el.type !== "hidden") filled++; return; }
        keep(name, v, isType ? null : v);
    });
    // a list by species or by genus reopens as that list (a list by subfamily has no choice here: Specimens)
    var rankViews = {species: "speciesList", genus: "genusList"};
    var view = values.output === "list" || !values.output ? (rankViews[values.resultRank] || "list")
             : values.output === "mapLocality" ? "mapSpecimen" : values.output;
    var radio = form.querySelector("input[name='output'][value='" + String(view).replace(/'/g, "") + "']");
    if (radio && (values.output || values.resultRank)) radio.checked = true;
    if (noteBox && kept.length) {
        noteBox.textContent = "This search also has: ";
        kept.forEach(function (kv, i) {
            var short = kv[1].replace(/\s+/g, " ");
            noteBox.appendChild(document.createTextNode((i ? "; " : "") + kv[0] + " = " + (short.length > 80 ? short.slice(0, 80) + "\u2026" : short)));
        });
        var drop = document.createElement("button");
        drop.type = "button"; drop.id = "af_drop_kept"; drop.textContent = "Remove";
        drop.addEventListener("click", function () {
            [].forEach.call(form.querySelectorAll("input.af_kept"), function (h) { h.parentNode.removeChild(h); });
            var redFlag = form.querySelector("input[name='redFlagOption']");
            if (redFlag) redFlag.value = redFlag.getAttribute("data-default");
            noteBox.hidden = true;
        });
        noteBox.appendChild(document.createTextNode(". They stay part of the search. "));
        noteBox.appendChild(drop);
        noteBox.hidden = false;
    }
    return filled + kept.length;
}
(function () {
    if (location.search.length < 2) return;
    afPrefill(document.getElementById("af_form"), location.search, document.getElementById("af_kept_note"));
    var form = document.getElementById("af_form");
    // a search without a family, or with its Family box cleared ("family="), searched every family: the box is empty
    var params = new URLSearchParams(location.search), family = form.querySelector("[name='family']");
    if (family && params.get("searchMethod") && !(params.get("family") || "").trim()) family.value = "";
})();
// Adm1 lists only the chosen country's (Brian 2026-12-20): the valid adm1s of each country, from GeolocaleMgr.
<%
    // 2026-12-21 (reviewers): the list held names with spaces around them, names whose letters were lost and adm1s
    // without specimens among the others. Adm1Options leaves the broken names out, sorts without regard to accents
    // and puts the adm1s without specimens after the others ({"Country":{"have":[...],"none":[...]}}).
    org.calacademy.antweb.search.Adm1Options adm1Options = new org.calacademy.antweb.search.Adm1Options();
    for (org.calacademy.antweb.geolocale.Geolocale a1 : org.calacademy.antweb.util.GeolocaleMgr.getValidAdm1s()) {
        if (a1.getParent() == null || a1.getName() == null) continue;
        adm1Options.add(a1.getParent(), a1.getName(), a1.getSpecimenCount());
    }
    String adm1Json = adm1Options.toJson();   // Gson escapes < and > (safe in a script)
%>
(function () {
    var adm1ByCountry = <%= adm1Json %>;
    var country = document.querySelector("#af_form select[name='country']");
    var adm1 = document.querySelector("#af_form select[name='adm1']");
    if (!country || !adm1) return;
    // With no country chosen: every country's adm1s as one list, built from the same cleaned names.
    var all = (function () {
        var have = {}, none = {};
        Object.keys(adm1ByCountry).forEach(function (c) {
            adm1ByCountry[c].have.forEach(function (n) { have[n] = 1; });
            adm1ByCountry[c].none.forEach(function (n) { none[n] = 1; });
        });
        function sorted(o) { return Object.keys(o).sort(function (a, b) { return a.localeCompare(b, "en", {sensitivity: "base"}); }); }
        return {have: sorted(have), none: sorted(none).filter(function (n) { return !have[n]; })};
    })();
    function fill(first, lists) {
        adm1.innerHTML = "";
        adm1.add(new Option(first, ""));
        (lists.have.length ? lists.have : lists.none).forEach(function (n) { adm1.add(new Option(n, n)); });
        if (lists.have.length && lists.none.length) {
            var group = document.createElement("optgroup");
            group.label = "No specimens yet";
            lists.none.forEach(function (n) { group.appendChild(new Option(n, n)); });
            adm1.appendChild(group);
        }
    }
    function refill(first) {
        var list = adm1ByCountry[country.value], keep = adm1.value;
        if (country.value && list) fill("Any in " + country.value, list); else fill("Any", all);
        adm1.value = keep;
        if (adm1.value !== keep) {
            // an adm1 the page was opened with stays chosen even when the cleaned list lacks it
            if (first === true && keep) { adm1.add(new Option(keep, keep)); adm1.value = keep; } else adm1.value = "";
        }
    }
    country.addEventListener("change", refill);
    refill(true);
})();
// Send only the filters that were filled in, so the result address stays short and shareable: a field's match
// select or hidden match type goes only with its value.
(function () {
    var form = document.getElementById("af_form");
    var paired = {subfamily: 1, genus: 1, species: 1, localityCode: 1, collectedBy: 1, collectionCode: 1, dateCollected: 1,
                  elevation: 1, habitat: 1, method: 1, caste: 1, ownedBy: 1,
                  specimenCode: 1, localityName: 1, adm2: 1, microhabitat: 1, lifeStage: 1, medium: 1, locatedAt: 1,
                  specimenNotes: 1, dnaExtractionNotes: 1, created: 1, family: 1};
    // "Species list": the same search, grouped by species (resultRank=species, output=list).
    function speciesChoice() {
        var picked = form.querySelector("input[name='output']:checked");
        var rank = form.querySelector("input[name='resultRank']");
        // "Genus list" (2026-12-21): the same, grouped by genus (resultRank=genus), as the classic form's "Group by".
        var ranks = {speciesList: "species", genusList: "genus"};
        if (picked && ranks[picked.value]) { var choice = picked.value; picked.value = "list"; rank.value = ranks[choice];
            setTimeout(function () { picked.value = choice; rank.value = "specimen"; }, 0); }
    }
    // Several places typed on one line with spaces ("Comoros Mayotte", Brian 2026-12-20): when the whole line is not a
    // place and every word is one (suggest.do lists it exactly), the words become separate places.
    var placesBox = document.getElementById("af_places"), placesChecked = false;
    function exactPlace(word) {
        return fetch("<%= domainApp %>/suggest.do?q=" + encodeURIComponent(word)).then(function (r) { return r.json(); })
            .then(function (d) {
                var w = word.toLowerCase();
                return (d.groups || []).some(function (g) {
                    // a bioregion is listed with the places (bioregion.do, 2026-12-21) and is no entry of the Places box
                    return g.kind === "place" && g.items.some(function (i) { return String(i.url || "").indexOf("bioregion.do") !== 0 && (i.name || i.label.split(",")[0]).trim().toLowerCase() === w; });
                });
            }).catch(function () { return false; });
    }
    function splitPlaces() {
        var lines = placesBox.value.split(/[\r\n,;]+/).map(function (l) { return l.trim(); }).filter(Boolean);
        var work = lines.map(function (line) {
            if (line.indexOf(" ") < 0) return Promise.resolve([line]);
            return exactPlace(line).then(function (whole) {
                if (whole) return [line];
                var words = line.split(/\s+/);
                return Promise.all(words.map(exactPlace)).then(function (ok) {
                    return ok.every(Boolean) ? words : [line];
                });
            });
        });
        return Promise.all(work).then(function (parts) {
            placesBox.value = [].concat.apply([], parts).join("\n");
        });
    }
    // The place check (reviewers 2026-12-21): "Comoros, Madagasgar" searched Comoros only and said nothing, and
    // "Georgia" searched the country and the state of the United States together. suggest.do?type=place (PlaceCheck)
    // says for each entry whether AntWeb knows it; an unknown entry or a name of two kinds of place stops the search
    // with a line under the box, where the user corrects it, chooses, or searches anyway (counties are not checked).
    var placesMsg = document.getElementById("af_places_msg"), placesAccepted = {};
    function replacePlace(entry, by) {
        placesBox.value = placesBox.value.split(/[\r\n,;]+/).map(function (l) { return l.trim(); }).filter(Boolean)
            .map(function (l) { return l === entry ? by : l; }).join("\n");
        placesBox.dispatchEvent(new Event("input"));
    }
    function placeButton(text, id, act) {
        var b = document.createElement("button");
        b.type = "button";
        b.textContent = text;
        if (id) b.id = id;
        b.addEventListener("click", function () { act(); placesMsg.hidden = true; placesMsg.innerHTML = ""; });
        return b;
    }
    function showPlaceProblems(problems) {
        placesMsg.innerHTML = "";
        problems.forEach(function (r, k) {
            var line = document.createElement("div");
            line.className = "af_place_problem";
            if (r.status === "region") {
                // a region, subregion or bioregion (2026-12-21: "africa" said "No place called africa"): the search has
                // a criterion of its own for it; the button moves the entry there (kept with the search, see af_kept_note)
                line.appendChild(document.createTextNode(r.entry + " is a " + r.kind + ", not a country or adm1. "));
                line.appendChild(placeButton("Search the " + r.kind + " " + r.name, "af_place_region_" + k, function () {
                    placesBox.value = placesBox.value.split(/[\r\n,;]+/).map(function (l) { return l.trim(); }).filter(Boolean)
                        .filter(function (l) { return l !== r.entry; }).join("\n");
                    placesBox.dispatchEvent(new Event("input"));
                    afPrefill(form, "?" + r.kind + "=" + encodeURIComponent(r.name), document.getElementById("af_kept_note"));
                }));
            } else if (r.status === "none") {
                line.appendChild(document.createTextNode("No place called " + r.entry + "." + (r.nearest ? " Did you mean " : " ")));
                if (r.nearest) {
                    line.appendChild(placeButton(r.nearest, "af_place_fix_" + k, function () { replacePlace(r.entry, r.nearest); }));
                    line.appendChild(document.createTextNode("? "));
                }
            } else {
                line.appendChild(document.createTextNode(r.entry + ": "));
                r.choices.forEach(function (c, i) {
                    if (i) line.appendChild(document.createTextNode(i === r.choices.length - 1 ? ", or " : ", "));
                    line.appendChild(placeButton(c.label, "af_place_choice_" + k + "_" + i, function () { replacePlace(r.entry, c.entry); }));
                });
                line.appendChild(document.createTextNode("? "));
            }
            placesMsg.appendChild(line);
        });
        var anyway = document.createElement("div");
        anyway.appendChild(placeButton("Search anyway", "af_places_anyway", function () {
            problems.forEach(function (r) { placesAccepted[r.entry.toLowerCase()] = 1; });
            setTimeout(function () { form.requestSubmit ? form.requestSubmit(document.getElementById("af_submit")) : form.submit(); }, 0);
        }));
        anyway.appendChild(document.createTextNode(" (counties and other adm2 names are not checked; a name that is both a country and a state finds both)"));
        placesMsg.appendChild(anyway);
        placesMsg.hidden = false;
        placesMsg.scrollIntoView({block: "center", behavior: "smooth"});
    }
    function checkPlaces() {
        var entries = placesBox.value.split(/[\r\n,;]+/).map(function (l) { return l.trim(); }).filter(Boolean).slice(0, 200);
        var chunks = [];
        for (var i = 0; i < entries.length; i += 40) chunks.push(entries.slice(i, i + 40));
        return Promise.all(chunks.map(function (chunk) {
            return fetch("<%= domainApp %>/suggest.do?type=place&q=" + encodeURIComponent(chunk.join("\n")))
                .then(function (r) { return r.ok ? r.json() : {results: []}; })
                .then(function (d) { return d.results || []; })
                .catch(function () { return []; });   // the check is advice: when it cannot be made, the search goes on
        })).then(function (lists) {
            return [].concat.apply([], lists).filter(function (r) {
                return r.status !== "ok" && !placesAccepted[String(r.entry).toLowerCase()];
            });
        });
    }
    placesBox.addEventListener("input", function () { placesMsg.hidden = true; });
    // A year alone in a date field (reviewers 2026-12-21: "2007" was accepted and matched nothing): expanded for
    // "on or after" and "on or before". Date collected "on 2007" is sent as typed: the search reads it as the whole
    // year (SearchHints.yearCondition, GenericSearch.getDateSearchString). Date uploaded is compared as one date, so
    // there "on" with a year alone stops the search and the field says what to give.
    function checkDates() {
        var ok = true;
        [["dateCollected", "af_date_msg", true], ["created", "af_created_msg", false]].forEach(function (d) {
            var field = form.querySelector("[name='" + d[0] + "']"), type = form.querySelector("[name='" + d[0] + "SearchType']");
            var msg = document.getElementById(d[1]);
            var r = window.AntwebSearchForm ? window.AntwebSearchForm.expandYear(type.value, field.value, d[2]) : {value: field.value};
            // a date that cannot be (2020-02-31) or is not written year-month-day says why (2026-12-21)
            var bad = window.AntwebSearchForm ? window.AntwebSearchForm.dateError(field.value) : null;
            if (bad) r = {value: field.value, error: bad};
            msg.hidden = !r.error;
            msg.textContent = r.error || "";
            if (r.error) { if (ok) { var more = document.getElementById("af_more"); if (more.contains(field)) more.open = true; field.focus(); } ok = false; }
            else if (field.value.trim()) field.value = r.value;
        });
        // the elevation is a number of metres (2026-12-21: "high" was sent and found nothing without a reason)
        var elev = document.getElementById("af_elev"), elevMsg = document.getElementById("af_elev_msg");
        var elevBad = window.AntwebSearchForm ? window.AntwebSearchForm.elevationError(elev.value) : null;
        elevMsg.hidden = !elevBad;
        elevMsg.textContent = elevBad || "";
        if (elevBad) { if (ok) elev.focus(); ok = false; }
        return ok;
    }
    // Enter in a pick list (Country, Adm1, Museum, Caste ...) does not send the form (reviewers 2026-12-21); Enter in
    // a text box still does.
    form.addEventListener("keydown", function (e) {
        if (e.key === "Enter" && e.target && e.target.tagName === "SELECT") e.preventDefault();
    });
    form.addEventListener("submit", function (e) {
        if (!checkDates()) { e.preventDefault(); return; }
        if (!placesChecked && placesBox.value.trim()) {
            e.preventDefault();
            // Wait a tick: when no place needs a lookup the check ends inside this submit event, and Chrome ignores
            // requestSubmit until the event is over (the first click did nothing, eye check 2026-12-20).
            splitPlaces().then(checkPlaces).then(function (problems) {
                if (problems.length) { showPlaceProblems(problems); return; }
                placesChecked = true;
                setTimeout(function () { form.requestSubmit ? form.requestSubmit(document.getElementById("af_submit")) : form.submit(); }, 0); });
            return;
        }
        placesChecked = false;
        speciesChoice();
        // the Family box is sent as the search reads it ("Formicidae (ants)" is formicidae); empty, it is sent
        // empty ("family="): every family, and the result says "Any family"
        var familyBox = form.querySelector("[name='family']"), familyTyped = familyBox ? familyBox.value : "";
        if (familyBox && window.AntwebSearchForm) {
            familyBox.value = window.AntwebSearchForm.familyValue(familyTyped);
            setTimeout(function () { familyBox.value = familyTyped; }, 0);
        }
        var els = form.querySelectorAll("input, select, textarea");
        for (var i = 0; i < els.length; i++) {
            var el = els[i], n = el.name;
            if (!n) continue;
            var base = n.replace(/SearchType$/, "");
            if (n === "searchType") {   // the match type of the Taxon names box (name)
                if (!form.querySelector("[name='name']").value.trim()) el.disabled = true;
            } else if (n !== base && paired[base]) {
                var v = form.querySelector("[name='" + base + "']");
                if (!v || !v.value.trim()) el.disabled = true;
            } else if (el.type !== "hidden" && el.type !== "radio" && el.type !== "checkbox" && !el.value.trim() && n !== "family") {
                el.disabled = true;
            }
        }
        setTimeout(function () { for (var i = 0; i < els.length; i++) els[i].disabled = false; }, 0);
    });
})();
// 2026-12-21 (reviewers): the count under each list box ("5 codes", as the classic form shows), More filters open
// when one of its fields is filled, and the stored values under Collector, Method, Habitat and Owned by.
// search/searchForm.js is loaded with defer (common/searchBar.jsp), so this waits for the page.
document.addEventListener("DOMContentLoaded", function () {
    var form = document.getElementById("af_form"), F = window.AntwebSearchForm;
    if (!form || !F) return;
    var counts = form.querySelectorAll(".af_list_count");
    function showCounts() {
        for (var i = 0; i < counts.length; i++) {
            var unit = counts[i].getAttribute("data-unit");
            var k = F.listCount(document.getElementById(counts[i].getAttribute("data-for")).value, unit);
            counts[i].textContent = k > 1 ? k.toLocaleString("en-US") + " " + unit : "";
        }
    }
    var more = document.getElementById("af_more");
    function openMore() {
        var fields = more.querySelectorAll("input[type=text]");
        // (the Family box with its default, "Formicidae (ants)", is not a filter that was filled in)
        for (var i = 0; i < fields.length; i++) if (fields[i].value.trim() && fields[i].value !== fields[i].getAttribute("data-default")) { more.open = true; return; }
    }
    function refresh() { showCounts(); openMore(); }
    form.addEventListener("input", showCounts);
    form.addEventListener("reset", function () { setTimeout(refresh, 0); });
    document.getElementById("af_examples").addEventListener("click", function () { setTimeout(refresh, 0); });
    window.addEventListener("pageshow", refresh);
    refresh();
    var app = "<%= domainApp %>";
    F.attachValueSuggest(document.getElementById("af_coll"), "collectedBy", app);
    F.attachValueSuggest(document.getElementById("af_meth"), "method", app);
    F.attachValueSuggest(document.getElementById("af_hab"), "habitat", app);
    F.attachValueSuggest(document.getElementById("af_owner"), "ownedBy", app);
});
</script>
