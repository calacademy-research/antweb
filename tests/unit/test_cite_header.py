"""Species page header and citation (PR #439, Vera de Kok, 2026-12-07), read from the templates and style sheets.

"Cite this page" took no clicks on desktop: the header's search fields are floated and taller than the grey bar's
fixed height:24px, so they hung below it, and #navigation (z-index 55) lies over #page_context (50) and #cite.
The citation copied the address visited, stray parameters and all; it now gives the name's own address
(Taxon.getUrl()). The classification links had a double slash after the host (domainApp + "/" + the facet, which
starts with "/"). The browser half of these is tests/e2e/test_browser_clicks.py (test_cite_this_page_opens...).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


def rule(css, selector):
    m = re.search(r"(?m)^\s*" + re.escape(selector) + r"\s*\{([^}]*)\}", css)
    return m.group(1) if m else None


class CiteHeaderTest(unittest.TestCase):

    def test_the_grey_bar_grows_with_the_search_fields(self):
        body = rule(read("web/common/base.css"), "#navigation")
        self.assertIsNotNone(body, "base.css has a #navigation rule")
        self.assertNotRegex(body, r"(?<!-)height\s*:\s*24px", "a fixed height lets the search fields hang below the bar")
        self.assertRegex(body, r"min-height\s*:\s*24px")

    def test_the_citation_gives_the_names_own_address(self):
        jsp = read("web/taxonPage-body.jsp")
        for field in ("for_print", "for_web"):
            line = next(l for l in jsp.splitlines() if 'id="%s"' % field in l)
            self.assertNotIn("getFullJspTarget(request)", line, field + " copies the address visited")
            self.assertIn("taxon.getUrl()", line, field)

    def test_a_homonym_page_cites_the_homonyms_own_address(self):
        # PR #444 (Vera de Kok): homonymPage-body.jsp copied the address visited, stray parameters included.
        # A homonym's getUrl() keeps the encoded authorDate that tells it apart from the valid name.
        jsp = read("web/homonymPage-body.jsp")
        for field in ("for_print", "for_web"):
            line = next(l for l in jsp.splitlines() if 'id="%s"' % field in l)
            self.assertNotIn("getFullJspTarget(request)", line, field + " copies the address visited")
            self.assertIn("taxon.getUrl()", line, field)
        homonym = read("src/org/calacademy/antweb/Homonym.java")
        self.assertIn("&authorDate=", homonym)

    def test_the_two_go_buttons_do_not_share_an_id(self):
        for rel in ("web/search/taxonNameSearchBox.jsp", "web/search/placeNameSearchBox.jsp"):
            jsp = read(rel)
            self.assertNotIn('id="search_submit"', jsp, rel)
            self.assertIn("aria-label=", jsp, rel + ": the search field has a label for screen readers")

    def test_classification_links_have_one_slash_after_the_host(self):
        jsp = read("web/common/taxonomicHierarchy.jsp")
        facet = re.search(r'String facet = HttpUtil\.getFacet\(request\);', jsp)
        self.assertIsNotNone(facet)
        # getFacet gives "/browse.do", "/description.do", ...: a target joined with domainApp + "/" must not keep it
        for name in ("strutsTarget", "otherViewTarget"):
            decl = re.search(r"String " + name + r"\s*=\s*([^;]+);", jsp).group(1)
            self.assertNotEqual(decl.strip(), "facet", name + " keeps the facet's leading slash: domainApp + \"/\" + it gives //")


if __name__ == "__main__":
    unittest.main()
