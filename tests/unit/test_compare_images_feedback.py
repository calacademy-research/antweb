#!/usr/bin/env python3
"""Two reports sent with the Feedback button by a curator, 22 Dec 2026, on View images and Compare images.

1. "The Zoom tool in Compare images is not available with the list of specimen codes pasted in Advanced search."
   A pasted list of codes opens Compare images with one row a specimen (the layout View images has); that layout hid
   "Zoom all to one part" on purpose. It is offered there now: a box drawn on one image zooms every image of that
   view (that column) to the same part.
2. "If multiple images (1, 2, 3), i.e., profile, wing, genitalia, clicking 2 or 3 takes you to top of page."
   A click on a shot number drew every row again: for a moment the page was a few short rows, so the browser put
   the window back to the top. The click now changes that one image and nothing else; the same for the Image size
   slider when it passes to the high resolution files, and for the zoom.

Runs the page's own script under Node (tests/unit/compare_images_harness.js, a stand-in for the page).
Run: python3 tests/unit/test_compare_images_feedback.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "compare_images_harness.js")
PAGE = ("web", "search", "compareImages-body.jsp")
ROW_IMG = "#compare_images .ci_srow img"


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def by_specimen(page):
    return page[page.index("function bySpecimenPage()"):page.index("// The species compared are named by the notice")]


def row(code, shots, name="Mystrium rogeri"):
    return {"code": code, "name": name, "taxonName": "myrmicinae" + name.lower(), "url": "description.do?x=1", "caste": "male",
            "country": "Madagascar", "shots": shots, "credits": {"p_1": "A. Photographer, 2020-01-01", "p_2": "B. Other, 2021-02-02"}}


def data(rows, from_list=True):
    """The data of a page with one row a specimen: a pasted list of codes (Compare images or View images)."""
    d = {"bySpecimen": True, "fromList": from_list, "rows": rows, "columns": [], "imgRoot": "https://static.example", "app": "https://www.example",
         "page": 1, "pages": 1, "total": len(rows), "listed": len(rows)}
    if from_list:
        d["entries"] = [{"code": r["code"], "status": "imaged"} for r in rows]
    return d


THREE = [row("casent0172015", {"h": [1], "p": [1, 2, 3], "d": [1]}),
         row("casent0172016", {"h": [1], "p": [1, 2], "d": [1]}),
         row("casent0172017", {"h": [1], "p": [1]})]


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


def srcs(snap, view):
    return [i["src"] for i in snap["imgs"] if i["view"] == view]


# --- report 1: Zoom all to one part on a pasted list of specimen codes ------------------------------------------------

def test_1_zoom_is_offered_for_a_pasted_list_of_codes():
    (start,), = play({"data": data(THREE)})
    assert start["rows"] == 4, start["rows"]   # the head row and three specimens
    assert start["zoomShown"], "Zoom all to one part is hidden on a pasted list of specimen codes"
    assert not start["zoomDisabled"] and start["zoomText"] == "Zoom all to one part" and start["zoomPressed"] == "false"
    assert not start["unzoomShown"]
    assert "Zoom all to one part" in start["help"], "Tips does not say how to zoom"


def test_1_zoom_is_offered_on_view_images_of_a_search_too():
    (start,), = play({"data": data(THREE, from_list=False)})
    assert start["zoomShown"], "the same layout, the same control"


def test_1_no_zoom_with_one_image_of_each_view():
    one = [row("casent0172015", {"h": [1], "p": [1]}), row("casent0172016", {"d": [1]})]
    (start,), = play({"data": data(one)})
    assert not start["zoomShown"], "nothing to compare: no view has two images"


def test_1_a_box_on_one_image_zooms_every_image_of_that_view():
    steps = [["click", "#ci_zoom"], ["box", ROW_IMG + "[data-view=p]", 1, 50, 30, 150, 90], ["click", "#ci_unzoom"]]
    start, picking, zoomed, whole = play({"data": data(THREE), "steps": steps})[0]
    assert picking["picking"] and picking["zoomPressed"] == "true" and picking["zoomText"].startswith("Draw a box")
    profiles = [i for i in zoomed["imgs"] if i["view"] == "p"]
    assert len(profiles) == 3 and all(i["zoomed"] for i in profiles), profiles
    assert all(i["src"].endswith("_high.jpg") for i in profiles), "a zoomed image is drawn from the high resolution file"
    assert not any(i["zoomed"] for i in zoomed["imgs"] if i["view"] != "p"), "only the view the box was drawn on zooms"
    assert zoomed["rowsKept"], "the rows were drawn again for the zoom: the page would jump"
    assert not zoomed["picking"] and zoomed["unzoomShown"] and zoomed["zoomText"] == "Zoom all to one part"
    assert "z=p_250_200_500_400" in zoomed["hash"], zoomed["hash"]   # kept in the address, in thousandths
    assert not any(i["zoomed"] for i in whole["imgs"]) and not whole["unzoomShown"] and "z=" not in whole["hash"]
    assert whole["rowsKept"] and srcs(whole, "p") == srcs(start, "p")


def test_1_a_link_with_a_zoom_opens_zoomed():
    (start,), = play({"data": data(THREE), "hash": "#x=l&z=h_100_100_300_300"})
    heads = [i for i in start["imgs"] if i["view"] == "h"]
    assert len(heads) == 3 and all(i["zoomed"] for i in heads) and start["unzoomShown"], heads


def test_1_the_layout_of_a_code_list_is_on_purpose_and_has_its_own_zoom():
    view = by_specimen(read(*PAGE))
    assert "['ci_views', 'ci_castes', 'ci_zoom']" not in view, "the row layout still hides the zoom control"
    assert "['ci_views', 'ci_castes'].forEach" in view, "View and Caste are still not for a page of rows"
    page = read(*PAGE)
    assert "#compare_images .ci_srow .ci_zoom img {" in page, "no style for a zoomed image of a row"
    assert "#compare_images.ci_picking .ci_srow img[data-view]" in page, "no crosshair while a box is drawn on a row's image"


# --- report 2: another shot of a view is shown in place ---------------------------------------------------------------

def test_2_a_shot_number_changes_that_image_and_no_row_is_drawn_again():
    steps = [["click", "#compare_images .ci_snav button", 1], ["click", "#compare_images .ci_snav button", 2]]
    start, two, three = play({"data": data(THREE), "steps": steps})[0]
    assert start["pressed"] == ["1", "1"], start["pressed"]
    assert srcs(start, "p")[0].endswith("casent0172015_p_1_med.jpg"), srcs(start, "p")
    assert two["rowsKept"], "a click on shot 2 drew every row again: the browser puts the window back to the top"
    assert srcs(two, "p")[0].endswith("casent0172015_p_2_med.jpg"), srcs(two, "p")
    assert two["pressed"] == ["2", "1"], two["pressed"]
    assert srcs(two, "p")[1:] == srcs(start, "p")[1:] and srcs(two, "h") == srcs(start, "h"), "another image changed"
    assert [i["title"] for i in two["imgs"] if i["view"] == "p"][0] == "B. Other, 2021-02-02", "the credit on hover is the old shot's"
    assert three["rowsKept"] and srcs(three, "p")[0].endswith("_p_3_med.jpg") and three["pressed"] == ["3", "1"]
    # shot 3 has no credit: the old one must not stay
    assert [i["title"] for i in three["imgs"] if i["view"] == "p"][0] == ""


def test_2_the_same_at_a_large_image_size_and_on_view_images():
    for from_list in (True, False):
        steps = [["click", "#compare_images .ci_snav button", 1]]
        start, two = play({"data": data(THREE, from_list), "hash": "#w=800&x=l", "steps": steps})[0]
        assert srcs(start, "p")[0].endswith("_p_1_high.jpg"), srcs(start, "p")
        assert two["rowsKept"] and srcs(two, "p")[0].endswith("casent0172015_p_2_high.jpg"), (from_list, srcs(two, "p"))


def test_2_the_size_slider_keeps_the_rows_when_it_changes_the_files():
    steps = [["slider", 800], ["slider", 300]]
    start, big, small = play({"data": data(THREE), "hash": "#w=300&x=l", "steps": steps})[0]
    assert all(s.endswith("_med.jpg") for s in srcs(start, "p"))
    assert big["rowsKept"], "the slider drew every row again when it passed to the high resolution files"
    assert all(i["src"].endswith("_high.jpg") for i in big["imgs"] if i["view"]), big["imgs"]
    assert "w=800" in big["hash"]
    assert small["rowsKept"] and all(i["src"].endswith("_med.jpg") for i in small["imgs"] if i["view"])


def test_2_a_shot_of_a_zoomed_view_changes_in_place_too():
    steps = [["click", "#compare_images .ci_snav button", 1]]
    start, two = play({"data": data(THREE), "hash": "#x=l&z=p_100_100_300_300", "steps": steps})[0]
    assert two["rowsKept"] and srcs(two, "p")[0].endswith("casent0172015_p_2_high.jpg"), srcs(two, "p")
    assert [i["zoomed"] for i in two["imgs"] if i["view"] == "p"] == [True, True, True]


def test_2_the_click_does_not_draw_the_page_again():
    view = by_specimen(read(*PAGE))
    assert "r.pick[v[0]] = n; draw();" not in view, "a shot number still draws every row again"
    assert "if ((w > 520) !== before) draw();" not in view, "the slider still draws every row again at 520 px"


def test_the_headings_of_the_rows_stand_over_their_own_images_on_a_phone():
    """Production review of 24 Dec 2026: on a phone a row's name takes a line of its own, but the heading "Specimen"
    did not, so Head stood over the profile images, Profile over the dorsal ones and Dorsal over the labels."""
    page = read(*PAGE)
    phone = "".join(line for line in page.splitlines(True) if "@media (max-width: 700px)" in line and ".ci_sname" in line)
    assert "#compare_images .ci_shead > div:first-child { grid-column:1 / -1; }" in phone, "Specimen takes no line of its own"


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError, KeyError, IndexError) as e:
                failed += 1
                print("FAIL", name, "-", str(e)[:400])
    sys.exit(1 if failed else 0)
