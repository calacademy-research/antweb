"""Red-flagged specimens page (redFlags.do, RedFlagsAction; Brian Fisher, 2026-11-30: list, filter, download).

The specimens AntWeb red-flagged at upload (specimen.flag = 'red') and why (specimen.issue), by reason, with a
tab-separated download. Read-only. Curators see their own group only; administrators every group, with a
group filter. Data queries: test/org/calacademy/antweb/curate/RedFlagsActionTest.java.

Live checks (read-only): anonymous visitors are asked to log in; on staging a curator gets no group filter and
only their group, an administrator gets the group filter, the reason table and a download whose header and
column count match the page; the Curate page links to the page. Skipped where the page is not deployed yet.
"""
import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, login, needs

HEADER = "code\ttaxon_name\tcountry\tadm1\tdecimal_latitude\tdecimal_longitude\tbioregion\treason\tgroup_id"


def _deployed(outcome):
    if outcome.category == "not_found":
        pytest.skip("redFlags.do is not deployed on this server yet")


def test_page_needs_login():
    outcome = get(new_session(), "/redFlags.do")
    _deployed(outcome)
    assert outcome.category == "login", outcome


def _page(session, query=""):
    r = session.get(BASE_URL + "/redFlags.do" + query, timeout=120)
    outcome = classify(r)
    _deployed(outcome)
    assert outcome.category == "ok", outcome
    assert "What this shows:" in r.text, "the page explains itself (report-help box)"
    return r.text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("uploader")
def test_curator_sees_own_group_only():
    """The uploader login has a group (the staging test group): ?groupId=1 (CAS) is ignored for it."""
    s, _token, _id = login("uploader")
    text = _page(s, "?groupId=1")
    assert 'name="groupId"' not in text, "curators get no group filter"
    assert "All groups:" not in text, "a curator's groupId parameter is ignored"
    assert "/redFlags.do" in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_admin_sees_groups_and_download():
    s, _token, _id = login("admin")
    text = _page(s)
    assert 'name="groupId"' in text and 'name="issue"' in text
    assert "All groups:" in text
    if "red-flags-list" in text:
        assert 'id="red-flags-by-reason"' in text and 'id="red-flags-download"' in text
    assert "/redFlags.do" in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_download_is_tab_separated():
    s, _token, _id = login("admin")
    r = s.get(BASE_URL + "/redFlags.do?format=tsv&groupId=1", timeout=300)
    _deployed(classify(r))
    assert r.status_code == 200, r.status_code
    assert "tab-separated" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    lines = [line for line in r.text.split("\n") if line]
    assert lines and lines[0] == HEADER, lines[:1]
    width = HEADER.count("\t")
    assert all(line.count("\t") == width for line in lines[1:]), "every row has every column"
