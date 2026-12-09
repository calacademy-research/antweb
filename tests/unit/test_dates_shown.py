"""Pages show dates to visitors without the database's time part (2026-12-09).

Seen on the eyetest screenshots of 2026-12-08: the species page "collected between 1887-12-31 00:00:00.0 and
2026-01-20 00:00:00.0", specimen lists "Uploaded: 2022-10-19 00:00:00.0", the specimen page "Last Modified:
2026-12-05 05:08:16.0" and "Type: false". The Java side is test/org/calacademy/antweb/util/DateShowTest.java.
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    return open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()


class DatesShownTest(unittest.TestCase):

    def test_collect_date_range_uses_days(self):
        taxon = read("src/org/calacademy/antweb/Taxon.java")
        body = taxon[taxon.index("public void setCollectDateRange("):]
        body = body[:body.index("this.collectDateRange = collectDateRange;")]
        self.assertNotRegex(body, r'"collected (on|between) " \+ min\b(?!\))')
        self.assertIn('"collected on " + DateUtil.day(min)', body)
        self.assertIn('"collected between " + DateUtil.day(min)', body)
        self.assertIn('" and " + DateUtil.day(max)', body)

    def test_specimen_list_shows_the_upload_day(self):
        page = read("web/specimenReport.jsp")
        line = next(l for l in page.splitlines() if "Uploaded: <%=" in l)
        self.assertIn("DateUtil.day(thisChild.getCreated())", line)

    def test_specimen_page_last_modified_and_type(self):
        page = read("web/specimen-body.jsp")
        self.assertIn("DateUtil.dayTime(specimen.getLastModified())", page)
        self.assertNotIn('<bean:write name="specimen" property="isType"/>', page, "no bare true/false")
        row = page[page.index("<li><b>Type: </b></li>") - 200:page.index("<li><b>Type: </b></li>")]
        self.assertIn("specimen.getIsType()", row, "the Type row shows only for a type")


if __name__ == "__main__":
    unittest.main()
