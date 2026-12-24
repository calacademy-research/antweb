#!/usr/bin/env python3
"""Search results: Compare images is a button, not a text line (Brian Fisher 2026-12-10: the Madagascar team
pasted species names and never found the comparison; the results page offered it only as a small link).

Run: python3 tests/unit/test_compare_images_button.py
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class CompareImagesButtonTest(unittest.TestCase):

    def test_compare_images_is_a_button_with_its_explanation(self):
        src = read("web/search/compareImagesLink.jsp")
        a = re.search(r'<a id="tb_compare_images"[^>]*>', src)
        self.assertIsNotNone(a)
        self.assertIn('class="tb_button"', a.group(0))
        css = re.search(r"\.tb_button\s*\{([^}]*)\}", src)
        self.assertIsNotNone(css, "the button's style rule")
        for prop in ("background", "color", "padding", "border-radius", "font-weight"):
            self.assertIn(prop, css.group(1), prop)
        self.assertIn("side by side", src)

    def test_both_result_pages_show_it_above_the_list(self):
        for body in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp"):
            src = read(body)
            # through the top part every result view shares (resultTop.jsp, 22 Dec 2026), above the count line
            self.assertIn('/search/compareImagesLink.jsp', read("web/search/resultTop.jsp"))
            self.assertLess(src.index('/search/resultTop.jsp'), src.index('class="result_count_row"'), body)


    def test_one_tool_bar_in_the_planned_order(self):
        """Results tools plan (Brian Fisher, 18 Dec): one bar, ways to look first, then things made from the results:
        List, View images, Map | Compare images, Field guide, Download; the page shown is marked."""
        src = read("web/search/compareImagesLink.jsp")
        bar = re.search(r'<nav id="results_tool_bar"[^>]*>(.*?)</nav>', src, re.S)
        self.assertIsNotNone(bar, "no results tool bar")
        ids = re.findall(r'id="(tb_[a-z_]+)"', bar.group(1))
        # Brian 2026-12-20: "how do I get to species list from here?" Specimens and Species list are two ways to list
        self.assertEqual(ids, ["tb_list", "tb_species", "tb_view_images", "tb_map", "tb_compare_images", "tb_field_guide", "tb_download"])
        # (24 Dec 2026: on a list by genus or subfamily the button names and opens that list; else the Species list)
        self.assertIn('resultRank=<%= ciListRank %>', bar.group(1))
        self.assertIn(': "species";', bar.group(1))
        self.assertIn('aria-current', src)
        self.assertIn('ciMark', bar.group(1))
        self.assertIn("ciByTaxon", src)   # the button of the list shown is marked: specimens or species
        self.assertIn("output=viewImages", bar.group(1))
        self.assertIn("output=mapSpecimen", bar.group(1))
        self.assertIn("output=compareImages", bar.group(1))
        # Field guide needs no ticked rows and no form of the page: a link to the field guide of the whole search
        # (2026-12-21; tests/unit/test_result_views.py)
        self.assertIn("output=fieldGuide", bar.group(1))

    def test_ticked_species_go_to_the_new_tools(self):
        """Brian Fisher 2026-12-20 (Comoros and Mayotte species list, three Anochetus ticked): the lower "Compare images"
        opened the old one-specimen page and the top one opened the new tool without the ticked species. One row of
        tools: Compare images and Map use the ticked species when any are ticked (else the whole search); the
        "With selected" buttons are gone; the ticks survive Back."""
        bar = read("web/search/compareImagesLink.jsp")
        self.assertIn("function tbTicked(", bar)
        self.assertIn("searchType=equals", bar)
        self.assertIn("output=compareImages", bar)
        # Brian 2026-12-20: View images is a tool people should use (it is to replace the field guide): it too
        for tid in ("tb_view_images", "tb_map", "tb_compare_images"):
            self.assertRegex(bar, r'<a id="%s"[^>]*onclick="return tbWithTicked\(this\);"' % tid, tid)
        taxon = read("web/search/advancedSearchResultsByTaxon-body.jsp")
        for gone in ('id="tt_compare"', 'id="tt_map"', 'id="tt_fieldguide"', "With selected:"):
            self.assertNotIn(gone, taxon, gone)
        self.assertIn("sessionStorage", taxon)
        # Staging 2026-12-21: the first link of the name cell is the status icon (no text): names came back empty
        for src in (bar, taxon):
            self.assertNotIn("td.tt_name a", src, "the name is read from the status icon link")

    def test_a_tick_made_while_the_page_loads_is_kept(self):
        """2026-12-21: a tick made while the page was still loading was cleared: the ticks were restored again on
        every "pageshow" (it also fires at the end of a normal load), which unticks every box not in storage. They are
        restored once when the script runs, and on pageshow only for a page that came back from the back/forward
        cache (event.persisted)."""
        taxon = read("web/search/advancedSearchResultsByTaxon-body.jsp")
        script = taxon[taxon.index('var key = tbTicksKey(location.search);'):]
        script = script[:script.index("</script>")]
        self.assertNotIn('window.addEventListener("pageshow", restore);', script)
        self.assertRegex(script, r'window\.addEventListener\("pageshow", function \((\w+)\) \{ if \(\1 && \1\.persisted\) restore\(\); \}\);')
        self.assertRegex(script, r"\n  restore\(\);\s*\n\}\)\(\);", "the ticks are no longer restored when the script runs")

    def test_ticks_are_stored_for_the_search_not_for_the_address(self):
        """2026-12-21 (verifier on staging): the species list opened from the form and the one "Back to all species
        of the search" opens are the same search written differently (parameter order, the view's own parameters),
        so ticks stored under the address were gone on the first return. The key is the search: the parameters
        without the view's own and without empty ones, sorted."""
        taxon = read("web/search/advancedSearchResultsByTaxon-body.jsp")
        script = taxon[taxon.index("// Keep the ticked species"):]
        script = script[:script.index("</script>")]
        # the key is made by the tool bar's tbTicksKey (22 Dec 2026: one rule for the Species list and the ways back to it)
        bar = read("web/search/compareImagesLink.jsp")
        key = bar[bar.index("function tbTicksKey("):]
        key = key[:key.index("\n}\n")]
        self.assertIn("var key = tbTicksKey(location.search);", script)
        self.assertNotIn('"tt_ticks:" + location.pathname + location.search', script + key)
        self.assertIn("URLSearchParams(search)", key)
        self.assertRegex(key, r"\.sort\(\)")
        links = read("src/org/calacademy/antweb/search/SearchLinks.java")
        view = re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
        for name in re.findall(r'"(\w+)"', view):
            self.assertIn('"%s"' % name, key, "view parameter %s is part of the key" % name)

    def test_ticks_survive_the_images_from_switch(self):
        """2026-12-22 (visitor on staging): tick three species, Compare images, "This search only", "Back to all
        species of the search": nothing was ticked. The tool bar keeps imagesFrom between the views (it is not one of
        SearchLinks.VIEW_PARAMS), so the address coming back carries imagesFrom=search and the key differed. The key
        leaves out the parameters that only say how a view shows things."""
        taxon = read("web/search/advancedSearchResultsByTaxon-body.jsp")
        script = taxon[taxon.index("// Keep the ticked species"):]
        script = script[:script.index("</script>")]
        # the key is made by the tool bar's tbTicksKey (22 Dec 2026: one rule for the Species list and the ways back to it)
        bar = read("web/search/compareImagesLink.jsp")
        key = bar[bar.index("function tbTicksKey("):]
        key = key[:key.index("\n}\n")]
        self.assertIn("var key = tbTicksKey(location.search);", script)
        script = key
        shown = re.search(r"var SHOWN = \[([^\]]*)\]", script)
        self.assertIsNotNone(shown, "the key has a list of parameters that only say how a view shows things")
        names = re.findall(r'"(\w+)"', shown.group(1))
        for name in ("imagesFrom", "fourth", "imgView"):
            self.assertIn(name, names)
        self.assertRegex(script, r"SHOWN\.indexOf\(k\) < 0")
        links = read("src/org/calacademy/antweb/search/SearchLinks.java")
        view = re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
        self.assertNotIn('"imagesFrom"', view, "the tool bar keeps imagesFrom between the views")

if __name__ == "__main__":
    unittest.main()
