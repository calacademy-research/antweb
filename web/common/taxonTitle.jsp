<%-- The h1 title of taxon and specimen pages: rank and name (a dagger for fossils), for a specimen also its taxon
     name (in italics from genus rank down, SciName), then author and date, the status icon (statusDisplayTitle.jsp) and the type specimen icon. Static include
     of taxonPage-body, showBrowse-body, imagePage-body, specimen-body, specimenImages-body, homonymPage-body,
     oneView-body, dynamicMap-body and mapComparison-body. Uses the including page's taxon and dagger. --%><!-- taxonTitle.jsp -->
<br>
<!-- functionality unnecessarily replicated in specimen-body.jsp --> 
<h1><%
   boolean isType = taxon.getIsType();

if (taxon.getRank() != null) { // Otherwise SkipIt

   if (Utility.notBlank(taxon.getFullName())) {
     if (taxon instanceof Specimen) {
       String headerTitle = new Formatter().capitalizeFirstLetter(taxon.getRank()) + ": " + taxon.getPrettyName();
       //A.log("taxonTitle:" + headerTitle);
       %>
       <%= headerTitle %>
<%   } else { %>
       <%= new Formatter().capitalizeFirstLetter(taxon.getRank()) %>: <%= dagger %><%= org.calacademy.antweb.util.SciName.html(taxon.getRank(), taxon.getPrettyName()) %>
<%   }
   } else {
     String target = HttpUtil.getTarget(request);
     AntwebUtil.log("taxonTitle.jsp isBlank fullName:" + taxon.getFullName() + " taxonName:" + taxon.getTaxonName() + " target:" + target);
     if (target.contains(".jsp")) {
       AntwebUtil.log("taxonTitle.jsp isStaticCall error target:" + target);
       out.println("IsStatic Call Error.");
       return;
     }
   }

   if (taxon instanceof Specimen) {
	 Specimen specimenTaxon = (Specimen) taxon;
	 //A.log("taxonTitle.jsp specimenTaxon subgenus:" + specimenTaxon.getSubgenus() + " prettyName:" + specimenTaxon.getTaxonPrettyName());
	 %>
	 <%= dagger %><%= org.calacademy.antweb.util.SciName.specimenHtml(specimenTaxon.getGenus(), specimenTaxon.getTaxonPrettyName()) %> <%    
	 isType = specimenTaxon.getIsType();
   } 
 
   if (taxon.getAuthorDate() != null) {  %> 
	  <font size=2>&nbsp;&nbsp;<%= taxon.getAuthorDate() %>&nbsp;</font>
<%   }
   // A.log("taxonTitle.jsp taxonPrettyName:" + taxon.getPrettyName() + " class:" + taxon.getClass()); 

%>
<%@include file="/common/statusDisplayTitle.jsp" %>
<%

 // A specimen's type status is the labelled badge under its title (SpecimenShow.typeBadge); the T here had no legend.
 if (isType && !(taxon instanceof Specimen)) { %>
<a href='<%= AntwebProps.getDomainApp() %>/statusDisplayPage.do#type' target="new">
<img src="<%= AntwebProps.getDomainApp() %>/image/has_type_status_icon.png" title="Has type specimen records (name-bearing types or other type material)">
</a>
<% }

} // End SkipIt

%>
</h1>