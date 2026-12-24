"""Possible distribution outliers page (possibleOutliers.do, OutlierReviewAction; Brian Fisher, proposal of 2026-12-11).

Records far outside their species' other records, one row for a species at a place, the farthest first, for the
curators of each upload group to check and answer ("Correct record", "Wrong identification or place", "Not sure").
Far records under the shown limit (1,000 km until an administrator sets another on the page) are held back (Brian,
2026-12-17: start with the extremes). Curators see their own
group only; administrators every group, with a group filter. Data and HTML:
test/org/calacademy/antweb/home/OutlierReviewDbTest.java, test/org/calacademy/antweb/curate/OutlierReviewActionTest.java.

Live checks: anonymous visitors are asked to log in; on staging an administrator sees the page with its
explanation, the limit sentence, the filter form and a download whose header and column count match; a filter value
that is not stored is ignored; a curator gets no group filter; a POST without the form token is refused. Nothing
here answers a row (test_possible_outliers_answers.py does, in the test group). Skipped where the page is not
deployed yet.

The shown limit (2026-12-22, a setting: OutlierSettingDb, table outlier_setting): the page says it to everyone;
an administrator has the form "Show records farther than ... km" and a curator has not; a number outside 500 to
20,000, a curator's POST and a POST without the form token change nothing; an administrator's change shows at once,
also to a curator, and the test puts the old limit back (staging only: it writes the setting).
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT, classify, get, new_session
from staging_accounts import IS_STAGING, has, login, needs

PATH = "/possibleOutliers.do"
HEADER = ("taxon_name\tspecies\tcountry\tbioregion\tlatitude\tlongitude\tspecimens\tcodes\treason\tkm\tnearest_code"
          "\tgroup_id\tanswer\tanswered_by\tanswered\tnote")
# the limit is a setting administrators change on the page (1,000 km while nothing is stored)
LIMIT = re.compile(r"Records farther than ([\d,]+) km from the species&#39; other records are listed; the limit is lowered as the list is worked down\.")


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
        assert LIMIT.search(text), "the shown limit is said"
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


SPECIMENS_HEADER = ("Specimen code\tSpecies\tCountry\tAdm1 (state or province)\tLocality\tLatitude\tLongitude\tBioregion\tCollected by"
                    "\tDate collected\tUpload group\tOwned by\tMuseum\tWhy listed\tDistance to the nearest other record of the species (km)"
                    "\tNearest other record (specimen code)\tNearest other record: country\tNearest other record: adm1"
                    "\tNearest other record: locality\tNearest other record: latitude\tNearest other record: longitude\tCurator's answer"
                    "\tSpecimen page")


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_specimen_records_download_is_for_administrators():
    """format=specimens (2026-12-23): one line for each listed specimen with its own record, for a working group to
    check. Administrators only, no limit on the lines; the filters hold (here: bioregion of the record, where the
    page offers Nearctic). Anonymous: the login page. A curator: the page, not the file."""
    assert get(new_session(), PATH + "?format=specimens").category == "login"
    s, _token, _id = login("admin")
    text = _page(s)
    if not _counted(text):
        pytest.skip("the distribution outliers are not counted on this server yet")
    query = "?format=specimens"
    nearctic = '<option value="Nearctic"' in text
    if nearctic:
        query += "&bioregion=Nearctic"
    if 'id="possible-outliers-list"' in text:
        assert 'id="possible-outliers-download-specimens"' in text, "administrators have the link under the list"
    r = s.get(BASE_URL + PATH + query, timeout=300)
    assert r.status_code == 200, r.status_code
    assert "tab-separated" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    assert "antweb-outlier-specimens" in r.headers.get("Content-Disposition", "")
    lines = [line for line in r.text.split("\n") if line]
    assert lines and lines[0] == SPECIMENS_HEADER, lines[:1]
    width = SPECIMENS_HEADER.count("\t")
    assert all(line.count("\t") == width for line in lines[1:]), "every line has every column"
    codes = [line.split("\t")[0] for line in lines[1:]]
    assert len(codes) == len(set(codes)), "one line for each specimen"
    if nearctic:
        assert all(line.split("\t")[7] in ("Nearctic", "") for line in lines[1:]), "only records of the bioregion asked for"
    if has("uploader"):
        c, _t, _i = login("uploader")
        r = c.get(BASE_URL + PATH + "?format=specimens", timeout=120)
        assert "text/html" in r.headers.get("Content-Type", "") and "<h1>Possible distribution outliers</h1>" in r.text, \
            "a curator gets the page, not the specimen records"
        assert 'id="possible-outliers-download-specimens"' not in r.text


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


# ---------------------------------------------------------------------------------- the shown limit (a setting)

LIMIT_FORM = 'id="possible-outliers-limit-form"'


def _shown_km(text):
    m = LIMIT.search(text)
    assert m, "the page says its limit"
    return int(m.group(1).replace(",", ""))


def _post_limit(session, token, km):
    """POST the limit form as the page does (the form token in its _csrf field); returns the page it leads to."""
    data = {"shownKm": str(km)}
    if token:
        data["_csrf"] = token
    r = session.post(BASE_URL + PATH, data=data, timeout=120)
    return r


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_limit_form_is_for_administrators():
    s, _token, _id = login("admin")
    text = _page(s)
    if not _counted(text):
        pytest.skip("the distribution outliers are not counted on this server yet")
    km = _shown_km(text)
    assert 500 <= km <= 20000, km
    assert LIMIT_FORM in text, "administrators have the form that changes the limit"
    form = text[text.index(LIMIT_FORM):]
    form = form[:form.index("</form>")]
    assert 'name="_csrf"' in form, "the form carries the form token"
    assert "Show records farther than" in form
    assert re.search(r'name="shownKm"[^>]*min="500"[^>]*max="20000"[^>]*value="%d"' % km, form), form
    assert 'id="possible-outliers-limit-save"' in form
    if has("uploader"):
        c, _t, _l = login("uploader")
        mine = _page(c)
        assert _shown_km(mine) == km, "a curator reads the same limit"
        assert LIMIT_FORM not in mine and 'name="shownKm"' not in mine, "a curator cannot change it"


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_a_limit_out_of_bounds_or_from_a_curator_changes_nothing():
    s, token, _id = login("admin")
    text = _page(s)
    if not _counted(text):
        pytest.skip("the distribution outliers are not counted on this server yet")
    km = _shown_km(text)
    for bad in ("100", "20001", "abc", "750.5", "-600"):
        r = _post_limit(s, token, bad)
        assert r.status_code == 200, (bad, r.status_code)
        assert "Nothing changed: the limit must be a whole number from 500 to 20,000 km." in r.text, bad
        assert _shown_km(r.text) == km, bad
    r = s.post(BASE_URL + PATH, data={"shownKm": str(km)}, timeout=60, allow_redirects=False)
    assert r.status_code == 403, f"the limit form without _csrf answered HTTP {r.status_code}"
    if has("uploader"):
        c, c_token, _l = login("uploader")
        other = km + 50 if km + 50 <= 20000 else km - 50
        r = _post_limit(c, c_token, other)
        assert r.status_code == 200, r.status_code
        assert "Nothing changed: only an administrator sets the limit." in r.text
        assert _shown_km(_page(s)) == km, "a curator's POST did not change the limit"


@pytest.mark.skipif(not IS_STAGING, reason="writes the limit: staging only")
@needs("admin")
def test_admin_changes_the_limit_and_it_shows_at_once():
    s, token, _id = login("admin")
    text = _page(s)
    if not _counted(text):
        pytest.skip("the distribution outliers are not counted on this server yet")
    km = _shown_km(text)
    other = km + 50 if km + 50 <= 20000 else km - 50
    try:
        r = _post_limit(s, token, other)
        assert r.status_code == 200, r.status_code
        assert f"Saved: records farther than {other:,} km from the species&#39; other records are listed now (the limit was {km:,} km)." in r.text
        assert _shown_km(r.text) == other
        assert re.search(r'name="minKm"[^>]*min="%d"' % other, r.text), "the distance filter starts at the limit"
        if has("uploader"):
            c, _t, _l = login("uploader")
            assert _shown_km(_page(c)) == other, "a curator sees the new limit"
    finally:
        back = _post_limit(s, token, km)
        assert _shown_km(back.text) == km, "the old limit is back"
