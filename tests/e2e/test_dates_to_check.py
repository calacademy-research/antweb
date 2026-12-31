"""Dates of 1905 to check (datesToCheck.do, DatesToCheckAction; Brian Fisher, 2026-12-29, D-742).

Dates of 1905 that a spreadsheet may have made from a year (D-690), the likeliest wrong first, with the mark
"Checked, right": a marked date is not listed in the upload report again unless it changes. Data and the rule:
test/org/calacademy/antweb/upload/CheckedDatesDbTest.java and CheckedDatesTest.java.

Live checks: an anonymous visitor is asked to log in; on staging a curator gets the own group only, an administrator
picks a group, the download has every column, and a mark can be set and taken back (staging only: it writes one row of
the table of marks and removes it; no specimen is changed). Skipped where the page is not deployed yet.
"""
import re
from html import unescape

import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, login, needs

HEADER = ("code\ttaxon_name\tdate_field\tdate\tdate_in_file\tyear_it_may_be\tis_it_wrong\treason\tcollected_by\t"
          "determined_by\tcountry\tadm1\tchecked_right_by\tchecked_on")
CAS = 1


def _deployed(outcome):
    if outcome.category == "not_found":
        pytest.skip("datesToCheck.do is not deployed on this server yet")


def test_page_needs_login():
    outcome = get(new_session(), "/datesToCheck.do")
    _deployed(outcome)
    assert outcome.category == "login", outcome


def _page(session, query=""):
    r = session.get(BASE_URL + "/datesToCheck.do" + query, timeout=120)
    outcome = classify(r)
    _deployed(outcome)
    assert outcome.category == "ok", outcome
    assert "What this shows:" in r.text, "the page explains itself (report-help box)"
    return r.text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("uploader")
def test_curator_sees_own_group_only():
    s, _token, _id = login("uploader")
    text = _page(s, f"?groupId={CAS}")
    assert 'id="dates-filter"' not in text, "curators get no group filter"
    assert f'name="groupId" value="{CAS}"' not in text, "a curator's groupId parameter is ignored"
    assert "/datesToCheck.do" in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_download_has_every_date_of_the_page():
    s, _token, _id = login("admin")
    text = _page(s, f"?groupId={CAS}")
    assert 'id="dates-other-group"' in text
    r = s.get(BASE_URL + f"/datesToCheck.do?format=tsv&groupId={CAS}", timeout=300)
    assert "tab-separated" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    lines = [line for line in r.text.split("\n") if line]
    assert lines and lines[0] == HEADER, lines[:1]
    assert all(line.count("\t") == HEADER.count("\t") for line in lines[1:]), "every row has every column"
    boxes = re.findall(r'name="date" value="([^"]+)"', text)
    if len(boxes) < 500:   # the page shows the first 500 of each table
        assert len(boxes) == len(lines) - 1, (len(boxes), len(lines) - 1)
    assert all("\t1905-" in line for line in lines[1:])


def _send(s, page, table, action, key):
    form = page[page.rindex("<form", 0, page.index(f'id="{table}"')):]
    token = re.search(r'<input type="hidden" name="([^"]+)" value="([^"]+)">', form)
    r = s.post(BASE_URL + "/datesToCheck.do", timeout=120,
               data={token.group(1): token.group(2), "groupId": str(CAS), "do": action, "date": key})
    assert classify(r).category == "ok", classify(r)
    return r.text


def _keys(page, table):
    if f'id="{table}"' not in page:
        return []
    part = page[page.index(f'id="{table}"'):]
    return [unescape(k) for k in re.findall(r'name="date" value="([^"]+)"', part[:part.index("</table>")])]


@pytest.mark.skipif(not IS_STAGING, reason="writes a mark: staging only")
@needs("admin")
def test_a_mark_is_set_and_taken_back():
    s, _token, _id = login("admin")
    page = _page(s, f"?groupId={CAS}")
    open_before = _keys(page, "dates-open")
    if not open_before or len(open_before) >= 500:
        pytest.skip("no date of 1905 to check on this server, or more than the page shows")
    key = open_before[-1]
    page = _send(s, page, "dates-open", "mark", key)
    try:
        assert "1 date marked" in page
        assert key not in _keys(page, "dates-open") and key in _keys(page, "dates-checked")
    finally:
        page = _page(s, f"?groupId={CAS}")
        if key in _keys(page, "dates-checked"):
            page = _send(s, page, "dates-checked", "takeBack", key)
    assert "1 mark taken back" in page
    assert _keys(page, "dates-open") == open_before, "the sheet is as before, in the same order"
