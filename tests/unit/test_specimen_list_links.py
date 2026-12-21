"""The "List all specimens held by / collected in ..." links of museum, place and project pages (2026-12-21).

Reviewers: museum.do?code=MCZC linked "List all specimens held by MCZC, Cambridge" to an advanced search with
museum=MCZC, Cambridge (the title). Advanced Search reads museumCode, not museum, so the list held every specimen in
AntWeb. The same link of a region, subregion or curated project passed region=, subregion= or project=, which the
search did not read either, and a project page printed the internal key ("collected in allantwebants").
Combined branch of 2026-12-21: the search now filters on region=, subregion= and project= (AdvancedSearch.regionCondition,
projectCondition), so every kind of place keeps its link, each with a filter the search reads.

The pages take the link from PlaceTaxonNotes (allSpecimensUrl, allSpecimensLabel), which passes only fields that
AdvancedSearchForm has and AdvancedSearch filters on (Java: test/org/calacademy/antweb/PlaceTaxonNotesTest.java).
Browser half: tests/e2e/test_specimen_list_links.py.
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


def method(src, name):
    m = re.search(r"public static String " + name + r"\(Overview overview\) \{(.*?)\n    \}", src, re.S)
    assert m, "PlaceTaxonNotes." + name + "(Overview)"
    return m.group(1)


class SpecimenListLinksTest(unittest.TestCase):

    def test_museum_search_criteria_is_the_code(self):
        museum = read("src/org/calacademy/antweb/Museum.java")
        body = re.search(r"public String getSearchCriteria\(\) \{(.*?)\}", museum, re.S).group(1)
        self.assertIn('"museumCode="', body)
        self.assertIn("getCode()", body)
        self.assertNotIn('"museum="', body, "Advanced Search has no museum field: the list held every specimen")

    def test_every_field_of_the_link_is_one_the_search_filters_on(self):
        notes = read("src/org/calacademy/antweb/PlaceTaxonNotes.java")
        keys = set(re.findall(r'"&?([A-Za-z0-9]+)="', method(notes, "specimenSearchCriteria")))
        self.assertEqual(keys, {"museumCode", "country", "adm1", "bioregion", "region", "subregion", "project"})
        form = read("src/org/calacademy/antweb/search/AdvancedSearchForm.java")
        action = read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")
        search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
        for key in keys:
            cap = key[0].upper() + key[1:]
            self.assertIn("public void set%s(String" % cap, form, key + " is not a field of the search form")
            setter = "ListProject" if key == "project" else cap   # the project of a species list, not the page's place
            self.assertIn("search.set%s(searchParameters.get%s())" % (setter, cap), action, key + " does not reach the search")
        for column in ("sp.museum", "sp.country", "sp.adm1", "sp.bioregion"):
            self.assertIn(column, search, column)
        # region, subregion and project are filters of the search itself
        self.assertIn("String place = placeWhere();", search) if "String place = placeWhere();" in search else self.assertIn("placeWhere()", search)
        self.assertIn("projectWhere()", search)
        self.assertIn("public static String regionCondition(String region, String subregion)", search)
        self.assertIn("public static String projectCondition(String project)", search)

    def test_the_pages_take_the_link_from_one_place(self):
        for rel in ("web/overview-body.jsp", "web/taxonomicPage-body.jsp"):
            jsp = read(rel)
            self.assertIn("PlaceTaxonNotes.allSpecimensUrl(overview)", jsp, rel)
            self.assertIn("PlaceTaxonNotes.allSpecimensLabel(overview)", jsp, rel)
            self.assertNotRegex(jsp, r"List all specimens[^\n]*overview\.getName\(\)",
                                rel + " prints the name itself (a project's is its internal key)")
            self.assertNotIn("getSearchCriteria()", jsp, rel + " builds the search itself")

    def test_the_bolton_world_catalog_page_has_no_link(self):
        """Brian Fisher, 2026-12-21: no "List all specimens ..." link at all on the Bolton World Catalog page
        (project=worldants); All AntWeb and the other projects keep theirs."""
        url = method(read("src/org/calacademy/antweb/PlaceTaxonNotes.java"), "allSpecimensUrl")
        self.assertRegex(url, r"Project\.WORLDANTS\.equals\(overview\.getName\(\)\)\) return null;")
        for rel in ("web/overview-body.jsp", "web/taxonomicPage-body.jsp"):
            jsp = read(rel)
            self.assertIn("if (allSpecimensUrl != null)", jsp, rel + " shows the link without asking whether there is one")
        # the line of specimens identified to genus only is another link: it keeps its search
        self.assertIn("PlaceTaxonNotes.specimensUrl(overview)", read("web/taxonReportBody.jsp"))

    def test_a_project_is_named_by_its_title(self):
        label = method(read("src/org/calacademy/antweb/PlaceTaxonNotes.java"), "allSpecimensLabel")
        self.assertIn("getTitle()", label)
        self.assertIn("held by", label)
        self.assertIn("collected in", label)


if __name__ == "__main__":
    unittest.main()
