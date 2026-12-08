"""Every page body (web/**/*-body.jsp) closes the divs it opens.

2026-12-08: the Advanced Search page left one div open, so everything after the page body sat inside the page's
976 px column. With the old footer nobody saw it; the new full-width black site footer showed as a narrow box on
that page (eyetest screenshot 14-search-laptop). A count of all page bodies found 12 more with a div left open
(four others close theirs as "</div >"; the map page leaves it open in its specimen branch only: the count cannot
see branches, so a close goes inside the branch that opened the div).
The layout (layouts/layout.jsp) opens and closes its own containers: a body is balanced by itself.
"""
import glob
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))

# The home page closes one div more than it opens (as on master before the footer change; it renders full width).
# Left alone until it is looked at on screen: changing it moves the home page's lower half.
KNOWN = {"web/index-body.jsp": -1}


def balance(rel):
    s = open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()
    s = re.sub(r"<%--.*?--%>", "", s, flags=re.S)
    s = re.sub(r"<!--.*?-->", "", s, flags=re.S)
    return len(re.findall(r"<div\b", s)) - len(re.findall(r"</div\s*>", s))   # "</div >" is a close too


class PageBodiesCloseTheirDivsTest(unittest.TestCase):

    def test_every_div_is_closed(self):
        bodies = sorted(os.path.relpath(p, ROOT) for p in glob.glob(os.path.join(ROOT, "web/**/*-body.jsp"), recursive=True))
        self.assertGreater(len(bodies), 100)
        wrong = {b: balance(b) for b in bodies if balance(b) != KNOWN.get(b, 0)}
        self.assertEqual(wrong, {}, "page bodies with divs left open (+) or closed twice (-)")


if __name__ == "__main__":
    unittest.main()
