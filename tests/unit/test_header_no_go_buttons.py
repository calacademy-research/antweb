#!/usr/bin/env python3
"""Header search boxes without Go buttons (Brian Fisher 2026-12-10, after asking the Madagascar team): choosing a
suggestion opens the page at once and Enter submits the box, so the two Go buttons only took room.

Run: python3 tests/unit/test_header_no_go_buttons.py
"""
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


class HeaderNoGoButtonsTest(unittest.TestCase):

    def test_boxes_have_no_go_button_and_still_submit(self):
        for rel in ("web/search/taxonNameSearchBox.jsp", "web/search/placeNameSearchBox.jsp"):
            with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
                src = f.read()
            self.assertNotIn('value="Go"', src, rel)
            self.assertIn('method="GET"', src, rel)            # Enter in the one text box submits the form
            self.assertIn("onItemSelect", src, rel)            # choosing a suggestion submits at once
            self.assertIn('enterkeyhint="go"', src, rel)       # phones show a Go key instead

    def test_phone_box_cell_still_fills_the_row(self):
        """Full run of #462 (2026-12-11): without the Go button the box's cell is both td:first-child and
        td:last-child, and the last-child rule (flex: none, for the Go cell) shrank it to 12 px on phones."""
        with open(os.path.join(ROOT, "web/common/responsive.css"), encoding="utf-8") as f:
            css = f.read()
        self.assertNotIn(".searchBoxes2 .search td:last-child {", css)
        self.assertIn(".searchBoxes2 .search td:last-child:not(:first-child) {", css)


if __name__ == "__main__":
    unittest.main()
