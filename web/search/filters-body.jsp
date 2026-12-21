<%-- Body of the All filters page (filters.do, SearchPageAction; wrapper search/filters.jsp), 2026-12-19: option B of
     the search design (claude/search-and-tools-design-brief.md). The smart box on top (search/smartBox.jsp) for one
     name, place or code; below it every filter at once, grouped by what it describes (Taxon, Place, Collecting,
     Specimen), and the view the result opens in. One GET to advancedSearch.do with the classic form's field names, so
     results, links and tool bar are the same. Empty fields are not sent. The classic form stays at advSearch.do.
     Tests: tests/unit/test_filters_page.py (every field is read by the search), tests/e2e/test_filters_page.py. --%><%@ page language="java" %>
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
.af_quiet{font-size:12px;color:#666}
.af_quiet a{color:#3b5f8a}
@media (max-width:700px){#af_groups{grid-template-columns:minmax(0,1fr)}.af_row{grid-template-columns:minmax(0,1fr)}}
</style>

<div id="af_page">
  <h1>Search AntWeb</h1>
  <p class="af_intro">Type a name, place or specimen code, or fill in any filters below. Fields left empty are ignored.
     <span class="af_quiet"><a href="<%= domainApp %>/advSearch.do" id="af_classic">Use the classic form</a></span></p>

  <% pageContext.setAttribute("smartBoxClass", "smart_box_filters_page"); %>
  <%@ include file="/search/smartBox.jsp" %>

  <%-- Example searches (Brian 2026-12-20: "examples quickly show how the data is to be entered"): a click fills in the
       form below and highlights the fields it used; the user then presses Search. --%>
  <div id="af_examples"><strong>Try an example:</strong>
    <button type="button" class="af_example" data-fill='{"places":"Comoros\nMayotte","output":"speciesList"}'>Species of Comoros and Mayotte</button>
    <button type="button" class="af_example" data-fill='{"genus":"Mystrium","country":"Madagascar","output":"viewImages"}'>Images of Mystrium in Madagascar</button>
    <button type="button" class="af_example" data-fill='{"genus":"Strumigenys","types":true,"output":"list"}'>Type specimens of Strumigenys</button>
    <button type="button" class="af_example" data-fill='{"collectedBy":"Fisher","dateCollectedSearchType":"greaterThanOrEqual","dateCollected":"2020-01-01","places":"Madagascar","output":"mapSpecimen"}'>Collected by Fisher in Madagascar since 2020, on a map</button>
  </div>

  <form id="af_form" method="GET" action="<%= domainApp %>/advancedSearch.do">
    <input type="hidden" name="searchMethod" value="advancedSearch">
    <input type="hidden" name="advanced" value="true">
    <input type="hidden" name="family" value="formicidae">
    <input type="hidden" name="familySearchType" value="equals">
    <input type="hidden" name="resultRank" value="specimen">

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
          <span class="af_pair"><select name="speciesSearchType" aria-label="Species match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_species" name="species" placeholder="e.g. rogeri, or a morphospecies code"></span></div>
        <div class="af_row"><label for="af_type">Type status</label>
          <input type="text" id="af_type" name="type" placeholder="e.g. holotype"></div>
        <label class="af_check"><input type="checkbox" name="types" value="on"> Type specimens only</label>
      </fieldset>

      <fieldset>
        <legend>Place</legend>
        <div class="af_row"><label>Bioregion</label><span><%= bioregionSelect == null ? "" : bioregionSelect %></span></div>
        <div class="af_row"><label>Country or island</label><span><%= countrySelect == null ? "" : countrySelect %></span></div>
        <div class="af_row"><label>Adm1 (state, province)</label><span><%= adm1Select == null ? "" : adm1Select %></span></div>
        <div class="af_row"><label for="af_places">Places</label>
          <textarea id="af_places" name="places" rows="3" placeholder="one per line or separated by commas, e.g.&#10;Comoros&#10;Mayotte"></textarea></div>
        <div class="af_row"><label for="af_loc">Locality code</label>
          <span class="af_pair"><select name="localityCodeSearchType" aria-label="Locality code match"><option value="equals">is</option><option value="contains">contains</option></select><input type="text" id="af_loc" name="localityCode"></span></div>
      </fieldset>

      <fieldset>
        <legend>Collecting</legend>
        <div class="af_row"><label for="af_coll">Collector</label>
          <span class="af_pair"><select name="collectedBySearchType" aria-label="Collector match"><option value="contains">contains</option><option value="equals">is exactly</option></select><input type="text" id="af_coll" name="collectedBy" placeholder="e.g. Fisher, or Fisher, Rakotonirina"></span></div>
        <div class="af_row"><label for="af_date">Date collected</label>
          <span class="af_pair"><select name="dateCollectedSearchType" aria-label="Date match"><option value="equals">on</option><option value="greaterThanOrEqual">on or after</option><option value="lessThanOrEqual">on or before</option></select><input type="text" id="af_date" name="dateCollected" placeholder="yyyy-mm-dd" inputmode="numeric"></span></div>
        <div class="af_row"><label for="af_elev">Elevation (m)</label>
          <span class="af_pair"><select name="elevationSearchType" aria-label="Elevation match"><option value="equals">is</option><option value="greaterThanOrEqual">at least</option><option value="lessThanOrEqual">at most</option></select><input type="text" id="af_elev" name="elevation" inputmode="numeric"></span></div>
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
    </div>

    <p id="af_kept_note" class="af_quiet" hidden></p>
    <div id="af_views" role="radiogroup" aria-label="Open the result as">
      <strong>Open the result as</strong>
      <label><input type="radio" name="output" value="list" checked> List of specimens</label>
      <label><input type="radio" name="output" value="speciesList"> Species list</label>
      <label><input type="radio" name="output" value="viewImages"> View images</label>
      <label><input type="radio" name="output" value="mapSpecimen"> Map</label>
      <label><input type="radio" name="output" value="compareImages"> Compare species</label>
      <span class="af_quiet">(you can switch after the search)</span>
    </div>
    <button type="submit" id="af_submit">Search</button>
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
// Example searches: clear the form, fill in the example's fields, mark them, and move to the Search button.
(function () {
    var form = document.getElementById("af_form");
    var buttons = document.querySelectorAll("#af_examples .af_example");
    for (var b = 0; b < buttons.length; b++) buttons[b].addEventListener("click", function () {
        var fill = JSON.parse(this.getAttribute("data-fill"));
        form.reset();
        var marked = form.querySelectorAll(".af_filled");
        for (var m = 0; m < marked.length; m++) marked[m].classList.remove("af_filled");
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
        });
        var go = document.getElementById("af_submit");
        go.scrollIntoView({block: "center", behavior: "smooth"});
        go.focus();
    });
})();
// Edit search (2026-12-21, Brian Fisher): a result view links here with its own parameters (search/searchSummary.jsp);
// the form opens filled in from the address: text boxes, the match lists, the places box, the tick boxes and the view
// to open. A criterion this page has no field for (a list of names or codes from the classic form) is kept and named
// in a note, with a button to drop it. Runs before the adm1 list is narrowed to the country (below).
function afPrefill(form, search, noteBox) {
    var skip = {searchMethod: 1, advanced: 1, output: 1, resultRank: 1, sortBy: 1, sortOrder: 1, page: 1, sorted: 1, t: 1, x: 1, y: 1,
                isIgnoreInsufficientCriteria: 1, collGroupOpen: 1, specGroupOpen: 1, geoGroupOpen: 1, typeGroupOpen: 1};
    var params = new URLSearchParams(search), values = {}, filled = 0, kept = [];
    params.forEach(function (v, k) { if (v !== "" && !(k in values)) values[k] = v; });
    function baseOf(name) { return name === "searchType" ? "name" : name.replace(/SearchType$/, ""); }
    Object.keys(values).forEach(function (name) {
        var v = values[name];
        if (skip[name] || v === "off" || v === "none" || (name === "statusSet" && v === "all") || (name === "uploadId" && v === "0")) return;
        var isType = name === "searchType" || /SearchType$/.test(name);
        if (isType && !values[baseOf(name)]) return;   // a match type without its value says nothing
        var el = form.querySelector("[name='" + name.replace(/'/g, "") + "']");
        if (el && el.type === "checkbox") { el.checked = v === "on"; if (el.checked) filled++; return; }
        if (el && el.tagName === "SELECT") {
            el.value = v;
            if (el.value !== v) { el.add(new Option(v, v)); el.value = v; }   // a choice this list does not offer is kept
            if (!isType) filled++;
            return;
        }
        if (el) { el.value = v; if (el.type !== "hidden") filled++; return; }
        var hidden = document.createElement("input");
        hidden.type = "hidden"; hidden.name = name; hidden.value = v; hidden.className = "af_kept";
        form.appendChild(hidden);
        if (!isType) kept.push([name, v]);
    });
    var view = values.output === "list" || !values.output ? (values.resultRank === "species" ? "speciesList" : "list")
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
})();
// Adm1 lists only the chosen country's (Brian 2026-12-20): the valid adm1s of each country, from GeolocaleMgr.
<%
    java.util.Map<String, java.util.TreeSet<String>> adm1ByCountryMap = new java.util.TreeMap<>();
    for (org.calacademy.antweb.geolocale.Geolocale a1 : org.calacademy.antweb.util.GeolocaleMgr.getValidAdm1s()) {
        if (a1.getParent() == null || a1.getName() == null) continue;
        adm1ByCountryMap.computeIfAbsent(a1.getParent(), k -> new java.util.TreeSet<>()).add(a1.getName());
    }
    String adm1Json = new com.google.gson.Gson().toJson(adm1ByCountryMap);   // Gson escapes < and > (safe in a script)
%>
(function () {
    var adm1ByCountry = <%= adm1Json %>;
    var country = document.querySelector("#af_form select[name='country']");
    var adm1 = document.querySelector("#af_form select[name='adm1']");
    if (!country || !adm1) return;
    var all = [].map.call(adm1.options, function (o) { return [o.value, o.text]; });
    function refill() {
        var list = adm1ByCountry[country.value], keep = adm1.value;
        adm1.options.length = 0;
        if (country.value && list) {
            adm1.add(new Option("Any in " + country.value, ""));
            list.forEach(function (n) { adm1.add(new Option(n, n)); });
        } else {
            all.forEach(function (p) { adm1.add(new Option(p[1], p[0])); });
        }
        adm1.value = keep;
        if (adm1.value !== keep) adm1.value = "";
    }
    country.addEventListener("change", refill);
    refill();
})();
// Send only the filters that were filled in, so the result address stays short and shareable: a field's match
// select or hidden match type goes only with its value.
(function () {
    var form = document.getElementById("af_form");
    var paired = {subfamily: 1, genus: 1, species: 1, localityCode: 1, collectedBy: 1, dateCollected: 1,
                  elevation: 1, habitat: 1, method: 1, caste: 1, ownedBy: 1};
    // "Species list": the same search, grouped by species (resultRank=species, output=list).
    function speciesChoice() {
        var picked = form.querySelector("input[name='output']:checked");
        var rank = form.querySelector("input[name='resultRank']");
        if (picked && picked.value === "speciesList") { picked.value = "list"; rank.value = "species";
            setTimeout(function () { picked.value = "speciesList"; rank.value = "specimen"; }, 0); }
    }
    // Several places typed on one line with spaces ("Comoros Mayotte", Brian 2026-12-20): when the whole line is not a
    // place and every word is one (suggest.do lists it exactly), the words become separate places.
    var placesBox = document.getElementById("af_places"), placesChecked = false;
    function exactPlace(word) {
        return fetch("<%= domainApp %>/suggest.do?q=" + encodeURIComponent(word)).then(function (r) { return r.json(); })
            .then(function (d) {
                var w = word.toLowerCase();
                return (d.groups || []).some(function (g) {
                    return g.kind === "place" && g.items.some(function (i) { return i.label.split(",")[0].trim().toLowerCase() === w; });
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
    form.addEventListener("submit", function (e) {
        if (!placesChecked && placesBox.value.trim()) {
            e.preventDefault();
            // Wait a tick: when no place needs a lookup the check ends inside this submit event, and Chrome ignores
            // requestSubmit until the event is over (the first click did nothing, eye check 2026-12-20).
            splitPlaces().then(function () { placesChecked = true;
                setTimeout(function () { form.requestSubmit ? form.requestSubmit(document.getElementById("af_submit")) : form.submit(); }, 0); });
            return;
        }
        placesChecked = false;
        speciesChoice();
        var els = form.querySelectorAll("input, select, textarea");
        for (var i = 0; i < els.length; i++) {
            var el = els[i], n = el.name;
            if (!n) continue;
            var base = n.replace(/SearchType$/, "");
            if (n !== base && paired[base]) {
                var v = form.querySelector("[name='" + base + "']");
                if (!v || !v.value.trim()) el.disabled = true;
            } else if (el.type !== "hidden" && el.type !== "radio" && el.type !== "checkbox" && !el.value.trim()) {
                el.disabled = true;
            }
        }
        setTimeout(function () { for (var i = 0; i < els.length; i++) els[i].disabled = false; }, 0);
    });
})();
</script>
