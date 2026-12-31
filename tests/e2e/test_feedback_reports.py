"""Reports of something amiss (Brian Fisher, 2026-12-29, decision D-743).

The link reads "See something amiss? Let us know." and opens the feedback form as a report; the report is kept with the
upload group of its record and that group's curator is told by email. A curator sees and closes the reports of the own
upload group only; administrators see everything. A report cannot be sent by a test (the human check), so the saving,
the group and the notice are covered by FeedbackReportTest and FeedbackReportDbTest; here: the pages, the form's own
check, and who gets the list.
"""
import re

from antweb import BASE_URL, TIMEOUT, new_session
from staging_accounts import login, needs

LINK = re.compile(r'<a id="amiss-report" class="amiss-report" href="([^"]+)">See something amiss\? Let us know\.</a>')


def _page(session, path):
    r = session.get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _specimen_page(session):
    from public_pages import imaged_specimen
    code = imaged_specimen()
    return code, _page(session, "/specimen.do?code=" + code)


def test_the_link_opens_the_form_on_a_specimen_its_collection_and_its_locality():
    s = new_session()
    code, page = _specimen_page(s)
    paths = {"specimen": None}
    for kind, pattern in (("collection", r'href="[^"]*?(/collection\.do\?name=[^"&]+)"'), ("locality", r'href="[^"]*?(/locality\.do\?code=[^"&]+)"')):
        m = re.search(pattern, page)
        if m:
            paths[kind] = m.group(1).replace("&amp;", "&")
    seen = []
    for kind, path in paths.items():
        html = page if path is None else _page(s, path)
        assert "Send us an email" not in html, kind + ": the old words"
        assert len(LINK.findall(html)) == 1, kind + ": not exactly one link"
        # the form the link opens is on the page, once, with the choice of a report
        assert html.count('id="fb_dialog"') == 1 and html.count('<input type="radio" name="verdict" value="err" id="fb_err" hidden>') == 1, kind
        assert re.search(r'id="page_feedback"[^>]* data-fb-code="[A-Za-z0-9._:-]+"', html), kind + ": the page does not hand the form its code"
        if kind != "specimen":
            assert re.search(r'<div id="page_feedback" class="fb_no_pill"', html), kind + ": a second Feedback button"
        seen.append(kind)
    assert "specimen" in seen and len(seen) >= 2, "no collection or locality page was reached from the specimen: %s" % seen
    # without the script the link is still the old email link, with the page in its text
    assert LINK.search(page).group(1).startswith("mailto:")


def test_the_link_is_on_taxon_pages_too():
    html = _page(new_session(), "/description.do?subfamily=dorylinae&genus=eburopone&rank=genus")
    assert "Send us an email" not in html
    assert 'class="amiss-report"' in html and "See something amiss? Let us know.</a>" in html
    assert html.count('id="fb_dialog"') == 1


def test_a_report_needs_its_words_before_anything_else():
    r = new_session().post(BASE_URL + "/feedback.do", data={"verdict": "err", "comment": "  ", "page": "/specimen.do", "pageCode": "casent0000000"},
                           timeout=TIMEOUT)
    assert r.status_code == 200 and r.json() == {"error": "Please say what is amiss."}, r.text[:200]
    # with words the human check comes next: a test cannot pass it, so nothing is saved and nobody is mailed
    r = new_session().post(BASE_URL + "/feedback.do", data={"verdict": "err", "comment": "e2e: never saved", "page": "/specimen.do",
                                                            "pageCode": "casent0000000"}, timeout=TIMEOUT)
    assert r.status_code == 200 and "error" in r.json() and "ok" not in r.json(), r.text[:200]


@needs("uploader")
def test_a_curator_gets_the_reports_of_the_own_group_and_nothing_else():
    s, token, _lid = login("uploader")
    r = s.get(BASE_URL + "/feedback.do", timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, r.status_code
    assert 'id="feedback-own-group"' in r.text, "the curator is not told what the list holds"
    rows = re.findall(r'<tr id="fb-(\d+)" data-status="\w+"><td>[^<]*</td><td>([^<]*)</td>', r.text)
    assert all(verdict == "report" for _i, verdict in rows), "an answer about the site is in a curator's list: %s" % rows[:3]
    for tab in ("done", "noaction", "all"):
        t = s.get(BASE_URL + "/feedback.do?tab=" + tab, timeout=max(TIMEOUT, 120))
        assert t.status_code == 200 and "<title>Feedback" in t.text and "id\tcreated\tstatus" not in t.text, tab
        assert all(v == "report" for _i, v in re.findall(r'<tr id="fb-(\d+)" data-status="\w+"><td>[^<]*</td><td>([^<]*)</td>', t.text)), tab
    # the export stays the administrator's
    tsv = s.get(BASE_URL + "/feedback.do?format=tsv", timeout=TIMEOUT)
    assert "id\tcreated\tstatus" not in tsv.text
    # the link is on the Curate page, under Your uploads
    assert '/feedback.do">Reports of something amiss</a>' in s.get(BASE_URL + "/curate.do", timeout=max(TIMEOUT, 120)).text


@needs("uploader")
@needs("admin")
def test_a_curator_cannot_close_what_is_not_a_report_of_the_own_group():
    admin, _t, _l = login("admin")
    html = admin.get(BASE_URL + "/feedback.do?tab=all", timeout=max(TIMEOUT, 120)).text
    others = re.findall(r'<tr id="fb-(\d+)" data-status="(\w+)"><td>[^<]*</td><td>(?:yes|no)</td>', html)
    if not others:
        import pytest
        pytest.skip("no answer about the site on staging to try")
    fid, status = others[0]
    target = "noaction" if status in ("new", "progress") else "new"
    s, token, _lid = login("uploader")
    r = s.post(BASE_URL + "/feedback.do", data={"op": "status", "id": fid, "status": target, "note": "e2e: must not be saved", "tab": "all",
                                                "_csrf": token}, timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    assert "Nothing changed: That answer was not found." in r.text, "the curator was not told that there is no such answer"
    after = admin.get(BASE_URL + "/feedback.do?tab=all", timeout=max(TIMEOUT, 120)).text
    assert re.search(r'<tr id="fb-%s" data-status="%s"' % (fid, status), after), "a curator changed an answer of the administrator's list"
    assert "e2e: must not be saved" not in after


def test_a_visitor_gets_no_list():
    r = new_session().get(BASE_URL + "/feedback.do", timeout=TIMEOUT)
    assert 'id="feedback-table"' not in r.text and 'id="feedback-own-group"' not in r.text
