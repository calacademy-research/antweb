#!/usr/bin/env python3
"""The far specimen that the end-to-end tests of the outliers page upload must be one the count reads (2026-12-26).

An upload red-flags a specimen whose coordinates lie outside its country (SpecimenUploadParse.isWithinCountryBounds),
and the count of the distribution outliers leaves red-flagged specimens out (OutlierDb.SPECIMENS_SQL). The far
specimen named Madagascar with coordinates in the South Pacific, so it never became a row of the list, and the nine
tests that answer that row were skipped in every full run (run 52045042924 of 26 Dec 2026). A specimen without a
country has no box to lie outside of. Reads the sources; needs no server.
"""
import ast
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8") as f:
        return f.read()


def far_line():
    """The cells of the far specimen's line, made by the test file's own _upload_text (run without its imports)."""
    source = read("tests", "e2e", "test_possible_outliers_answers.py")
    tree = ast.parse(source)
    keep = [n for n in tree.body if (isinstance(n, ast.FunctionDef) and n.name == "_upload_text")
            or (isinstance(n, ast.Assign) and any("FAR_" in ast.unparse(t) for t in n.targets))]
    assert len(keep) >= 3, "tests/e2e/test_possible_outliers_answers.py has _upload_text and the FAR_ constants"
    header = "SpecimenCode\tSubfamily\t[Species]Genus\tSpeciesName\tCountry\tLocLatitude\tLocLongitude\tCollectedBy"
    names = {"BASELINE_HEADER": header, "baseline_text": lambda *a: header + "\n", "code": lambda n: "zztest%04d" % n}
    exec(compile(ast.Module(body=keep, type_ignores=[]), "test_possible_outliers_answers.py", "exec"), names)  # noqa: S102
    text = names["_upload_text"]({"subfamily": "myrmicinae", "genus": "tetramorium", "species": "bicarinatum"}, far=True)
    return dict(zip(header.split("\t"), text.splitlines()[1].split("\t")))


def test_the_far_specimen_names_no_country():
    row = far_line()
    assert row["SpecimenCode"] == "zztest0011" and row["LocLatitude"] and row["LocLongitude"], row
    assert row["Country"] == "", ("the far specimen names the country %r: its coordinates lie outside it, the upload "
                                  "red-flags it and the count leaves it out" % row["Country"])


def test_the_two_rules_this_rests_on():
    upload = read("src", "org", "calacademy", "antweb", "upload", "SpecimenUploadParse.java")
    bounds = upload[upload.index("private String isWithinCountryBounds("):]
    assert "if (country == null) return null;" in bounds[:900], "a specimen without a country is not out of bounds"
    outliers = read("src", "org", "calacademy", "antweb", "home", "OutlierDb.java")
    assert 'SpecimenDb.notRedFlagged("s")' in outliers, "the count leaves red-flagged specimens out"


if __name__ == "__main__":
    failed = 0
    for name, test in sorted(globals().items()):
        if name.startswith("test_") and callable(test):
            try:
                test()
                print("ok  ", name)
            except AssertionError as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
