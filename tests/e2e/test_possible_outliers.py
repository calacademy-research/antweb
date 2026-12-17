"""Possible distribution outliers page (possibleOutliers.do, OutlierReviewAction; Brian Fisher, proposal of 2026-12-11).

Records far outside their species' other records, one row for a species at a place, the farthest first, for the
curators of each upload group to check and answer ("Correct record", "Wrong identification or place", "Not sure").
Far records under 1,000 km are held back (Brian, 2026-12-17: start with the extremes). Curators see their own
group only; administrators every group, with a group filter. Data and HTML:
test/org/calacademy/antweb/home/OutlierReviewDbTest.java, test/org/calacademy/antweb/curate/OutlierReviewActionTest.java.

Live checks: anonymous visitors are asked to log in; on staging an administrator sees the page with its
explanation, the limit sentence, the filter form and a download whose header and column count match; a filter value
that is not stored is ignored; a curator gets no group filter; a POST without the form token is refused. Nothing
here answers a row: an answer is kept for good and "wrong" red-flags specimens, and staging has no outlier rows of
the test group to answer and clean up. Skipped where the page is not deployed yet.
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, login, needs

PATH = "/possibleOutliers.do"
HEADER = ("taxon_name\tspecies\tcountry\tbioregion\tlatitude\tlongitude\tspecimens\tcodes\treason\tkm\tnearest_code"
          "\tgroup_id\tanswer\tanswered_by\tanswered\tnote")
LIMIT = "Showing records more than 1,000 km from the species&#39; other records; the limit is lowered as the list is worked down."


def _deployed(outcome):
    if outcome.category == "not_found":
        pytest.skip("possibleOutliers.do is not deployed on this server yet")


def test_page_needs_login():
    outcome = get(new_session(), PATH)
    _deployed(outcome)
    assert outcome.category == "login", outcome


def _page(session, query=""):
    r = session.get(BASE_URL + PATH + query, timeout=120)
    outcome = classify(r)
    _deployed(outcome)
    assert outcome.category == "ok", outcome
    assert "<h1>Possible distribution outliers</h1>" in r.text
    assert "What this shows:" in r.text, "the page explains itself (report-help box)"
    return r.text


def _counted(text):
    return 'id="possible-outliers-not-counted"' not in text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_admin_sees_the_list_its_limit_and_filters():
    s, _token, _id = login("admin")
    text = _page(s)
    assert 'id="possible-outliers-report"' in text
    if _counted(text):
        assert LIMIT in text, "the shown limit is said"
        assert re.search(r'<span id="possible-outliers-held-back">[\d,]+</span>', text), "how many places are held back"
        assert 'id="possible-outliers-filter"' in text
        for field in ('name="show"', 'name="groupId"', 'name="minKm"'):
            assert field in text, field
        assert re.search(r'<span id="possible-outliers-open-places">[\d,]+</span>', text)
        assert re.search(r'<span id="possible-outliers-open-specimens">[\d,]+</span>', text)
        if 'id="possible-outliers-list"' in text:
            assert 'id="possible-outliers-download"' in text
            assert 'id="possible-outliers-by-group"' in text, "administrators: open places by upload group"
            assert "/bigMap.do?taxonName=" in text and "/specimen.do?code=" in text
            assert 'name="_csrf"' in text and 'name="answer" value="unsure"' in text, "open rows have the answer form"
            assert "<th>Group</th>" in text
    assert PATH in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_a_filter_value_that_is_not_stored_is_ignored():
    s, _token, _id = login("admin")
    plain = _page(s)
    if not _counted(plain):
        pytest.skip("the distribution outliers are not counted on this server yet")
    odd = _page(s, "?country=No+Such+Country%27+or+%271%27%3D%271&show=nonsense&minKm=abc&genus=%3Cscript%3E")
    assert "No Such Country" not in odd

    def open_places(text):
        return re.search(r'<span id="possible-outliers-open-places">([\d,]+)</span>', text).group(1)

    assert open_places(odd) == open_places(plain), "the list is the unfiltered one"
    assert "format=tsv&amp;" not in odd, "the download link carries no filter"


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_download_is_tab_separated():
    s, _token, _id = login("admin")
    r = s.get(BASE_URL + PATH + "?format=tsv&minKm=5000", timeout=300)
    _deployed(classify(r))
    assert r.status_code == 200, r.status_code
    assert "tab-separated" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    assert "antweb-possible-outliers" in r.headers.get("Content-Disposition", "")
    lines = [line for line in r.text.split("\n") if line]
    assert lines and lines[0] == HEADER, lines[:1]
    width = HEADER.count("\t")
    assert all(line.count("\t") == width for line in lines[1:]), "every row has every column"
    for line in lines[1:]:
        km = line.split("\t")[9]
        assert km and int(km) >= 5000, "the minimum distance holds in the download: " + line


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("uploader")
def test_curator_sees_own_group_only():
    """The uploader login has a group (the staging test group): ?groupId=1 (CAS) is ignored for it."""
    s, _token, _id = login("uploader")
    text = _page(s, "?groupId=1")
    assert 'name="groupId"' not in text, "curators get no group filter"
    assert 'id="possible-outliers-by-group"' not in text, "the table by group is for administrators"
    assert "<th>Group</th>" not in text
    assert PATH in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_post_without_the_form_token_is_refused():
    """An answer is a POST with the session's form token; without it nothing is read or stored (HTTP 403)."""
    s, _token, _id = login("admin")
    _page(s)
    data = {"taxonName": "myrmicinaezz nosuchspecies", "place": "0.00000,0.00000", "answer": "unsure"}
    r = s.post(BASE_URL + PATH, data=data, timeout=60, allow_redirects=False)
    assert r.status_code == 403, f"POST without _csrf answered HTTP {r.status_code}"
    r = s.post(BASE_URL + PATH, data=dict(data, _csrf="x" * 43), timeout=60, allow_redirects=False)
    assert r.status_code == 403, f"POST with a wrong _csrf answered HTTP {r.status_code}"
