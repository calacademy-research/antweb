"""A specimen upload sets again the red flags of the distribution outliers answered "wrong" (Brian Fisher,
2026-12-17), and that step never stops an upload.

An upload deletes the group's specimens and inserts them anew without their red flag (SpecimenUploadDb.dropSpecimens),
so after the specimens are saved SpecimenUpload.importSpecimens calls OutlierReviewDb.reapplyWrong for the group,
inside a try block that catches SQLException and RuntimeException. Both a curator's upload and the daily CAS
TaxonWorks upload go through importSpecimens (Uploader).

Run: python3 tests/unit/test_outlier_flags_after_upload.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def main():
    src = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "upload", "SpecimenUpload.java"), encoding="utf-8").read()
    assert src.count("reapplyWrong(") == 1, "reapplyWrong is called once in SpecimenUpload"
    start = src.index("public UploadDetails importSpecimens(")
    call = src.index("reapplyWrong(")
    assert call > start, "the call is in importSpecimens"
    assert call > src.index("compileMessages(accessGroup);", start), "after the specimens are saved and checked"
    block = src[src.rindex("try {", start, call):]
    catch = re.search(r"\}\s*catch\s*\(\s*SQLException\s*\|\s*RuntimeException\s+\w+\s*\)", block)
    assert catch, "the call is in a try block that catches SQLException and RuntimeException"
    assert block.index("reapplyWrong(") < catch.start(), "the catch belongs to the call's try block"
    assert "accessGroup.getId()" in block[:catch.start()], "only the uploading group's specimens"
    print("OK")


if __name__ == "__main__":
    main()
