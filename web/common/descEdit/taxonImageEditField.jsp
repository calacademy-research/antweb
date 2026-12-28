<%-- Static include of taxonPage-body.jsp for the Images text field: the field's text (images curators added). A
     curator who may edit (canEditDesc) also gets an [Edit] link, the history link and a form that uploads an image
     file to descEditImageUpload.do (file field theFile2, target the taxon page), and the field being edited gets
     the editor. Uses the including page's desc, thisDesc, descHeader, editField and taxon. Text in table
     description_edit. --%><!-- TaxonImageEditField.jsp -->
  <% /* This jsp is included for each description item.
  
     accessGroup != null: if curator, allow for the editing of descriptions.
     desc.containsKey(thisDesc): If there is a description in the edit field display to user or empty to curator.
     thisDesc.equals(editField): Curator may edit one field at a time.  If it is this one, use editor.     
  */ %>   

<%     
      if (canEditDesc || (desc.containsKey(thisDesc ))) { %>   
        <% // Then we will do somesomething at least, if only a header with an empty box. %>
        <% // desc, thisDesc and utility are defined in the including jsp (taxonPage-body.jsp) %>
        <div<%= (canEditDesc && !org.calacademy.antweb.TaxonPages.hasText(desc.get(thisDesc)) && !thisDesc.equals(editField)) ? " class=\"aw_edit_only\"" : "" %>>
        <p><a name="<%= thisDesc %>"></a><h3 style="float:left;"><%= descHeader %>:</h3>

<%      String contents = (String) desc.get(thisDesc);     

        if (canEditDesc) { %>     
       <% // They are an admin.  So display editable if this is the editField %>
       <% if (thisDesc.equals(editField)) { %>
         Click "Source" (in the new editor: the &lt;&gt; Source code button) to edit html code.  Contact <%= AntwebUtil.getAdminEmail() %> with any issues.<br>       
         <div class="clear"></div><%@ include file="/common/descEdit/ckEditorMinConfigTaxonForm.jsp" %>         
       <% } else { 
              String browserParams = taxon.getBrowserParams();
              //if (AntwebProps.isDevMode()) AntwebUtil.log("taxonImageEditField.jsp taxonName:" + taxon.getTaxonName() + " browserParams:" + browserParams);       
       %>
         <p><small class="aw_edit_only" style="float:left; margin-top:14px; margin-left:5px;"> <a href="description.do?<%= org.calacademy.antweb.util.Html.escAttr(Utility.stripParams(browserParams, "editField")) %>&editField=<%= thisDesc %>#<%= thisDesc %>">[Edit]</a> <%= org.calacademy.antweb.DescHistory.link(request, thisDesc, thisPageTarget) %></small><div class="clear"></div></p>
         <div class="aw_edit_only">
         <html:form method="POST" action='<%= org.calacademy.antweb.util.Csrf.action(request, "descEditImageUpload.do") %>' enctype="multipart/form-data"><%= org.calacademy.antweb.util.Csrf.field(request) %>
           <input type="hidden" name="homePageDirectory" value="curator" />
<input type="hidden" name="editField" value="images">
<input type="hidden" name="isSaveEditField" value="true">
<input type="hidden" name="rank" value="<%= org.calacademy.antweb.util.Html.escAttr(taxon.getRank()) %>">
<input type="hidden" name="name" value="<%= org.calacademy.antweb.util.Html.escAttr(taxon.getName()) %>">
<input type="hidden" name="target" value="description.do?<%= org.calacademy.antweb.util.Html.escAttr(Utility.stripParams(browserParams, "editField")) %>">
<%-- No copy of the field's text: the server adds the image to the text stored at that moment. --%>

           <span class="float:left;"><html:file property="theFile2" /></span>
           <input type="submit" class="tool_label"  style="float:none;" value="Submit">
           <div class="clear"></div>
         </html:form>
         </div>
         <%= (contents != null) ? contents : "" %>       
       <% } %>       
     <% } else { %>
       <% // just output the text %>
         <%= contents %>
     <% } %>
     </div>
   <% } else { %>
     <% /* Do nothing.  Not a curator and there is no value. */ %>
   <% } %>

