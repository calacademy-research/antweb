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


class OneSwitchForCuratorTools(unittest.TestCase):
    """Brian Fisher, 2026-12-29 18:13 (D-745): curator tools are behind the switch "Edit page" everywhere: Delete on the
    image page, Edit Species List on a place's or project's list, the Admin Note of the lists of places. "Retain the
    existing permissions and require confirmation for deletion." The server checks are unchanged."""

    def _page(self, name):
        return web(name)

    def _tool(self, body, marker):
        """The text from the last aw_edit_only before the marker to the marker."""
        i = body.index(marker)
        j = body.rfind("aw_edit_only", 0, i)
        self.assertGreater(j, 0, marker + " is not inside aw_edit_only")
        return body[j:i]

    def test_each_page_has_the_switch_once_and_only_for_who_has_a_tool(self):
        for name in ("taxonomicPage-body.jsp", "bigPicture-body.jsp", "overviews-body.jsp"):
            body = self._page(name)
            self.assertEqual(1, body.count('<%@ include file="/common/editToggle.jsp" %>'), name)
            self.assertIn('request.setAttribute("awEditOnlyIf"', body, name)
            self.assertLess(body.index('request.setAttribute("awEditOnlyIf"'), body.index('/common/editToggle.jsp'), name)
        self.assertIn('request.getAttribute("awEditOnlyIf") != null ? Boolean.TRUE.equals(request.getAttribute("awEditOnlyIf"))', TOGGLE)
        for name in ("awEditOnlyIf", "awEditStrip"):   # of the page that set them only
            self.assertIn('request.removeAttribute("%s");' % name, TOGGLE)

    def test_edit_species_list_is_a_tool(self):
        body = self._page("taxonomicPage-body.jsp")
        between = self._tool(body, ">Edit Species List</a>")
        self.assertNotIn("</span>", between)
        self.assertIn('request.setAttribute("awEditOnlyIf", editSpeciesListUrl != null || LoginMgr.isAdmin(request));', body)
        # the administrators' list of the place's parts is a tool too
        admin = body[body.index('id="admin-children-list"') - 200:body.index('id="admin-children-list"')]
        self.assertIn('<div class="aw_edit_only"', admin)
        self.assertIn("if (LoginMgr.isAdmin(request)) {", admin)
        # the link to all specimens stays for every visitor
        link = body[body.index("allSpecimensLabel) %></a>") - 300:body.index("allSpecimensLabel) %></a>")]
        self.assertNotIn("aw_edit_only", link)

    def test_delete_is_a_tool_and_keeps_its_question_and_its_permission(self):
        body = self._page("bigPicture-body.jsp")
        between = self._tool(body, 'name="action" value="delete"')
        self.assertNotIn("</div>", between)
        self.assertIn("return confirm('Delete this image? This cannot be undone.');", between)
        self.assertIn("Csrf.field(request)", between)
        for heading in ("<h3>Curator Information:</h3>", "<h3>Admin Information:</h3>"):
            self.assertIn('class="plain aw_edit_only"', body[body.index(heading) - 80:body.index(heading)], heading)
        self.assertIn('request.setAttribute("awEditOnlyIf", LoginMgr.isCurator(request) || LoginMgr.isAdmin(request));', body)
        cond = body[:body.index('id="image-delete"')]
        self.assertIn("LoginMgr.isAdmin(request) || (theImage.getGroup() != null && accessGroup != null && "
                      "theImage.getGroup().getId() == accessGroup.getId())", cond[-1400:])

    def test_admin_note_of_the_lists_is_a_tool_of_administrators(self):
        body = self._page("overviews-body.jsp")
        between = self._tool(body, "<b>Admin Note:</b>")
        self.assertNotIn("</div>", between)
        self.assertIn("if (LoginMgr.isAdmin(request)) {", body[:body.index('id="admin-note"')][-700:])


class EditToggle(unittest.TestCase):

    def test_no_viewer_is_left_with_hidden_tools_and_no_button(self):
        # review of #562: the rule that hides the tools is written only with the button, and an administrator of
        # the image page gets the button even where the login does not count as a curator
        toggle = (ROOT / "web/common/editToggle.jsp").read_text()
        rule = toggle.index("body:not(.aw-editing) .aw_edit_only")
        self.assertGreater(rule, toggle.index("if (awCanEdit) {"), "the hiding rule reaches viewers who get no button")
        body = (ROOT / "web/bigPicture-body.jsp").read_text()
        self.assertIn('request.setAttribute("awEditOnlyIf", LoginMgr.isCurator(request) || LoginMgr.isAdmin(request))', body)
        self.assertNotIn("Curator and Admin Information, Delete.", body, "the strip promises tools a curator may not have")

    def test_the_image_page_keeps_one_kind_of_line_ending(self):
        raw = (ROOT / "web/bigPicture-body.jsp").read_bytes()
        self.assertEqual(raw.count(b"\n"), raw.count(b"\r\n"), "bigPicture-body.jsp mixes line endings")

    def test_toggle_button_for_those_who_can_edit(self):
        self.assertRegex(TOGGLE, r"(?s)<% if \(awCanEdit\) \{ %>(?:(?!<% \} %>).)*<button type=\"button\" id=\"aw_edit_toggle\"")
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
