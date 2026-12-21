<%-- The overlay Cite this page opens (common/citeTool.jsp): the citation for print (common/citeInclude.jsp) and for
     the web. Static include of common/siteNav.jsp. --%>  <div id="citation_overlay">
	  <div id="citation_info_overlay">
		  <div class="left"><h3>Citing AntWeb</h3></div><div class="right" id="close_citation_overlay">X</div>
		  <div class="clear"></div>
		  <p>To cite this page, please use the following:</p>
		  <p><b>&middot; For print:</b> &nbsp;&nbsp;&nbsp;&nbsp;<jsp:include page="/common/citeInclude.jsp" flush="true"/>					  
		  <p><b>&middot; For web:</b> <span id="cite_web"></span></p>
		  <p><span id="cite_copyright"></span></p>
	  </div>
  </div>
  <div class="clear"></div>
