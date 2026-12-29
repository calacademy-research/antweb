"""The upload line behind a specimen: what a curator of another group sees (Brian Fisher, 2026-12-24).

Any curator may open the line of any group's specimen (2026-10-24). A curator of ANOTHER group sees only the
columns AntWeb reads and shows on the public specimen page; the columns AntWeb ignores (OnLoan, UnpublishedType,
"DNA prepared by", dataGeneralizations, ...) and the raw text of the line are for the owning group and
administrators. One rule: org.calacademy.antweb.upload.UploadLineColumns (unit test UploadLineColumnsTest).

Staging only, test group only: uploads the test group's two baseline specimens with two extra columns AntWeb
does not read, opens zztest0001's line as the owning group's uploader, as an administrator and as the test
curator (another group), then uploads the plain baseline again.
"""
import os
import re
from html import unescape

import pytest

from antweb import BASE_URL, TIMEOUT, new_session, post_login
from staging_accounts import (BASELINE_HEADER, IS_STAGING, assert_upload_complete, code, login, needs,
                              require_test_group, specimen_page, upload_specimens)

USER = os.environ.get("ANTWEB_TEST_USER")
PASSWORD = os.environ.get("ANTWEB_TEST_PASSWORD")

pytestmark = [pytest.mark.skipif(not IS_STAGING, reason="specimen uploads run only on staging"),
              pytest.mark.skipif(not USER or not PASSWORD, reason="needs ANTWEB_TEST_USER / ANTWEB_TEST_PASSWORD"),
              needs("uploader"), needs("admin")]

NAME = ("Amblyoponinae", "Mystrium", "mysticum")       # a valid AntCat species on every server
LOAN = "zzloan to the e2e museum"
UNPUBLISHED = "holotype of Mystrium zzunpublished"
PREPARED = "zzpreparer"
NOTE = "Columns that AntWeb does not read or does not show on the specimen page"


def _file(extra):
    header = BASELINE_HEADER + ("\tOnLoan\tUnpublishedType\tDNA prepared by\tSpecimenNotes" if extra else "")
    lines = [header]
    for n in (1, 2):
        row = [code(n), *NAME, "Madagascar", "-18.91", "47.52", "AntWeb e2e test"]
        if extra:
            row += [LOAN, UNPUBLISHED, PREPARED, "zznote shown to all"]
        lines.append("\t".join(row))
    return "\n".join(lines) + "\n"


def _line_url(session):
    exists, page = specimen_page(session, code(1))
    assert exists, code(1) + " is not on the server after the upload"
    m = re.search(r"""id="upload-file-line">Upload File Line: <a href='([^']+)'""", page)
    assert m, "the specimen page does not link its upload line: " + re.sub(r"<[^>]+>", " ", page)[-600:]
    return unescape(m.group(1))


def _columns(html):
    return [unescape(c) for c in re.findall(r"<tr><td>([^<]*)</td><td>", html)]


@pytest.fixture(scope="module")
def views():
    up, token, _ = login("uploader")
    require_test_group(up)            # an upload replaces all of a group's specimens: the test group only
    try:
        r = upload_specimens(up, token, _file(extra=True))
        assert_upload_complete(r)   # inside the try: a failed upload still puts the plain baseline back
        url = _line_url(up)
        admin, _, _ = login("admin")
        other = new_session()
        post_login(other, USER, PASSWORD)
        info = other.get(BASE_URL + "/editSession.do", timeout=TIMEOUT).json()
        assert info.get("loggedIn"), "the test curator's login failed"
        got = {who: s.get(url, timeout=TIMEOUT) for who, s in (("owner", up), ("admin", admin), ("other", other))}
        got["details"] = {who: s.get(f"{BASE_URL}/logMgr.do?action=specimenDetails&code={code(1)}", timeout=TIMEOUT)
                          for who, s in (("owner", up), ("other", other))}
        got["url"] = url
        yield got
    finally:
        back = upload_specimens(up, token, _file(extra=False))     # the group's resting state
        assert_upload_complete(back)


@pytest.mark.parametrize("who", ["owner", "admin"])
def test_owning_group_and_administrator_see_the_whole_line(views, who):
    html = views[who].text
    assert views[who].status_code == 200, (who, views[who].status_code)
    for text in (LOAN, UNPUBLISHED, PREPARED, "zznote shown to all", "<b>raw text:</b>"):
        assert text in html, f"{who} does not see {text!r}"
    assert {"OnLoan", "UnpublishedType", "DNA prepared by", "SpecimenCode"} <= set(_columns(html)), _columns(html)
    assert NOTE not in html


def test_curator_of_another_group_sees_only_the_columns_antweb_uses(views):
    r = views["other"]
    assert r.status_code == 200, r.status_code
    html = r.text
    cols = _columns(html)
    for shown in ("SpecimenCode", "Subfamily", "[Species]Genus", "SpeciesName", "Country", "LocLatitude", "LocLongitude",
                  "CollectedBy", "SpecimenNotes"):
        assert shown in cols, (shown, cols)
    assert code(1) in html and "zznote shown to all" in html
    for hidden in ("OnLoan", "UnpublishedType", "DNA prepared by", LOAN, UNPUBLISHED, PREPARED, "<b>raw text:</b>", "<pre>"):
        assert hidden not in html, f"a curator of another group sees {hidden!r}"
    assert NOTE in html and "3 columns of this line are left out" in re.sub(r"\s+", " ", html), html[-900:]
    # nothing but columns the owning group sees too
    assert set(cols) <= set(_columns(views["owner"].text))


def test_stored_details_follow_the_same_rule(views):
    """logMgr.do?action=specimenDetails holds the file's other columns: whole for the owning group only."""
    owner, other = views["details"]["owner"].text, views["details"]["other"].text
    assert LOAN in owner and UNPUBLISHED in owner, re.sub(r"<[^>]+>", " ", owner)[:600]
    for hidden in (LOAN, UNPUBLISHED, PREPARED):
        assert hidden not in other, f"a curator of another group sees {hidden!r} in the stored details"
    assert NOTE in other


def test_whole_file_stays_with_the_owning_group(views):
    """Unchanged (2026-10-18): the whole upload file is for the group's own curators and administrators."""
    name = re.search(r"file=([^&]+)", views["url"]).group(1)
    other = new_session()
    post_login(other, USER, PASSWORD)
    r = other.get(f"{BASE_URL}/uploadFile.do?file={name}", timeout=TIMEOUT)
    assert r.status_code == 404 and LOAN not in r.text, r.status_code
