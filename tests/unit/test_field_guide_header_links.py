#!/usr/bin/env python3
"""Field guide header: the list link is named after the taxon's own rank (Brian Fisher's field guide restyle, 2026-12-10).

fieldGuide.do without rank= (the field guide link from a genus page) showed "Overview | null | Images": the middle
link's name came from the request's rank parameter, which is missing there. It now comes from the taxon shown
(a genus: "Species"), and the link is left out when no lower rank exists.

Run: python3 tests/unit/test_field_guide_header_links.py
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


class FieldGuideHeaderLinksTest(unittest.TestCase):

    def test_list_link_uses_the_taxon_rank(self):
        with open(os.path.join(ROOT, "web/search/fieldGuide-body.jsp"), encoding="utf-8") as f:
            src = f.read()
        self.assertNotIn("Rank.getNextPluralRank(rank)", src)
        # since 2026-12-21 the row is the one of every taxon page (common/taxonTabs.jsp), named after the taxon shown
        self.assertIn('<%@ include file="/common/taxonTabs.jsp" %>', src)
        with open(os.path.join(ROOT, "web/common/taxonTabs.jsp"), encoding="utf-8") as f:
            tabs = f.read()
        self.assertIn("Rank.getNextPluralRank(taxon.getRank())", tabs)
        self.assertRegex(tabs, r"if \(ttListName != null\)")

if __name__ == "__main__":
    unittest.main()
