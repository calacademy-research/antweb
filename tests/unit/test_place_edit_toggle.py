"""Place pages for logged-in curators and admins (Brian Fisher, 2026-12-11: "the logged in viewer sees an ugly screen: is
there a way for the logged in user to see a pretty screen and if an edit is needed, then click edit and the edit view is
shown"). The page looks as it does to visitors; an "Edit page" button shows the tools (Admin Info, Curator Info, [Edit]
and history links, empty fields, image upload forms) and the choice is remembered per viewer. The server's checks are
unchanged: the button only hides. Run: python3 tests/unit/test_place_edit_toggle.py"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BODY = (ROOT / "web/overview-body.jsp").read_text(encoding="utf-8")
FIELD = (ROOT / "web/common/descEdit/descEditFieldCK.jsp").read_text(encoding="utf-8")
IMAGE = (ROOT / "web/common/descEdit/imageDescEditField.jsp").read_text(encoding="utf-8")


class PlaceEditToggle(unittest.TestCase):

    def test_toggle_button_for_those_who_can_edit(self):
        self.assertIn('id="aw_edit_toggle"', BODY)
        m = re.search(r"<% if \(([^)]*)\) \{ %>\s*<button type=\"button\" id=\"aw_edit_toggle\"", BODY)
        self.assertTrue(m, "the button is not shown on a condition")
        cond = m.group(1)
        if cond == "awCanEdit":
            cond = re.search(r"boolean awCanEdit = ([^;]*);", BODY).group(1)
        self.assertIn("canEditDesc", cond)
        self.assertIn("localStorage", BODY)
        self.assertRegex(BODY, r"body:not\(\.aw-editing\) \.aw_edit_only\s*\{\s*display:\s*none\s*!important")

    def test_open_editor_shows_the_tools(self):
        self.assertRegex(BODY, r'"none"\.equals\(editField\)')
        self.assertIn("awEditForced", BODY)

    def test_admin_and_curator_info_are_tools(self):
        for h in ("<h2>Admin Info</h2>", "<h2>Curator Info</h2>"):
            i = BODY.index(h)
            self.assertGreater(BODY.rfind('class="aw_edit_only"', 0, i), BODY.rfind("</div>", 0, i), h)

    def test_edit_links_and_empty_fields_are_tools(self):
        self.assertIn('<small class="aw_edit_only"', FIELD)
        self.assertIn("aw_edit_only", FIELD.split("<small")[0])   # an empty field's heading
        self.assertIn('class="aw_edit_only"', IMAGE)
        self.assertLess(IMAGE.index('class="aw_edit_only"'), IMAGE.index("<html:form"))


if __name__ == "__main__":
    unittest.main()
