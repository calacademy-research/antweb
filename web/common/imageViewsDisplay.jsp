<%-- The "View: Head, Profile, Dorsal, All" menu of the images views: each choice is a link to the page's own
     address with imgView=h, p, d or a (PageScope.shot; Head when the address names none), so the caste, status and
     place of the address are kept and the choice belongs to this page alone. Until 2026-12-21 a choice was kept in
     the cookie thumbs, shared by every tab, and the page reloaded an address rebuilt without its caste. Static
     include of taxonChildImages.jsp (images.do) and taxonomicPageImages-body.jsp (taxonomicPage.do?images=true).
     Tests: tests/e2e/test_scope_from_address.py, tests/e2e/test_browser.py. --%>            <%
            // The address without imgView; it always has a query string on these pages.
            // A new shot keeps the page of the Images tab (imgPage; 2026-12-21: it went back to page 1): the names
            // listed are those with any image, the same for every shot. A new caste or status has other names and
            // starts at the first page.
            String imgViewTarget = HttpUtil.getTargetMinusParam(request, "imgView");
            String imgViewNow = org.calacademy.antweb.util.PageScope.shot(request.getParameter("imgView")); %>
            <%-- The cookie thumbs is still written, as a default for the pages that have no View menu of their own
                 (a species' specimen list, a specimen's images, search results by taxon); these two pages do not read it. --%>
            <script>function rememberThumbs(t) { try { $.cookie('thumbs', t, { path: '/', expires: 5*365 }); } catch (e) {} }</script>

             <div id="status_toggle">
 
                <div class="left">Shot:</div>
                <div id="change_thumbs" class="has_options">
                    <span id="which_view"><%= org.calacademy.antweb.util.PageScope.shotName(imgViewNow) %></span>
                    <div id="thumb_choices" class="options">
                        <ul>
                            <li><a id="img_view_h" onclick="rememberThumbs('h');" class="clean_url head" rel="nofollow" href="<%= Html.escAttr(imgViewTarget + "&imgView=h") %>">Head</a></li>
                            <li><a id="img_view_p" onclick="rememberThumbs('p');" class="clean_url profile" rel="nofollow" href="<%= Html.escAttr(imgViewTarget + "&imgView=p") %>">Profile</a></li>
                            <li><a id="img_view_d" onclick="rememberThumbs('d');" class="clean_url dorsal" rel="nofollow" href="<%= Html.escAttr(imgViewTarget + "&imgView=d") %>">Dorsal</a></li>
                            <li><a id="img_view_a" onclick="rememberThumbs('a');" class="clean_url all" rel="nofollow" href="<%= Html.escAttr(imgViewTarget + "&imgView=a") %>">All</a></li>
                        </ul>
                    </div>
                    <div class="clear"></div>
                </div>
            </div>