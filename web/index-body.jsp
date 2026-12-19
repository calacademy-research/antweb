<%-- Body of the home page (index.jsp): the generated statistics box "AntWeb in numbers" (web/genInc/statistics.jsp, StatisticsDb.homeBoxHtml, 2026-11-06), Recent Images
     and Recent Edits (genInc/*.html) pasted in by FileUtil.getContent(), the mission text, the subfamily slideshow
     (common/slideshow_homepage.jsp), the AntWeb Community links (groups, curators, museums, artists, staff), and the
     World Ant Collections box. No database work at request time. Docs: docs/flows/home-and-statistics.md,
     docs/numbers.md rows 1 to 5. Tests: tests/e2e/test_home_and_stats.py, test_home_page_links.py. --%><%@ page language="java" %>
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
        <p>AntWeb is the world's largest online database of images, 
specimen records, and natural history information on ants. It is community driven and open to contribution from anyone with specimen records, natural history comments, or images. </p>
<p> </p>
<p>Our mission is to publish for the scientific community 
high quality images of all the world&#39;s ant species.  AntWeb 
provides tools for submitting images, specimen records, annotating species 
pages, and managing regional species lists. <a href="<%= domainApp %>/about.do">More...</a></p>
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

<div id="home_lower">
    <div class="lower_home_gradient">

<div id="contributor_container">
    <div id="contributors">
<h3>AntWeb Community</h3>
       <br>&nbsp;&nbsp;&nbsp;<b><a href="<%= AntwebProps.getDomainApp() %>/groups.do?orderBy=specimens">Specimen Contributors</a></b><br />
       <br>&nbsp;&nbsp;&nbsp;<b><a href="<%= AntwebProps.getDomainApp() %>/curators.do?sortBy=specimenUploadCount">Curators</a></b><br />
       <br>&nbsp;&nbsp;&nbsp;<b><a href="<%= AntwebProps.getDomainApp() %>/museums.do">Museums</a></b><br />
       <br>&nbsp;&nbsp;&nbsp;<b><a href="<%= AntwebProps.getDomainApp() %>/artists.do">Artists (Photographers)</a></b><br />
    </div>


    <div id="get_involved">
        <b><a href="/staff.do">Meet the rest of the team!</a></b><br />
            <p>Many curators already contribute to AntWeb - would you like to join us?  Curators can edit the home page of the geographic section they curate, upload specimen data and authority files, and control a number of other aspects of their project. Learn how to <a href=https://www.antweb.org/documentation.do> submit data to AntWeb</a>.

<p>If you would like to join us, contact us at - <a href="mailto:antweb@antweb.org">antweb@antweb.org</a>.
       </div>
   <div class="clear"></div>
</div>

<div id="promo_container">
    <div class="promo">
        <b><a href="https://www.antcourse.org/">Ant Course</a></b><br />
        Ant Course is a 10-day workshop designed for systematists, ecologists, behaviorists, conservation biologists, whose research require a greater understanding of ant taxonomy and field research techniques. Emphasis is on the evolution, classification and identification of ant genera.  <a href="https://www.antcourse.org/">Read&nbsp;More&nbsp;&#187;</a>

    </div>
    <%-- Two columns (2026-12-08, design review): the museums and the button belong to World Ant Collections. --%>
    <div class="promo right">
        <b><a href="<%= domainApp %>/worldants.do">World Ant Collections</a></b><br />
        We at AntWeb have been busy taking photos of many of the world's great ant collections.  Visit the AntWeb <a href="<%= domainApp %>/worldants.do">World Ant Collection</a> to see the collections and get information about where they are housed.
        <ul class="home_museums">
            <li><a href="<%= domainApp %>/basel.do">Basel</a> (Santschi collection)</li>
            <li><a href="<%= domainApp %>/berlin.do">Berlin</a> (Roger collection)</li>
            <li><a href="<%= domainApp %>/copenhagen.do">Copenhagen</a> (Fabricius collection)</li>
            <li><a href="<%= domainApp %>/geneva.do">Geneva</a> (Forel collection)</li>
            <li><a href="<%= domainApp %>/genoa.do">Genoa</a> (Emery collection)</li>
            <li><a href="<%= domainApp %>/oxford.do">Oxford</a> (Hope, Crawley and Bingham collections)</li>
        </ul>
        <a class="home_button" href="<%= domainApp %>/worldants.do">See the World Ant Collections &rarr;</a>
    </div>
    <div class="clear"></div>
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
