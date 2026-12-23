"""Zoom all to one part: dragging one zoomed image moves ALL images of that view (review of #514, 23 Dec 2026: after
zooming, a drag panned only the image under the pointer; the others stayed, so the same part could no longer be
compared). Runs the page's own script (web/search/compareImages-body.jsp) under Node
(tests/unit/compare_images_harness.js) in both layouts, rows (View images, a pasted list) and columns (Compare images):
  - with zoom on, a drag on any image of the view moves every image of that view by the same part of its photo;
  - the box never leaves the photo (the offset is held at its edges);
  - the zoom kept in the address (z=) follows, so a reload or a shared link shows the same part;
  - Shift and drag still moves that one image alone (a photo framed differently), and is not kept in the address;
  - while zoom is on, "Whole images" is shown pressed (aria-pressed, the pressed style of the other switches).

In the harness an image is 1,200 x 900 in a frame 240 wide, and 240 x 180 on the page: a drag of 24 px is a tenth.

Run: python3 tests/unit/test_compare_images_pan.py   (also in .github/workflows/tests.yaml; needs node)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from test_compare_images_feedback import PAGE, ROW_IMG, THREE, data, play, read   # noqa: E402
from test_compare_images_columns import column, columns, sp   # noqa: E402

FRAME = "#compare_images .ci_zoom"
ZOOM_ROWS = [["click", "#ci_zoom"], ["box", ROW_IMG + "[data-view=p]", 1, 50, 30, 150, 90]]   # z = p_250_200_500_400
COLS = columns(column("Mystrium rogeri", [sp("casent0000001", "worker", {"h": [1]}), sp("casent0000002", "worker", {"h": [1]})]),
               column("Mystrium mysticum", [sp("casent0000003", "worker", {"h": [1]})]))


def offsets(snap, view):
    return [(i["left"], i["top"]) for i in snap["imgs"] if i["view"] == view and i["zoomed"]]


def test_rows_a_drag_moves_every_image_of_the_view_and_the_address_follows():
    snaps = play({"data": data(THREE), "steps": ZOOM_ROWS + [["drag", FRAME, 1, -24, -18]]})[0]
    moved = snaps[-1]
    got = offsets(moved, "p")
    # x 0.25 -> 0.35 and y 0.2 -> 0.3 of a photo drawn 480 x 360: 168 px and 108 px
    assert got == [("-168px", "-108px")] * 3, got
    assert "z=p_350_300_500_400" in moved["hash"], moved["hash"]
    assert moved["rowsKept"], "the rows were drawn again for a drag"


def test_rows_the_box_stays_on_the_photo():
    snaps = play({"data": data(THREE), "steps": ZOOM_ROWS + [["drag", FRAME, 0, 2000, 2000], ["drag", FRAME, 2, -4000, -4000]]})[0]
    assert offsets(snaps[-2], "p") == [("0px", "0px")] * 3, offsets(snaps[-2], "p")
    assert "z=p_0_0_500_400" in snaps[-2]["hash"], snaps[-2]["hash"]
    # as far as it goes: x = 1 - 0.5, y = 1 - 0.4
    assert offsets(snaps[-1], "p") == [("-240px", "-216px")] * 3, offsets(snaps[-1], "p")
    assert "z=p_500_600_500_400" in snaps[-1]["hash"], snaps[-1]["hash"]


def test_rows_shift_and_drag_moves_one_image_alone():
    snaps = play({"data": data(THREE), "steps": ZOOM_ROWS + [["drag", FRAME, 0, -24, -18], ["drag", FRAME, 1, -24, 0, True]]})[0]
    got = offsets(snaps[-1], "p")
    assert got[0] == got[2] == ("-168px", "-108px") and got[1] == ("-216px", "-108px"), got
    assert "z=p_350_300_500_400" in snaps[-1]["hash"], "one image's own adjustment is not kept in the address"


def test_columns_a_drag_moves_every_image_of_the_view_and_the_address_follows():
    snaps = play({"data": COLS, "hash": "#view=h&caste=all&z=h_250_200_500_400", "steps": [["drag", FRAME, 2, -24, -18]]})[0]
    start, moved = snaps
    assert len(offsets(start, "h")) == 3, start["imgs"]
    assert offsets(moved, "h") == [("-168px", "-108px")] * 3, offsets(moved, "h")
    assert "z=h_350_300_500_400" in moved["hash"], moved["hash"]


def test_columns_the_box_stays_on_the_photo_and_shift_moves_one():
    snaps = play({"data": COLS, "hash": "#view=h&caste=all&z=h_250_200_500_400",
                  "steps": [["drag", FRAME, 0, 4000, 4000], ["drag", FRAME, 1, -24, -18, True]]})[0]
    assert offsets(snaps[1], "h") == [("0px", "0px")] * 3, offsets(snaps[1], "h")
    got = offsets(snaps[2], "h")
    assert got[0] == got[2] == ("0px", "0px") and got[1] == ("-48px", "-36px"), got
    assert "z=h_0_0_500_400" in snaps[2]["hash"], snaps[2]["hash"]


def test_whole_images_is_shown_pressed_while_zoom_is_on():
    rows = play({"data": data(THREE), "steps": ZOOM_ROWS + [["click", "#ci_unzoom"]]})[0]
    assert rows[0]["unzoomPressed"] != "true" and not rows[0]["unzoomShown"]
    assert rows[2]["unzoomShown"] and rows[2]["unzoomPressed"] == "true", rows[2]["unzoomPressed"]
    assert rows[3]["unzoomPressed"] == "false" and not rows[3]["unzoomShown"]
    cols = play({"data": COLS, "hash": "#view=h&caste=all&z=h_250_200_500_400", "steps": [["click", "#ci_unzoom"]]})[0]
    assert cols[0]["unzoomPressed"] == "true" and cols[1]["unzoomPressed"] == "false", cols[0]["unzoomPressed"]
    page = read(*PAGE)
    assert '#ci_controls button[aria-pressed="true"] {' in page, "the pressed style of the switches"
    assert 'id="ci_unzoom" aria-pressed="false" hidden' in page


def test_tips_say_how_a_drag_moves():
    page = read(*PAGE)
    assert page.count("drag an image to move them all; hold Shift to move only that one") == 2, "Tips of both layouts"
    assert "drag an image to adjust it" not in page


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print(len(tests), "tests passed")
