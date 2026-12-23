"""Small findings of the review of #514 on staging and of a tester on the live site, 22 and 23 Dec 2026.

  a. A pasted list of codes narrowed by ticks: the count line starts with what is shown, "4 specimens with images ·
     2 species, of the 14 codes pasted. In the order of your list." (it started "14 codes pasted.").
  b. View images, All specimens: "Sorted by name, then code" (was "... then specimen code", on a second row at 1,280
     px), and the row of controls is made closer so that it stays one row.
  c. The chooser of Compare images says under its buttons what "View all images in rows" is (it was a tooltip only,
     which a touch screen never shows).
  d. That button keeps the chooser's From: with All of AntWeb the next page counted "13 species" where the chooser
     said 14.
  e. The field guide: "1 time found in ...", not "1 times".
  f. A specimen row with an adm2 that repeats its adm1 says the name once ("Madagascar: Diana: Diana:").

a to d run the page's own script under Node (tests/unit/compare_images_harness.js); e and f read the sources (their
logic is in SpecimenShowTest).

Run: python3 tests/unit/test_review_batch_three.py   (also in .github/workflows/tests.yaml; needs node)
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from test_compare_images_feedback import PAGE, THREE, data, play, read   # noqa: E402
from test_compare_images_columns import chooser   # noqa: E402

REPORT = {"pasted": 14, "repeated": 0, "unmatched": 0, "labelOnly": 0, "noImages": 0, "imaged": 4, "species": 2}


def line(search, **report):
    d = data(THREE)
    d["report"] = dict(REPORT, **report)
    (start,), = play({"data": d, "search": search})
    return start["countLine"]


def test_a_a_ticked_code_list_starts_with_what_is_shown():
    ticked = "?output=viewImages&specimenCode=a%0Ab&ticked=1"
    assert line(ticked) == "4 specimens with images \u00b7 2 species, of the 14 codes pasted. In the order of your list.", line(ticked)
    assert line(ticked, repeated=2) == "4 specimens with images \u00b7 2 species, of the 14 codes pasted \u00b7 2 repeated. In the order of your list."
    assert line(ticked, noImages=1).startswith("4 specimens with images \u00b7 2 species \u00b7 1 found without images, of the 14 codes pasted.")
    # without ticks the line is as it was
    plain = line("?output=viewImages&specimenCode=a%0Ab")
    assert plain == "14 codes pasted. 4 specimens with images \u00b7 2 species. In the order of your list.", plain
    assert line("?output=viewImages&unticked=1&specimenCode=a") == plain, "ticked=1 is read as a whole parameter"


def test_b_sorted_by_name_then_code_on_one_row():
    row = {"code": "casent0172015", "name": "Mystrium voeltzkowi", "taxonName": "amblyoponinaemystrium voeltzkowi", "url": "description.do?x=1",
           "caste": "worker", "country": "Madagascar", "shots": {"h": [1], "p": [1]}}
    d = {"bySpecimen": True, "fromList": False, "rows": [row, dict(row, code="casent0172016")], "columns": [], "imgRoot": "https://static.example",
         "app": "https://www.example", "page": 1, "pages": 1, "total": 2, "listed": 2, "countLine": "1 species with images"}
    (all_,), (one,) = play({"data": d}, {"data": dict(d, onePerSpecies=True)})
    assert all_["sorted"] == "Sorted by name, then code", all_["sorted"]
    assert one["sorted"] == "Sorted by name"
    page = read(*PAGE)
    assert "then specimen code" not in page
    style = page[page.index("<style>"):page.index("</style>")]
    rule = style[style.index("@media (min-width: 701px) {\n  #ci_controls.ci_one_row"):]
    rule = rule[:rule.index("\n}") + 2]
    # The estimate of commit 66f7eb43 (about 944 px with "Sorted by name", in a column of 976 px), continued: the
    # longer words add about 62 px; the slider (110 to 90 px), the buttons (8 to 7 px each side) and the gap (12 to
    # 10 px) give back about 38: about 968 px. The words take the room that is left and are cut with "..." (their
    # title says them whole) before they would take a row of their own.
    for piece in ("#ci_controls.ci_one_row { gap:8px 10px; }", "#ci_controls.ci_one_row button { padding:5px 7px; }",
                  "#ci_controls.ci_one_row #ci_size { width:90px; }",
                  "#ci_controls.ci_one_row #ci_sorted { flex:1 1 120px; min-width:0; margin-left:0; text-align:right; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }"):
        assert piece in rule, piece
    assert all_["sortedTitle"] == "Sorted by name, then code", "the whole words on hover, should they be cut"


HINT = "One row per specimen, with Zoom. To compare species side by side in columns, tick up to 10."


def test_c_the_chooser_says_under_its_buttons_what_view_all_is():
    (start,), = play({"data": chooser(viewAllLabel="View all images in rows", viewAllHint=HINT, imagesFrom="all")})
    assert start["viewAll"]["text"] == "View all images in rows"
    assert start["viewAllHint"] == HINT, start["viewAllHint"]
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'data.put("viewAllHint", ResultCounts.VIEW_ALL_IN_ROWS_HINT);' in java
    page = read(*PAGE)
    # after the two buttons, before the box that narrows the list
    assert page.index("box.appendChild(go);") < page.index("box.appendChild(hint);") < page.index("box.appendChild(filter);")


def test_d_view_all_keeps_the_choosers_from():
    def href(search, **more):
        (start,), = play({"data": chooser(**more), "search": search})
        return start["viewAll"]["href"]
    base = "?searchMethod=advancedSearch&country=Mayotte&output=compareImages"
    h = href(base, imagesFrom="all")
    assert re.search(r"[?&]imagesFrom=all(&|$)", h) and "output=viewImages" in h and "one=0" in h, h
    h = href(base + "&imagesFrom=all", imagesFrom="all", imagesFromExplicit=True)
    assert h.count("imagesFrom=") == 1 and "imagesFrom=all" in h, h
    h = href(base + "&imagesFrom=search", imagesFrom="search")
    assert h.count("imagesFrom=") == 1 and "imagesFrom=search" in h, h
    assert "imagesFrom" not in href("?searchMethod=advancedSearch&genus=Mystrium&output=compareImages"), "a search without a place has no From"


def test_e_one_time_found():
    """The singular is written by the next-batch change's own helpers (Taxon.foundTimes, Taxon.times: "found once
    in", "1 time ", "14 times "), which this batch took at the merge instead of its own."""
    java = read("src", "org", "calacademy", "antweb", "Taxon.java")
    assert 'n == 1 ? "found once in "' in java and '(n == 1 ? " time " : " times ")' in java
    assert java.count("foundTimes(count)") >= 1 and java.count("+ times(count") == 2, "habitats, microhabitats and methods"
    assert java.count('" times') == 2, "only the two helpers write ' times'; anything else can say '1 times'"


def test_f_adm2_that_repeats_adm1_is_said_once():
    java = read("src", "org", "calacademy", "antweb", "Specimen.java")
    fn = java[java.index("public String getLocalityInfoString(String sortBy)"):]
    fn = fn[:fn.index("String linkName")]
    assert "SpecimenShow.adm2Once(getAdm1(), getAdm2())" in fn, fn


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print(len(tests), "tests passed")
