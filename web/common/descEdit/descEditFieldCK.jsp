<%-- One page-text field of a place page, statically included by overview-body.jsp once per field (uses thisDesc,
     descHeader, descNotes, desc, editField, canEditDesc, hasExtraPrivs, thisPageTarget): curators and admins
     (DescEditSafety.canEdit) get the heading with [Edit] and the history link, or the editor
     (ckEditorMinConfigProjectForm.jsp) when it is the field being edited; others see the text when there is one. The
     notes field is editable only with hasExtraPrivs. Docs: docs/flows/places.md. --%><!-- TaxonEditFieldCK.jsp. -->   
  <% 
  if (true) {
     boolean turnedOn = true; // AntwebProps.isDevOrStageMode();
     
     if (canEditDesc || (desc.containsKey(thisDesc ))) {        
       %>

     <%-- an empty field is only a tool (2026-12-11: shown with "Edit page", overview-body.jsp) --%>
     <div class="aw_desc_field<%= (canEditDesc && !desc.containsKey(thisDesc) && !thisDesc.equals(editField)) ? " aw_edit_only" : "" %>">
     <p><a name="<%= thisDesc %>"></a><h3 style="float:left;"><%= descHeader %>:</h3>
     <% if (turnedOn && canEditDesc) { 
          // A curator or admin (DescEditSafety.canEdit).  So display editable if this is the editField 
          if ((thisDesc.equals(editField)) && (!thisDesc.equals("notes") || ( hasExtraPrivs) )) { %>
         <div class="clear"></div>
         <%= descNotes %>
         <%@ include file="/common/descEdit/ckEditorMinConfigProjectForm.jsp" %>
         <% // AntwebUtil.log("include ckEditorMinConfigForm.jsp ****"); %>
       <% } else { %>
         <% if (thisDesc.equals("notes") && !hasExtraPrivs ) { %>            
         <%= (desc.get(thisDesc) != null) ? desc.get(thisDesc) : "" %>   
         <% } else { 
         %>
         <small class="aw_edit_only" style="float:left; margin-top: 1px; margin-left:5px;"> <a href="<%= org.calacademy.antweb.util.Html.escAttr(thisPageTarget) %>&editField=<%= thisDesc %>#<%= thisDesc %>">[Edit]</a> <%= org.calacademy.antweb.DescHistory.link(request, thisDesc, thisPageTarget) %></small><div class="clear"></div>
         <%= (desc.get(thisDesc) != null) ? desc.get(thisDesc) : "" %>       
         <% }
          }
        } else { %>
       <% // just output the text %>
         <%= desc.get(thisDesc) %>
     <% } %>
     </div>
   <% } else { %>
     <% /* Do nothing.  Not a curator and there is no value. */ %>
   <% } 
  } %>

