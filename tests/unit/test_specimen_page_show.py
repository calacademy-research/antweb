#!/usr/bin/env python3
"""The specimen page's three views and what they print (review of 2026-12-20), read from the templates.

Reviewers found: the tabs Overview | Images | Map differed between the three views (the Map page dropped "Map", its
specimen is loaded without a map) and the browser titles followed three patterns; the Overview showed one image cut
to a square; the type status was the fifth row of Specimen Information, followed by "Type: yes" and a red T by the
title without a legend; museum links used museum.do?name= in one place and ?code= in another; collectors were plain
text; raw values ("Malaise|Malaise Trap|", "(Input as: 2008-9-16)", "Last Modified", "See Also") were printed as
stored; "Show N empty fields" was small text at the very end of the page.

The logic is in org.calacademy.antweb.util.SpecimenShow (test/org/calacademy/antweb/util/SpecimenShowTest.java);
here: the pages use it. The browser half is tests/e2e/test_browser.py (test_specimen_tabs_*, test_specimen_overview_*).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


VIEWS = {"overview": "web/specimen-body.jsp", "images": "web/specimenImages-body.jsp", "map": "web/dynamicMap-body.jsp"}


class SpecimenPageShowTest(unittest.TestCase):

    def test_the_three_views_print_the_same_tabs(self):
        for view, path in VIEWS.items():
            page = read(path)
            self.assertRegex(page, r'SpecimenShow\.tabs\([^;]*"%s"' % view, path + ": the tabs of SpecimenShow, this view current")
        # no hand-written tab list is left on the specimen pages
        for path in ("web/specimen-body.jsp", "web/specimenImages-body.jsp"):
            self.assertNotIn("<li>Overview</li>", read(path), path)
            self.assertNotIn("<li>Images</li>", read(path), path)

    def test_the_three_views_have_titles_of_one_pattern(self):
        for view, path in (("overview", "web/specimen.jsp"), ("images", "web/specimenImages.jsp"), ("map", "web/dynamicMap.jsp")):
            self.assertRegex(read(path), r'SpecimenShow\.title\([^;]*"%s"\)' % view, path)
        self.assertNotIn('"Specimen: "', read("web/specimenImages.jsp"))
        # the map page reads the specimen of this request (set by BigMapAction), not what an earlier page left in the session
        self.assertIn('request.setAttribute("mapSpecimen", specimen)', read("src/org/calacademy/antweb/BigMapAction.java"))
        self.assertIn('request.getAttribute("mapSpecimen")', read("web/dynamicMap.jsp"))
        self.assertIn('request.getAttribute("mapSpecimen")', read("web/dynamicMap-body.jsp"))

    def test_the_tabs_sit_beside_the_title_as_on_taxon_pages(self):
        # taxon pages: title and tabs inside #page_contents, the classification after it
        page = read("web/specimen-body.jsp")
        head = page[page.index('<div id="page_contents">'):page.index('<div id="page_data">')]
        self.assertLess(head.index("SpecimenShow.tabs("), head.index("taxonomicHierarchy.jsp"))
        between = head[head.index("SpecimenShow.tabs("):head.index("taxonomicHierarchy.jsp")]
        self.assertIn("</div>", between, "the title block is closed before the classification, as on taxon pages")

    def test_the_overview_shows_uncropped_images_in_a_row(self):
        page = read("web/specimen-body.jsp")
        self.assertIn("SpecimenShow.overviewShots(", page)
        self.assertIn('id="specimen_shots"', page)
        self.assertNotIn('id="specimen_page_image" class="slide', page, "the one image cut to a square")
        self.assertIn("No images of this specimen", page)
        self.assertIn("Images of the same specimen:", page)
        css = read("web/common/antweb.css")
        rule = re.search(r"#specimen_shots img\s*\{([^}]*)\}", css)
        self.assertTrue(rule, "antweb.css has a rule for the images of the row")
        self.assertRegex(rule.group(1), r"object-fit\s*:\s*contain")
        # the base code's images are looked up by the action, once, only for a part without images
        action = read("src/org/calacademy/antweb/SpecimenAction.java")
        self.assertIn("SpecimenShow.baseCode(", action)
        self.assertIn('request.setAttribute("baseCodeWithImages"', action)

    def test_the_type_status_is_a_badge_on_all_three_views(self):
        for path in VIEWS.values():
            # 2026-12-24: typeBadgeFor: the type badge for a counted type, the review badge for a historical or uncertain designation
            self.assertIn("SpecimenShow.typeBadgeFor(", read(path), path)
        page = read("web/specimen-body.jsp")
        self.assertNotIn("<li><b>Type: </b></li>", page, 'the "Type: yes" row repeats the type status')
        self.assertNotIn("<li><b>Type status: </b></li>", page, "the type status is the badge by the title, not a row")
        # the red T by the title has no legend: for a specimen the badge replaces it
        title = read("web/common/taxonTitle.jsp")
        self.assertRegex(title, r"if \(isType && !\(taxon instanceof Specimen\)\)")
        self.assertIn("getTypeNameAntcatId()", page)

    def test_museum_links_use_the_code(self):
        for path in ("web/specimen-body.jsp", "web/locality-body.jsp", "web/collection-body.jsp"):
            self.assertNotIn("museum.do?name=", read(path), path)
        page = read("web/specimen-body.jsp")
        self.assertIn("SpecimenShow.museumHref(", page)
        self.assertIn("SpecimenShow.museumHref(", read("web/locality-body.jsp"))
        self.assertIn("SpecimenShow.museumRepeatsOwnedBy(", page)
        self.assertRegex(page, r'<b title="The collection that owns the specimen">Owned by: </b>')
        self.assertRegex(page, r'<b title="Where the specimen is kept now, if not in the collection that owns it">Located at: </b>')

    def test_collectors_are_linked(self):
        for path in ("web/specimen-body.jsp", "web/collection-body.jsp"):
            self.assertIn("SpecimenShow.collectorLinks(", read(path), path)

    def test_raw_values_are_made_readable(self):
        page = read("web/specimen-body.jsp")
        self.assertIn("Record updated in AntWeb", page)
        self.assertNotIn("Last Modified", page)
        self.assertIn("Other parts of this specimen", page)
        self.assertIn("SpecimenShow.partsOfOneSpecimen(", page)
        self.assertIn("SpecimenShow.pipeList(specimen.getCollectionNotes())", page)
        self.assertIn("SpecimenShow.adm2Repeats(", page)
        # "(Input as: ...)": for curators, and only when the input differs in more than zero padding
        shown = [l for l in page.splitlines() if "(Input as: <%=" in l]
        self.assertEqual(3, len(shown), "collected start, collected end, determined")
        self.assertEqual(3, len(re.findall(r"LoginMgr\.isCurator\(request\)\s*&&\s*SpecimenShow\.inputDiffers\(", page)))
        self.assertNotRegex(page, r"LoginMgr\.isLoggedIn\(request\) && specimen\.getDate")

    def test_a_specimen_without_a_map_point_shows_no_coordinates(self):
        # production review of 29 Dec 2026: CASENT0172015, whose map point was removed, read "Latitude: 0.0 Longitude: 0.0".
        # A missing coordinate is read as 0; 0 and 0 together is no point, as on the locality and collection pages
        for path, bean in (("web/specimen-body.jsp", "specimen"), ("web/locality-body.jsp", "locality"), ("web/collection-body.jsp", "locality")):
            page = read(path)
            self.assertIn("boolean noCoordinates = %s.getDecimalLatitude() == 0 && %s.getDecimalLongitude() == 0;" % (bean, bean), page, path)
        page = read("web/specimen-body.jsp")
        self.assertIn('<b>Latitude: </b></li><li><%= noCoordinates ? "" : Html.esc(specimen.getLocLatitude()) %></li>', page)
        self.assertIn('<b>Longitude: </b></li><li><%= noCoordinates ? "" : Html.esc(specimen.getLocLongitude()) %></li>', page)
        self.assertNotIn('property="locLatitude"', page)

    def test_show_empty_fields_is_under_the_specimen_information(self):
        page = read("web/specimen-body.jsp")
        here = page.index('id="empty_rows_here"')
        self.assertGreater(here, page.index("Record updated in AntWeb"))
        self.assertLess(here, page.index("<h3>Curator Information"))
        self.assertLess(here, page.index("String nameHistory"))
        script = read("web/common/emptyRows.jsp")
        self.assertIn('document.getElementById("empty_rows_here")', script)
        rule = re.search(r"#empty_rows_toggle\s*\{([^}]*)\}", read("web/common/antweb.css")).group(1)
        self.assertNotIn("font-size", rule, "a link of normal size")

    def test_curator_and_admin_blocks_stay_restricted(self):
        # reviewers asked which blocks a visitor sees: none of these (checked 2026-12-21); keep it so
        page = read("web/specimen-body.jsp")
        admin = page[:page.index("<h3>Admin Information: </h3>")]
        self.assertRegex(admin[-200:], r"if \(LoginMgr\.isAdmin\(request\)\) \{")
        curator = page[:page.index("<h3>Curator Information: </h3>")]
        self.assertRegex(curator[-250:], r"if \(LoginMgr\.isAdmin\(request\) \|\| LoginMgr\.isCurator\(request\)\)")
        images = read("web/specimenImages-body.jsp")
        line = images[:images.index("Image Dir")]
        self.assertRegex(line[-300:], r"if \(LoginMgr\.isAdmin\(request\)\)")
        field = read("web/common/descEdit/taxonEditFieldCK.jsp")
        self.assertLess(field.index("<% if (canEditDesc) {"), field.index("&editField="), "[Edit] only inside canEditDesc")


if __name__ == "__main__":
    unittest.main()
