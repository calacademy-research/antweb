"""The Advanced Search page (web/search/advancedSearch-body.jsp) closes every div it opens.

2026-12-08: it left one div open, so everything after the page body sat inside the page's 976 px column. With the old
footer nobody saw it; the new full-width black site footer showed as a narrow box on this page only (eyetest
screenshot 14-search-laptop).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def balance(rel):
    s = open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()
    s = re.sub(r"<%--.*?--%>", "", s, flags=re.S)
    s = re.sub(r"<!--.*?-->", "", s, flags=re.S)
    return len(re.findall(r"<div\b", s)) - len(re.findall(r"</div>", s))


class SearchPageDivsTest(unittest.TestCase):

    def test_every_div_is_closed(self):
        self.assertEqual(balance("web/search/advancedSearch-body.jsp"), 0)


if __name__ == "__main__":
    unittest.main()
