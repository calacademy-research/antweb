"""The texts about the red flag of an outlier answered "wrong" say what the code does.

Since 2026-12-17 an upload sets the flag again for every answer "wrong" (SpecimenUpload.importSpecimens calls
OutlierReviewDb.reapplyWrong; tests/unit/test_outlier_flags_after_upload.py), and Reopen takes the flag away. Four
texts still said the flag lasts only until the group's next upload, and one that a weekly count follows (the count
has no schedule: an administrator starts it).

Run: python3 tests/unit/test_outlier_flag_texts.py   (also in .github/workflows/tests.yaml)
"""
import csv
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def _read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", newline="") as f:
        return f.read()


def _flat(text):
    return re.sub(r"\s+", " ", text.replace(" * ", " "))


STALE = ("does not survive the group's next upload", "lasts until the group's next upload", "until the next upload)",
         "until the next upload of corrected data", "Nothing here removes a red flag", "a weekly job follows")


def test_the_action_says_the_flag_is_set_again_and_reopen_lifts_it():
    src = _flat(_read("src", "org", "calacademy", "antweb", "curate", "OutlierReviewAction.java"))
    doc = src[:src.index("public final class OutlierReviewAction")]
    for stale in STALE:
        assert stale not in doc, stale
    assert "reapplyWrong" in doc, "the class comment names what sets the flag again after an upload"
    assert "Reopen" in doc and "takes" in doc, "the class comment says Reopen takes the flags away"


def test_the_catalog_note_says_the_flag_is_set_again():
    with open(os.path.join(ROOT, "docs", "catalog", "actions.csv"), encoding="utf-8", newline="") as f:
        rows = [r for r in csv.DictReader(f) if r["key"] == "/possibleOutliers"]
    assert len(rows) == 1
    note = rows[0]["notes"]
    for stale in STALE:
        assert stale not in note, stale
    assert "set again after each upload" in note, note


def test_the_data_model_says_the_flag_is_set_again_and_the_count_has_no_schedule():
    doc = _flat(_read("docs", "data-model.md"))
    for stale in STALE:
        assert stale not in doc, stale
    assert doc.count("reapplyWrong") >= 2, "the specimen.flag row and the answer table's section name reapplyWrong"
    outlier = doc[doc.index("### `distribution_outlier`"):doc.index("### `distribution_outlier_answer`")]
    assert "no schedule" in outlier, "the count has no schedule: an administrator starts it"


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
