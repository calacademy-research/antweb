"""A page takes its place and its image filters from its own address, never from the HTTP session (2026-12-21).

Reviewers found that a second browser tab, or simply the last place visited, changed what a page showed: a
Madagascar species list headed "Project: All AntWeb", a specimen of the Comoros under "Georegion: ... Madagascar",
an Images tab that came back with Caste: Male nobody chose. The place ("overview") and the caste were kept in the
session and read back by the JSPs; the shot view was a cookie shared by every tab.

The rule checked here in the sources (the logic itself: test/.../util/PageScopeTest.java; live pages:
tests/e2e/test_scope_from_address.py):
  1. OverviewMgr never reads or writes the session; the JSPs get the overview the action resolved for this request.
  2. Caste, the shot view and statusSetSize are read from request parameters only.
  3. The View menu of the images pages is made of links that carry imgView= and keep the other parameters.
  4. Specimen, collection and locality maps carry no place parameters, and the big map names what the address names.
"""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", newline="") as f:
        return f.read()


def code_lines(text):
    """The lines that are not comments (// ..., * ..., <%-- ... --%> on one line)."""
    out = []
    for line in text.splitlines():
        s = line.strip()
        if s.startswith("//") or s.startswith("*") or s.startswith("/*") or s.startswith("<%--"):
            continue
        out.append(line)
    return "\n".join(out)


class OverviewFromTheRequest(unittest.TestCase):
    def test_overview_mgr_does_not_touch_the_session(self):
        code = code_lines(read("src", "org", "calacademy", "antweb", "util", "OverviewMgr.java"))
        self.assertNotIn("getSession", code, "OverviewMgr must not read or write the session")
        self.assertNotIn("HttpSession", code)

    def test_get_overview_reads_the_request_attribute(self):
        code = code_lines(read("src", "org", "calacademy", "antweb", "util", "OverviewMgr.java"))
        m = re.search(r"public static Overview getOverview\(HttpServletRequest request\) \{(.*?)\n    \}", code, re.S)
        self.assertTrue(m, "getOverview(HttpServletRequest) not found")
        self.assertIn('request.getAttribute("overview")', m.group(1))

    def test_find_overview_asks_the_pure_rule(self):
        code = code_lines(read("src", "org", "calacademy", "antweb", "util", "OverviewMgr.java"))
        self.assertIn("PageScope.placeKind(", code)

    def test_no_jsp_reads_the_overview_from_the_session(self):
        bad = []
        for folder, _dirs, files in os.walk(os.path.join(ROOT, "web")):
            for name in files:
                if not name.endswith(".jsp"):
                    continue
                path = os.path.join(folder, name)
                with open(path, encoding="utf-8", errors="replace") as f:
                    text = f.read()
                if re.search(r'session\.getAttribute\("(overview|lastOverview|caste|statusSetSize)"\)', text):
                    bad.append(os.path.relpath(path, ROOT))
        self.assertEqual(bad, [])


class FiltersFromTheRequest(unittest.TestCase):
    def test_caste_is_not_kept_in_the_session(self):
        code = code_lines(read("src", "org", "calacademy", "antweb", "Caste.java"))
        self.assertNotIn("getSession", code)
        self.assertNotIn('Attribute("caste"', code)

    def test_status_set_size_is_not_kept_in_the_session(self):
        code = code_lines(read("src", "org", "calacademy", "antweb", "StatusSet.java"))
        self.assertNotIn('Attribute("statusSetSize"', code)

    def test_images_pages_open_with_the_last_shot_chosen(self):
        """imgView= of the address first, else the cookie thumbs (2026-12-26: ignoring it made people choose All again
        and again)."""
        for page in ("imagePage-body.jsp", "taxonChildImages.jsp", "taxonomicPageImages-body.jsp"):
            code = code_lines(read("web", page))
            self.assertIn("HttpUtil.shotView(request)", code, page)
            self.assertNotIn("PageScope.shot(request", code, page + ": this forgets the visitor's last choice")

    def test_view_menu_is_links_with_imgView(self):
        text = read("web", "common", "imageViewsDisplay.jsp")
        code = code_lines(text)
        self.assertNotIn("changeThumbView(", code, "a choice of view is a link, not a cookie and a reload")
        self.assertIn('getTargetMinusParam(request, "imgView")', code)
        for shot in ("h", "p", "d", "a"):
            self.assertIn('id="img_view_' + shot + '"', code)
        self.assertNotIn('id="which_thumbs"', code, "layout.jsp rewrites #which_thumbs from the cookie")

    def test_no_image_heading_names_the_caste(self):
        code = code_lines(read("web", "unImagedTaxa.jsp"))
        self.assertIn("PageScope.noImageHeading(", code)


