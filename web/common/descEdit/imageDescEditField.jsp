<%-- Static include of overview-body.jsp (project and place overview pages), once per image field (Project Page
     Image 1 to 3, Author Image): shows the field's text; a curator who may edit (canEditDesc) also gets an [Edit]
     link, the field's history link and a form that uploads a file to descEditImageUpload.do
     (DescEditImageUploadAction, file field theFile2), and the field being edited (editField) gets the editor. Uses
     the including page's desc, thisDesc, descHeader, editField and thisPageTarget. Text in table description_edit. --%>  <%
  if (true) {
      boolean turnedOn =  true; //AntwebProps.isDevOrStageMode();
      
      if (canEditDesc || (desc.containsKey(thisDesc ))) { %>   

     <% if (canEditDesc) { %>
          <div class="aw_edit_only"><p><a name="<%= thisDesc %>"></a><h3 style="float:left;"><%= descHeader %>:</h3></div>
     <% } %>
<%      String contents = (String) desc.get(thisDesc);

        if (turnedOn && canEditDesc) { %>
       <% // They are an admin.  So display editable if this is the editField %>
       <% if (thisDesc.equals(editField)) { %>
         Click "Source" (in the new editor: the &lt;&gt; Source code button) to edit html code.  Contact <%= AntwebUtil.getAdminEmail() %> with any issues.<br>
         <div class="clear"></div><%@ include file="/common/descEdit/ckEditorMinConfigDescEditForm.jsp" %>
       <% } else { %>
         <div class="aw_edit_only">
         <p><small style="float:left; margin-top:14px; margin-left:5px;"> <a href="<%= org.calacademy.antweb.util.Html.escAttr(thisPageTarget) %>&editField=<%= thisDesc %>#<%= thisDesc %>">[Edit]</a> <%= org.calacademy.antweb.DescHistory.link(request, thisDesc, thisPageTarget) %></small><div class="clear"></div></p>
         <html:form method="POST" action='<%= org.calacademy.antweb.util.Csrf.action(request, "descEditImageUpload.do") %>' enctype="multipart/form-data"><%= org.calacademy.antweb.util.Csrf.field(request) %>
           <input type="hidden" name="homePageDirectory" value="curator" />
           <input type="hidden" name="editField" value="<%= thisDesc %>">
           <input type="hidden" name="isSaveEditField" value="true">
           <input type="hidden" name="target" value="<%= org.calacademy.antweb.util.Html.escAttr(thisPageTarget) %>">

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
   <% } else { %>
     <% /* Do nothing.  Not a curator and there is no value. */ %>
   <% } 
  } %>

