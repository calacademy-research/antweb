#!/usr/bin/env python3
"""Collection and locality pages (review of 2026-12-20, findings 9 and 10), read from the sources; node for the script.

The collection page's specimen list (collection.do?name=BLF01862: 464 specimens) was built from floated divs of a
fixed width: a cell that wrapped pushed its words into the next column. It is a real table now: Code, Taxon, Caste,
Type status, Images (the number, linked to the specimen's Images tab), Owned by; a click on a heading sorts (codes in
natural order: BLF1862(01)-2 before BLF1862(01)-11), a box filters, and a link opens the same specimens in the
advanced search (map, images, download). The locality page's list of collections is a table too, with the date
collected and the number of specimens of each collection from the one grouped query the page already ran.
The three pages (specimen, collection, locality) name their fields alike and print them alike (label bold, value
plain); the collection and locality pages have their own titles and the Cite this page control.

The browser half is tests/e2e/test_browser.py (test_collection_table_*, test_locality_collections_table).
"""
import json
import os
import re
import shutil
import subprocess
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
HERE = os.path.dirname(os.path.abspath(__file__))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


class CollectionLocalityPagesTest(unittest.TestCase):

    def test_codes_sort_in_natural_order_and_rows_filter(self):
        node = shutil.which("node")
        self.assertTrue(node, "node is needed (it is on the GitHub runners)")
        script = os.path.join(ROOT, "web", "common", "sortTable.js")
        self.assertTrue(os.path.exists(script), "web/common/sortTable.js")
        r = subprocess.run([node, os.path.join(HERE, "sort_table_harness.js"), script], capture_output=True, text=True, timeout=60)
        self.assertEqual(0, r.returncode, r.stderr)
        got = json.loads(r.stdout)
        self.assertEqual(["ANTC999", "ANTC2113", "BLF01862", "BLF1862(01)-1", "BLF1862(01)-2", "blf1862(01)-10",
                          "BLF1862(01)-11", "BLF1862(02)-1"], got["sorted"])
        self.assertEqual(0, got["equal"])
        self.assertTrue(got["numbersBeforeLonger"])
        self.assertEqual(["a", "b", ""], got["emptyLast"], "rows without a value sort last")
        self.assertEqual(["0", "9", "10", "100"], got["numeric"])
        self.assertEqual([True, True, False, True], got["matches"], "every word of the filter must be in the row; no filter shows all")

    def test_the_collection_page_lists_its_specimens_in_a_table(self):
        page = read("web/collection-body.jsp")
        self.assertNotIn("browse_col_", page, "the floated columns")
        table = page[page.index('<table id="specimen_table"'):page.index("</table>")]
        heads = re.findall(r"<th[^>]*>([^<]+)</th>", table)
        self.assertEqual(["Code", "Taxon", "Caste", "Type status", "Images", "Owned by"], heads)
        self.assertIn('class="aw-list aw-sortable"', table)
        self.assertRegex(table, r'<th[^>]*data-sort="natural"[^>]*>Code</th>')
        self.assertRegex(table, r'<th[^>]*data-sort="number"[^>]*>Images</th>')
        self.assertIn("specimenImages.do?name=", table, "the number of images opens the specimen's Images tab")
        # the taxon in italics by the site's rule (SciName: codes such as "mg048" and "(indet)" stay upright)
        self.assertIn('SciName.specimenHtml(resultItem.getGenus(), Html.esc(SpecimenShow.rowTaxon(', table)
        self.assertIn('data-filter-for="specimen_table"', page)
        self.assertIn("SpecimenShow.collectionSearchHref(", page)
        self.assertIn("Open these specimens in search", page)
        self.assertIn('Asset.url(application, "/common/sortTable.js")', page, "the script by its versioned address")
        # the number of images of each specimen: from the query the page already runs
        make = read("src/org/calacademy/antweb/Collection.java")
        self.assertIn('result.setLabelCount(labelImages)', make)
        self.assertIn('result.setImageCount(Math.max(0, rset.getInt(rset.findColumn("images")) - labelImages))', make,
                      "images of the ant; label images apart, as everywhere (ImageCounts)")
        query = read("src/org/calacademy/antweb/home/CollectionDb.java")
        self.assertIn("as labelcount", query[query.index("count(image.image_of_id) as images"):query.index(" from specimen as sp ")])
        # the page shows the collection of this request
        self.assertIn('request.setAttribute("collection", collection)', read("src/org/calacademy/antweb/CollectionAction.java"))
        self.assertIn('request.getAttribute("collection")', page)

    def test_the_locality_page_lists_its_collections_in_a_table(self):
        page = read("web/locality-body.jsp")
        self.assertNotIn("browse_col_", page, "the floated columns")
        table = page[page.index('<table id="collection_table"'):page.index("</table>")]
        heads = re.findall(r"<th[^>]*>([^<]+)</th>", table)
        self.assertEqual(["Collection", "Date collected", "Collected by", "Sampling method", "Habitat", "Specimens"], heads)
        self.assertIn('class="aw-list aw-sortable"', table)
        self.assertIn("SpecimenShow.dateRange(", table)
        self.assertIn('Asset.url(application, "/common/sortTable.js")', page)
        # one grouped query gives the number of specimens of every collection: no query per row
        src = read("src/org/calacademy/antweb/home/LocalityDb.java")
        body = src[src.index("String collectionQuery"):]
        body = body[:body.index("executeQuery(collectionQuery)")]
        self.assertIn("count(*) as specimens", body)
        self.assertIn("group by sp.collectioncode", body)
        make = read("src/org/calacademy/antweb/Collection.java")
        make = make[make.index("public Collection makeCollectionFromRset("):make.index("public static ResultItem makeResultItem(")]
        self.assertIn('collection.setSpecimenCount(rset.getInt("specimens"))', make)
        self.assertIn('collection.setDateCollectedEnd(rset.getString("datecollectedend"))', make)

    def test_cells_wrap_inside_their_own_column(self):
        css = read("web/common/antweb.css")
        rule = re.search(r"table\.aw-list td\s*\{([^}]*)\}", css)
        self.assertTrue(rule, "antweb.css: table.aw-list td")
        self.assertRegex(rule.group(1), r"overflow-wrap\s*:\s*anywhere")
        self.assertRegex(rule.group(1), r"vertical-align\s*:\s*top")
        for path in ("web/collection-body.jsp", "web/locality-body.jsp"):
            self.assertRegex(read(path), r'<table id="\w+" class="aw-list', path)

    def test_the_three_pages_name_their_fields_alike(self):
        specimen = read("web/specimen-body.jsp")
        collection = read("web/collection-body.jsp")
        locality = read("web/locality-body.jsp")
        for label in ("Collection code: ", "Collected by: ", "Date collected start: ", "Date collected end: ", "Sampling method: ",
                      "Habitat: ", "Microhabitat: ", "Collection notes: ", "Bioregion: ", "Locality name: ", "Lat/Long max error: ",
                      "Elevation max error: ", "Locality notes: "):
            self.assertIn("<b>%s</b>" % label, specimen, "specimen page: " + label)
            self.assertIn("<li><b>%s</b></li>" % label, collection, "collection page: " + label)
        for label in ("Bioregion: ", "Locality name: ", "Lat/Long max error: ", "Elevation max error: ", "Locality notes: "):
            self.assertIn("<li><b>%s</b></li>" % label, locality, "locality page: " + label)
        for old in ("Collection Start Date", "<li>Method:</li>", "<li>Name:</li>", "Locality Name:", "Locality Code:", "Lat. Lon. max error",
                    "<li>Code:</li>"):
            self.assertNotIn(old, collection, "collection page: " + old)
            self.assertNotIn(old, locality, "locality page: " + old)
        # label bold, value plain, on the three pages: no label is left without <b>
        for name, page in (("collection", collection), ("locality", locality)):
            data = page[page.index('<div id="overview_data"'):page.index('<div class="left">')]
            bare = re.findall(r"<ul>\s*<li>([A-Z][^<]*:)\s*</li>", data)
            self.assertEqual([], bare, name + " page: labels without <b>")
            self.assertNotRegex(data, r"<li><b><(?:bean:write|%=)", name + " page: a value in bold")
        # caste as stored ("worker"), as on the specimen page; it was capitalised here
        self.assertNotIn("capitalizeFirstLetter((String) prettyCaste)", collection)
        # an Adm2 that only repeats Adm1 is left out, as on the specimen page
        self.assertIn("SpecimenShow.adm2Repeats(", collection)
        self.assertIn("SpecimenShow.adm2Repeats(", locality)

    def test_titles_and_cite_this_page(self):
        self.assertIn('SpecimenShow.placeTitle("Collection"', read("web/collection.jsp"))
        self.assertNotIn("Collection Search - AntWeb", read("web/collection.jsp"))
        self.assertIn('SpecimenShow.placeTitle("Locality"', read("web/locality.jsp"))
        self.assertNotIn('value="Locality - AntWeb"', read("web/locality.jsp"))
        nav = read("web/common/siteNav.jsp")
        # the two pages keep out of the place menu ("Current View"), but get the Cite this page control every other
        # page has; one copy of its markup
        self.assertEqual(1, len(re.findall(r'<span class="page_tool" id="cite">', nav + read("web/common/citeTool.jsp"))))
        self.assertEqual(2, nav.count('<%@ include file="citeTool.jsp" %>'))
        self.assertEqual(2, nav.count('<%@ include file="citeOverlay.jsp" %>'))
        # which pages: PageTools (2026-12-29: the lists of places, the numbers and the views of a search too)
        self.assertIn('boolean citeOnly = PageTools.cite(uri, request.getParameter("searchMethod") != null);', nav)
        cite = read("src/org/calacademy/antweb/util/PageTools.java")
        cite = cite[cite.index("Set<String> CITE = "):]
        self.assertRegex(cite[:200], r'"/collection\.jsp", "/locality\.jsp"')
        for path in ("web/collection-body.jsp", "web/locality-body.jsp"):
            self.assertIn('id="for_print"', read(path), path)


if __name__ == "__main__":
    unittest.main()