class SpecimenAndMapPages(unittest.TestCase):
    def test_enlarge_map_of_a_specimen_carries_no_place(self):
        code = code_lines(read("web", "maps", "googleMapInclude.jsp"))
        m = re.search(r'if \("specimen"\.equals\(object\)[^{]*\{(.*?)\}', code, re.S)
        self.assertTrue(m, "a branch of its own for object specimen")
        self.assertIn('overviewParam = ""', m.group(1))

    def test_specimen_images_map_link_carries_no_place(self):
        code = code_lines(read("web", "specimenImages-body.jsp"))
        for line in code.splitlines():
            if "bigMap.do?specimen=" in line:
                self.assertNotIn("overview.getParams()", line)

    def test_big_map_page_reads_what_the_action_made_for_this_request(self):
        action = code_lines(read("src", "org", "calacademy", "antweb", "BigMapAction.java"))
        self.assertIn('request.setAttribute("map"', action)
        self.assertIn('request.setAttribute("mapTaxon"', action)
        for page in ("dynamicMap.jsp", "dynamicMap-body.jsp"):
            code = code_lines(read("web", page))
            self.assertIn('request.getAttribute("mapTaxon")', code, page)
        body = code_lines(read("web", "dynamicMap-body.jsp"))
        self.assertIn('request.getAttribute("map")', body)

    def test_big_map_of_a_specimen_or_collection_is_not_a_place_map(self):
        body = code_lines(read("web", "dynamicMap-body.jsp"))
        self.assertIn("boolean namesOwnObject", body)
        self.assertRegex(body, r"if \(!isTaxon && !namesOwnObject && \(adm1Name != null \|\| countryName != null\)\) isGeolocale = true;")

    def test_list_pages_do_not_take_another_tabs_taxon(self):
        code = code_lines(read("web", "common", "siteNav.jsp"))
        self.assertIn('request.getAttribute("taxon")', code)
        self.assertNotIn('Taxon taxon = (Taxon) session.getAttribute("taxon");', code)


class TaxonOfTheRequest(unittest.TestCase):
    """The pages of BrowseAction (description, browse, images, the comparisons) show the taxon the action set on
    this request. They read the copy in the session, which another tab replaces while this page is being drawn:
    the title could name another taxon than the page."""
    PAGES = ("showBrowse.jsp", "imagePage.jsp", "taxonPage.jsp", "homonymPage.jsp", "homonymPage-body.jsp",
             "comparison-body.jsp", "oneView-body.jsp", "mapComparison-body.jsp")

    def test_browse_action_sets_both_on_the_request(self):
        action = code_lines(read("src", "org", "calacademy", "antweb", "BrowseAction.java"))
        self.assertIn('request.setAttribute("taxon", taxon);', action)
        self.assertIn('request.setAttribute("showTaxon", taxon);', action)

    def test_pages_read_the_taxon_of_the_request(self):
        bad = []
        for page in self.PAGES:
            text = read("web", page)
            if re.search(r'<jsp:useBean id="(taxon|showTaxon)" scope="session"', text):
                bad.append(page)
        self.assertEqual(bad, [])


class CompareKeepsThePlace(unittest.TestCase):
    def test_compare_form_sends_the_place_of_the_page(self):
        code = code_lines(read("web", "taxonChildImages.jsp"))
        self.assertIn("PageScope.hiddenFields(overview.getParams()", code)


if __name__ == "__main__":
    unittest.main()
