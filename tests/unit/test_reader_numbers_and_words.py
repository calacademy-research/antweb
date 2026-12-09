#!/usr/bin/env python3
"""What a reader sees (design review 2026-12-08, rules 9 and 11).

- Counts have a thousands separator: the Bioregion Data and Museum Data tables of statsPage.do (StatSet) showed
  14532 beside 14,532 elsewhere on the page.
- No computer words: the API page showed "Current View: allantwebants" above its title; it is a documentation
  page and has no view to change, like About or How to cite.
"""
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


class ReaderNumbersAndWordsTest(unittest.TestCase):

    def test_statset_rows_format_their_counts(self):
        src = read("src/org/calacademy/antweb/util/StatSet.java")
        row = src[src.index("public String toString()"):src.index("public String getFooter()")]
        self.assertEqual(row.count("show(value"), 4, "each of the four values through show()")
        self.assertIn("commaFormat(value)", src)

    def test_api_page_has_no_current_view_line(self):
        nav = read("web/common/siteNav.jsp")
        listed = nav[nav.index("// in page list"):nav.index("// not in page list")]
        self.assertIn('uri.contains("apiV3_1.jsp")', listed)


if __name__ == "__main__":
    unittest.main()
