#!/usr/bin/env python3
"""Favorite images, Statistics and Imaging progress pages (review of 2026-12-20, findings 11 to 13), from the sources.

favs.do was one endless page with the name in white over each image. statsPage.do's headline numbers are not the
sums of the tables under them (other sets: the headline's images include images whose code has no specimen record;
"species + ssp. imaged" counts species identified to genus, the Imaged Species table names of any rank), which read
as mistakes; a row of typed dashes stood above Sum. imagingProgress.do's headline (living) and trend (with fossils)
read as a typo, its trend axis ran from the smallest to the largest value, its tables were wider than the page, and
"red-flagged" was never defined.

The logic is org.calacademy.antweb.util.PageMath (test/org/calacademy/antweb/util/PageMathTest.java). The browser half is
tests/e2e/test_browser.py (test_favorite_images_*, test_statistics_*, test_imaging_progress_*).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


class FavoriteImagesTest(unittest.TestCase):

    def test_the_page_is_paged(self):
        page = read("web/imageLikes-body.jsp")
        self.assertIn("int perPage = 60;", page)
        self.assertIn('PageMath.pageNumber(request.getParameter("page")', page)
        self.assertIn('PageMath.pager("favs_pager_top"', page)
        self.assertIn('PageMath.pager("favs_pager_bottom"', page)
        self.assertIn("likeObjectList.subList(", page, "only this page's tiles are written")

    def test_captions_are_under_the_image(self):
        page = read("web/imageLikes-body.jsp")
        self.assertNotIn('<div class="name">', page, "the name in white over the image")
        self.assertIn('class="fav_caption"', page)
        self.assertNotIn("getLongPrettyTaxonName", page, "the caption without the subfamily")
        self.assertIn("SciName.html(", page, "the taxon in italics by the site's rule")
        self.assertIn("Taxon.getPrettyTaxonName(likeObject.taxonName)", page)
        self.assertRegex(page, r"specimen\.do\?name=<%= Html\.escAttr\(Html\.url\(likeObject\.getCode\(\)\)\) %>")
        css = read("web/common/antweb.css")
        rule = re.search(r"\.fav_caption\s*\{([^}]*)\}", css)
        self.assertTrue(rule, "antweb.css: .fav_caption")
        self.assertNotRegex(rule.group(1), r"color\s*:\s*#fff")

    def test_likes_per_image_is_for_admins(self):
        page = read("web/imageLikes-body.jsp")
        # already so on 2026-12-20 (the reviewers were logged in); kept
        line = next(l for l in page.splitlines() if "list.do?action=pictureLikes" in l and "href=" in l)
        self.assertIn("if (LoginMgr.isAdmin(request))", line)


class StatisticsPageTest(unittest.TestCase):

    def test_the_headline_says_how_it_differs_from_the_tables(self):
        page = read("web/util/statsPage-body.jsp")
        images = re.search(r'<span id="stats-images-note">(.*?)</span>', page, re.S)
        self.assertTrue(images, "a line under the total specimen images")
        self.assertIn("no specimen record", images.group(1))
        self.assertIn("Images table", images.group(1))
        imaged = re.search(r'<span id="stats-imaged-note">(.*?)</span>', page, re.S)
        self.assertTrue(imaged, "a line under species + ssp. imaged")
        self.assertIn("Imaged Species table", imaged.group(1))
        self.assertIn("any rank", imaged.group(1))
        morpho = re.search(r'<span id="stats-morpho-note">(.*?)</span>', page, re.S)
        self.assertTrue(morpho, "a line under morphospecies imaged")
        self.assertIn("Morphotaxon", morpho.group(1))
        # the tables say what they count, too
        self.assertRegex(page, r'<p id="stats-images-table-note">[^<]*specimen record')
        self.assertRegex(page, r'<p id="stats-imaged-table-note">[^<]*any rank')
        # counting rules unchanged: the numbers still come from where the count check reads them
        self.assertIn("AntwebMgr.getTotalImagesCount()", page)
        self.assertIn("AntwebMgr.getImagedSpeciesCount()", page)
        self.assertIn('request.getAttribute("imageStats")', page)

    def test_sum_is_a_table_footer(self):
        page = read("web/util/statsPage-body.jsp")
        self.assertNotIn("---------------", page, "a row of typed dashes")
        foot = re.search(r"<tfoot>(.*?)</tfoot>", page, re.S)
        self.assertTrue(foot, "a table footer")
        self.assertIn("<td>Sum</td>", foot.group(1))
        # the count check reads the rows as <tr align=right><td>name</td><td>n</td>...: kept
        self.assertRegex(foot.group(1), r"<tr align=right><td>Sum</td><td><%= A\.commaFormat\(grandTotal\) %></td>")

    def test_row_labels_are_left_aligned(self):
        page = read("web/util/statsPage-body.jsp")
        self.assertIn('id="stats_page"', page)
        css = read("web/common/antweb.css")
        rule = re.search(r"#stats_page table td:first-child\s*\{([^}]*)\}", css)
        self.assertTrue(rule, "antweb.css: #stats_page table td:first-child")
        self.assertRegex(rule.group(1), r"text-align\s*:\s*left")

    def test_the_page_says_daily_update(self):
        page = read("web/util/statsPage-body.jsp")
        text = re.sub(r"<%--.*?--%>", "", page, flags=re.S)
        text = "\n".join(l for l in text.splitlines() if not l.strip().startswith("//") and "// " not in l[:6])
        self.assertNotRegex(text, r">[^<%]*nightly", "visible text says daily update, never nightly")
        self.assertIn("at the end of the daily update", page)


class ImagingProgressTest(unittest.TestCase):

    def test_the_headline_names_the_number_with_fossils(self):
        page = read("web/util/imagingProgress-body.jsp")
        note = re.search(r'<span id="ip-with-fossils">(.*?)</span>', page, re.S)
        self.assertTrue(note, "beside the headline")
        self.assertIn("living species; with fossils:", note.group(1))
        self.assertIn("living.imaged + fossil.imaged", note.group(1))
        self.assertIn("living.total + fossil.total", note.group(1))
        self.assertLess(page.index('id="ip-headline"'), page.index('id="ip-with-fossils"'))
        self.assertLess(page.index('id="ip-with-fossils"'), page.index('class="ip-explain"'))

    def test_the_trend_axis_starts_at_a_round_number(self):
        page = read("web/util/imagingProgress-body.jsp")
        self.assertIn("PageMath.axisFloor(min)", page)
        self.assertIn("PageMath.axisCeil(max, ", page)
        self.assertNotIn("if (max == min) { max = max + 1; min = Math.max(0, min - 1); }", page)
        # first, middle and last dates under the axis
        self.assertEqual(3, len(re.findall(r'<text class="ip-date"', page)))
        self.assertIn("trend.get(trend.size() / 2)", page)

    def test_tables_fit_the_page(self):
        page = read("web/util/imagingProgress-body.jsp")
        style = page[page.index("<style>"):page.index("</style>")]
        head = re.search(r"#imaging-progress table\.ip-table th\s*\{([^}]*)\}", style).group(1)
        self.assertNotIn("nowrap", head, "long header words wrap")
        scroll = re.search(r"#imaging-progress \.ip-scroll\s*\{([^}]*)\}", style).group(1)
        self.assertRegex(scroll, r"overflow-x\s*:\s*auto")
        self.assertRegex(scroll, r"border", "a container that scrolls is marked")
        # every table of the page is inside a scroll container
        tables = len(re.findall(r"<table class=\"ip-table", page))
        self.assertEqual(tables, len(re.findall(r'<div class="ip-scroll"[^>]*>\s*<table class="ip-table', page)))

    def test_red_flagged_is_defined_at_first_use(self):
        page = read("web/util/imagingProgress-body.jsp")
        body = page[page.index('<div id="imaging-progress">'):]
        first = body.index("red-flagged")
        definition = body.index('id="ip-red-flag-definition"')
        self.assertLess(definition, first + 600, "the definition comes with the first use")
        text = re.search(r'id="ip-red-flag-definition">(.*?)</', body, re.S).group(1)
        self.assertIn("failed a check", text)
        self.assertIn("coordinates outside its country", text)
        # the genus list of the same page defines it too (it is a page of its own to a reader)
        self.assertEqual(2, page.count("RED_FLAG_DEFINITION"), "declared once, printed on the genus list and on the main page: %d" % page.count("RED_FLAG_DEFINITION"))


if __name__ == "__main__":
    unittest.main()
