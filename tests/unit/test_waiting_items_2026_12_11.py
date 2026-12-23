"""Brian Fisher's yes of 2026-12-11 to three waiting items: the ant-head logo on a transparent background (the white
square around the head is gone, so the head sits on the black header); species and genus names in italics in the
other name lists (the taxon lists of place and taxon pages, Advanced Search results by species and genus); the line
above Compare images names the species ("3 species: Mystrium rogeri, ...") instead of the search's database wording.
Run: python3 tests/unit/test_waiting_items_2026_12_11.py"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class WaitingItems(unittest.TestCase):

    def test_logo_head_on_transparent_background(self):
        try:
            from PIL import Image
        except ImportError:
            self.skipTest("Pillow is not installed here (the Tests job installs it)")
        im = Image.open(ROOT / "web/image/antwebHeadIcon1.png").convert("RGBA")
        w, h = im.size
        for x, y in ((3, 3), (3, h - 4), (170, 3), (170, h - 4), (5, 80)):
            self.assertEqual(im.getpixel((x, y))[3], 0, "pixel %s,%s of the old white square is not transparent" % (x, y))
        self.assertEqual(im.getpixel((300, 80))[3], 255, "the black of the word mark stays")
        self.assertGreater(im.getpixel((90, 80))[3], 200, "the head stays")

    def test_taxon_lists_italic(self):
        body = (ROOT / "web/taxonReportBody.jsp").read_text(encoding="utf-8")
        line = next(l for l in body.splitlines() if "child.getPrettyName()" in l and "description.do?" in l)
        self.assertIn("SciName.html(child.getRank(), child.getPrettyName())", line)

    def test_search_results_by_taxon_italic(self):
        body = (ROOT / "web/search/advancedSearchResultsByTaxon-body.jsp").read_text(encoding="utf-8")
        self.assertIn('SciName.html("species", org.calacademy.antweb.util.Html.esc(new Formatter().capitalizeFirstLetter((String) prettyname)))', body)
        self.assertIn('SciName.html("genus", org.calacademy.antweb.util.Html.esc(new Formatter().capitalizeFirstLetter((String) genus)))', body)

    def test_compare_line_names_the_species(self):
        body = (ROOT / "web/search/compareImages-body.jsp").read_text(encoding="utf-8")
        # 22 Dec 2026 (one top part for all result views): the line "3 species: A, B, C" is gone; the species are
        # named, in italics, by the heads of the columns and by the notice of the ticked names
        self.assertNotIn("function speciesLine(", body)
        self.assertNotIn("' species: '", body)
        self.assertIn("sciNameInto(a, c.name);", body)
        self.assertIn("document.createElement('i')", body)

    def test_ghana_off_the_daily_place_skip_list(self):
        """Brian Fisher 2026-12-11: yes, the daily place step places Ghana's specimens in the 2018 regions."""
        lines = (ROOT / "tools/place/place_daily_skip.txt").read_text(encoding="utf-8").splitlines()
        entries = [l.split("#")[0].strip() for l in lines if l.strip() and not l.lstrip().startswith("#")]
        self.assertNotIn("Ghana", entries)

    def test_locality_code_box_as_small_as_the_others(self):
        """The Madagascar team, 2026-12-11: one line, like the other boxes of Geographic Distribution; a list still works."""
        body = (ROOT / "web/search/advancedSearch-body.jsp").read_text(encoding="utf-8")
        line = next(l for l in body.splitlines() if 'property="localityCode"' in l and "textarea" in l)
        self.assertIn('rows="1"', line)
        self.assertIn('styleClass="input_150"', line)


    def test_richness_chart_asks_for_children_by_the_parents_georank(self):
        """Staging 2026-12-11: GeolocaleMgr.getValidChildren takes the parent's georank; "adm1" gave null and every
        country page failed. The chart must never break its page."""
        src = (ROOT / "src/org/calacademy/antweb/OverviewAction.java").read_text(encoding="utf-8")
        body = src[src.index("static void setPlaceRichness("):]
        self.assertIn('getValidChildren(overview.getName(), "country")', body)
        self.assertIn('getValidChildren(overview.getName(), "subregion")', body)
        self.assertNotIn('getValidChildren(overview.getName(), "adm1")', body)
        self.assertIn("if (children != null)", src)
        call = src[src.index("setPlaceRichness(request, connection, overview);") - 200:]
        self.assertIn("try {", call[:250])
        self.assertIn("catch (RuntimeException e)", call[:500])


if __name__ == "__main__":
    unittest.main()
