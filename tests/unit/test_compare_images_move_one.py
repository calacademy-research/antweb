#!/usr/bin/env python3
"""Zoom all to one part: one image can be moved, and zoomed, alone (a curator through Feedback, 23 Dec 2026: the tool
"zooms to same parts of image based on image ratio but not same characters within image"; Brian Fisher the same day:
"moving one image alone is part of getting the search tools right").

While images are zoomed a row under the controls shows  Move: All together | One image, Reset, Whole images.
  - All together (the default): a drag moves every image of the view; Shift and drag moves that image alone.
  - One image: a drag moves that image alone, and + and - on it zoom it alone (the ants differ in size in the photo).
  - Reset puts every image back in line.
  - The address keeps each image's own place after the zoom:  z=p_250_200_500_400&n=casent0172016:100:0,casent0172017:-50:20:125
    n = one entry a specimen, "code:dx:dy" or "code:dx:dy:zoom": dx and dy in thousandths of the photo (as z=), zoom in
    percent (left out at 100). A link without n= is as before; an entry that cannot be read is left out.
  - "Whole images" is a plain button: it is not shown pressed.

Runs the page's own script under Node (tests/unit/compare_images_harness.js), rows (View images, a pasted list) and
columns (Compare images). An image there is 1,200 x 900 in a frame 240 wide, and 240 x 180 on the page: 24 px is a tenth.

Run: python3 tests/unit/test_compare_images_move_one.py   (also in .github/workflows/tests.yaml; needs node)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from test_compare_images_feedback import PAGE, ROW_IMG, THREE, data, play, read   # noqa: E402
from test_compare_images_columns import column, columns, sp   # noqa: E402

FRAME = "#compare_images .ci_zoom"
ZOOM_ROWS = [["click", "#ci_zoom"], ["box", ROW_IMG + "[data-view=p]", 1, 50, 30, 150, 90]]   # z = p_250_200_500_400
ROWS_HASH = "#z=p_250_200_500_400"
COLS = columns(column("Mystrium rogeri", [sp("casent0000001", "worker", {"h": [1]}), sp("casent0000002", "worker", {"h": [1]})]),
               column("Mystrium mysticum", [sp("casent0000003", "worker", {"h": [1]})]))
COLS_HASH = "#view=h&caste=all&z=h_250_200_500_400"
IN_LINE = ("-120px", "-72px")     # x 0.25 and y 0.2 of a photo drawn 480 x 360
MOVED = ("-168px", "-72px")       # a tenth of the photo to the left


def places(snap, view):
    return [(i["left"], i["top"]) for i in snap["imgs"] if i["view"] == view and i["zoomed"]]


def widths(snap, view):
    return [i["width"] for i in snap["imgs"] if i["view"] == view and i["zoomed"]]


def both(steps, rows_extra="", cols_extra=""):
    """The same steps on the rows and on the columns: [(snapshots, view, codes), ...]."""
    out = play({"data": data(THREE), "hash": ROWS_HASH + rows_extra, "steps": steps},
               {"data": COLS, "hash": COLS_HASH + cols_extra, "steps": steps})
    return [(out[0], "p", ["casent0172015", "casent0172016", "casent0172017"]),
            (out[1], "h", ["casent0000001", "casent0000002", "casent0000003"])]


def test_the_move_switch_is_shown_only_while_zoomed_and_starts_at_all_together():
    rows = play({"data": data(THREE), "steps": ZOOM_ROWS + [["click", "#ci_unzoom"]]})[0]
    assert not rows[0]["moveShown"] and not rows[1]["moveShown"], "the switch is shown without zoom"
    assert rows[2]["moveShown"] and rows[2]["movePressed"] == "all" and rows[2]["resetDisabled"], rows[2]["movePressed"]
    assert rows[2]["unzoomShown"]
    assert not rows[3]["moveShown"] and not rows[3]["unzoomShown"]
    cols = play({"data": COLS, "hash": "#view=h&caste=all", "steps": []}, {"data": COLS, "hash": COLS_HASH, "steps": [["click", "#ci_unzoom"]]})
    assert not cols[0][0]["moveShown"]
    assert cols[1][0]["moveShown"] and cols[1][0]["movePressed"] == "all" and not cols[1][1]["moveShown"]


def test_whole_images_is_not_shown_pressed():
    for snaps, _, _ in both([["click", "#ci_unzoom"]]):
        assert snaps[0]["unzoomShown"] and snaps[0]["unzoomPressed"] is None, snaps[0]["unzoomPressed"]
        assert snaps[1]["unzoomPressed"] is None
    assert 'id="ci_unzoom" title=' in read(*PAGE)


def test_one_image_a_drag_moves_that_image_alone_and_the_address_keeps_it():
    for snaps, v, codes in both([["click", "#ci_move_one"], ["drag", FRAME, 1, -24, 0]]):
        assert snaps[1]["movePressed"] == "one", snaps[1]["movePressed"]
        assert places(snaps[2], v) == [IN_LINE, MOVED, IN_LINE], places(snaps[2], v)
        assert snaps[2]["hash"].endswith("z=%s_250_200_500_400&n=%s:100:0" % (v, codes[1])), snaps[2]["hash"]
        assert not snaps[2]["resetDisabled"], "Reset has something to put back"
        assert snaps[2]["rowsKept"], "the page was drawn again for a drag"


def test_all_together_is_as_before_and_shift_moves_one_which_the_address_keeps():
    for snaps, v, codes in both([["drag", FRAME, 0, -24, 0], ["drag", FRAME, 2, 12, -18, True]]):
        assert places(snaps[1], v) == [MOVED] * 3 and "n=" not in snaps[1]["hash"], snaps[1]["hash"]
        assert places(snaps[2], v) == [MOVED, MOVED, ("-144px", "-108px")], places(snaps[2], v)
        assert snaps[2]["hash"].endswith("z=%s_350_200_500_400&n=%s:-50:100" % (v, codes[2])), snaps[2]["hash"]


def test_a_finger_moves_as_the_mouse_does():
    for snaps, v, codes in both([["drag", FRAME, 0, -24, 0, False, "touch"], ["click", "#ci_move_one"], ["drag", FRAME, 1, -24, 0, False, "touch"]]):
        assert places(snaps[1], v) == [MOVED] * 3
        assert places(snaps[3], v) == [MOVED, ("-216px", "-72px"), MOVED], places(snaps[3], v)


def test_reset_puts_every_image_back_in_line_and_clears_the_address():
    steps = [["click", "#ci_move_one"], ["drag", FRAME, 1, -24, 0], ["drag", FRAME, 2, -12, 12], ["click", ".ci_zin", 0], ["click", "#ci_reset"]]
    for snaps, v, codes in both(steps):
        assert "n=" in snaps[4]["hash"] and len(set(places(snaps[4], v))) == 3
        assert places(snaps[5], v) == [IN_LINE] * 3 and widths(snaps[5], v) == ["480px"] * 3, places(snaps[5], v)
        assert snaps[5]["hash"].endswith("z=%s_250_200_500_400" % v), snaps[5]["hash"]
        assert snaps[5]["resetDisabled"] and snaps[5]["movePressed"] == "one" and snaps[5]["moveShown"]


def test_a_link_with_places_opens_with_them_and_one_without_is_as_before():
    rows = play({"data": data(THREE), "hash": ROWS_HASH + "&n=casent0172016:100:0,casent0172017:-50:100", "steps": []},
                {"data": data(THREE), "hash": "#w=300&x=l&z=p_250_200_500_400&n=casent0172016:100:0", "steps": []},
                {"data": data(THREE), "hash": ROWS_HASH, "steps": []})
    assert places(rows[0][0], "p") == [IN_LINE, MOVED, ("-96px", "-108px")], places(rows[0][0], "p")
    assert not rows[0][0]["resetDisabled"]
    assert places(rows[1][0], "p") == [IN_LINE, MOVED, IN_LINE]
    assert places(rows[2][0], "p") == [IN_LINE] * 3 and rows[2][0]["resetDisabled"]
    cols = play({"data": COLS, "hash": COLS_HASH + "&n=casent0000002:100:0", "steps": [["slider", 300]]},
                {"data": COLS, "hash": COLS_HASH, "steps": []})
    assert places(cols[0][0], "h") == [IN_LINE, MOVED, IN_LINE], places(cols[0][0], "h")
    assert cols[0][1]["hash"].endswith("&n=casent0000002:100:0"), "the slider dropped the places: " + cols[0][1]["hash"]
    assert places(cols[1][0], "h") == [IN_LINE] * 3


def test_entries_that_cannot_be_read_are_left_out():
    bad = "&n=casent0172016:abc:0,,nosuchcode:10:10,casent0172017:9999:0:5000,casent0172015"
    snap = play({"data": data(THREE), "hash": ROWS_HASH + bad, "steps": []})[0][0]
    # 9999 is held at the photo's edge (x 0.5 at most with a box half the photo wide); zoom 5000% is held at 800%
    got = places(snap, "p")
    assert got[0] == IN_LINE and got[1] == IN_LINE, got
    assert got[2] != IN_LINE, got


def test_one_image_can_be_zoomed_alone_about_the_middle_of_the_box():
    for snaps, v, codes in both([["click", "#ci_move_one"], ["click", ".ci_zin", 1], ["click", ".ci_zout", 1], ["click", ".ci_zout", 1]]):
        assert snaps[0]["ownZoomButtons"] == 0, "+ and - are shown before One image is chosen"
        assert snaps[1]["ownZoomButtons"] == 6
        # 125%: the part shown is 0.4 x 0.32 of the photo about the box's middle (0.5, 0.4): from 0.3, 0.24; photo 600 x 450
        assert widths(snaps[2], v) == ["480px", "600px", "480px"], widths(snaps[2], v)
        assert places(snaps[2], v) == [IN_LINE, ("-180px", "-108px"), IN_LINE], places(snaps[2], v)
        assert snaps[2]["hash"].endswith("&n=%s:0:0:125" % codes[1]), snaps[2]["hash"]
        assert widths(snaps[3], v) == ["480px"] * 3 and "n=" not in snaps[3]["hash"], snaps[3]["hash"]
        assert widths(snaps[4], v) == ["480px", "384px", "480px"], widths(snaps[4], v)   # 80%: 0.625 x 0.5 of the photo
        assert snaps[4]["hash"].endswith("&n=%s:0:0:80" % codes[1]), snaps[4]["hash"]


def test_the_link_opens_every_image_exactly_where_it_was():
    """The address keeps thousandths of the photo; the page shows what its address says, to the pixel (a drag of 2 px,
    then + twice, stood 1 px away from where the same link opened it)."""
    steps = [["click", "#ci_move_one"], ["drag", FRAME, 1, -2, 0], ["click", ".ci_zin", 1], ["click", ".ci_zin", 1], ["drag", FRAME, 0, -5, -3, True]]
    for snaps, v, codes in both(steps):
        last = snaps[-1]
        tail = last["hash"][last["hash"].index("&n="):]
        again = both([], tail, tail)[0 if v == "p" else 1][0][0]
        assert places(again, v) == places(last, v) and widths(again, v) == widths(last, v), (places(last, v), places(again, v), last["hash"])
    # All together: the box too is where its address says
    for snaps, v, codes in both([["drag", FRAME, 0, -5, -7], ["click", "#ci_move_one"], ["click", ".ci_zin", 1], ["click", ".ci_zin", 1]]):
        last = snaps[-1]
        h = last["hash"][last["hash"].index("z="):]
        sc = {"data": data(THREE), "hash": "#" + h, "steps": []} if v == "p" else {"data": COLS, "hash": "#view=h&caste=all&" + h, "steps": []}
        again = play(sc)[0][0]
        assert places(again, v) == places(last, v), (places(last, v), places(again, v), last["hash"])


def test_a_new_box_or_whole_images_forgets_the_places():
    snaps = play({"data": COLS, "hash": COLS_HASH + "&n=casent0000002:100:0", "steps": [["click", "#ci_unzoom"]]})[0]
    assert "n=" not in snaps[1]["hash"] and "z=" not in snaps[1]["hash"], snaps[1]["hash"]


def test_tips_say_what_the_tool_does_in_one_line():
    page = read(*PAGE)
    line = "Zoom all to one part zooms to the same place in each picture; to line up a part, choose Move: One image and drag that image."
    assert page.count(line) == 2, "Tips of both layouts"
    assert ">All together</button>" in page and ">One image</button>" in page and ">Put back in line</button>" in page
    assert page.index('<span class="ci_label">Move</span>') < page.index(">All together</button>") < page.index(">One image</button>") < page.index(">Put back in line</button>") < page.index(">Whole images</button>")


def test_the_button_that_puts_images_back_shows_only_when_one_was_moved():
    """Michele Esposito, feedback of 28 Dec 2026: "Once the Zoom tool is used, the Reset button appears but is
    inoperable. Is the purpose of the Reset button the same as the Whole images button?" It was greyed out until an
    image had been moved by itself. Now it is not shown until then, and its name says what it does."""
    from pathlib import Path
    page = (Path(__file__).resolve().parents[2] / "web/search/compareImages-body.jsp").read_text(encoding="utf-8")
    assert "#ci_reset[disabled] { display:none; }" in page
    assert ">Reset</button>" not in page and 'id="ci_reset" disabled title="Put the images you moved one by one back in line with the others"' in page


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print("%d tests passed" % len(tests))
