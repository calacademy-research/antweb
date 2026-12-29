"""Answering a row of "Possible distribution outliers" (possibleOutliers.do, OutlierReviewAction): these tests WRITE.

Staging only, the test group only ("ZZ Test Group (staging only)", codes zztest....), like the upload tests: every
test is skipped on any other host and without the staging test logins (staging_accounts.needs), the logins go through
the paced post_login helper (staging_accounts.login), and before anything is written the uploader's group is checked
to be the test group (require_test_group). The file is not in the parallel set (areas.toml): its tests run one at a
time, in this order.

The place the tests answer for (fixture `place`): an open row of the test group, one species at one place whose
specimens all carry zztest codes and are still filed under that species. Where staging has no such row, the fixture
makes its own with the suite's existing hooks: the test uploader uploads the group's baseline (zztest0001, zztest0002
at Antananarivo) plus zztest0011, the same species in the middle of the South Pacific, without a country (staging_accounts.upload_specimens),
and the test administrator counts the outliers again (utilData.do?action=distributionOutliers, followed on
jobStatus.do like test_background_jobs.py). Afterwards it uploads the baseline again and counts once more, so the
group and the list are as before. Where that gives no row either (the count is busy, or the shown limit is
above the distance), the tests are skipped and say why.

What is checked (Brian Fisher's rules of 2026-12-17):
  - a POST without the form token is refused (HTTP 403) and the row stays open;
  - "Correct record": the row is answered, with who and when, has no answer form any more, and no specimen is flagged;
  - "Wrong identification or place": the row is answered with who, when and the note, and every specimen of that
    species at that place carries the red flag with the reason; Reopen (an administrator) opens the row again and
    lifts those flags; a curator has no Reopen;
  - a second answer for an answered place changes nothing, from a curator or an administrator, until Reopen;
  - an answered place is on the list "Answered places" (read from the answers, so it stays after a recount), with
    Reopen for administrators only;
  - an answer given by another login settles the row for the group's curators: they see it answered, without a form.
    Staging has one test group, so "a curator of another group" is here another login than the one who answered
    (the administrator answers, the test group's curators look). That one group's answer covers the specimens of
    every group at the place is OutlierReviewDbTest's (two groups at one place);
  - the red flag of "wrong" is set again when the group uploads the same data again.
Every test reopens the row at its end, also when it fails, so no answer and no red flag is left on staging.
"""
import re
from html import unescape
from urllib.parse import quote

import pytest

from antweb import BASE_URL, TIMEOUT, classify, new_session
from staging_accounts import (BASELINE_HEADER, IS_STAGING, assert_upload_complete, baseline_text, code, has, job_url,
                              login, needs, require_test_group, specimen_page, upload_specimens, wait_for_job)

pytestmark = pytest.mark.skipif(not IS_STAGING, reason="answers outlier rows (writes): staging only, never production")

PATH = "/possibleOutliers.do"
ISSUE = "Distribution outlier: wrong identification or place"
FAR_CODE = 11                       # zztest0011, the fixture's own far specimen
FAR_LAT, FAR_LON = "-48.88", "-123.39"   # the South Pacific, farther than 2,000 km from any land
# The far specimen names no country: coordinates outside a named country are red-flagged by the upload, and the count
# leaves red-flagged specimens out (it said Madagascar until 2026-12-26 and never became a row; tests/unit/test_outlier_fixture_row.py).
ROW = re.compile(r'<tr class="outlier-row" data-taxon="([^"]*)" data-place="([^"]*)" data-state="(open|answered)">(.*?)</tr>', re.S)
WHO_WHEN = r" \(([^,()]+), (\d{4}-\d\d-\d\d)\)"


def _text(html):
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", html or ""))


def _page(session, query=""):
    r = session.get(BASE_URL + PATH + query, timeout=120)
    outcome = classify(r)
    if outcome.category == "not_found":
        pytest.skip("possibleOutliers.do is not deployed on this server yet")
    assert outcome.category == "ok", outcome
    return r.text


