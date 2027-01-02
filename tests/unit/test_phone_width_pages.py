"""Pages that scrolled sideways on a phone (eyetest screenshots of 2026-12-08) size themselves to the screen.

The pie charts of country, state, bioregion and museum pages (chart/pieChart.jsp, removed 2026-12-29) were a fixed
590 px; the API page's
long addresses did not wrap. The browser test is tests/e2e/test_browser.py::test_phone_page_fits_screen (country,
museum, api); this one checks the code without a browser.
"""
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    return open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()


class PhoneWidthPagesTest(unittest.TestCase):

    def test_no_fixed_width_pie_is_left(self):
        # the pies (chart/pieChart.jsp, 590 px) are gone since 2026-12-29: bars, which follow the page's width
        # (tests/unit/test_no_pie_charts.py)
        self.assertFalse(os.path.exists(os.path.join(ROOT, "web/chart/pieChart.jsp")))

    def test_museum_lines_close_their_bold(self):
        page = read("web/overview-body.jsp")
        for line in page.splitlines():
            if "types at the museum" in line or "type specimen records from the museum" in line:
                self.assertEqual(line.count("<b>"), line.count("</b>"), line[:80])

    def test_pie_titles_are_plain(self):
        for rel in ("web/overview-body.jsp", "web/overviews-body.jsp"):
            self.assertNotIn("'Pie Chart'", read(rel), rel)

    def test_api_page_wraps_long_addresses(self):
        self.assertIn('id="api_doc"', read("web/documentation/api/apiV3_1-body.jsp"))
        css = read("web/common/responsive.css")
        block = css[css.index("#api_doc,"):]
        self.assertIn("overflow-wrap: anywhere", block)
        self.assertIn("overflow-x: auto", block)
        # up to 1000 px (a tablet in portrait), where the page's container is fluid too (review of #448)
        head = css[css.rindex("@media", 0, css.index("#api_doc,")):css.index("#api_doc,")]
        self.assertIn("max-width: 1000px", head)

    def test_view_buttons_start_their_own_line_on_a_phone(self):
        # images.do at 390 px (2026-12-21): the buttons are a flex box, which is laid out beside the floated counts
        # line before it; the note added to that line left it a sliver and the buttons ran off the screen.
        css = read("web/common/responsive.css")
        start = css.index("#status_toggle.view-switch {")
        block = css[start:css.index("}", start)]
        self.assertIn("clear: both", block)

    def test_four_images_of_a_row_stand_two_by_two_on_a_phone(self):
        # production review of 27 Dec 2026 (Eburopone mg06): a square photograph made its table cell 2 px taller than
        # the others, so the third image stood under the second and the map alone in a third row
        css = read("web/common/responsive.css")
        start = css.index("#page_data .slide.medium.ratio {")
        block = css[start:css.index("}", start)]
        self.assertIn("display: block", block)
        self.assertIn("overflow: hidden", block)

    def test_a_specimen_with_a_label_only_keeps_it_beside_its_map(self):
        self.assertIn("rowShots = rowHasAnt ?", read("web/taxonChildImageSet.jsp"))

    def test_footer_links_to_other_sites_do_not_hand_over_the_window(self):
        layout = read("web/layouts/layout.jsp")
        footer = layout[layout.index('id="site_footer"'):]
        for line in footer.splitlines():
            if 'target="new"' in line and 'href="https://' in line:
                self.assertIn('rel="noopener"', line, line.strip()[:70])


def test_names_of_two_lines_and_columns_of_numbers_on_a_phone():
    """The reviewers of 27 Dec 2026: the second line of a species name stood under the icons, far left of its genus;
    the numbers of Statistics touched ("179,765146,855")."""
    import os
    root = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
    css = open(os.path.join(root, "web", "common", "responsive.css"), encoding="utf-8").read()
    rule = css[css.index("/* A name of two lines goes on under itself"):]
    assert "text-indent: -60px" in rule[:500] and "padding-left: 66px" in rule[:500]
    assert ".aw-table-scroll td + td" in css


def test_lists_of_places_take_the_width_of_the_screen():
    """Review of 30 Dec 2026: countries.do and museums.do were 990 px wide on a 390 px screen, their numbers off the
    screen without a word about it, and the numbers of neighbouring columns nearly touched ("Sao Paulo1,117"). The body
    of these pages was one floated box, as wide as its widest content, so no table was ever wider than its box."""
    page = read("web/overviews-body.jsp")
    assert '<div class=left>' not in page
    assert '<div id="place_list" class="aw-say-scroll">' in page
    css = read("web/common/antweb.css")
    rule = css[css.index("/* Lists of places"):css.index("/* end of lists of places */")]
    assert "float" not in rule
    assert "#place_list td:nth-last-child(-n+3)" in rule and "text-align:right" in rule


def test_the_heading_of_the_kinds_of_collections():
    """Brian Fisher, 1 Jan 2027 (D-764): "Kinds of Collections", not "Kinds of Collections AntWeb"."""
    page = read("web/overviews-body.jsp")
    assert "<h3><u>Kinds of Collections</u></h3>" in page
    assert "Kinds of Collections AntWeb" not in page


def test_the_field_guide_menu_opens_under_its_button():
    """Review of 1 Jan 2027: on the list of a place the menu of Field guide (Subfamilies, Genera, Species) opened under
    View images, the first button, and read as that button's menu. It stands under its own button, and is moved left
    where it would leave the screen."""
    css = read("web/common/antweb.css")
    start = css.index("#project_fg {")
    assert "position:relative" in css[start:css.index("}", start)]
    js = read("web/common/antweb.jquery.js")
    click = js[js.index("$('#project_fg').click("):js.index("$('#change_view').click(")]
    assert "clientWidth" in click


if __name__ == "__main__":
    unittest.main()
