"""Place, taxon and specimen pages for logged-in curators and admins (Brian Fisher, 2026-12-11: "the logged in viewer sees
an ugly screen: is there a way for the logged in user to see a pretty screen and if an edit is needed, then click edit and
the edit view is shown"; D-120). The page looks as it does to visitors; an "Edit page" button shows the tools (Admin and
Curator Information, [Edit] and history links, empty fields, image upload forms) and the choice is remembered per viewer.
Taxon and specimen pages since 2026-12-28 (he found Pheidole mesomontana with all its tools open). The server's checks are
unchanged: the button only hides. Run: python3 tests/unit/test_place_edit_toggle.py"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def web(name):
    return (ROOT / "web" / name).read_text(encoding="utf-8")


TOGGLE = web("common/editToggle.jsp") if (ROOT / "web/common/editToggle.jsp").exists() else ""
PAGES = {n: web(n) for n in ("overview-body.jsp", "taxonPage-body.jsp", "specimen-body.jsp")}
FIELD = web("common/descEdit/descEditFieldCK.jsp")
IMAGE = web("common/descEdit/imageDescEditField.jsp")
TAXON_FIELD = web("common/descEdit/taxonEditFieldCK.jsp")
TAXON_IMAGE = web("common/descEdit/taxonImageEditField.jsp")
TAXON_VIDEO = web("common/descEdit/taxonVideoEditField.jsp")


def opened_before(text, mark):
    """Text between the last aw_edit_only block opened before the mark and the mark itself."""
    i = text.index(mark)
    j = text.rfind("aw_edit_only", 0, i)
    return None if j < 0 else text[j:i]


class EditToggle(unittest.TestCase):

    def test_toggle_button_for_those_who_can_edit(self):
        self.assertRegex(TOGGLE, r"<% if \(awCanEdit\) \{ %>\s*<button type=\"button\" id=\"aw_edit_toggle\"")
        cond = re.search(r"boolean awCanEdit = ([^;]*);", TOGGLE).group(1)
        for who in ("canEditDesc", "LoginMgr.isCurator", "LoginMgr.isAdmin"):
            self.assertIn(who, cond)
        self.assertIn("localStorage", TOGGLE)
        self.assertRegex(TOGGLE, r"body:not\(\.aw-editing\) \.aw_edit_only\s*\{\s*display:\s*none\s*!important")

    def test_the_same_button_on_place_taxon_and_specimen_pages(self):
        for name, body in PAGES.items():
            self.assertEqual(1, body.count('<%@ include file="/common/editToggle.jsp" %>'), name)
            self.assertNotIn('id="aw_edit_toggle"', body, name + " has a copy of the button")

    def test_open_editor_shows_the_tools(self):
        self.assertRegex(TOGGLE, r'awEditForced = !"none"\.equals\(editField\)')

    def test_admin_and_curator_info_are_tools(self):
        for name, heads in (("overview-body.jsp", ("<h2>Admin Info</h2>", "<h2>Curator Info</h2>")),
                            ("taxonPage-body.jsp", ("<h3>Admin Information:</h3>", "<b>Common Names:</b>")),
                            ("specimen-body.jsp", ("<h3>Curator Information: </h3>", "<h3>Admin Information: </h3>"))):
            for h in heads:
                between = opened_before(PAGES[name], h)
                self.assertIsNotNone(between, name + ": " + h)
                self.assertNotIn("</div>", between, name + ": " + h)

    def test_edit_links_and_empty_fields_are_tools(self):
        self.assertIn('<small class="aw_edit_only"', FIELD)
        self.assertIn("aw_edit_only", FIELD.split("<small")[0])   # an empty field's heading
        self.assertIn('class="aw_edit_only"', IMAGE)
        self.assertLess(IMAGE.index('class="aw_edit_only"'), IMAGE.index("<html:form"))
        for name, field in (("text", TAXON_FIELD), ("images", TAXON_IMAGE), ("videos", TAXON_VIDEO)):
            code = field.split("--%>", 1)[1]
            self.assertIn('<small class="aw_edit_only"', code, name)
            self.assertIn("aw_edit_only", code.split("<h3")[0], name + ": an empty field's heading")
        self.assertNotIn("</div>", opened_before(TAXON_IMAGE, "<html:form"))

    def test_an_empty_taxon_field_opens_and_closes_its_block(self):
        for name, field in (("text", TAXON_FIELD), ("images", TAXON_IMAGE), ("videos", TAXON_VIDEO)):
            code = re.sub(r"<%--.*?--%>", "", field, flags=re.S)
            self.assertEqual(len(re.findall(r"<div\b", code)), code.count("</div>"), name)


if __name__ == "__main__":
    unittest.main()
