<%-- Body of imageLikes.jsp: one medium image per liked image (request attribute likeObjectList, from table
     image_like), 60 a page (page=), linked to bigPicture.do and to the specimen page; admins also get the number of likes per image
     (list.do?action=pictureLikes). Images are liked on bigPicture.do (pictureLike.do). Docs: docs/data-model.md
     (image_like). Tests: tests/e2e/test_site_links.py. --%><%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.home.*" %>

<%@ page language="java" %>
<%@ page errorPage = "error.jsp" %>

<%
  if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
%>
<div id="page_contents">
<h1>AntWeb's Favorite Images</h1>
<div class="clear"></div>
<div class="page_divider"></div>
</div>
<!-- /div -->
<div id="page_data">
AntWeb's curators' favorite ant images!
<% if (LoginMgr.isAdmin(request)) { %><br><a href="<%= AntwebProps.getDomainApp() %>/list.do?action=pictureLikes">Number of likes per image</a><% } %>
    <div class="clear"></div>
    <div class="page_spacer"></div>

<%-- 2026-12-21: 60 tiles a page with Previous and Next above and below (it was one endless page), and the caption
     under the image in normal text: the taxon without its subfamily, in italics by the site's rule (SciName), and
     the specimen code (it was "Myrmicinae Calyptomyrmex beccarii_cf" in white over the image). --%>
<%
ArrayList<LikeObject> likeObjectList = (ArrayList) request.getAttribute("likeObjectList");
if (likeObjectList == null) likeObjectList = new ArrayList<LikeObject>();
int perPage = 60;
int pages = PageMath.pageCount(likeObjectList.size(), perPage);
int pageNo = PageMath.pageNumber(request.getParameter("page"), pages);
String favsHref = AntwebProps.getDomainApp() + "/favs.do";
if (likeObjectList.isEmpty()) { %>
    <p id="favs_none">No favorite images yet.</p>
<% } else { %>
<%= PageMath.pager("favs_pager_top", favsHref, pageNo, pages, likeObjectList.size(), "images") %>
    <div class="clear"></div>
<%
int position = 0;
for (LikeObject likeObject : likeObjectList.subList(PageMath.from(pageNo, perPage), PageMath.to(pageNo, perPage, likeObjectList.size()))) {
    ++position;
    if (position == 5) {
        position = 1;
    }
    String favCode = likeObject.getCode() == null ? "" : likeObject.getCode();
    String favName = Taxon.getPrettyTaxonName(likeObject.taxonName);
%>
    <div class="fav_tile<% if (position == 1) { %> first<% } %><% if (position == 4) { %> last<% } %>">
      <a href="<%= AntwebProps.getDomainApp() %>/bigPicture.do?imageId=<%= Html.escAttr(Html.url(likeObject.imageId)) %>" title="Open the large image"><span class="slide medium" role="img" aria-label="<%= Html.escAttr(favName) %>, specimen <%= Html.escAttr(favCode.toUpperCase()) %>" style="background-image:url('<%= AntwebProps.getImgDomainApp() %>/images/<%= Html.escAttr(Html.url(favCode)) %>/<%= Html.escAttr(Html.url(favCode)) %>_<%= Html.escAttr(Html.url(likeObject.shot)) %>_<%= Html.escAttr(Html.url(likeObject.number)) %>_med.jpg');"></span></a>
      <div class="fav_caption"><%= SciName.html("species", Html.esc(favName)) %><br><a href="<%= AntwebProps.getDomainApp() %>/specimen.do?name=<%= Html.escAttr(Html.url(likeObject.getCode())) %>"><%= Html.esc(favCode.toUpperCase()) %></a></div>
    </div>
<%  
} %>
    <div class="clear"></div>
<%= PageMath.pager("favs_pager_bottom", favsHref, pageNo, pages, likeObjectList.size(), "images") %>
<% } %>

</div><%-- closes the page body's container, left open until 2026-12-08 --%>
