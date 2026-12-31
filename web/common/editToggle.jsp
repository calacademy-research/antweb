<%-- Static include of overview-body.jsp, taxonPage-body.jsp and specimen-body.jsp, and since 2026-12-29 of
     taxonomicPage-body.jsp (Edit Species List), bigPicture-body.jsp (Delete) and overviews-body.jsp (Admin Note), so
     that curator tools are behind one switch everywhere (D-745): logged-in viewers see the page as
     visitors do (Brian Fisher 2026-12-11: "the logged in viewer sees an ugly screen ... click edit and the edit view is
     shown"; D-120; taxon and specimen pages since 2026-12-28). "Edit page" shows the tools (class aw_edit_only: Admin and
     Curator Information, [Edit] and history links, empty fields, image upload forms); the choice is kept per viewer, one
     for all kinds of page (localStorage). The page opens editing when a field is open in the editor. Only hides:
     the server checks are those of each tool. Uses the including page's canEditDesc, accessLogin and editField.
     Test: tests/unit/test_place_edit_toggle.py. --%>
<%  boolean awEditForced = !"none".equals(editField);
    // A page whose only tools are for some viewers says so itself (request attribute awEditOnlyIf, a Boolean: the image
    // page's Delete, a list's Edit Species List, the Admin Note of the lists of places; Brian Fisher 2026-12-29 18:13,
    // D-745): no button for a viewer it would show nothing to.
    boolean awCanEdit = request.getAttribute("awEditOnlyIf") != null ? Boolean.TRUE.equals(request.getAttribute("awEditOnlyIf")) : (canEditDesc || LoginMgr.isCurator(request) || LoginMgr.isAdmin(accessLogin));
    String awEditStrip = request.getAttribute("awEditStrip") instanceof String ? (String) request.getAttribute("awEditStrip") : "Editing tools are shown: [Edit] links, Admin and Curator Information, empty fields."; %>
<style>
#aw_edit_toggle { float: right; margin: -4px 0 6px 10px; padding: 5px 14px; border: 1px solid #2a6db0; border-radius: 16px; background: #fff; color: #1d4f80; font: inherit; font-size: 13px; font-weight: bold; cursor: pointer; }
body.aw-editing #aw_edit_toggle { background: #2a6db0; color: #fff; }
#aw_edit_strip { display: none; clear: both; margin: 4px 0 8px; padding: 6px 10px; background: #fff4d6; border: 1px solid #e0b84a; border-radius: 4px; font-size: 13px; }
body.aw-editing #aw_edit_strip { display: block; }
</style>
<% if (awCanEdit) { %>
<%-- written only with the button: a viewer without it has no way to show what the rule hides --%>
<style>
body:not(.aw-editing) .aw_edit_only { display: none !important; }
</style>
<button type="button" id="aw_edit_toggle" aria-pressed="false">Edit page</button>
<div id="aw_edit_strip"><%= org.calacademy.antweb.util.Html.esc(awEditStrip) %> <a href="#" id="aw_edit_done">Done editing</a></div>
<script>
(function () {
  var KEY = 'aw.placeEdit', forced = <%= awEditForced ? "true" : "false" %>, on = forced;
  try { if (!forced) on = localStorage.getItem(KEY) === '1'; } catch (e) {}
  var btn = document.getElementById('aw_edit_toggle');
  function apply() {
    document.body.classList.toggle('aw-editing', on);
    btn.textContent = on ? 'Done editing' : 'Edit page';
    btn.setAttribute('aria-pressed', on ? 'true' : 'false');
  }
  function flip(e) { if (e) e.preventDefault(); on = !on; try { localStorage.setItem(KEY, on ? '1' : '0'); } catch (err) {} apply(); }
  btn.addEventListener('click', flip);
  document.getElementById('aw_edit_done').addEventListener('click', flip);
  apply();
})();
</script>
<% } %>
<%  // the two attributes are of the page that set them: a later include of this file in the same request starts afresh
    request.removeAttribute("awEditOnlyIf");
    request.removeAttribute("awEditStrip"); %>
