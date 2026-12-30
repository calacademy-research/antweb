"""Small faults the picture reviewers found on the pages of #557 (29 Dec 2026); display only (no server needed).

  1. imagingProgress.do, By genus: the subfamily was written in lower case ("myrmicinae"), everywhere else "Myrmicinae".
  2. The Map page of a specimen without a map point was empty, without a word (CASENT0172015).
  3. statsPage.do on a phone: the Images table is wider than the screen; the line that says so (class aw-say-scroll,
     responsive.js) was missing, as the lists and imagingProgress.do have it.
  4. Place pages name the view All specimen names without a link: the words are the link now.
  5. Map popups wrote specimen codes in lower case; upper case on every other page. The link keeps the code as stored.
  6. A search that shows red-flagged specimens ("show them") had no way back: "Red-flagged specimens shown: hide them."

Run: python3 tests/unit/test_review_557.py   (also in .github/workflows/tests.yaml; needs node)
"""
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "..")
sys.path.insert(0, HERE)


def read(name):
    with open(os.path.join(ROOT, name), encoding="utf-8") as f:
        return f.read()


class Review557(unittest.TestCase):
    def test_subfamily_has_a_capital(self):
        page = read("web/util/imagingProgress-body.jsp")
        self.assertIn('ImagingProgressDb.GENUS.equals(r.type) ? org.calacademy.antweb.Formatter.initCap(r.parent) : r.parent', page)

    def test_map_page_without_a_point_says_so(self):
        page = read("web/dynamicMap-body.jsp")
        branch = page[page.index("} else if (isSpecimen) {"):page.index("page_contents of the specimen branch")]
        # D-753 (Brian Fisher, 30 Dec 2026): one specimen without coordinates reads "No geographic coordinates recorded
        # in AntWeb."; never "has no map point"; a specimen left off the map for another reason is said apart.
        self.assertNotIn("has no map point", page)
        self.assertIn('<p id="no_map_point">No geographic coordinates recorded in AntWeb.</p>', branch)
        self.assertIn('<p id="no_map_point">This specimen has coordinates but is not shown on a map.</p>', branch)
        # the rule of every map (D-NUM-11: an exact 0 or a missing value in either of the two is no coordinates), not a copy
        self.assertIn("if (!org.calacademy.antweb.MapCounts.located(specimen.getDecimalLongitude(), specimen.getDecimalLatitude()))", branch)
        self.assertNotIn("getDecimalLatitude() == 0", page)
        self.assertIn("map.getGoogleMapFunction() == null || map.getGoogleMapFunction().isEmpty()", branch)
        self.assertLess(branch.index("no_map_point"), branch.index("googleMapInclude.jsp"))

    def test_statistics_tables_say_that_they_scroll(self):
        self.assertIn('<div id="stats_page" class="aw-say-scroll">', read("web/util/statsPage-body.jsp"))

    def test_all_specimen_names_is_a_link(self):
        page = read("web/overview-body.jsp")
        for name, rank in (("generaDef", "genus"), ("speciesDef", "species")):
            self.assertIn(name + ' = ' + name + '.replace("All specimen names", "<a rel=\\"nofollow\\" href=\\"" + Html.escAttr(listBase + "'
                          + rank + '&statusSet=" + org.calacademy.antweb.StatusSet.LIST_ALL) + "\\">All specimen names</a>");', page)

    def test_popup_codes_are_upper_case_and_links_as_stored(self):
        import test_map_popups as popups
        call = ("drawGoogleMapSpecimens('small', 'map1',new Array(-18.9,-19.5),new Array(47.5,46.5),new Array('Mystrium rogeri','Mystrium mysticum'),"
                "new Array('casent0117736','casent0001'),new Array('',''), " + popups.DOMAIN + ");")
        text = " ".join(popups.run([call])[0])
        self.assertIn(">CASENT0117736</a>", text)
        self.assertIn("specimen.do?name=casent0117736", text)
        script = read("web/maps/sdk/drawMap.js")
        self.assertIn('${esc(c.toUpperCase())}</a>`', script, "the popup of a split dot")
        self.assertIn('${esc(present(m.code).toUpperCase())}</a>`', script, "the popup of a marked specimen")

    def test_shown_red_flagged_specimens_can_be_hidden_again(self):
        top = read("web/search/resultTop.jsp")
        self.assertIn('<p id="red_flags_shown" class="result_red_flags">Red-flagged specimens shown: <a id="red_flags_hide" rel="nofollow"', top)
        self.assertIn("SearchLinks.withoutRedFlagged(", top)
        self.assertIn(">hide them</a>.</p>", top)
        line = top[:top.index('id="red_flags_shown"')]
        self.assertIn("FLAG_INCLUDE.equals(", line[-900:], "only when the search was asked to show them")
        self.assertIn("!org.calacademy.antweb.search.AdvancedSearch.isSpecimenCodeList(", line[-900:],
                      "a list of codes always shows every code: nothing to hide")


if __name__ == "__main__":
    unittest.main()
