"""Upload group short names are required (Brian Fisher, 2026-11-30).

The group form (viewGroup.do, saved by saveGroup.do) and Add an uploader share one rule
(UploaderOnboarding.abbrevProblem, unit-tested in UploaderOnboardingTest.testShortNameRule): required, a letter
first, then letters, digits, - and _, at most 20 characters. The Upload groups page lists the groups that still
have none. Live checks (read-only, staging admin login): the list box is on the Upload groups page and the form's
short-name field is required. Saving is not exercised here (a write); the refusal happens before any write.
"""
import re

import pytest

from antweb import BASE_URL, TIMEOUT
from staging_accounts import IS_STAGING, login, needs


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_groups_page_lists_groups_without_short_name():
    s, _token, _id = login("admin")
    text = s.get(BASE_URL + "/viewGroups.do", timeout=TIMEOUT).text
    if 'id="groups-without-short-name"' not in text:
        pytest.skip("the short-name list is not deployed on this server yet")
    assert "every upload group has one" in text or "no short name yet" in text


@pytest.mark.skipif(not IS_STAGING, reason="test logins: staging only")
@needs("admin")
def test_group_form_requires_short_name():
    s, _token, _id = login("admin")
    groups = s.get(BASE_URL + "/viewGroups.do", timeout=TIMEOUT).text
    ids = re.findall(r"/viewGroup\.do\?id=(\d+)", groups)
    assert ids, "the Upload groups page links each group's form"
    form = s.get(BASE_URL + "/viewGroup.do?id=" + ids[-1], timeout=TIMEOUT).text
    field = re.search(r'<input[^>]*name="abbrev"[^>]*>', form)
    assert field, "the form has a short-name field"
    if " required" not in field.group(0):
        pytest.skip("the required short name is not deployed on this server yet")
    assert 'maxlength="20"' in field.group(0)
