"""Feedback button, "See something amiss? Let us know." and Cite this page on every public data page (Brian Fisher,
2026-12-29): one class decides (PageTools, PageToolsTest), the navigation and the layout draw them.

Run: python3 tests/unit/test_page_tools.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace") as f:
        return re.sub(r"<%--.*?--%>", "", f.read(), flags=re.S)


def test_the_navigation_draws_button_and_cite():
    nav = read("web", "common", "siteNav.jsp")
    assert nav.count('<%@ include file="feedbackTool.jsp" %>') == 2, "in both kinds of page controls"
    assert "PageTools.cite(uri, request.getParameter(\"searchMethod\") != null)" in nav
    assert 'class="page_tool fb-open"' in read("web", "common", "feedbackTool.jsp")


def test_the_layout_draws_the_line_once():
    layout = read("web", "layouts", "layout.jsp")
    assert layout.count("/common/pageAmiss.jsp") == 1
    assert layout.index('attribute="body-content"') < layout.index("/common/pageAmiss.jsp") < layout.index('id="site_footer"')
    below = read("web", "common", "pageAmiss.jsp")
    assert "PageTools.line(" in below and "PageTools.FORM_DRAWN) == null" in below
    assert below.count("/common/feedbackButton.jsp") == 1 and "fb_no_pill" in below
    assert 'class="amiss-report"' in below and "See something amiss? Let us know." in below


def test_the_button_of_the_page_controls_opens_the_form():
    script = read("web", "common", "feedbackButton.jsp")
    assert "closest('.fb-open')" in script


def test_a_page_without_citation_fields_cites_its_address():
    """The overlay is filled from the hidden fields of the page; the pages that get Cite this page now have none."""
    js = read("web", "common", "antweb.jquery.js")
    assert re.search(r"if \(for_web === undefined\) \$\(\"#cite_web\"\)\.text\(", js), "as text: an address is never markup"


def test_the_form_says_that_it_is_drawn():
    """The ids of the form are single, and whether a map or a field guide holds it depends on the request (review of
    0c283b8e: the field guide of a place had no form): the form leaves a mark, the layout adds one only without it."""
    assert "request.setAttribute(org.calacademy.antweb.util.PageTools.FORM_DRAWN, Boolean.TRUE)" in read("web", "common", "feedbackButton.jsp")
    assert "fb-waits" in read("web", "common", "feedbackTool.jsp") and ".fb-waits" in read("web", "common", "pageAmiss.jsp")
    assert "amiss-report" not in read("web", "dynamicMap-body.jsp"), "the layout draws the line under every map"
    assert "button.page_tool[hidden]" in read("web", "common", "antweb.css"), "a hidden button is not shown by its display"


def test_pages_in_the_lists_are_drawn_by_the_layout():
    """util/list.jsp was in a list and is no page of the layout: it would have got nothing."""
    java = read("src", "org", "calacademy", "antweb", "util", "PageTools.java")
    for page in sorted(set(re.findall(r'"(/[^"]+\.jsp)"', java))):
        text = read("web", *page.lstrip("/").split("/"))
        assert re.search(r'<tiles:insert\s+beanName="antweb\.default', text), page


def test_cite_of_a_search_stands_on_the_line_of_the_heading():
    """The row with Cite this page pushed every view of a search 17 px down (View images 402 to 419 px, run
    53247793647, 1 Jan 2027). On a computer it stands at the right end of the heading's line and takes no height."""
    nav = read("web", "common", "siteNav.jsp")
    first = nav[nav.index("boolean citeOnly"):nav.index('<%@ include file="feedbackTool.jsp" %>')]
    assert re.search(r'id="page_tools"<%= citeOnly && request\.getParameter\("searchMethod"\) != null \? " class=\\"beside_heading\\"" : "" %>', first)
    css = read("web", "common", "antweb.css")
    rule = re.search(r"@media \(min-width:761px\) \{\s*#page_tools\.beside_heading \{([^}]*)\}", css)
    assert rule and "position:absolute" in rule[1] and "right:0" in rule[1], "on a phone the tools keep their own row"


def test_no_page_has_two_forms():
    """A page that always includes the form does not belong in PageTools.FORM_BELOW."""
    java = read("src", "org", "calacademy", "antweb", "util", "PageTools.java")
    start = java.index("Set<String> FORM_BELOW")
    below = re.findall(r'"(/[^"]+\.jsp)"', java[start:java.index(";", start)])
    assert len(below) > 25, below
    sys.path.insert(0, os.path.join(ROOT, "tools", "catalog"))
    import page_inventory as pi
    for page in below:
        assert os.path.exists(os.path.join(ROOT, "web") + page), page
        assert "/common/feedbackButton.jsp" not in pi.closure(page), page


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:  # noqa: BLE001
                failed += 1
                print("FAIL", name, type(e).__name__, e)
    sys.exit(1 if failed else 0)
