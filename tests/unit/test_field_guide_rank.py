"""The field guide asks for a rank the same way the list page does: one of the ranks it can show, checked before use
(2026-12-31). Reads the source; the rule itself is tested in BrowseActionRankTest."""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def _read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", newline="") as f:
        return f.read()


class FieldGuideRank(unittest.TestCase):

    def test_the_field_guide_refuses_a_rank_it_cannot_show_before_anything_else_uses_it(self):
        action = _read("src", "org", "calacademy", "antweb", "search", "FieldGuideAction.java")
        check = action.index("if (!Rank.isFieldGuideRank(rank)) {")
        self.assertIn('"invalid rank:" + Html.esc(rank)', action[check:check + 400])
        for later in ("AntwebCacheMgr.fetchFromCache(", "getFullTaxon(", "taxaPage.fetchChildren("):
            self.assertLess(check, action.index(later), later)

    def test_a_list_is_never_fetched_for_another_rank(self):
        page = _read("src", "org", "calacademy", "antweb", "TaxaPage.java")
        body = page[page.index("public String fetchChildren("):]
        first = re.search(r"\{\s*(.*?)\n", body, re.S).group(1)
        self.assertIn("if (!Rank.isListRank(rank)) return", first)

    def test_both_files_keep_their_line_endings(self):
        for parts in (("src", "org", "calacademy", "antweb", "TaxaPage.java"),
                      ("src", "org", "calacademy", "antweb", "search", "FieldGuideAction.java")):
            text = _read(*parts)
            self.assertEqual(text.count("\n"), text.count("\r\n"), parts[-1])


if __name__ == "__main__":
    unittest.main()
