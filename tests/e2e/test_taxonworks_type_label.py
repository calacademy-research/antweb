"""The TaxonWorks upload and a historical type label (Brian Fisher, 24 and 26 Dec 2026; D-664, D-665, D-704, D-705). Staging, test group only.

As the test uploader, a TaxonWorks archive (data.tsv) of nine records goes through upload.do?action=taxonWorksUpload:
the same transformer and the same specimen upload as the nightly TaxonWorks step of the daily update, which staging's
daily update does not have.
  zztest0101  typeStatus empty, verbatimTypeStatus the first wording   -> "Not type material", its own badge
  zztest0102  typeStatus empty, another verbatimTypeStatus             -> no type status: that column stays unread
  zztest0103  a paratype in typeStatus, the wording beside it          -> TaxonWorks' own type status wins, counted
  zztest0104  neither                                                  -> no type status
  zztest0105  the form of 26 December, not type material               -> two rows, "Not type material"; category D only
  zztest0106  the form of 26 December, requires review                 -> two rows, "Requires review"; category C only
  zztest0107  typeStatus empty, "type status requires review: <name>"  -> "Requires review", category C (27 Dec, D-717)
  zztest0108  a syntype, "original type series (role unresolved): .."  -> the text wins: its sentence, category B, counted
  zztest0109  a paralectotype, the review text beside it               -> the text wins: "Requires review", not counted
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
NOT_MATERIAL = "historical type label (not type material): \u201cCotypus\u201d of Strumigenys horvathi Emery, 1897"
UNRESOLVED = ("historical type label (requires review): \u201cTypus\u201d, \u201ccaptiosa \u2640 type\u201d, "
              "\u201cdesignated lectotype H. Feldhaar\u201d of Crematogaster (Decacrema) captiosa Forel, 1911")
REVIEW_TEXT = "type status requires review: Acropyga oceanica"
SERIES = "original type series (role unresolved): Aphaenogaster belti Forel, 1895"
SERIES_SHOWN = "Original type series. Individual status as lectotype or paralectotype unresolved. \u2014 Aphaenogaster belti Forel, 1895"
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
    for n, status, verbatim in [(101, "", LABEL), (102, "", OTHER), (103, OWN, LABEL), (104, "", ""),
                                (105, "", NOT_MATERIAL), (106, "", UNRESOLVED),
                                (107, "", REVIEW_TEXT), (108, "syntype of Aphaenogaster belti", SERIES),
                                (109, "paralectotype of Acropyga oceanica", REVIEW_TEXT)]:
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
        for n in range(101, 110):
            there, pages[n] = specimen_page(s, code(n))
            assert there, f"{code(n)} was not loaded"
        assert "Type status: Not type material" in _text(pages[101]), "the first wording is not read"
        assert "Historical type label: type of Formica nitida Razoumowsky, 1789" in _text(pages[101])
        for n, status, label in ((105, "Not type material", "\u201cCotypus\u201d \u2014 Strumigenys horvathi Emery, 1897"),
                                 (106, "Requires review", "\u201cTypus\u201d, \u201ccaptiosa \u2640 type\u201d, \u201cdesignated "
                                  "lectotype H. Feldhaar\u201d \u2014 Crematogaster (Decacrema) captiosa Forel, 1911")):
            assert "Type status: " + status in _text(pages[n]) and "Historical type label: " + label in _text(pages[n]), n
            assert 'id="type_antcat"' in pages[n] and 'id="type_badge"' not in pages[n], n
        for n in (101, 105):
            assert 'id="type_label_badge"' in pages[n] and 'id="type_review_badge"' not in pages[n], n
        assert 'id="type_review_badge"' in pages[106]
        # each is found by its own type category and by no other; a type search lists the unresolved one only
        search = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&resultRank=specimen&output=list&genus=camponotus&genusSearchType=equals&specimenCode="
        for n in (107, 109):
            assert "Type status: Requires review \u2014 Acropyga oceanica" in _text(pages[n]), n
            assert 'id="type_review_badge"' in pages[n] and 'id="type_badge"' not in pages[n], n
        assert SERIES_SHOWN in _text(pages[108]) and 'id="type_badge"' in pages[108] and "(other type material)" in _text(pages[108])
        for n, letter in ((105, "D"), (106, "C"), (107, "C"), (108, "B"), (109, "C")):
            for category in ("A", "B", "C", "D"):
                found = s.get(BASE_URL + search + code(n) + "&typeCategory=" + category, timeout=max(TIMEOUT, 180)).text
                row = re.search(r"specimen\.do\?code=" + code(n), found, flags=re.I)
                assert bool(row) == (category == letter), (n, category)
            types = s.get(BASE_URL + search + code(n) + "&types=on", timeout=max(TIMEOUT, 180)).text
            assert bool(re.search(r"specimen\.do\?code=" + code(n), types, flags=re.I)) == (n != 105), n
        assert OTHER not in _text(pages[102]), "another verbatimTypeStatus was read"
        assert OWN in _text(pages[103]) and "Historical type label" not in _text(pages[103]), "TaxonWorks' own type status must win"
        assert 'id="type_badge"' in pages[103]
        for n in (102, 104):
            assert 'id="type_label_badge"' not in pages[n]
            assert 'id="type_review_badge"' not in pages[n] and 'id="type_badge"' not in pages[n], n
    finally:
        # the resting state of the other upload tests, the same name: under another name (Camponotus maculatus until
        # 25 Dec 2026) the daily update counted two specimens that the next run moved, and three count checks failed
        from test_specimen_upload_roundtrip import find_names
        _syn, valid = find_names()
        back = upload_specimens(s, token, baseline_text((valid.get("subfamily") or "").capitalize(), valid["genus"].capitalize(), valid["species"]))
    assert_upload_complete(back)
    assert not specimen_page(s, code(101))[0], "the test records are gone after the baseline upload"
