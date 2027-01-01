<%-- The public page layout, statically included by layouts/basicLayout.jsp and secureLayout.jsp (which set
     domainApp). Writes the head: the escaped tiles title, the optional meta attribute, Open Graph tags (request
     attributes ogTitle, ogImage, ogDesc), the stylesheets (base.css, antweb.css, responsive.css last;
     clear_style.css on getSearchList.do and getSpecimenList.do, plazi.css on description.do), jQuery 3.7.1 and
     Migrate from cdnjs when HttpUtil.isOnline(), the site scripts and the cookie scripts (browse hint, thumbs view,
     sortBy on browse and search results). Then the tiles attributes academyHeader, siteNav, body-content and
     copyright (in the footer). The home page (a request URI with index.jsp or without .jsp) gets the home footer
     classes. Docs: docs/guides/page-style.md. Tests: tests/e2e/test_tool_pages_style.py, tests/e2e/test_browser.py. --%><%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Project" %>
<%@ page import="org.calacademy.antweb.Formatter" %>

<% String theTarget = HttpUtil.getTarget(request); %>

<!doctype html>
<html xmlns="http://www.w3.org/1999/xhtml"
      xmlns:fb="http://ogp.me/ns/fb#">

<!-- Must be used by including basicLayout.jsp or maybe secureLayout.jsp -->
<!--[if lt IE 9]><html lang="en" class="ie"><![endif]-->
<!--[if gte IE 9]><!--><html lang="en"><!--<![endif]-->
<head>
<%-- The title is plain text: escaped here, so names typed by curators (project titles, ...) can not add markup. --%>
<tiles:importAttribute name="title" ignore="true" />
<% Object layoutTitle = pageContext.getAttribute("title"); %>
<title><%= org.calacademy.antweb.util.Html.esc(layoutTitle == null ? "" : layoutTitle.toString().trim()) %></title>
<html:base/>
<meta charset="utf-8"/>
<tiles:getAsString name="meta" ignore="true" /> 
<meta http-equiv="X-UA-Compatible" content="IE=edge,chrome=1"/>

<%-- One layout for every device: phones get the same pages, made to fit by /common/responsive.css.
     Pinch zoom stays allowed (no maximum-scale). --%>
<meta name="viewport" content="width=device-width, initial-scale=1"/>

<meta name="mobile-web-app-capable" content="yes" />
<meta name="apple-mobile-web-app-capable" content="yes">

<meta name="referrer" content="strict-origin-when-cross-origin" />

<% 
   String ogTitle = (String) request.getAttribute("ogTitle"); // OpenGraphMgr.getOGTitle();
   if (ogTitle == null) ogTitle = "AntWeb";
   String ogImage = (String) request.getAttribute("ogImage"); // OpenGraphMgr.getOGImage();
   if (ogImage == null) ogImage = "/image/new_antweb_logo.png";
   String ogDesc = (String) request.getAttribute("ogDesc"); // OpenGraphMgr.getOGDesc();
   
   //if (LoginMgr.isDeveloper(request)) AntwebUtil.log("layout.jsp ogTitle:" + ogTitle + " ogImage:" + ogImage + " ogDesc:" + ogDesc);
%>
<meta property="og:image" content="<%= AntwebProps.getImgDomainApp() %><%= ogImage %>" />
 <!-- was: /image/new_antweb_logo.png" was: http://www.antweb.org -->
<meta property="og:title" content="<%= Html.escAttr(ogTitle) %>" />
<meta property="og:site_name" content="AntWeb" />
<meta property="og:type" content="website" />

<% if (ogDesc != null) { %>
<meta property="og:description" content="<%= Html.escAttr(ogDesc) %>" />
<% } %>
<%
  //  if (AntwebProps.isDevMode()) {
  // If we go to a page, using projectName, and that project has a displayKey, add canonical tag to display key.
  // functionality removed. Temporarily to be found in untitled 63
%>


<!-- See:
  layout.jsp antweb.css antweb-defs.jsp
  -->
<% if (false) { %>
  <link rel="stylesheet" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/hamburgers-master/dist/hamburgers.css") %>">
<% } %>


