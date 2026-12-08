"""Pages that scrolled sideways on a phone (eyetest screenshots of 2026-12-08) size themselves to the screen.

The pie charts of country, state, bioregion and museum pages (chart/pieChart.jsp) were a fixed 590 px; the API page's
long addresses did not wrap. The browser test is tests/e2e/test_browser.py::test_phone_page_fits_screen (country,
museum, api); this one checks the code without a browser.
"""
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    return open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()


class PhoneWidthPagesTest(unittest.TestCase):

    def test_pie_chart_width_follows_the_page(self):
        pie = read("web/chart/pieChart.jsp")
        self.assertNotIn('"canvasWidth": 590', pie)
        self.assertIn('"canvasWidth": pieWidth', pie)
        self.assertIn("Math.min(590, pieRoom)", pie)

    def test_pie_titles_are_plain(self):
        for rel in ("web/overview-body.jsp", "web/overviews-body.jsp"):
            self.assertNotIn("'Pie Chart'", read(rel), rel)

    def test_api_page_wraps_long_addresses(self):
        self.assertIn('id="api_doc"', read("web/documentation/api/apiV3_1-body.jsp"))
        css = read("web/common/responsive.css")
        block = css[css.index("#api_doc,"):]
        self.assertIn("overflow-wrap: anywhere", block)
        self.assertIn("overflow-x: auto", block)


if __name__ == "__main__":
    unittest.main()
