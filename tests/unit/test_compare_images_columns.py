#!/usr/bin/env python3
"""Compare images: the line under a column's name, and the chooser's button to View images (a tester on the live
site, 22 Dec 2026).

4. On the chooser (more than 10 species with images) the button "View all images (29 specimens)" opened View images
   with one specimen per species. It now says where it goes, "View all images in rows (29 specimens)", with a hint,
   and opens View images with Show = All specimens (one=0), so the number it names is the number shown.
6. With Caste = Worker a column whose species has images, but none of a worker, said "no image" (Mystrium mgm09: its
   only imaged specimen is a male). It now says "no worker of 1 imaged specimen"; "no image" is left for a species
   without any imaged specimen.

Runs the page's own script under Node (tests/unit/compare_images_harness.js, a stand-in for the page).
Run: python3 tests/unit/test_compare_images_columns.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "compare_images_harness.js")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def play(*scenarios):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
        json.dump(list(scenarios), f)
        name = f.name
    try:
        out = subprocess.run([node, HARNESS, ROOT, name], capture_output=True, text=True, timeout=60)
    finally:
        os.unlink(name)
    assert out.returncode == 0, out.stderr[-2000:]
    return json.loads(out.stdout)


def sp(code, caste, shots):
    return {"code": code, "caste": caste, "type": "", "picked": False, "suggested": False, "country": "Madagascar", "shots": shots}


def column(name, specimens):
    return {"name": name, "url": "description.do?x=1", "specimens": specimens}


def columns(*cols):
    return {"columns": list(cols), "imgRoot": "https://static.example", "app": "https://www.example", "truncated": False}


WORKERS = column("Mystrium rogeri", [sp("casent0000001", "worker", {"h": [1], "p": [1]}), sp("casent0000002", "worker", {"h": [1]}),
                                     sp("casent0000003", "queen", {"h": [1]})])
MALE_ONLY = column("Mystrium mgm09", [sp("casent0000010", "male", {"p": [1]})])
MALE_WITH_HEAD = column("Mystrium mgm10", [sp("casent0000020", "male", {"h": [1]}), sp("casent0000021", "queen", {"p": [1]}),
                                           sp("casent0000022", "queen", {"p": [1]})])
WORKER_NO_HEAD = column("Mystrium mgm11", [sp("casent0000030", "worker", {"p": [1]}), sp("casent0000031", "worker", {"d": [1]}),
                                           sp("casent0000032", "male", {"p": [1]})])


def counts(cols, hash_):
    (start,), = play({"data": columns(*cols), "hash": hash_})
    return start["counts"]


# --- fault 6: the line under a column's name ---------------------------------------------------------------------------

def test_6_no_worker_of_the_imaged_specimens():
    got = counts([WORKERS, MALE_ONLY, MALE_WITH_HEAD], "#view=h&caste=worker")
    assert got[0] == "2 workers of 3 imaged specimens", got
    assert got[1] == "no worker of 1 imaged specimen", got     # it read "no image"
    assert got[2] == "no worker of 3 imaged specimens", got    # a male is shown in its place; it read "no worker image"


def test_6_queen_and_male_likewise():
    got = counts([WORKERS, MALE_WITH_HEAD], "#view=h&caste=male")
    assert got[0] == "no male of 3 imaged specimens", got
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=queen")
    assert got[1] == "no queen of 1 imaged specimen", got


def test_6_workers_without_an_image_of_the_view_are_not_denied():
    got = counts([WORKERS, WORKER_NO_HEAD], "#view=h&caste=worker")
    assert got[1] == "no head image of 2 workers", got
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=all")
    assert got[1] == "no head image of 1 imaged specimen", got


def test_6_caste_all_and_counts_as_before():
    got = counts([WORKERS, MALE_ONLY], "#view=p&caste=all")
    assert got == ["1 of 3 imaged specimens", "1 imaged specimen"], got
    got = counts([WORKERS, MALE_ONLY], "#view=all&caste=all")
    assert got == ["3 imaged specimens", "1 imaged specimen"], got


def test_6_no_image_only_without_any_imaged_specimen():
    page = read("web", "search", "compareImages-body.jsp")
    fn = page[page.index("function columnLine("):]
    fn = fn[:fn.index("\n  }\n") + 5]
    assert re.search(r"if \(!imagedAll\) return 'no image';", fn), fn


# --- fault 4: the chooser's button to View images ---------------------------------------------------------------------

def chooser(n=12, **more):
    d = {"columns": [], "chooser": [{"name": "Cataulacus sp%02d" % i, "specimens": 2 if i == 0 else 1} for i in range(n)], "chooserMax": 10,
         "countLine": "29 specimens \u00b7 12 species with images", "imgRoot": "https://static.example", "app": "https://www.example", "truncated": False}
    d.update(more)
    return d


def test_4_the_button_says_where_it_goes_and_opens_all_specimens():
    (start,), = play({"data": chooser(viewAllLabel="View all images in rows (29 specimens)",
                                      viewAllTitle="One row per specimen, with Zoom; to compare species side by side in columns tick up to 10.")})
    b = start["viewAll"]
    assert b["text"] == "View all images in rows (29 specimens)", b
    assert b["title"].startswith("One row per specimen, with Zoom"), b
    assert "output=viewImages" in b["href"] and re.search(r"[?&]one=0(&|$)", b["href"]), b["href"]


def test_4_the_words_come_from_result_counts():
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'data.put("viewAllLabel", ResultCounts.viewAllInRows(' in java and 'data.put("viewAllTitle", ResultCounts.VIEW_ALL_IN_ROWS_TITLE)' in java
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    # the number in the label is what View images, All specimens, then counts: specimens with any image
    assert "compare.setViewAllSpecimens(" in search
    page = read("web", "search", "compareImages-body.jsp")
    assert "'View all images (' +" not in page and "'View all images of this search'" not in page


def test_4_zoom_is_offered_on_the_rows_it_opens():
    row = {"code": "casent0172015", "name": "Cataulacus sp01", "taxonName": "myrmicinaecataulacus sp01", "url": "description.do?x=1", "caste": "worker",
           "country": "Madagascar", "shots": {"h": [1], "p": [1]}, "credits": {}}
    d = {"bySpecimen": True, "fromList": False, "rows": [row, dict(row, code="casent0172016")], "columns": [], "imgRoot": "https://static.example",
         "app": "https://www.example", "page": 1, "pages": 1, "total": 2, "listed": 2, "oneOffered": True}
    (start,), = play({"data": d})
    assert start["zoomShown"], "Zoom all to one part is not offered on View images, All specimens"


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError, KeyError, IndexError, TypeError) as e:
                failed += 1
                print("FAIL", name, "-", str(e)[:600])
    sys.exit(1 if failed else 0)
