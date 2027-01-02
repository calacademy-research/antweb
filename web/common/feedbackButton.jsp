<%-- The Feedback button of the tool pages (Brian Fisher, 2026-12-19): statically included by
     search/searchSummary.jsp, at the right end of the Searched line of every result view of a search (lists, View
     images, Compare images, map, field guide; since 22 Dec 2026, before under the tool bar, search/compareImagesLink.jsp).
     Since 23 Dec 2026 also on taxon and specimen pages, at the right end of the heading row (common/pageFeedback.jsp,
     which hands the form the page's taxon or specimen code). Never include it twice in one page: its ids are single.
     A small link opens a form: useful (yes, no), an optional comment and email, the human check (Turnstile, loaded
     only when the form opens); it posts to feedback.do (FeedbackAction) and says thank you. Signed-in users send
     the CSRF token (SessionRequestFilter); visitors get no session from this page. Uses Html, Turnstile, Csrf,
     LoginMgr (org.calacademy.antweb.util.*). Tests: tests/e2e/test_feedback.py. --%>
<% request.setAttribute(org.calacademy.antweb.util.PageTools.FORM_DRAWN, Boolean.TRUE);   // so the layout adds no second form (common/pageAmiss.jsp) %>
<style>
#fb_open { font: inherit; font-size: 13px; background: none; border: 1px solid #556b83; color: #253035; border-radius: 14px; padding: 3px 12px; cursor: pointer; }
#fb_dialog { box-sizing: border-box; max-width: 440px; width: calc(100% - 32px); border: 1px solid #9aa6b2; border-radius: 8px; padding: 18px 20px; }
#fb_dialog::backdrop { background: rgba(0,0,0,.35); }
#fb_dialog h2 { margin: 0 0 10px; font-size: 18px; }
#fb_dialog fieldset { border: 0; padding: 0; margin: 0 0 10px; display: flex; gap: 16px; }
#fb_dialog label.fb_block { display: block; margin: 8px 0 2px; font-size: 14px; }
#fb_dialog textarea, #fb_dialog input[type=email] { width: 100%; box-sizing: border-box; font: inherit; font-size: 14px; padding: 6px; border: 1px solid #9aa6b2; border-radius: 4px; background: #fff; min-height: 34px; }
#fb_dialog .fb_actions { display: flex; gap: 10px; justify-content: flex-end; margin-top: 12px; }
#fb_dialog .fb_actions button { font: inherit; padding: 7px 14px; border-radius: 5px; border: 1px solid #556b83; background: #fff; cursor: pointer; }
#fb_dialog .fb_actions button[type=submit] { background: #556b83; color: #fff; }
.fb_no_pill #fb_open { display: none; }
#fb_msg { font-size: 14px; color: #b00020; min-height: 1em; }
</style>
<button type="button" id="fb_open">Feedback</button>
<dialog id="fb_dialog" aria-labelledby="fb_title">
  <form id="fb_form" method="post" action="<%= org.calacademy.antweb.util.AntwebProps.getDomainApp() %>/feedback.do">
    <h2 id="fb_title">Was this page useful?</h2>
    <%-- a report of something amiss (the link "See something amiss? Let us know.", D-743): this choice, never shown --%>
    <input type="radio" name="verdict" value="err" id="fb_err" hidden>
    <fieldset id="fb_useful">
      <legend style="position:absolute;left:-9999px">Useful</legend>
      <label><input type="radio" name="verdict" value="yes" required> Yes</label>
      <label><input type="radio" name="verdict" value="no"> No</label>
    </fieldset>
    <label class="fb_block" for="fb_comment" id="fb_comment_label">What worked, what was missing? (optional)</label>
    <textarea id="fb_comment" name="comment" rows="4" maxlength="<%= org.calacademy.antweb.util.Feedback.COMMENT_MAX %>"></textarea>
    <label class="fb_block" for="fb_email">Your email, if you would like a reply (optional)</label>
    <input type="email" id="fb_email" name="email" maxlength="<%= org.calacademy.antweb.util.Feedback.EMAIL_MAX %>">
    <input type="hidden" name="page" id="fb_page">
    <input type="hidden" name="output" id="fb_output">
    <input type="hidden" name="resultRank" id="fb_rank">
    <input type="hidden" name="pageRank" id="fb_pageRank">
    <input type="hidden" name="pageTaxon" id="fb_pageTaxon">
    <input type="hidden" name="pageCode" id="fb_pageCode">
<% if (org.calacademy.antweb.util.LoginMgr.getLogin(request) != null) { %>    <%= org.calacademy.antweb.util.Csrf.field(request) %>
<% } %>
<% if (org.calacademy.antweb.util.Turnstile.isEnabled()) { %>    <div id="fb_turnstile" data-sitekey="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Turnstile.getSiteKey()) %>" style="margin-top:10px"></div>
<% } %>
    <p id="fb_msg" role="status"></p>
    <div class="fb_actions">
      <button type="button" id="fb_cancel">Cancel</button>
      <button type="submit">Send</button>
    </div>
  </form>
  <div id="fb_done" hidden><h2>Thank you</h2><p id="fb_thanks"></p></div>
</dialog>
<script>
(function () {
  var dlg = document.getElementById('fb_dialog'), form = document.getElementById('fb_form'), msg = document.getElementById('fb_msg');
  var ts = document.getElementById('fb_turnstile'), tsLoaded = false;
  var fbReport = false;
  // The form as a report of something amiss, or as the answer "was this page useful" (the Feedback button).
  function fbMode(report) {
    fbReport = report;
    var title = document.getElementById('fb_title'), label = document.getElementById('fb_comment_label'),
        useful = document.getElementById('fb_useful'), err = document.getElementById('fb_err'), comment = document.getElementById('fb_comment');
    title.textContent = report ? 'What is amiss on this page?' : 'Was this page useful?';
    label.textContent = report ? 'What is wrong, and what should it be?' : 'What worked, what was missing? (optional)';
    useful.hidden = report;
    useful.style.display = report ? 'none' : '';
    err.checked = report;
    if (!report) { var picked = form.querySelector('input[name=verdict]:checked'); if (picked && picked.value === 'err') picked.checked = false; }
    comment.required = report;
  }
  function fbShow(report) {
    // a second answer on the same page: the form again, empty (the form is kept after an answer, 2026-12-29)
    form.hidden = false; document.getElementById('fb_done').hidden = true; msg.textContent = '';
    fbMode(report);
    document.getElementById('fb_page').value = location.pathname;
    // which view of a search this is (its output and resultRank only; the rest of the query is not sent)
    var fbQuery = new URLSearchParams(location.search);
    document.getElementById('fb_output').value = fbQuery.get('output') || '';
    document.getElementById('fb_rank').value = fbQuery.get('resultRank') || '';
    // a taxon or specimen page: what the page itself says it shows (common/pageFeedback.jsp), not the address
    var fbBox = document.getElementById('page_feedback');
    document.getElementById('fb_pageRank').value = (fbBox && fbBox.getAttribute('data-fb-rank')) || '';
    document.getElementById('fb_pageTaxon').value = (fbBox && fbBox.getAttribute('data-fb-taxon')) || '';
    document.getElementById('fb_pageCode').value = (fbBox && fbBox.getAttribute('data-fb-code')) || '';
    if (ts && !tsLoaded) {   // the human check only when someone opens the form
      tsLoaded = true;
      var s = document.createElement('script');
      s.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?onload=fbTurnstile';
      window.fbTurnstile = function () { window.turnstile.render(ts, { sitekey: ts.getAttribute('data-sitekey') }); };
      document.head.appendChild(s);
    }
    if (dlg.showModal) dlg.showModal(); else dlg.setAttribute('open', '');
  }
  document.getElementById('fb_open').addEventListener('click', function () { fbShow(false); });
  // the Feedback button of the page controls (common/feedbackTool.jsp), on a page whose own button is hidden
  document.addEventListener('click', function (e) {
    if (e.target && e.target.closest && e.target.closest('.fb-open')) fbShow(false);
  });
  // "See something amiss? Let us know." anywhere on the page opens this form as a report; without this script
  // the link is still the old email link.
  document.addEventListener('click', function (e) {
    var a = e.target && e.target.closest ? e.target.closest('a.amiss-report') : null;
    if (!a) return;
    e.preventDefault();
    fbShow(true);
  });
  document.getElementById('fb_cancel').addEventListener('click', function () { dlg.close ? dlg.close() : dlg.removeAttribute('open'); });
  form.addEventListener('submit', function (e) {
    e.preventDefault();
    msg.style.color = '#555';
    msg.textContent = 'Sending\u2026';
    fetch(form.action, { method: 'POST', body: new URLSearchParams(new FormData(form)), credentials: 'same-origin' })
      .then(function (r) { return r.json(); })
      .then(function (d) {
        if (d.ok) {
          document.getElementById('fb_thanks').textContent = fbReport ? 'Your report is recorded and goes to the people who look after this page.'
            : 'Your answer helps us decide what to improve.';
          form.reset(); form.hidden = true; document.getElementById('fb_done').hidden = false;
          if (window.turnstile && ts) window.turnstile.reset();
          setTimeout(function () { dlg.close ? dlg.close() : dlg.removeAttribute('open'); }, 1800);
        } else { msg.style.color = '#b00020'; msg.textContent = d.error || 'Not sent.'; if (window.turnstile && ts) window.turnstile.reset(); }
      })
      .catch(function () { msg.style.color = '#b00020'; msg.textContent = 'Not sent: no answer from the site. Please try again.'; });
  });
})();
</script>
