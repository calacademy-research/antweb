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
        from PIL import Image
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
        self.assertIn("function speciesLine(", body)
        self.assertIn("' species: '", body)
        self.assertIn("document.createElement('i')", body)


if __name__ == "__main__":
    unittest.main()