def _rows(text):
    """The rows of a page: dicts with taxon, place, state (open or answered), codes (of the specimen codes cell) and html."""
    rows = []
    for taxon, place_key, state, inner in ROW.findall(text):
        cells = inner.split("<td")
        # the 7th cell: species, answer (beside the species since 28 Dec 2026), country, bioregion, coordinates, specimens, codes
        codes = re.findall(r"/specimen\.do\?code=([^\"&]+)\"", cells[7]) if len(cells) > 7 else []
        rows.append({"taxon": unescape(taxon), "place": unescape(place_key), "state": state,
                     "codes": [unescape(c).lower() for c in codes], "html": inner})
    return rows


def _row(session, taxon, place_key):
    """The row of the species at the place as this login sees it among open and answered rows; None when not listed."""
    text = _page(session, "?show=all&taxonName=" + quote(taxon))
    return next((r for r in _rows(text) if r["taxon"] == taxon and r["place"] == place_key), None)


def _post(session, token, taxon, place_key, answer, note=""):
    """POST an answer as the row's form does (the form token in _csrf); follows the redirect back to the list."""
    data = {"taxonName": taxon, "place": place_key, "answer": answer, "note": note, "show": "all", "filterTaxonName": taxon}
    if token:
        data["_csrf"] = token
    return session.post(BASE_URL + PATH, data=data, timeout=120)


def _filed_under(codes, taxon):
    """True when every code is a specimen on this server filed under the species (the API's antwebTaxonName)."""
    for c in codes:
        r = new_session().get(f"{BASE_URL}/v3.1/specimens?specimenCode={c}&up=1", timeout=max(TIMEOUT, 120))
        if r.status_code != 200 or "application/json" not in r.headers.get("Content-Type", ""):
            pytest.skip(f"API not available to check {c}: HTTP {r.status_code}")
        recs = r.json().get("specimens") or []
        if not recs or (recs[0].get("antwebTaxonName") or "").lower() != taxon:
            return False
    return True


def _usable(session):
    """The test group's row with most specimens whose codes are all zztest codes, still filed under the row's species."""
    best = None
    for r in _rows(_page(session, "?show=all")):
        if r["codes"] and all(c.startswith("zztest") for c in r["codes"]) and (best is None or len(r["codes"]) > len(best["codes"])):
            best = r
    return best if best and _filed_under(best["codes"], best["taxon"]) else None


def _count_again(admin, token):
    """The administrators' "Count again" of the distribution outliers, as a data job; waits for its end."""
    r = admin.post(BASE_URL + "/utilData.do", headers={"X-CSRF-Token": token}, data={"action": "distributionOutliers"},
                   timeout=120, allow_redirects=False)
    if "Another data job is running" in r.text:
        pytest.skip("staging is busy: another data job is running, the outliers cannot be counted for the fixture")
    url = job_url(r)
    assert url, f"utilData.do did not answer with a redirect to jobStatus.do: HTTP {r.status_code} " + _text(r.text)[:300]
    return wait_for_job(admin, url, timeout=1500)


def _taxon_of(taxon_name):
    r = new_session().get(f"{BASE_URL}/v3.1/taxa?taxonName={quote(taxon_name)}&up=1", timeout=max(TIMEOUT, 120))
    if r.status_code != 200 or "application/json" not in r.headers.get("Content-Type", ""):
        pytest.skip(f"API not available for {taxon_name}: HTTP {r.status_code}")
    taxa = r.json().get("taxa") or []
    if not taxa:
        pytest.skip(f"the API does not know {taxon_name}")
    return taxa[0]


def _upload_text(taxon, far):
    """The group's baseline (zztest0001, zztest0002), with zztest0011 of the same species far away when asked."""
    sub, genus, species = (taxon.get("subfamily") or "").capitalize(), taxon["genus"].capitalize(), taxon["species"]
    text = baseline_text(sub, genus, species)
    if far:
        text += "\t".join([code(FAR_CODE), sub, genus, species, "", FAR_LAT, FAR_LON, "AntWeb e2e test"]) + "\n"
    assert text.startswith(BASELINE_HEADER)
    return text


