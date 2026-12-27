"""The TaxonWorks upload and an old type label (Brian Fisher, 24 Dec 2026; D-664, D-665). Staging, test group only.

As the test uploader, a TaxonWorks archive (data.tsv) of four records goes through upload.do?action=taxonWorksUpload:
the same transformer and the same specimen upload as the nightly TaxonWorks step of the daily update, which staging's
daily update does not have.
  zztest0101  typeStatus empty, verbatimTypeStatus the agreed wording  -> the wording is its type status, group C:
                                                                         the review badge, no type badge
  zztest0102  typeStatus empty, another verbatimTypeStatus             -> no type status: that column stays unread
  zztest0103  a paratype in typeStatus, the wording beside it          -> TaxonWorks' own type status wins, counted
  zztest0104  neither                                                  -> no type status
Then the group goes back to its two-line baseline.
"""
import html
import os
import re

import pytest

from antweb import BASE_URL, TIMEOUT
from staging_accounts import (IS_STAGING, assert_upload_complete, baseline_text, code, job_url, login, needs,
                              require_test_group, skip_if_busy, specimen_page, upload_specimens, wait_for_job, zip_of)

pytestmark = pytest.mark.skipif(not IS_STAGING, reason="specimen uploads run only on staging")

LABEL = "type of Formica nitida Razoumowsky, 1789 (historical type label; not type material)"
OTHER = "zztest old red label"
OWN = "paratype of Camponotus maculatus"
# The header of a real export, as in the unit test's fixture (the transformer refuses an archive that lacks its columns).
FIXTURE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "test", "org", "calacademy", "antweb",
                       "upload", "fixtures", "taxonworks-data.tsv")
VERBATIM = "TW:DataAttribute:CollectionObject:verbatimTypeStatus"


def _archive():
    with open(FIXTURE, encoding="utf-8") as f:
        columns = f.readline().rstrip("\r\n").split("\t")
    if VERBATIM not in columns:
        columns.append(VERBATIM)
    same = {"TW:DataAttribute:CollectingEvent:adm1": "Toamasina", "TW:DataAttribute:CollectingEvent:Country": "Madagascar",
            "country": "Madagascar", "stateProvince": "Toamasina", "decimalLatitude": "-18.9", "decimalLongitude": "48.4",
            "genus": "Camponotus", "specificEpithet": "maculatus", "TW:Internal:otu_name": "Camponotus maculatus",
            "taxonRank": "species", "subfamily": "Formicinae", "family": "Formicidae", "recordedBy": "AntWeb e2e test",
            "institutionCode": "CAS"}
    lines = ["\t".join(columns)]
    for n, status, verbatim in [(101, "", LABEL), (102, "", OTHER), (103, OWN, LABEL), (104, "", "")]:
        row = dict(same, catalogNumber=code(n).upper(), typeStatus=status)
        row[VERBATIM] = verbatim
        row["TW:Internal:collection_object_id"] = str(9100000 + n)
        lines.append("\t".join(row.get(c, "") for c in columns))
    return zip_of("data.tsv", "\n".join(lines) + "\n")


def _text(page):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", page)))


@needs("uploader")
def test_the_taxonworks_upload_uses_the_agreed_wording_and_no_other_verbatim_type_status():
    s, token, _ = login("uploader")
    require_test_group(s)
    try:
        r = s.post(BASE_URL + "/upload.do", headers={"X-CSRF-Token": token}, data={"action": "taxonWorksUpload"},
                   files={"theFile": ("zztest_taxonworks.zip", _archive(), "application/zip")}, timeout=max(TIMEOUT, 120),
                   allow_redirects=False)
        url = job_url(r)
        if not url:
            skip_if_busy(r)
            pytest.fail("the TaxonWorks upload did not start: " + _text(r.text)[:400])
        assert_upload_complete(wait_for_job(s, url))

        pages = {}
        for n in (101, 102, 103, 104):
            there, pages[n] = specimen_page(s, code(n))
            assert there, f"{code(n)} was not loaded"
        assert LABEL in _text(pages[101]), "the agreed wording is not the type status"
        assert 'id="type_review_badge"' in pages[101] and 'id="type_badge"' not in pages[101]
        assert OTHER not in _text(pages[102]), "another verbatimTypeStatus was read"
        assert OWN in _text(pages[103]) and LABEL not in _text(pages[103]), "TaxonWorks' own type status must win"
        assert 'id="type_badge"' in pages[103]
        for n in (102, 104):
            assert 'id="type_review_badge"' not in pages[n] and 'id="type_badge"' not in pages[n], n
    finally:
        # the resting state of the other upload tests, the same name: under another name (Camponotus maculatus until
        # 25 Dec 2026) the daily update counted two specimens that the next run moved, and three count checks failed
        from test_specimen_upload_roundtrip import find_names
        _syn, valid = find_names()
        back = upload_specimens(s, token, baseline_text((valid.get("subfamily") or "").capitalize(), valid["genus"].capitalize(), valid["species"]))
    assert_upload_complete(back)
    assert not specimen_page(s, code(101))[0], "the test records are gone after the baseline upload"
