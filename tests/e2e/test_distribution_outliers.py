"""Distribution outliers, the counts (distributionOutliers.do, OutlierCountsAction; Brian Fisher, proposal of 2026-12-11).

An administrators' page: how many specimens the outlier rules propose for review (table distribution_outlier), by
reason, by subfamily and by upload group, or a line saying they are not counted on this server yet. Read-only. The
count itself is a data job (utilData.do?action=distributionOutliers), which these tests never start. Rules and data:
test/org/calacademy/antweb/curate/OutlierRulesTest.java, test/org/calacademy/antweb/home/OutlierDbTest.java; the
page's HTML: OutlierCountsActionTest.

Live checks (read-only): anonymous visitors are asked to log in; on staging a curator is refused and gets no link on
the Curate page, an administrator sees the explanation, the Count again link and either the counts or the "not
counted yet" line, and the Curate page links to the page. Skipped where the page is not deployed yet.
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, login, needs

PATH = "/distributionOutliers.do"


def _deployed(outcome):
    if outcome.category == "not_found":
        pytest.skip("distributionOutliers.do is not deployed on this server yet")


def test_page_needs_login():
    outcome = get(new_session(), PATH)
    _deployed(outcome)
    assert outcome.category == "login", outcome


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("uploader")
def test_curator_is_refused_and_has_no_link():
    s, _token, _id = login("uploader")
    r = s.get(BASE_URL + PATH, timeout=TIMEOUT)
    _deployed(classify(r))
    assert 'id="distribution-outliers-page"' not in r.text, "administrators only"
    assert PATH not in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_admin_sees_the_counts_or_that_nothing_is_counted_yet():
    s, _token, _id = login("admin")
    r = s.get(BASE_URL + PATH, timeout=120)
    outcome = classify(r)
    _deployed(outcome)
    assert outcome.category == "ok", outcome
    text = r.text
    assert "<h1>Distribution outliers: the counts</h1>" in text
    assert "What this shows:" in text, "the page explains itself (report-help box)"
    assert 'id="outliers-count-again"' in text and "utilData.do?action=distributionOutliers" in text
    if 'id="outliers-not-counted"' in text:
        assert "<table" not in text.split('id="outliers-counts"')[1].split("</div>")[0]
    else:
        m = re.search(r'<span id="outliers-total">([\d,]+)</span>', text)
        assert m, "the total"
        total = int(m.group(1).replace(",", ""))
        if total:
            for table in ("outliers-by-reason", "outliers-by-subfamily", "outliers-by-group"):
                assert 'id="%s"' % table in text
            # the rows of the reason table add up to the total
            reasons = text.split('id="outliers-by-reason"')[1].split("</table>")[0]
            assert sum(int(n.replace(",", "")) for n in re.findall(r'<td class="aw-num">([\d,]+)</td>', reasons)) == total
    assert PATH in s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text