class Place:
    """The row under test, with the logins that act on it."""

    def __init__(self, up, up_token, admin, admin_token, row, upload_text):
        self.up, self.up_token, self.admin, self.admin_token = up, up_token, admin, admin_token
        self.taxon, self.key, self.codes = row["taxon"], row["place"], row["codes"]
        self.upload_text = upload_text   # the file that holds the group's specimens now; None when not known

    def reopen(self):
        """Administrator: delete the answer (and the flags of a wrong answer). Harmless on an open row."""
        return _post(self.admin, self.admin_token, self.taxon, self.key, "reopen")

    def flags(self):
        """code -> the page text of its red flag ('' when not flagged)."""
        found = {}
        for c in self.codes:
            exists, text = specimen_page(self.up, c)
            assert exists, f"{c} has no specimen page"
            m = re.search(r"Red Flag.*?</h3>", text, re.S)
            found[c] = _text(m.group(0)) if m else ""
        return found


@pytest.fixture(scope="module")
def place():
    if not (has("uploader") and has("admin")):
        pytest.skip("needs the staging test uploader and administrator logins (ANTWEB_TEST_UPLOADER_*, ANTWEB_TEST_ADMIN_*)")
    up, up_token, _id = login("uploader")
    require_test_group(up)
    admin, admin_token, _aid = login("admin")
    if 'id="possible-outliers-not-counted"' in _page(up):
        pytest.skip("the distribution outliers are not counted on this server yet")

    row = _usable(up)
    made, text, taxon = False, None, None
    if row is None:
        # No row of the test group to answer: make one (upload a far specimen, count again).
        from test_specimen_upload_roundtrip import find_names
        _syn, taxon = find_names()
        made = True
        assert_upload_complete(upload_specimens(up, up_token, _upload_text(taxon, far=True)))
        text = _upload_text(taxon, far=True)
        try:
            exists, page = specimen_page(up, code(FAR_CODE))
            assert exists, f"the far specimen {code(FAR_CODE)} was not loaded"
            assert "Red Flag" not in page, f"the upload red-flagged {code(FAR_CODE)}: the count leaves it out"
            _count_again(admin, admin_token)
            row = _usable(up)
        finally:
            if row is None:
                assert_upload_complete(upload_specimens(up, up_token, _upload_text(taxon, far=False)))
        if row is None:
            pytest.skip("no row of the test group after uploading a far specimen and counting again: the distance to the "
                        "species' other records may not be far for its range, or below the shown limit of the page")
    elif sorted(row["codes"]) == [code(1), code(2)]:
        taxon = _taxon_of(row["taxon"])
        text = _upload_text(taxon, far=False)   # the group's resting state

    p = Place(up, up_token, admin, admin_token, row, text)
    p.reopen()   # an answer left by an interrupted run
    assert _row(up, p.taxon, p.key)["state"] == "open", "the row is open before the tests"
    try:
        yield p
    finally:
        p.reopen()
        if made:
            assert_upload_complete(upload_specimens(up, up_token, _upload_text(taxon, far=False)))
            try:
                _count_again(admin, admin_token)   # the far specimen's row leaves the list
            except BaseException:  # noqa: B902  a busy server must not fail the tests that passed
                pass


def _answered(row, words):
    """(who, when) of an answered row that shows the answer's words."""
    m = re.search("<b>" + re.escape(words) + "</b>" + WHO_WHEN, row["html"])
    assert m, f"the row does not say '{words}' with who and when: " + _text(row["html"])[:400]
    return m.group(1), m.group(2)


@needs("uploader")
def test_an_answer_without_the_form_token_is_refused(place):
    data = {"taxonName": place.taxon, "place": place.key, "answer": "correct"}
    r = place.up.post(BASE_URL + PATH, data=data, timeout=60, allow_redirects=False)
    assert r.status_code == 403, f"an answer without _csrf answered HTTP {r.status_code}"
    r = place.up.post(BASE_URL + PATH, data=dict(data, _csrf="x" * 43), timeout=60, allow_redirects=False)
    assert r.status_code == 403, f"an answer with a wrong _csrf answered HTTP {r.status_code}"
    assert _row(place.up, place.taxon, place.key)["state"] == "open", "nothing was stored"


