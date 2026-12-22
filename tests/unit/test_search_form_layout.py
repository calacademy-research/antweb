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

    def test_output_is_a_row_of_buttons_with_a_search_button_that_stays_in_view(self):
        """Brian Fisher 2026-12-10: the choices at the bottom were a pulldown nobody opened. Show results as: four
        visible choices (radio buttons drawn as buttons, List chosen) beside a Search button with a word, in a
        bar that stays at the bottom of the window while the form is filled in."""
        bar = re.search(r'<div id="adv_submit_bar"[^>]*>(.*?)</div>\s*<%-- end adv_submit_bar --%>', BODY, re.S)
        self.assertTrue(bar, "no adv_submit_bar")
        inside = bar.group(1)
        self.assertIn("Show results as", inside)
        choices = re.findall(r'<label class="adv_out"[^>]*>\s*<input type="radio" name="output" value="(\w+)"( checked)?[^>]*>\s*<span>([^<]+)</span>', inside)
        self.assertEqual([(v, t) for v, _, t in choices],
                         [("list", "List"), ("viewImages", "View images"), ("mapSpecimen", "Map specimens"), ("mapLocality", "Map localities"), ("compareImages", "Compare images")])
        self.assertEqual([v for v, checked, _ in choices if checked], ["list"])
        self.assertRegex(inside, r'<button type="submit" id="adv_search_button"[^>]*>\s*Search\s*</button>')
        self.assertNotIn('property="output"', BODY, "the Output pulldown is still there")
        self.assertRegex(BODY, r'#adv_submit_bar\s*\{[^}]*position:\s*sticky;[^}]*bottom:\s*0', "the bar does not stay in view")
        notes = re.search(r'<div id="adv_output_notes"[^>]*>(.*?)</div>', BODY, re.S)
        self.assertTrue(notes and "Compare images" in notes.group(1) and "Map" in notes.group(1))
        self.assertLess(BODY.index('id="adv_output_notes"'), BODY.index('id="adv_search_button"'))


class LayoutScript(unittest.TestCase):
    """Found by the browser test of the search form (2026-12-10): the page layout's script held an HTML comment of
    two lines. In a script only the first line of such a comment is a comment; the second ("function on the
    browse.do ...") was read as code, so on every search sent from the form (it has sortBy) the whole script
    block failed with "Unexpected identifier 'the'"."""

    def test_no_html_comment_inside_a_script(self):
        layout = (Path(__file__).resolve().parents[2] / "web/layouts/layout.jsp").read_text(encoding="utf-8", errors="replace")
        layout = re.sub(r"<%--.*?--%>", "", layout, flags=re.S)
        for script in re.findall(r"<script\b[^>]*>(.*?)</script>", layout, re.S):
            self.assertNotIn("<!--", script, "an HTML comment inside a script of layout.jsp")


class SpecimenListScript(unittest.TestCase):
    """2026-12-10, full run of #460: a search sent from the form carries sortBy, and specimen_list.js scrolled to
    #specimen_list_header, which the Compare images page does not have: "Cannot read properties of undefined
    (reading 'top')" stopped the rest of the script."""

    def test_scroll_only_when_the_list_header_exists(self):
        src = (Path(__file__).resolve().parents[2] / "web/common/specimen_list.js").read_text(encoding="utf-8")
        self.assertIn('if (sort_by && $("#specimen_list_header").length)', src)


class BasicSearchCompact(unittest.TestCase):
    """Brian Fisher 2026-12-11: "the basic search has too much white space above and below, pushing advanced search
    too far down (I almost never use basic search)". No blank lines around it; a small heading."""

    def test_no_blank_lines_around_basic_search(self):
        src = (Path(__file__).resolve().parents[2] / "web/search/advancedSearch-body.jsp").read_text(encoding="utf-8")
        i = src.index('id="basic_search"')
        before = src[max(0, src.rfind("<% } %>", 0, i)):i]
        after = src[i:src.index("<h1>Advanced Search</h1>")]
        self.assertNotIn("<br>", before)
        self.assertNotIn("<br>", after.replace("<br clear", ""))
        self.assertNotIn("<h1>Basic Search</h1>", src)
        self.assertIn('<h2 class="basic_search_title">Basic Search', src)

    def test_no_blank_lines_at_the_top_of_the_page(self):
        """The design review of 2026-12-10: three blank lines under page_contents still pushed the page down."""
        src = (Path(__file__).resolve().parents[2] / "web/search/advancedSearch-body.jsp").read_text(encoding="utf-8")
        i = src.index('<div id="page_contents">')
        self.assertNotIn("<br>", src[i:src.index("<html:form", i)])


