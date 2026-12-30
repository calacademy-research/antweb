<%-- The switch "Pick images" of a species' Images tab (static include of taxonChildImages.jsp, beside Fourth image;
     Brian Fisher 2026-12-29 06:22: "pick is not the same as edit", 06:25 yes to the proposal; D-740): a curator sees the
     page as a visitor does; "Pick images" shows the Pick and Unpick buttons of the rows (class aw_pick_only,
     taxonChildImageSet.jsp), "Done picking" hides them again. Off whenever the page is opened; it stays on only for the
     reload that follows a Pick or Unpick, so several can be picked in a row. The button appears only when the page has
     something to pick. Only hides: defaultSpecimen.do checks the curator and the form token as before.
     Test: tests/unit/test_pick_switch.py. --%>
<% if (LoginMgr.isCurator(request)) { %>
<style>
body:not(.aw-picking) .aw_pick_only { display: none !important; }
#aw_pick_toggle { display: none; margin: 2px 0 6px 10px; padding: 4px 12px; border: 1px solid #2a6db0; border-radius: 16px; background: #fff; color: #1d4f80; font: inherit; font-size: 13px; font-weight: bold; cursor: pointer; }
body.aw-picking #aw_pick_toggle { background: #2a6db0; color: #fff; }
</style>
<button type="button" id="aw_pick_toggle" aria-pressed="false">Pick images</button>
<script>
(function () {
  var KEY = 'aw.pickKeep', on = false;
  // the mark holds the time of the Pick: it counts only for a page opened within a minute of it (a Pick that did not
  // come back to this page must not switch a later page on; review of #562)
  try { var at = parseInt(sessionStorage.getItem(KEY), 10); sessionStorage.removeItem(KEY); on = at > 0 && Date.now() - at >= 0 && Date.now() - at < 60000; } catch (e) {}
  var btn = document.getElementById('aw_pick_toggle');
  function apply() {
    document.body.classList.toggle('aw-picking', on);
    btn.textContent = on ? 'Done picking' : 'Pick images';
    btn.setAttribute('aria-pressed', on ? 'true' : 'false');
  }
  btn.addEventListener('click', function () { on = !on; apply(); });
  // the page comes back after a Pick or Unpick: keep the switch on for that one reload
  document.addEventListener('submit', function (e) {
    var t = e.target;
    if (on && t && t.closest && t.closest('.aw_pick_only')) { try { sessionStorage.setItem(KEY, String(Date.now())); } catch (err) {} }
  }, true);
  function show() { if (document.querySelector('.aw_pick_only')) btn.style.display = 'inline-block'; }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', show); else show();
  apply();
})();
</script>
<% } %>
