<%-- Body of the home page (index.jsp): the generated statistics box "AntWeb in numbers" (web/genInc/statistics.jsp, StatisticsDb.homeBoxHtml, 2026-11-06), Recent Images
     and Recent Edits (genInc/*.html) pasted in by FileUtil.getContent(), the mission text (two sentences), the subfamily
     slideshow (common/slideshow_homepage.jsp), and one band of three columns (div#home_band, 2026-12-23): Contribute
     (How to participate), Community (specimen contributors, curators, photographers, staff) and More (World Ant
     Collections, Ant Course). All of the text is written here; none is stored in the database. No database work at
     request time. Docs: docs/flows/home-and-statistics.md, docs/numbers.md rows 1 to 5. Tests:
     tests/unit/test_home_page_band.py, tests/e2e/test_home_and_stats.py, test_home_page_links.py, test_browser.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import = "org.calacademy.antweb.util.*" %>

<logic:present parameter="project">
   <% session.removeAttribute("project"); %>
</logic:present>

<%
    //A.log("index-body.jsp target:" + HttpUtil.getTarget(request));

    String domainApp = org.calacademy.antweb.util.AntwebProps.getDomainApp(); 

   // if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
 %>

<logic:present name="mode">
<div class="msg">
    <div class="msg_alert"></div>
    <div class="msg_type">Preview</div>
    <div class="msg_pipe"></div>
    <div class="msg_copy"> This is what the Homepage will look like. If it is correct, click <b>Save</b> below - if you want to make changes, click <b>Edit</b> below.</div>
    <div class="clear"></div>
</div>
</logic:present>

<div id="page_data" class="home">

<%-- One smart search box (search/smartBox.jsp), larger than the header's: names, places, specimen codes. --%>
<% pageContext.setAttribute("smartBoxClass", "smart_box_home"); %>
<%@ include file="/search/smartBox.jsp" %>

<div id="home_upper">
    <div id="stats">
        <b class="stats-title">AntWeb in numbers</b>
        <%= FileUtil.getContent("web/genInc/statistics.jsp") %>
        <span class="right"><a href="<%= domainApp %>/statsPage.do">More &#187;</a></span> 
    </div>
    <div id="mission">
        <p>AntWeb is the world's largest online database of ant images and specimen records, run from the California Academy of Sciences. Our mission is to publish high quality images of all the world's ant species. Names follow <a href="https://www.antcat.org">AntCat</a>.</p>
        <p><a href="<%= domainApp %>/about.do">About AntWeb</a></p>
    </div>
    <div id="recent_activity">
        <b>Recent Images:</b><br />
        <%= FileUtil.getContent("web/genInc/recentImages_gen_inc.html") %>
        <span class="right"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&daysAgo=30">More &#187;</a></span>
        <div class="clear"></div>
        <b>Recent Edits:</b><br />
        <%= FileUtil.getContent("web/genInc/recentDescEdits.html") %>
        <div class="clear"></div>
    </div>
    <div class="clear"></div>
    <div id="background_attr">Background image: Specimen: <a id="specimen_link" href=""><span class="uppercase" id="the_specimen"></span></a> Species: <a id="species_link" href=""><span id="the_species"></span></a></div>
    <div class="clear"></div>
    <div id="slideshow">
        <!-- we don't use fileUtils.getContent() here because this file contains imports and stuff... -->
        <jsp:include page="/common/slideshow_homepage.jsp"/>
    </div>

<script>
$(document).ready(function() {
var root = $("#autoscroll").scrollable({speed: 700, circular: true}).autoscroll({ autoplay: false});
window.api = root.data("scrollable");
});
</script>

    <div class="clear"></div>

    </div>
    <div class="clear"></div>
</div>

<%-- One band under the subfamily strip (2026-12-23, Brian: "the boxy layout at the bottom could be improved, maybe we
     have too much text"): its own solid background at every width, three equal columns, one column at 768 px and
     below (antweb.css #home_band, responsive.css). It replaces four blocks with 180 words and 18 links. Museums is in
     the menu and the footer; the six collections (Basel ... Oxford) are listed on worldants.do. --%>
<div id="home_lower">
<div id="home_band">
    <div class="home_band_col" id="home_contribute">
        <h2>Contribute</h2>
        <p>Curators upload specimen records and images and maintain species lists for their region or project.</p>
        <p><a class="home_button" href="<%= domainApp %>/documentation.do">How to participate</a></p>
    </div>
    <div class="home_band_col" id="home_community">
        <h2>Community</h2>
        <p>The people and institutions behind AntWeb's records and images.</p>
        <p class="home_band_links"><a href="<%= domainApp %>/groups.do?orderBy=specimens">Specimen contributors</a> <span class="home_band_sep">&middot;</span>
           <a href="<%= domainApp %>/curators.do?sortBy=specimenUploadCount">Curators</a> <span class="home_band_sep">&middot;</span>
           <a href="<%= domainApp %>/artists.do">Photographers</a> <span class="home_band_sep">&middot;</span>
           <a href="<%= domainApp %>/staff.do">Staff</a></p>
    </div>
    <div class="home_band_col" id="home_more">
        <h2>More</h2>
        <p><a href="<%= domainApp %>/worldants.do">World Ant Collections</a>: photographs of six historical collections.</p>
        <p><a href="https://www.antcourse.org/">Ant Course</a>: a yearly field course on ant taxonomy.</p>
    </div>
</div>

<logic:present name="mode">
<div class="clear"></div>
<br />
<br />
<div class="msg">
    <div class="msg_actions" align="center">
    </div>
</div>
</logic:present>

    </div>
</div>