<link rel="image_src" type="image/png" href="<%= domainApp %>/image/new_antweb_logo.png" />
<link rel="shortcut icon" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/image/favicon.ico") %>" />
<link rel="apple-touch-icon" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/image/apple-touch-icon.png") %>">
<link rel="stylesheet" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/base.css") %>"/>

<%-- Phones used to get antwebMobile.css (an old fixed-width copy of antweb.css) by user agent;
     now every device gets antweb.css, and responsive.css (below, loaded last) adapts it to small screens. --%>
<link rel="stylesheet" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/antweb.css") %>"/>

<% if ((theTarget.contains("getSearchList.do")) || (theTarget.contains("getSpecimenList.do"))) { %>
<link rel="stylesheet" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/clear_style.css") %>"/>
<% } %>
<% if (theTarget.contains("description.do")) { %>
<link rel="stylesheet" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/plazi.css") %>"/>
<% } %>
<%-- Small screens (phones, narrow windows). Loaded after the other stylesheets so its media queries win;
     no effect at desktop widths. responsive.js adds the phone menu button behaviour and wraps wide tables. --%>
<link rel="stylesheet" href="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/responsive.css") %>"/>

<%
 if (HttpUtil.isOnline()) { %>
<script src="https://cdnjs.cloudflare.com/ajax/libs/jquery/3.7.1/jquery.min.js" integrity="sha512-v2CJ7UaYy4JwqLDIrZUI/4hqeoQieOmAZNXBeQyjo21dadnwR+8ZaIJVT8EE2iyI61OV8e6M8PP2/4hpQINQ/g==" crossorigin="anonymous" referrerpolicy="no-referrer"></script>
<script src="https://cdnjs.cloudflare.com/ajax/libs/jquery-migrate/3.5.2/jquery-migrate.min.js" integrity="sha512-BzvgYEoHXuphX+g7B/laemJGYFdrq4fTKEo+B3PurSxstMZtwu28FHkPKXu6dSBCzbUWqz/rMv755nUwhjQypw==" crossorigin="anonymous" referrerpolicy="no-referrer"></script>
<% } %>

<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/jquery.tools.min.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/jshashtable-2.1.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/jquery.numberformatter-1.2.3.jsmin.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/jquery.cookie.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/antweb.jquery.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/purl.js") %>"></script>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/jquery.jqURL.js") %>"></script>
<script defer src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/responsive.js") %>"></script>
<% if ((request.getRequestURI().contains("taxonPage.jsp")) 
    || (request.getRequestURI().contains("dynamicMap.jsp")) 
    || (request.getRequestURI().contains("specimen.jsp")))  { %>
<% } else { %>
<script type="text/javascript" src="<%= domainApp %><%= org.calacademy.antweb.util.Asset.url(application, "/common/specimen_list.js") %>"></script>
<% } 

   String requestUri = HttpUtil.getRequestURI(request);
   Object o = request.getParameterValues("rank");
   String rank = "";
   if (o != null) rank = ((String[]) o)[0];
%>
<script>
if (!$.cookie('ftue')) {
    $.cookie('ftue', '1', { path: '/', expires: 365 });
} else {
    $.cookie('ftue');
}
$(function() {
<% /* 
    if ($.cookie('ftue') != 2) {
        $('#ftue_container').show();
    }
*/ %>
    $('#show_me').click(function(e) {
        e.preventDefault();
        $('#ftue_container').hide();
        $.cookie('ftue', '2', { path: '/', expires: 10*365 });
        window.location = '/user_guide.jsp';
    });
    $('#no_thanks').click(function(e) {
        e.preventDefault();
        $('#ftue_container').hide();
        $.cookie('ftue', '2', { path: '/', expires: 10*365 });
    });
});

if (!$.cookie('browse')) {
    $.cookie('browse', '1', { path: '/', expires: 365 });
} else {
    $.cookie('browse');
}
$(function() {
    if ($.cookie('browse') != 2) {
        $('#browse_hint').show();
    }
    $('#close_browse_hint').click(function(e) {
        e.preventDefault();
        $('#browse_hint').hide();
        $.cookie('browse', '2', { path: '/', expires: 10*365 });
    });
});