class DesignReview20261211(unittest.TestCase):
    """Design review of the search pages, 2026-12-10; Brian Fisher 2026-12-11: "build these so they are released
    today". Points 1 to 7: the four list boxes open together at the top, large enough to check a pasted list, with a
    count; readable form controls; Search the one filled button; species names in italics in the results; the sort
    pulldown names the order the list is in; Compare images shows no buttons for choices with no images."""

    ROOT = Path(__file__).resolve().parents[2]

    def _section(self, sid):
        i = BODY.index('<div id="%s"' % sid)
        j = BODY.index("<h3>", i)
        return BODY[i:j]

    def test_1_the_list_boxes_are_open_together_at_the_top(self):
        """Brian Fisher 2026-12-11: locality codes are an internal code nobody pastes; that box stays in Geographic
        Distribution, closed as before."""
        m = re.search(r'<div id="adv_paste_lists"[^>]*>(.*?)</div>\s*<%-- end adv_paste_lists --%>', BODY, re.S)
        self.assertTrue(m, "no open section with the list boxes")
        inside = m.group(1)
        self.assertNotIn("display:none", inside)
        for prop in ("name", "specimenCode", "collectionCode", "localityCode"):
            self.assertEqual(BODY.count('property="%s"' % prop), 1, prop)
        for prop in ("name", "specimenCode", "collectionCode", "places", "searchType", "specimenCodeSearchType", "collectionCodeSearchType"):
            self.assertIn('property="%s"' % prop, inside, prop)
        self.assertNotIn('property="localityCode"', inside)
        self.assertIn('property="localityCode"', self._section("geo"))
        self.assertLess(BODY.index('id="adv_paste_lists"'), BODY.index('<div id="geo"'))
        for sid in ("coll", "spec"):
            self.assertNotIn("<html:textarea", self._section(sid), sid)

    def test_2_list_boxes_are_large_with_a_count(self):
        boxes = [b for b in re.findall(r"<html:textarea ([^>]*)/>", BODY) if 'property="localityCode"' not in b]
        self.assertEqual(len(boxes), 4)   # names, specimen codes, collection codes, places (2026-12-11)
        for b in boxes:
            self.assertIn('styleClass="adv_list"', b)
            self.assertIn('rows="8"', b)
        self.assertRegex(BODY, r"textarea\.adv_list\s*\{[^}]*max-width:\s*420px[^}]*\}")
        self.assertRegex(BODY, r"textarea\.adv_list\s*\{[^}]*font:\s*13px[^}]*monospace")
        self.assertIn('id="adv_list_counts"', BODY)

    def test_3_form_controls_are_readable(self):
        self.assertRegex(BODY, r"#page_data \.input_150\s*\{[^}]*font-size:\s*14px;[^}]*color:\s*#222")
        self.assertRegex(BODY, r"@media \(max-width: 700px\)\s*\{[^}]*#page_data \.input_150\s*\{[^}]*min-height:\s*40px")

    def test_4_search_is_the_one_filled_button(self):
        checked = re.search(r"label\.adv_out input:checked \+ span\s*\{([^}]*)\}", BODY).group(1)
        self.assertNotRegex(checked, r"background:\s*#556b83", "the chosen output is filled like a button")
        self.assertIn("border", checked)
        self.assertRegex(BODY, r"label\.adv_out input:checked \+ span::before\s*\{[^}]*content:")
        self.assertRegex(BODY, r"#adv_search_button\s*\{[^}]*margin-left:\s*auto")
        self.assertRegex(BODY, r"scroll-padding-bottom:\s*80px")

    def test_5_species_names_in_the_results_are_italic(self):
        report = (self.ROOT / "web/specimenReport.jsp").read_text(encoding="utf-8")
        line = next(l for l in report.splitlines() if 'class="sd_specimen_name"><%@include' in l)
        self.assertIn("SciName.specimenHtml(", line)

    def test_6_the_sort_pulldown_names_the_order_of_the_list(self):
        report = (self.ROOT / "web/specimenReport.jsp").read_text(encoding="utf-8")
        opt = next(l for l in report.splitlines() if 'option value="taxonname"' in l)
        self.assertIn('"name".equals(sortedBy)', opt)

    def test_7_compare_images_shows_no_buttons_without_images(self):
        ci = (self.ROOT / "web/search/compareImages-body.jsp").read_text(encoding="utf-8")
        self.assertIn("if (n === 0 && item[0] !== current) return;", ci)


if __name__ == "__main__":
    unittest.main()
