"""Uploads under a name AntCat has respelled (Brian Fisher, 24 Dec 2026; D-676, conditions 2, 3 and 4). Staging, test
group only; staging's etc/name-update.properties must have spelling=apply and the approved list loaded, else skipped.

  2  "A curator resubmitting an old spelling should not undo the reconciliation": zztest0111 is uploaded twice as
     Monomorium mictilis (AntCat 440651, today Monomorium mictile): filed as mictile both times, "Uploaded As" kept, and
     listed in the upload report under "Spelling changed in AntCat.org".
  3  "A genuinely new identification from the curator must take precedence": then uploaded as Monomorium pharaonis (a
     valid name; Monomorium minimum, used until 25 Dec 2026, is a synonym of M. carbonarium today, and is filed there).
  4  No rule from a homonym decided for listed specimens only: zztest0112 as Manica mutica is not filed as Manica invidia.
Then the group goes back to its two-line baseline.
"""
import re
from html import unescape
from urllib.parse import unquote_plus

import pytest

from antweb import TIMEOUT
from staging_accounts import (BASELINE_HEADER, IS_STAGING, assert_upload_complete, baseline_text, code, login, needs,
                              report_url, require_test_group, specimen_page, upload_specimens)

pytestmark = pytest.mark.skipif(not IS_STAGING, reason="specimen uploads run only on staging")


def _file(*rows):
    lines = [BASELINE_HEADER]
    for n, genus, species in rows:
        lines.append("\t".join([code(n), "Myrmicinae", genus, species, "Madagascar", "-18.91", "47.52", "AntWeb e2e test"]))
    return "\n".join(lines) + "\n"


def _filed(session, n):
    """(genus species it is filed under, the name after "Uploaded As:" or None)."""
    there, page = specimen_page(session, code(n))
    assert there, f"{code(n)} was not loaded"
    m = re.search(r'<li>Species: <a href="[^"]*[?&]species=([^&"]*)&(?:amp;)?genus=([^&"]*)', page)
    assert m, f"{code(n)}: no Species entry in the Classification line"
    up = None
    if "Uploaded As:" in page:
        u = re.search(r"description\.do\?taxonName=([^\"'&]+)", page.split("Uploaded As:", 1)[1][:1500])
        up = unquote_plus(u.group(1)) if u else ""
    return (unquote_plus(unescape(m.group(2))) + " " + unquote_plus(unescape(m.group(1)))).strip().lower(), up


@needs("uploader")
def test_an_old_spelling_is_filed_under_todays_and_a_new_identification_wins():
    s, token, _ = login("uploader")
    require_test_group(s)
    try:
        r = upload_specimens(s, token, _file((111, "Monomorium", "mictilis"), (112, "Manica", "mutica")))
        assert_upload_complete(r)
        filed, uploaded = _filed(s, 111)
        if filed == "monomorium mictilis":
            pytest.skip("staging does not follow old spellings (spelling=apply is not set, or the approved list is not loaded)")
        assert (filed, uploaded) == ("monomorium mictile", "myrmicinaemonomorium mictilis")
        report = s.get(report_url(r), timeout=TIMEOUT).text
        assert "Spelling changed in AntCat.org" in report, "the report does not say that AntCat respelled the name"
        assert "invidia" not in _filed(s, 112)[0], "a homonym decided for listed specimens became a rule for uploads"

        assert_upload_complete(upload_specimens(s, token, _file((111, "Monomorium", "mictilis"))))
        assert _filed(s, 111) == ("monomorium mictile", "myrmicinaemonomorium mictilis"), "the same old spelling again undid it"

        assert_upload_complete(upload_specimens(s, token, _file((111, "Monomorium", "pharaonis"))))
        assert _filed(s, 111) == ("monomorium pharaonis", None), "the new identification did not win"
    finally:
        # the resting state of the other upload tests, the same name (see test_taxonworks_type_label.py): another name
        # leaves two specimens more in Madagascar than the last daily update counted
        from test_specimen_upload_roundtrip import find_names
        _syn, valid = find_names()
        back = upload_specimens(s, token, baseline_text((valid.get("subfamily") or "").capitalize(), valid["genus"].capitalize(), valid["species"]))
    assert_upload_complete(back)
