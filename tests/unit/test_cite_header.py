"""Species page header and citation (PR #439, Vera de Kok, 2026-12-07), read from the templates and style sheets.

"Cite this page" took no clicks on desktop: the header's search fields are floated and taller than the grey bar's
fixed height:24px, so they hung below it, and #navigation (z-index 55) lies over #page_context (50) and #cite.
The citation copied the address visited, stray parameters and all; it now gives the name's own address
(Taxon.getUrl()). The classification links had a double slash after the host (domainApp + "/" + the facet, which
starts with "/"). The browser half of these is tests/e2e/test_browser_clicks.py (test_cite_this_page_opens...).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


def rule(css, selector):
    m = re.search(r"(?m)^\s*" + re.escape(selector) + r"\s*\{([^}]*)\}", css)
    return m.group(1) if m else None


class CiteHeaderTest(unittest.TestCase):

    def test_the_grey_bar_grows_with_the_search_fields(self):
        body = rule(read("web/common/base.css"), "#navigation")
        self.assertIsNotNone(body, "base.css has a #navigation rule")
        self.assertNotRegex(body, r"(?<!-)height\s*:\s*24px", "a fixed height lets the search fields hang below the bar")
        self.assertRegex(body, r"min-height\s*:\s*24px")

    def test_the_citation_gives_the_names_own_address(self):
        jsp = read("web/taxonPage-body.jsp")
        for field in ("for_print", "for_web"):
            line = next(l for l in jsp.splitlines() if 'id="%s"' % field in l)
            self.assertNotIn("getFullJspTarget(request)", line, field + " copies the address visited")
            self.assertIn("taxon.getUrl()", line, field)

    def test_a_homonym_page_cites_the_homonyms_own_address(self):
        # PR #444 (Vera de Kok): homonymPage-body.jsp copied the address visited, stray parameters included.
        # A homonym's getUrl() keeps the encoded authorDate that tells it apart from the valid name.
        jsp = read("web/homonymPage-body.jsp")
        for field in ("for_print", "for_web"):
            line = next(l for l in jsp.splitlines() if 'id="%s"' % field in l)
            self.assertNotIn("getFullJspTarget(request)", line, field + " copies the address visited")
            self.assertIn("taxon.getUrl()", line, field)
        homonym = read("src/org/calacademy/antweb/Homonym.java")
        make = re.search(r"public String makeUrl\(String targetDo,[^)]*String authorDate\) \{(.*?)\n    \}", homonym, re.S)
        self.assertTrue(make, "Homonym.makeUrl(targetDo, ..., authorDate)")
        self.assertIn('"&authorDate=" + org.calacademy.antweb.util.Html.url(authorDate)', make.group(1),
                      "the author date is added, URL-encoded (spaces, commas, parentheses, &)")

    def test_a_specimen_page_cites_its_persistent_identifier(self):
        # 2026-12-21: the citation was the generic one with the address visited (specimen.do?name=code), while the
        # page shows "Persistent Identifier: https://www.antweb.org/specimen/CODE". The citation names the specimen
        # code and taxon (Specimen.getCitation) and gives the persistent address (Specimen.getPersistentUrl).
        jsp = read("web/specimen-body.jsp")
        printed = next(l for l in jsp.splitlines() if 'id="for_print"' in l)
        web = next(l for l in jsp.splitlines() if 'id="for_web"' in l)
        for field, line in (("for_print", printed), ("for_web", web)):
            self.assertNotIn("getFullJspTarget(request)", line, field + " copies the address visited")
        self.assertIn("Html.escAttr(specimen.getCitation())", printed)
        self.assertIn("Html.escAttr(specimen.getPersistentUrl())", web)
        # the page's Persistent Identifier is the same address
        self.assertIn("String persistentIdentifier = specimen.getPersistentUrl();", jsp)
        java = read("src/org/calacademy/antweb/Specimen.java")
        url = re.search(r"public String getPersistentUrl\(\) \{(.*?)\n    \}", java, re.S)
        self.assertTrue(url, "Specimen.getPersistentUrl()")
        self.assertIn('"/specimen/"', url.group(1))
        self.assertIn("toUpperCase()", url.group(1))

    def test_home_page_faults_of_the_new_header_and_footer(self):
        # Brian on staging, 2026-12-08: a white line right of the logo; the museums column out of line with the two
        # beside it; too much empty black in the footer.
        css = read("web/common/antweb.css")
        logo = css[css.index("#masthead #logo {"):]
        logo = logo[:logo.index("}")]
        self.assertIn("background:none", logo)
        self.assertIn("align-self:center", logo, "the logo is centred vertically in the black bar")
        self.assertIn("padding-right:0", logo)
        row = css[css.rindex("#promo_container {"):]
        self.assertIn("display:flex", row[:row.index("}")])
        self.assertIn("align-items:flex-start", row[:row.index("}")])
        phone = read("web/common/responsive.css")
        self.assertRegex(phone, r"#promo_container \{\s*display: block;")
        # two columns: Ant Course | World Ant Collections with its museums and then the button
        home = read("web/index-body.jsp")
        promos = home[home.index('<div id="promo_container">'):]
        self.assertEqual(promos.count('<div class="promo'), 2)
        self.assertLess(promos.index("World Ant Collections</a></b>"), promos.index("home_museums"))
        self.assertLess(promos.index("home_museums"), promos.index('class="home_button"'))
        layout = read("web/layouts/layout.jsp")
        cols = layout.split('<div class="footer_col">')
        inner = css[css.index("#site_footer .site_footer_inner {"):]
        self.assertIn("font-weight:normal", inner[:inner.index("}")], "the footer does not inherit bold from a page")
        # Footer option A (Brian 12-08): the links researchers use, so the end of a long page offers a next place
        # to go; every link is a page that exists (struts-config or a JSP).
        self.assertEqual(len(cols), 5, "AntWeb, Browse, Data, Connect")
        for i, (name, n) in enumerate((("AntWeb", 5), ("Browse", 5), ("Data", 5)), 1):
            self.assertIn("<h2>%s</h2>" % name, cols[i])
            self.assertEqual(cols[i].count("<li>"), n, name)
        config = read("WEB-INF/struts-config.xml")
        for href in re.findall(r'getDomainApp\(\) %>/([A-Za-z_]+)\.do"', "".join(cols[1:4])):
            self.assertIn('path="/%s"' % href, config, href + ".do is not an action")
        self.assertIn("citing_antweb.jsp", cols[1])

    def test_footer_decisions_of_2026_12_08(self):
        # Brian: the image-use rules stay on the single-image page (the footer links to How to cite); the link to
        # favs.do is "Favorite images", not "Images" (it is not all images).
        # the live single-image page is bigPicture.do (displayOneShot.jsp and displaySpecimenImage.jsp are unused)
        big = read("web/bigPicture-body.jsp")
        self.assertLess(big.index('class="big_picture"'), big.index('<jsp:include page="/common/imageUse.jsp" flush="true"/>'))
        use = read("web/common/imageUse.jsp")
        self.assertIn("attribution to its photographer", use)
        self.assertIn("citing_antweb.jsp", use)
        self.assertIn('/favs.do">Favorite images</a>', read("web/layouts/layout.jsp"))

    def test_header_declares_the_tag_library_of_its_search_forms(self):
        # searchBar.jsp (html:form in the two search boxes) is a static include; the including file declares the tags.
        header = read("web/common/academyHeader.jsp")
        self.assertIn('<%@ include file="/common/searchBar.jsp" %>', header)
        self.assertLess(header.index('taglib uri="/WEB-INF/struts-html.tld" prefix="html"'),
                        header.index('<%@ include file="/common/searchBar.jsp" %>'))

    def test_choosing_a_suggestion_submits_the_header_search(self):
        for rel, field in (("web/search/taxonNameSearchBox.jsp", "taxonName"), ("web/search/placeNameSearchBox.jsp", "placeName")):
            jsp = read(rel)
            self.assertIn("onItemSelect", jsp, rel)
            self.assertIn('document.getElementById("%s").form.submit()' % field, jsp, rel)

    def test_page_tools_cannot_break_the_page(self):
        # Review of #447: the AntCat page tool is built after page_context opens; a wrong object under "taxon" or an
        # exception must not leave the div unclosed or drop Cite this page. The body's link hides only for the same name.
        nav = read("web/common/siteNav.jsp")
        # 2026-12-21: the Cite control is common/citeTool.jsp (also printed alone on collection and locality pages,
        # the first page_tools of the file); the page tools with the AntCat link are the last
        tools = nav[nav.rindex('<div id="page_tools">'):nav.rindex('<%@ include file="citeTool.jsp" %>')]
        self.assertIn('id="cite"', read("web/common/citeTool.jsp"))
        self.assertIn("instanceof Taxon", tools)
        self.assertNotIn('(Taxon) request.getAttribute("taxon")', tools)
        self.assertIn("catch (Exception antcatEx)", tools)
        self.assertIn('id="antcat_tool"', tools)
        body = read("web/common/viewInAntCat.jsp")
        self.assertIn('antcatViewName.equals(request.getAttribute("awAntcatInPageTools"))', body)

    def test_every_homonym_address_keeps_the_author_date(self):
        # The Homonym Report links description.do?taxonName=...&status=homonym&authorDate=...; BrowseAction's
        # taxonNameRedirect sends the visitor to fetchTaxon.getUrl(targetDo). Homonym overrode only getUrl(), so the
        # redirect used Taxon.getUrl(targetDo) and landed on the valid name (2026-12-07, Protamblyopone Dlussky 1981).
        homonym = read("src/org/calacademy/antweb/Homonym.java")
        one = re.search(r"public String getUrl\(String targetDo\) \{(.*?)\}", homonym, re.S)
        self.assertTrue(one, "Homonym overrides getUrl(String targetDo)")
        self.assertIn("getAuthorDate()", one.group(1))
        self.assertIn('makeUrl("description.do",', one.group(1), "a homonym has one page: its description page")
        plain = re.search(r"public String getUrl\(\) \{(.*?)\}", homonym, re.S)
        self.assertIn('getUrl("description.do")', plain.group(1), "getUrl() goes through the same method")

    def test_the_two_go_buttons_do_not_share_an_id(self):
        for rel in ("web/search/taxonNameSearchBox.jsp", "web/search/placeNameSearchBox.jsp"):
            jsp = read(rel)
            self.assertNotIn('id="search_submit"', jsp, rel)
            self.assertIn("aria-label=", jsp, rel + ": the search field has a label for screen readers")

    def test_classification_links_have_one_slash_after_the_host(self):
        jsp = read("web/common/taxonomicHierarchy.jsp")
        facet = re.search(r'String facet = HttpUtil\.getFacet\(request\);', jsp)
        self.assertIsNotNone(facet)
        # getFacet gives "/browse.do", "/description.do", ...: a target joined with domainApp + "/" must not keep it
        for name in ("strutsTarget", "otherViewTarget"):
            decl = re.search(r"String " + name + r"\s*=\s*([^;]+);", jsp).group(1)
            self.assertNotEqual(decl.strip(), "facet", name + " keeps the facet's leading slash: domainApp + \"/\" + it gives //")


if __name__ == "__main__":
    unittest.main()
