"""Managing the Feedback answers on feedback.do (Brian Fisher, 2026-12-23): each answer has a status (New, In
progress, Done, No action) with a note; the list opens on what is open; administrators see the number of New
answers as a red badge on the Curate page and beside Curate in the header; feedback.do?format=tsv gives the open
answers as lines.

Staging only, as an administrator (the test account). Nothing is inserted (an answer needs the human check). When
at least one New answer exists, one is set to In progress with a note and then reopened: it is New again, but its
status line then names the test account. The rules: test/.../util/FeedbackStatusTest.java, FeedbackStatusDbTest.java;
the wiring: tests/unit/test_feedback_management.py.
"""
import re

from antweb import BASE_URL, TIMEOUT, new_session
from staging_accounts import login, needs

NOTE = "e2e test_feedback_management"


def _get(session, path):
    r = session.get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r


def _rows(html):
    """{id: status} of the rows the list shows, in the page's order."""
    return dict((int(i), s) for i, s in re.findall(r'<tr id="fb-(\d+)" data-status="(\w+)"', html))


def _number(html, element_id):
    m = re.search(r'id="%s"[^>]*>([\d,]+)<' % element_id, html)
    assert m, "no " + element_id
    return int(m.group(1).replace(",", ""))


def _badge(html, before):
    """The number in the red badge that follows `before` (0 when there is no badge there)."""
    m = re.search(re.escape(before) + r'\s*<span class="fb-new-badge"[^>]*aria-label="([\d,]+) new answers?"[^>]*>([\d,]+)</span>', html)
    if not m:
        return 0
    assert m.group(1) == m.group(2), m.group(0)
    return int(m.group(2).replace(",", ""))


def test_visitors_get_neither_the_list_nor_the_export_nor_a_badge():
    s = new_session()
    for path in ("/feedback.do", "/feedback.do?tab=all", "/feedback.do?format=tsv"):
        r = s.get(BASE_URL + path, timeout=TIMEOUT)
        assert 'id="feedback-table"' not in r.text and "id\tcreated\tstatus" not in r.text, path
    assert "fb-new-badge" not in s.get(BASE_URL + "/", timeout=max(TIMEOUT, 120)).text


def test_a_visitor_cannot_set_a_status():
    r = new_session().post(BASE_URL + "/feedback.do", data={"op": "status", "id": "1", "status": "done", "note": NOTE},
                           timeout=TIMEOUT)
    assert 'id="feedback-table"' not in r.text and NOTE not in r.text


@needs("admin")
def test_the_list_opens_on_what_is_open_and_has_the_four_tabs():
    s, _token, _lid = login("admin")
    html = _get(s, "/feedback.do").text
    assert 'id="feedback-tabs"' in html
    for tab in ("open", "done", "noaction", "all"):
        assert 'id="fb-tab-%s"' % tab in html, tab
    assert re.search(r'id="fb-tab-open"[^>]*aria-current="page"', html), "Open is not the default tab"
    rows = _rows(html)
    assert all(status in ("new", "progress") for status in rows.values()), rows
    assert _number(html, "fb-open-count") == _number(html, "fb-new-count") + _number(html, "fb-progress-count")
    assert "New means no administrator has set a status yet" in html
    assert "Mark all" not in html
    for tab, allowed in (("done", {"done"}), ("noaction", {"noaction"}), ("all", {"new", "progress", "done", "noaction"})):
        page = _get(s, "/feedback.do?tab=" + tab).text
        assert re.search(r'id="fb-tab-%s"[^>]*aria-current="page"' % tab, page), tab
        assert set(_rows(page).values()) <= allowed, (tab, _rows(page))


@needs("admin")
def test_the_badges_show_the_number_of_new_answers():
    s, _token, _lid = login("admin")
    new = _number(_get(s, "/feedback.do").text, "fb-new-count")
    curate = _get(s, "/curate.do").text
    assert _badge(curate, '/feedback.do">Feedback</a>') == new, "the Curate page's badge"
    home = _get(s, "/").text
    assert _badge(home, '/curate.do">Curate</a>') == new, "the header's badge"


@needs("admin")
def test_the_export_is_the_open_answers_as_lines():
    s, _token, _lid = login("admin")
    r = _get(s, "/feedback.do?format=tsv")
    assert r.headers.get("Content-Type", "").startswith("text/plain"), r.headers.get("Content-Type")
    lines = r.text.split("\n")
    assert lines[0] == "id\tcreated\tstatus\tverdict\tpage\tfrom\tcomment", lines[0]
    assert "<" not in lines[0] and "<html" not in r.text.lower()
    body = [line for line in lines[1:] if line]
    assert len(body) == _number(_get(s, "/feedback.do").text, "fb-open-count") or len(body) == 500
    for line in body:
        fields = line.split("\t")
        assert len(fields) == 7 and fields[0].isdigit() and fields[2] in ("new", "progress"), line


@needs("admin")
def test_a_status_is_set_with_a_note_and_reopened():
    s, token, _lid = login("admin")
    html = _get(s, "/feedback.do").text
    new_ids = [i for i, status in _rows(html).items() if status == "new"]
    if not new_ids:
        import pytest
        pytest.skip("no New answer on staging to change (an answer cannot be inserted: the human check)")
    fid = new_ids[0]
    new_before = _number(html, "fb-new-count")
    # never by a GET
    _get(s, "/feedback.do?op=status&id=%d&status=done&note=x" % fid)
    assert _rows(_get(s, "/feedback.do").text).get(fid) == "new", "a GET changed the status"
    # not without the form's token
    r = s.post(BASE_URL + "/feedback.do", data={"op": "status", "id": fid, "status": "progress", "note": NOTE}, timeout=TIMEOUT)
    assert r.status_code == 403, r.status_code
    try:
        r = s.post(BASE_URL + "/feedback.do", data={"op": "status", "id": fid, "status": "progress", "note": NOTE + " <b>&",
                                                    "tab": "open", "_csrf": token}, timeout=TIMEOUT)
        assert r.status_code == 200, r.status_code
        assert "tab=open" in r.url, "the page did not come back to its tab: " + r.url
        assert _rows(r.text).get(fid) == "progress", _rows(r.text).get(fid)
        row = re.search(r'<tr id="fb-%d" .*?</tr>' % fid, r.text, re.S).group(0)
        assert NOTE + " &lt;b&gt;&amp;" in row and "<b>&" not in row, "the note is not escaped"
        assert _number(r.text, "fb-new-count") == new_before - 1
        assert _badge(_get(s, "/curate.do").text, '/feedback.do">Feedback</a>') == new_before - 1, "the badge did not follow"
        # only what the buttons offer: Done answers are reopened first, an unknown status is refused
        bad = s.post(BASE_URL + "/feedback.do", data={"op": "status", "id": fid, "status": "closed", "tab": "open", "_csrf": token}, timeout=TIMEOUT)
        assert _rows(bad.text).get(fid) == "progress"
    finally:
        r = s.post(BASE_URL + "/feedback.do", data={"op": "status", "id": fid, "status": "new", "note": "", "tab": "open",
                                                    "_csrf": token}, timeout=TIMEOUT)
    assert _rows(r.text).get(fid) == "new", "the answer was not reopened"
    assert _number(r.text, "fb-new-count") == new_before