if ($.cookie('thumbs')) {
    var which_thumbs = $("#which_thumbs");
    if (which_thumbs) {
        var which_thumb = $.cookie('thumbs');
        if (which_thumb == 'h') {
            $(function() {
                $("#which_thumbs").html("Head");
        	});
        } else if (which_thumb == 'p') {
            $(function() {
                $("#which_thumbs").html("Profile");
            });
        } else if (which_thumb == 'd') {
            $(function() {
                $("#which_thumbs").html("Dorsal");
            });
        } else if (which_thumb == 'a') {
            $(function() {
                $("#which_thumbs").html("All");
            });
        }
    }
} else {
    $.cookie('thumbs', 'h', { path: '/', expires: 365 });
}
<% if (request.getParameter("sortBy") !=null) {

// was (but then added sort: String sortByExtras = HttpUtil.getQueryStringNoQuestionMark(request);
    String targetMinusSort = HttpUtil.getTargetMinusParam(request, "sortOrder");
    String sortByExtras = HttpUtil.getAfterQuestionMark(targetMinusSort);
%>

<%-- layout.jsp A dubious piece of javascript code. This logic should be in a jsp not as javascript. It is for the sort
     function on the browse.do specimen page and advanced search results. (A JSP comment: as an HTML comment of two
     lines inside this script its second line was read as code and the whole block failed, 2026-12-10.) --%>

$(function() {
    var full_query = '<%= Html.js(sortByExtras) %>';
    var regex = '[?&]sortBy=([^&]*)'; 
    var regex2 = '[?&]t=([^&]*)'; 
    var re = new RegExp(regex, "g");
    var re2 = new RegExp(regex2, "g");
    var clear_it = ''; 
    var cleaned_query = ''; 
    cleaned_query = full_query.replace(re,clear_it);
    cleaned_query = cleaned_query.replace(re2,clear_it);
    $("#ns_sortby_extras").val(cleaned_query);
});
<% } %>
<% 
    if ((theTarget.contains("getComparison.do"))
       || (theTarget.contains("mapComparison.do"))
       || (theTarget.contains("fieldGuide.do"))
    ) { 
%>
<%     if (request.getParameter("pr") !=null) { %>
        var clean_map = $("a.clean_url.map");
        $(function() {
            var clean_overview = $("a.clean_url.overview").attr("href");
            var edit_overview = clean_overview.replace(/&pr=.*/, '');
            $("a.clean_url.overview").attr("href", edit_overview);

            var clean_images = $("a.clean_url.images").attr("href");
            var edit_images = clean_images.replace(/&pr=.*/, '');
            $("a.clean_url.images").attr("href", edit_images);

            var clean_list = $("a.clean_url.list").attr("href");
            var edit_list = clean_list.replace(/&pr=.*/, '');
            $("a.clean_url.list").attr("href", edit_list);

            var clean_return = $("#thumb_toggle a").attr("href");
            var edit_return = clean_return.replace(/&pr=.*/, '');
            $("#thumb_toggle a").attr("href", edit_return);

            if (clean_map) {
                var clean_map = $("a.clean_url.map").attr("href");
                var edit_map = clean_map.replace(/&pr=.*/, '');
                $("a.clean_url.map").attr("href", edit_map);
            }
});
<%     } %>
<% } %>
</script>
</head>
<body>
<% /*
<div id="ftue_container">
    <div class="ftue_screen"></div>
    <div class="disable"></div>
    <div id="ftue_overlay">
            <div class="ftue_gradient"></div>
            <div class="ftue_contents">
                <h1>Welcome to the new AntWeb!</h1>
                <div class="page_divider"></div>
                We here at AntWeb have been busy working on our newest (and most ambitious) version of the site - and there are lots of great new things! Which means there are lots of changes (don't worry, they're all for the best). 

                <p>And we've put together a handy little guide to show you all the new features and enhancements - why don't you have a quick look to check out all the new features and enhancements?</p>
                <div align="center" style="margin-top:18px; margin-bottom:12px;">
                    <input id="show_me" class="submit" value="Show me!"> <span id="no_thanks">No thanks</span>
                </div>
            <div class="clear"></div>
            </div>
    </div>
</div>
*/ %>

<tiles:insert attribute="academyHeader"/>

<tiles:insert attribute="siteNav"/>

<tiles:insert attribute="body-content"/>

<jsp:include page="/common/pageAmiss.jsp" />


