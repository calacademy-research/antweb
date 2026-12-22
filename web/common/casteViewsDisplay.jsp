<%-- The Caste selector of the image pages, statically included by taxonChildImages.jsp and
     taxonomicPageImages-body.jsp: links to the same page with caste= (all, male, worker, queen, other and their
     sub-castes), and Caste: linked to common/casteDisplayPage.jsp. Docs: docs/flows/taxon-pages.md. --%><%@ page import="org.calacademy.antweb.util.*" %>

<% 
// taxonomicPageImages-body.jsp is same as taxonChildImages.jsp except uses theTaxaPage instead of taxon and has images=true 
            
  // A new caste starts at the first page of the Images tab (imgPage=, 2026-12-21): another caste has other names with images.
  String casteTarget = HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, "caste"), "imgPage");
 
  String cvCaste = Caste.getCaste(request);
  String displayCaste = Caste.getShortDisplayCaste(request);
  if (Caste.DEFAULT.equals(displayCaste)) displayCaste = "All";
  //A.log("cvCaste:" + cvCaste);
%>
 
<div id="caste_toggle">
            <!-- div class="left"><img src = '<%= AntwebProps.getDomainApp() %>/image/new3.jpg' width=30></div -->
            <!-- (<img src="< %=AntwebProps.getDomainApp() % >/image/i.png" width=15>) -->
            <%-- The word Caste opens the menu, like the value beside it; the help page is behind the "?" (2026-12-21:
                 the word was the help link and only "All" opened the menu). --%>
            <div class="left"><span id="caste_label" style="cursor:pointer;">Caste:</span></div>
            <a id="caste_help" style="float:right; margin-left:6px;" href="<%= AntwebProps.getDomainApp() %>/common/casteDisplayPage.jsp" target="new" title="What the castes mean">?</a>

            <div id="change_caste" class="has_options">
                <span id="which_caste"><span style="text-transform:capitalize;"><%= displayCaste %></span></span>
                <div id="caste_choices" class="options">
                    <ul>
                        <li><a href="<%= Html.escAttr(casteTarget) + "&caste=default" %>"><span style="text-transform:capitalize;">All</span></a></li>                        
                        <li><a href="<%= Html.escAttr(casteTarget) + "&caste=male" %>"><span style="text-transform:capitalize;">Male</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=ergatoidMale" %>"><span style="text-transform:capitalize;">Ergatoid</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=alateMale" %>"><span style="text-transform:capitalize;">Alate</span></a></li>                        
                        <li><a href="<%= Html.escAttr(casteTarget) + "&caste=worker" %>"><span style="text-transform:capitalize;">Worker</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=majorSoldier" %>"><span style="text-transform:capitalize;">Major/Soldier</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=normal" %>"><span style="text-transform:capitalize;">Normal</span></a></li>                        
                        <li><a href="<%= Html.escAttr(casteTarget) + "&caste=queen" %>"><span style="text-transform:capitalize;">Queen</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=ergatoidQueen" %>"><span style="text-transform:capitalize;">Ergatoid</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=alateDealateQueen" %>"><span style="text-transform:capitalize;">Alate/Dealate</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=brachypterous" %>"><span style="text-transform:capitalize;">Brachypterous</span></a></li>                        

                        <li><a href="<%= Html.escAttr(casteTarget) + "&caste=other" %>"><span style="text-transform:capitalize;">Other</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=intercaste" %>"><span style="text-transform:capitalize;">Intercaste</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=gynandromorph" %>"><span style="text-transform:capitalize;">Gynandromorph</span></a></li>                        
                          <li>&nbsp;&nbsp;<a href="<%= Html.escAttr(casteTarget) + "&caste=larvaPupa" %>"><span style="text-transform:capitalize;">Larva/pupa</span></a></li>                        
                    </ul>
                </div>
                <div class="clear"></div>
            </div>

</div>

