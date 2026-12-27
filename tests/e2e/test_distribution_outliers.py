"""Distribution outliers, the counts (distributionOutliers.do, OutlierCountsAction; Brian Fisher, proposal of 2026-12-11).

An administrators' page: how many specimens the outlier rules propose for review (table distribution_outlier), by
reason, by subfamily and by upload group, or a line saying they are not counted on this server yet. Read-only. The
count itself is a data job (utilData.do?action=distributionOutliers), which these tests never start. Rules and data:
test/org/calacademy/antweb/curate/OutlierRulesTest.java, test/org/calacademy/antweb/home/OutlierDbTest.java; the
page's HTML: OutlierCountsActionTest.

Live checks (read-only): anonymous visitors are asked to log in; on staging a curator is refused and gets no link on
the Curate page, an administrator sees the explanation, the Count again link, the link back to "Possible
distribution outliers" and either the counts or the "not counted yet" line. Skipped where the page is not deployed
yet.

One link on the Curate page (Brian Fisher, 23 Dec 2026: "why two links: makes it confusing: why not just give admin a
button on the curator link?"): the Curate page links to possibleOutliers.do only, for everyone. An administrator
finds "Count again" and the link "Counts by reason, subfamily and upload group" on that page, also before the first
count; a curator who is not an administrator sees neither. Nothing here follows "Count again": the count is a data
job, and these tests only read.
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, login, needs

PATH = "/distributionOutliers.do"
LIST = "/possibleOutliers.do"
COUNT_AGAIN = "/utilData.do?action=distributionOutliers"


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
    curate = s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text
    assert PATH not in curate
    assert "Count again" not in curate and 'id="curate-outliers-admin"' not in curate, "the administrators' words are shown to a curator"


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("uploader")
def test_curator_gets_no_count_again_and_no_counts_link_on_the_list():
    s, _token, _id = login("uploader")
    r = s.get(BASE_URL + LIST, timeout=120)
    _deployed(classify(r))
    text = r.text
    assert 'id="possible-outliers-page"' in text, "a curator opens the list"
    assert 'id="outliers-count-again"' not in text and "Count again" not in text, "Count again is for administrators"
    assert COUNT_AGAIN not in text, "the link that starts the count is for administrators"
    assert PATH not in text and 'id="possible-outliers-admin"' not in text, "the counts link is for administrators"


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_admin_has_count_again_and_the_counts_link_on_the_list():
    """Near the top of the list page, before the limit sentence and the list; also before the first count."""
    s, _token, _id = login("admin")
    r = s.get(BASE_URL + LIST, timeout=120)
    outcome = classify(r)
    _deployed(outcome)
    assert outcome.category == "ok", outcome
    text = r.text
    m = re.search(r'<div class="aw-actions" id="possible-outliers-admin">(.*?)</div>', text, flags=re.S)
    assert m, "the administrators' line"
    line = m.group(1)
    assert re.search(r'<a class="aw-btn" id="outliers-count-again" href="[^"]*/utilData\.do\?action=distributionOutliers">Count again</a>', line), line
    assert re.search(r'<a id="possible-outliers-counts-link" href="[^"]*/distributionOutliers\.do">Counts by reason, subfamily and upload group</a>', line), line
    assert "<form" not in line, "Count again is a link to the page that asks to confirm, as on the counts page"
    assert text.count('id="outliers-count-again"') == 1
    if 'id="possible-outliers-not-counted"' in text:
        assert text.index('id="possible-outliers-not-counted"') < text.index('id="possible-outliers-admin"')
        assert '"Count again" counts them.' in text or "&quot;Count again&quot; counts them." in text
    else:
        assert text.index('id="possible-outliers-admin"') < text.index('id="possible-outliers-limit"'), "near the top"
        if re.search(r'<span id="possible-outliers-open-places">[1-9]', text):
            assert re.search(r'<p id="possible-outliers-counted">The list was last counted on \d{4}-\d\d-\d\d \d\d:\d\d \(server time\)\.</p>', text)


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_count_again_asks_to_confirm_first():
    """The link opens the confirmation page (a GET changes nothing); the count starts only with its POST "Run it",
    which this test never sends."""
    s, _token, _id = login("admin")
    r = s.get(BASE_URL + COUNT_AGAIN, timeout=120)
    _deployed(classify(r))
    assert "Run it" in r.text, "the confirmation step"
    assert re.search(r'<form[^>]*method="post"', r.text, flags=re.I), "the count starts with a POST only"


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
    assert re.search(r'<a id="outliers-back-to-list" href="[^"]*/possibleOutliers\.do">Possible distribution outliers</a>', text), \
        "the link back to the working list"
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
    # one link on the Curate page: the list; the counts page is reached from the list
    curate = s.get(BASE_URL + "/curate.do", timeout=TIMEOUT).text
    assert PATH not in curate and "Distribution outliers: the counts" not in curate
    assert curate.count(LIST) == 1
    assert re.search(r'<span id="curate-outliers-admin">[^<]*Count again[^<]*counts by reason, subfamily and upload group[^<]*</span>', curate), \
        "the item tells an administrator where the counts and Count again are"
