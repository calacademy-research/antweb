<%-- Body of bioregionCountryList.do (util.ReportAction, public): "Country and adm1 names". Since 2026-11-29 (Phil Ward
     asked for AntWeb's preferred spellings): every valid country A to Z with its ISO code and bioregion, then its valid
     adm1s; after each name the other spellings an upload translates to it. From the request attribute geographyNames
     (util.GeographyNames, table geolocale). The download (action=geographyNames) is the same list as a tab-separated
     file, the one TaxonWorks gets (tools/place/geography_names.py). The three bioregion boundary maps stay at the end.
     Read-only. Docs: docs/catalog/actions.csv; test: tests/e2e/test_geography_names_page.py. --%><%@ page errorPage = "/error.jsp" %>

<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="java.util.*" %>

<style>
  .gn details { margin: 2px 0; }
  .gn summary { cursor: pointer; }
  .gn .also { color: #666; font-size: 90%; }
  .gn .adm1s { margin: 2px 0 8px 22px; }
  .gn .former { color: #999; }
  .gn .letters a { margin-right: 6px; }
</style>

<div class="left gn">
<br>
<h1>Country and adm1 names</h1>

<p>The names AntWeb uses for countries and their first-level divisions (adm1: state, province, region, department).
Please write these spellings in the Country and Adm1 columns of your upload files.
The names after <i>in the Country column, also read as this country</i> and <i>also accepted</i> are other spellings, old names and parts of the country that curators have written as the country (or other names of the adm1 they follow): an upload translates them to AntWeb's name, and the upload report lists them under "Recognized under AntWeb's place names".
Adm1 names follow ISO 3166-2, in English for countries written in another script.
A specimen with coordinates whose adm1 AntWeb does not know gets the adm1 its coordinates fall in.</p>

<p><b>Download</b> the whole list as a tab-separated file: <a href="<%= AntwebProps.getDomainApp() %>/bioregionCountryList.do?action=geographyNames">antweb-geography-names.tsv</a>
(columns: level, country, value, iso_code, live, variants).</p>

<%
    List<GeographyNames.Name> countries = (List<GeographyNames.Name>) request.getAttribute("geographyNames");
    if (countries == null) {
%>
<h2>The list could not be read just now. Please try again later.</h2>
<%
    } else {
      int adm1Count = 0;
      for (GeographyNames.Name c : countries) adm1Count += c.adm1s.size();
      Set<Character> letters = new TreeSet<>();
      for (GeographyNames.Name c : countries) if (!c.value.isEmpty()) letters.add(Character.toUpperCase(c.value.charAt(0)));
%>
<p><%= countries.size() %> countries, <%= String.format("%,d", adm1Count) %> adm1s. Click a country to see its adm1s.</p>
<p class="letters"><% for (Character l : letters) { %><a href="#letter-<%= l %>"><%= l %></a><% } %></p>
<%
      Character last = null;
      for (GeographyNames.Name c : countries) {
        Character l = c.value.isEmpty() ? null : Character.toUpperCase(c.value.charAt(0));
        if (l != null && !l.equals(last)) { last = l; %><a id="letter-<%= l %>"></a><% }
%>
<details id="<%= Html.escAttr(c.value) %>"><summary><b><%= Html.esc(c.value) %></b><%= c.iso.isEmpty() ? "" : " (" + Html.esc(c.iso) + ")" %><%= c.bioregion.isEmpty() ? "" : ", " + Html.esc(c.bioregion) %>,
  <%= c.adm1s.size() %> adm1<%= c.adm1s.size() == 1 ? "" : "s" %><% if (!c.variants.isEmpty()) { %> <span class="also"><%= c.variantLabel() %> <%= Html.esc(c.variantText()) %></span><% } %></summary>
<div class="adm1s">
<%      if (!c.note().isEmpty()) { %><span class="also"><%= Html.esc(c.note()) %></span><br>
<%      } %><%      if (c.adm1s.isEmpty()) { %><span class="also">No adm1s in AntWeb: leave Adm1 empty.</span><% }
        for (GeographyNames.Name a : c.adm1s) {
          if (a.former()) { %><span class="former"><%= Html.esc(a.value) %> (a former province: not used; please give the region)</span><br>
<%        } else { %><%= Html.esc(a.value) %><%= !a.bioregion.isEmpty() && !a.bioregion.equals(c.bioregion) ? " <span class=\"also\">(" + Html.esc(a.bioregion) + ")</span>" : "" %><% if (!a.alsoText().isEmpty()) { %> <span class="also">also accepted: <%= Html.esc(a.alsoText()) %></span><% } %><% if (!a.finer.isEmpty()) { %> <span class="also"><%= GeographyNames.finerLabel() %> <%= Html.esc(a.finerText()) %></span><% } %><br>
<%        }
        } %>
</div>
</details>
<%    }
    } %>

<h2 style="margin-top:24px">Bioregion boundaries</h2>
<p>Where a country lies in two bioregions, its adm1s in the other one are marked with that bioregion above.</p>
<a href="<%= AntwebProps.getDomainApp() %>/image/indomalayaAustralasia.png"><img src="<%= AntwebProps.getDomainApp() %>/image/indomalayaAustralasia.png" border="0" width="300" alt="Indomalaya / Australasia" title="Indomalaya / Australasia"></a>
<a href="<%= AntwebProps.getDomainApp() %>/image/indomalayaPalearctic.jpg"><img src="<%= AntwebProps.getDomainApp() %>/image/indomalayaPalearctic.jpg" border="0" width="300" alt="Indomalaya / Palearctic" title="Indomalaya / Palearctic"></a>
<a href="<%= AntwebProps.getDomainApp() %>/image/mexico.png"><img src="<%= AntwebProps.getDomainApp() %>/image/mexico.png" border="0" width="300" alt="Mexico" title="Mexico"></a>
</div>
