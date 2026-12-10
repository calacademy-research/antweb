"""Advanced Search form (Brian Fisher 2026-12-10): the long help text at the top can be shown and hidden (closed at
first), and the notes under Output use the width of the form, not a narrow column.
Run: python3 tests/unit/test_search_form_layout.py"""
import re
import unittest
from pathlib import Path

BODY = (Path(__file__).resolve().parents[2] / "web/search/advancedSearch-body.jsp").read_text(encoding="utf-8")


class SearchFormLayout(unittest.TestCase):

    def test_help_text_can_be_shown_and_hidden(self):
        m = re.search(r'<details id="search_help"(?P<attrs>[^>]*)>\s*<summary[^>]*>(?P<summary>.*?)</summary>(?P<inside>.*?)</details>', BODY, re.S)
        self.assertTrue(m, "the help text is not in a details element with a summary")
        self.assertIn('<jsp:include page="/search/instruct.jsp"', m.group("inside"))
        self.assertNotIn("open", m.group("attrs"), "the help text is open at first")
        self.assertRegex(m.group("summary"), r"(?i)how to search")
        self.assertEqual(BODY.count('<jsp:include page="/search/instruct.jsp"'), 1)

    def test_output_notes_use_the_width_of_the_form(self):
        column = re.search(r'<div class=adv_left_col>\s*Output:.*?</div>', BODY, re.S)
        self.assertTrue(column)
        self.assertNotIn("Map defaults to locality", column.group(0), "the notes are still in the narrow column")
        notes = re.search(r'<div id="adv_output_notes"[^>]*style="[^"]*clear:both[^"]*"[^>]*>(.*?)</div>', BODY, re.S)
        self.assertTrue(notes, "no full-width notes block under Output")
        self.assertIn("Map defaults to locality", notes.group(1))
        self.assertIn("Compare images", notes.group(1))
        self.assertLess(BODY.index('property="output"'), BODY.index('id="adv_output_notes"'))
        self.assertLess(BODY.index('id="adv_output_notes"'), BODY.rindex("magnifyGlassButton.png"))   # the form's own Search button, the last one


if __name__ == "__main__":
    unittest.main()
