#!/usr/bin/env python3
"""Eyetest findings of 2026-12-09.

- The map page (bigMap.do) on a phone was 986 px wide: its map box has a fixed width of 974 px. The box now never
  exceeds its container.
- endemic.do (and any page whose session has no view yet) showed "Current View: allantwebants": OverviewMgr made a
  bare Project with only its key. It now takes the loaded project, which has the title All Antweb.
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


class ViewNameAndMapWidthTest(unittest.TestCase):

    def test_map_box_never_wider_than_its_container(self):
        box = read("web/maps/googleMapInclude.jsp")
        style = re.search(r'<div id="<%= divName %>"\s+style="([^"]*)"', box).group(1)
        self.assertIn("max-width:100%", style.replace(" ", ""))
        self.assertIn("box-sizing:border-box", style.replace(" ", ""))

    def test_default_view_is_the_loaded_project(self):
        src = read("src/org/calacademy/antweb/util/OverviewMgr.java")
        self.assertNotIn("overview = new Project(Project.ALLANTWEBANTS)", src.split("static Overview allAntweb()")[0])
        self.assertIn("allAntweb()", src)
        helper = src[src.index("static Overview allAntweb()"):]
        self.assertIn("ProjectMgr.getProject(Project.ALLANTWEBANTS)", helper[:600])
        self.assertIn("new Project(Project.ALLANTWEBANTS)", helper[:600], "before the projects are loaded")

    def test_endemic_and_introduced_pages_use_brians_wording(self):
        # Brian 2026-12-09: "Endemic ants of Burundi", "Introduced ants of the Malagasy bioregion" and the texts below.
        endemic, introduced = read("web/endemic-body.jsp"), read("web/introduced-body.jsp")
        self.assertIn("<h2>Endemic ants of <%= place %></h2>", endemic)
        self.assertIn("Species and subspecies recorded in <%= place %> but nowhere else in AntWeb within the same "
                      "geographic category. This list excludes morphospecies, indeterminate or unidentifiable "
                      "specimens, unrecognized names, fossils, and introduced populations.", endemic)
        self.assertIn("<h2>Introduced ants of <%= place %></h2>", introduced)
        self.assertIn("Species and subspecies recorded in <%= place %> that are not native to that area.", introduced)
        for body in (endemic, introduced):
            self.assertIn('"the " + Html.esc(overview.getName()) + " bioregion"', body)
            self.assertNotIn(" for <%= overview.getHeading() %>", body)

    def test_default_view_is_spelled_all_antweb_with_a_capital_w(self):
        project = read("src/org/calacademy/antweb/Project.java")
        self.assertIn('"All AntWeb"', project)
        self.assertNotIn("All Antweb Ants</a>", project)

    def test_empty_rows_are_hidden_with_a_toggle_on_specimen_collection_and_locality_pages(self):
        # Brian 2026-12-09: hide rows without a value (15 of 40 on CASENT0102117), with a link that shows them.
        for body in ("web/specimen-body.jsp", "web/collection-body.jsp", "web/locality-body.jsp"):
            self.assertIn('<%@ include file="/common/emptyRows.jsp" %>', read(body), body)
        inc = read("web/common/emptyRows.jsp")
        self.assertIn("overview_data", inc)
        self.assertIn("empty_row", inc)
        self.assertIn("Show ", inc)
        self.assertIn("Hide ", inc)
        self.assertIn(".empty_row", read("web/common/antweb.css"))



if __name__ == "__main__":
    unittest.main()