<div class="clear"></div>

<%  boolean awHomePage = (request.getRequestURI().indexOf("index.jsp") != -1) || (request.getRequestURI().indexOf(".jsp") == -1);
    if (awHomePage) { %>
</div>
<% } %>

</div>
<%-- Site footer, modelled on AntCat's and the Academy's: black, full width, at the bottom of the window when the
     page is short (antweb.css). Link columns (the release number and deployed commit after the GitHub icon), the Academy and AntCat logos,
     then the small print (copyright.jsp). --%>
<% String antwebRelease = "0"; %><%@include file="/documentation/releaseNum.jsp" %>
<%-- On the home page the footer has no space above it (antweb.css #site_footer.home): the space is see-through and
     showed as a white band under the dark page. --%>
<footer id="site_footer"<%= awHomePage ? " class=\"home\"" : "" %>>
<div class="site_footer_inner">
    <div class="footer_top">
        <nav id="site_links" aria-label="AntWeb">
            <div class="footer_col">
                <h2>AntWeb</h2>
                <ul>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/about.do">About</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/documentation.do">Participate</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/contact.do">Contact</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/citing_antweb.jsp">How to cite</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/press.do">Press</a></li>
                </ul>
            </div>
            <div class="footer_col">
                <h2>Browse</h2>
                <ul>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/bioregions.do">Bioregions</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/countries.do">Countries</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/museums.do">Museums</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/projects.do">Projects</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/worldants.do">World Ant Collections</a></li>
                </ul>
            </div>
            <div class="footer_col">
                <h2>Data</h2>
                <ul>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/filters.do">Advanced search</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/favs.do">Favorite images</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/statsPage.do">Statistics</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/imagingProgress.do">Imaging progress</a></li>
                    <li><a href="<%= AntwebProps.getDomainApp() %>/api.do" target="new">API</a></li>
                </ul>
            </div>
            <div class="footer_col">
                <h2>Connect</h2>
                <ul class="social">
                    <li><a href="https://www.facebook.com/Antweb.org" target="new" rel="noopener" aria-label="AntWeb on Facebook" title="AntWeb on Facebook"><svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" focusable="false"><path d="M9.101 23.691v-7.98H6.627v-3.667h2.474v-1.58c0-4.085 1.848-5.978 5.858-5.978.401 0 .955.042 1.468.103a8.68 8.68 0 0 1 1.141.195v3.325a8.623 8.623 0 0 0-.653-.036 26.805 26.805 0 0 0-.733-.009c-.707 0-1.259.096-1.675.309a1.686 1.686 0 0 0-.679.622c-.258.42-.374.995-.374 1.752v1.297h3.919l-.386 2.103-.287 1.564h-3.246v8.245C19.396 23.238 24 18.179 24 12.044c0-6.627-5.373-12-12-12s-12 5.373-12 12c0 5.628 3.874 10.35 9.101 11.647Z"/></svg></a></li>
                    <li><a href="https://github.com/calacademy-research/antweb" aria-label="AntWeb on GitHub" title="AntWeb on GitHub"><svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" focusable="false"><path d="M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"/></svg></a></li>
                    <li><div id="version"><a href="https://github.com/calacademy-research/antweb/releases" title="Release notes (change log)">v<%= antwebRelease %></a><%
                        String gitCommit = GitCommit.shortHash();
                        if (gitCommit != null) { %><span class="aw-commit"> &middot; <a href="<%= GitCommit.url() %>" title="Deployed commit on GitHub"><%= gitCommit %></a></span><% } %></div></li>
                </ul>
            </div>
        </nav>
        <div class="footer_partners">
            <a href="https://www.calacademy.org/" target="new" rel="noopener"><img src="<%= AntwebProps.getDomainApp() %>/image/california_academy_of_sciences_white_80x213.png" width="160" height="60" alt="California Academy of Sciences"></a>
            <a href="https://www.antcat.org/" target="new" rel="noopener"><img src="<%= AntwebProps.getDomainApp() %>/image/antcat_head_white_27x89.png" width="89" height="27" alt="AntCat"></a>
        </div>
    </div>
    <div class="footer_bottom">
<tiles:insert attribute="copyright"/>
    </div>
</div>
</footer>
</body>
</html>
