"""Specimen codes held by other groups (Brian Fisher 2026-10-20; built 2026-12-10).

list.do?action=codesHeldElsewhere lists the specimens whose code starts with an institution's prefix (default
casent, the CAS codes) but that another upload group holds, grouped by the holding group, with the group's curators,
the taxon and the date uploaded, and a CSV per group, so Brian can write each institution to delete records that
are now at CAS. Admins only. Grouping and CSV are unit-tested in CodesElsewhereReportTest (CI).
"""
import pytest

from antweb import BASE_URL, REPO_ROOT, TIMEOUT, classify, get, new_session
from test_reports_plain_language import admin, admin_only, curator, staging_only  # noqa: F401 (fixtures)

PAGE = "/list.do?action=codesHeldElsewhere"
CSV = "/list.do?action=codesHeldElsewhere&format=csv"
CSV_HEADER = "holding group,specimen code,taxon name,uploaded,group curators,specimen page"


def _text(path):
    return (REPO_ROOT / path).read_text(encoding="utf-8", errors="replace")


def test_query_is_bound_and_admin_checked_first():
    db = _text("src/org/calacademy/antweb/home/SpecimenDb.java")
    q = db[db.index("getCodesHeldElsewhere("):]
    q = q[:q.index("return rows;")]
    assert "prepareStatement(" in q and "code like ?" in q and "access_group" in q
    la = _text("src/org/calacademy/antweb/util/ListAction.java")
    assert la.index('"codesHeldElsewhere".equals(action)') < la.index("CodesElsewhereReport.csv(")
    assert "list.do?action=codesHeldElsewhere" in _text("web/curate/curatorLinks.jsp")


@pytest.mark.parametrize("url", [PAGE, CSV])
def test_page_and_csv_need_login(url):
    r = get(new_session(), url)
    assert r.category == "login", (url, r)


@staging_only
@pytest.mark.parametrize("url", [PAGE, CSV])
def test_page_and_csv_refused_for_curator(curator, url):  # noqa: F811
    r = curator.get(BASE_URL + url, timeout=TIMEOUT)
    assert r.status_code < 500 and classify(r).category == "login", (url, classify(r))
    assert "text/csv" not in r.headers.get("Content-Type", "")


@admin_only
def test_page_lists_casent_codes_of_other_groups(admin):  # noqa: F811
    r = admin.get(BASE_URL + PAGE, timeout=max(TIMEOUT, 300))
    assert r.status_code == 200 and classify(r).category == "ok", classify(r)
    assert "Specimen codes held by other groups" in r.text
    assert "What this shows:" in r.text
    if "None: no other group holds" not in r.text:
        assert "Download this list (CSV)" in r.text
        assert "specimen.do?code=casent" in r.text


@admin_only
def test_csv_download_for_admin(admin):  # noqa: F811
    r = admin.get(BASE_URL + CSV, timeout=max(TIMEOUT, 300))
    assert r.status_code == 200, r.status_code
    assert r.headers.get("Content-Type", "").startswith("text/csv"), r.headers.get("Content-Type")
    assert "attachment" in r.headers.get("Content-Disposition", "")
    lines = r.text.splitlines()
    assert lines[0] == CSV_HEADER
    assert all(",casent" in line for line in lines[1:50])
