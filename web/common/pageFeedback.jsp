<%-- The Feedback pill of a taxon page or a specimen page (Brian Fisher said yes, 23 Dec 2026): the pill and dialog
     of the result views (common/feedbackButton.jsp), at the right end of the heading row. A right float after the
     title and the tabs (both float left), so neither moves; on a narrow screen it wraps under them. Statically
     included, once a page, by taxonPage-body.jsp, showBrowse-body.jsp, imagePage-body.jsp, dynamicMap-body.jsp
     (the map of a taxon and the map of a specimen; never beside the Searched line of a search, which has the
     pill already), specimen-body.jsp, specimenImages-body.jsp and bigPicture-body.jsp, before View in AntCat and
     before the row's clearing div. Uses the including page's taxon (a Specimen on the pages of a specimen): the
     box carries its rank and catalogue name, or the specimen's code (Feedback.pageData, checked and escaped), which
     the form sends with the answer; the address's query is never sent. The stored page then reads
     "/description.do (species: Mystrium rogeri, tab Images)" or "/specimen.do (CASENT0172015)" (Feedback.pageText).
     Tests: FeedbackTest, tests/unit/test_feedback_on_taxon_and_specimen_pages.py, tests/e2e/test_feedback.py,
     tests/e2e/test_browser.py. --%><div id="page_feedback" style="float:right; margin:3px 0 0 12px; max-width:100%;"<%= org.calacademy.antweb.util.Feedback.pageData(
       taxon == null || taxon instanceof org.calacademy.antweb.Specimen ? null : taxon.getRank(),
       taxon == null || taxon instanceof org.calacademy.antweb.Specimen ? null : taxon.getPrettyName(),
       taxon instanceof org.calacademy.antweb.Specimen ? taxon.getCode() : null) %>><%@ include file="/common/feedbackButton.jsp" %></div>