@needs("uploader")
def test_correct_record_answers_the_row_and_flags_nothing(place):
    try:
        r = _post(place.up, place.up_token, place.taxon, place.key, "correct")
        assert r.status_code == 200, r.status_code
        assert 'id="possible-outliers-flash"' in r.text and ": correct record." in r.text, _text(r.text)[:400]
        row = _row(place.up, place.taxon, place.key)
        assert row and row["state"] == "answered", "the row shows as answered"
        who, when = _answered(row, "Correct record")
        assert who.strip() and when, (who, when)
        assert 'name="answer"' not in row["html"], "an answered row has no answer form (and a curator no Reopen)"
        assert "red-flagged" not in row["html"]
        assert all(flag == "" for flag in place.flags().values()), place.flags()
        open_rows = _rows(_page(place.up, "?taxonName=" + quote(place.taxon)))
        assert not any(o["place"] == place.key for o in open_rows), "an answered row leaves the open list"
    finally:
        place.reopen()


@needs("uploader")
def test_wrong_flags_every_specimen_there_and_reopen_lifts_the_flags(place):
    try:
        r = _post(place.up, place.up_token, place.taxon, place.key, "wrong", note="e2e test: label of another vial")
        assert r.status_code == 200, r.status_code
        m = re.search(r": wrong identification or place\. ([\d,]+) specimens? (?:was|were) red-flagged\.", r.text)
        assert m, "the page says how many specimens were red-flagged: " + _text(r.text)[:400]
        assert int(m.group(1).replace(",", "")) >= len(place.codes), (m.group(1), place.codes)
        row = _row(place.up, place.taxon, place.key)
        assert row and row["state"] == "answered"
        who, _when = _answered(row, "Wrong identification or place")
        assert "e2e test: label of another vial" in row["html"], "the note is shown"
        assert "The specimens are red-flagged, also after later uploads" in row["html"]
        assert 'value="reopen"' not in row["html"], "a curator has no Reopen"
        for c, flag in place.flags().items():
            assert ISSUE in flag, f"{c} is not red-flagged with the reason: {flag!r}"
            assert unescape(who).strip() in unescape(flag), f"{c}: the reason names who answered: {flag!r}"

        admin_row = _row(place.admin, place.taxon, place.key)
        assert admin_row and 'value="reopen"' in admin_row["html"], "an administrator has Reopen on the answered row"
        r = place.reopen()
        assert r.status_code == 200 and "Reopened for" in r.text, _text(r.text)[:400]
        row = _row(place.up, place.taxon, place.key)
        assert row and row["state"] == "open" and 'name="answer" value="wrong"' in row["html"], "the row is open again, with its form"
        assert all(flag == "" for flag in place.flags().values()), "Reopen lifts the flags of that answer: %r" % place.flags()
    finally:
        place.reopen()


ANSWERED_ROW = re.compile(r'<tr class="outlier-answered-row" data-taxon="([^"]*)" data-place="([^"]*)">(.*?)</tr>', re.S)


def _answered_line(session, taxon, place_key, query=""):
    """The line of the species at the place in the list "Answered places" as this login sees it; None when not there."""
    for t, k, inner in ANSWERED_ROW.findall(_page(session, query)):
        if unescape(t) == taxon and unescape(k) == place_key:
            return inner
    return None


@needs("uploader")
def test_an_answered_place_is_on_the_answered_list_with_reopen_for_administrators(place):
    """The list "Answered places" (2026-12-23) is read from the answers, not from the candidates, so Reopen stays
    reachable after "Count again" has taken a place answered wrong off the list above. Here: the line is there on the
    plain page (no filter), with how many specimens the answer flags now; Reopen for the administrator only."""
    try:
        assert _answered_line(place.admin, place.taxon, place.key) is None, "an open place is not on the answered list"
        r = _post(place.up, place.up_token, place.taxon, place.key, "wrong")
        assert r.status_code == 200 and "red-flagged." in r.text, _text(r.text)[:400]
        line = _answered_line(place.admin, place.taxon, place.key)
        assert line, "the administrator's page lists the answered place under Answered places"
        assert "<b>Wrong identification or place</b>" in line
        cells = [_text(c).strip() for c in line.split("<td")[1:]]
        assert int(cells[5].split(">")[-1].strip().replace(",", "")) >= len(place.codes), cells
        assert 'value="reopen"' in line, "an administrator has Reopen on the line"
        mine = _answered_line(place.up, place.taxon, place.key)
        assert mine and "<form" not in mine, "the group's curator sees the line, without Reopen"
        r = place.reopen()
        assert r.status_code == 200 and "Reopened for" in r.text
        assert _answered_line(place.admin, place.taxon, place.key) is None, "a reopened place leaves the answered list"
    finally:
        place.reopen()


@needs("uploader")
def test_an_answered_place_takes_no_other_answer_until_it_is_reopened(place):
    """A hand-made POST for a place that has an answer changes nothing (2026-12-23): not from the curator, not from an
    administrator; the first answer, who gave it and the red flags stay until Reopen."""
    try:
        r = _post(place.up, place.up_token, place.taxon, place.key, "wrong")
        assert r.status_code == 200 and "red-flagged." in r.text, _text(r.text)[:400]
        who, _when = _answered(_row(place.up, place.taxon, place.key), "Wrong identification or place")
        for session, token in ((place.up, place.up_token), (place.admin, place.admin_token)):
            r = _post(session, token, place.taxon, place.key, "correct", note="e2e test: a second answer")
            assert r.status_code == 200 and "Nothing changed: that place has an answer already." in r.text, _text(r.text)[:400]
        row = _row(place.up, place.taxon, place.key)
        assert row and row["state"] == "answered"
        assert _answered(row, "Wrong identification or place")[0] == who, "the first answer stays, with who gave it"
        assert "a second answer" not in row["html"]
        for c, flag in place.flags().items():
            assert ISSUE in flag, f"{c} lost its red flag to a refused answer: {flag!r}"
    finally:
        place.reopen()
        assert all(flag == "" for flag in place.flags().values()), place.flags()


@needs("uploader")
def test_an_answer_of_another_login_settles_the_row_for_the_groups_curators(place):
    try:
        r = _post(place.admin, place.admin_token, place.taxon, place.key, "correct", note="e2e test: settled by another login")
        assert r.status_code == 200 and ": correct record." in r.text, _text(r.text)[:400]
        admin_who, _when = _answered(_row(place.admin, place.taxon, place.key), "Correct record")
        sessions = [("uploader", place.up)]
        if has("noupload"):
            sessions.append(("noupload", login("noupload")[0]))
        for kind, s in sessions:
            row = _row(s, place.taxon, place.key)
            assert row and row["state"] == "answered", f"{kind} sees the row as settled"
            who, _w = _answered(row, "Correct record")
            assert who == admin_who, f"{kind} sees who answered: {who!r}"
            assert "<form" not in row["html"], f"{kind} has no form on a settled row"
            assert not any(o["place"] == place.key for o in _rows(_page(s, "?taxonName=" + quote(place.taxon)))), \
                f"the row is not on {kind}'s open list"
    finally:
        place.reopen()


@needs("uploader")
def test_the_flag_of_wrong_is_set_again_after_the_groups_next_upload(place):
    if place.upload_text is None:
        pytest.skip("the file of the test group's specimens is not known (the group is not at its baseline)")
    try:
        r = _post(place.up, place.up_token, place.taxon, place.key, "wrong")
        assert r.status_code == 200 and "red-flagged." in r.text, _text(r.text)[:400]
        assert_upload_complete(upload_specimens(place.up, place.up_token, place.upload_text))
        for c, flag in place.flags().items():
            assert ISSUE in flag, f"{c} lost its red flag in the upload: {flag!r}"
        row = _row(place.up, place.taxon, place.key)
        assert row and row["state"] == "answered", "the answer stays"
    finally:
        place.reopen()
        assert all(flag == "" for flag in place.flags().values()), "Reopen lifts the flags set again by the upload"
