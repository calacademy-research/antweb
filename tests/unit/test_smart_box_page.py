"""The smart search box on the page (Brian Fisher 2026-12-19, "lots of boxes"): one search box per page (the home page
leaves out the header's), the header box links Browse taxa (Advanced search sits beside it), and the suggestion list is
readable on the home page, where every link is white (#page_data.home a in antweb.css).
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def test_one_search_box_on_the_home_page():
    assert 'request.setAttribute("awPageSearchBox", Boolean.TRUE)' in read("web/index.jsp")
    bar = read("web/common/searchBar.jsp")
    i = bar.index('request.getAttribute("awPageSearchBox") == null')
    assert i < bar.index('<%@ include file="/search/smartBox.jsp" %>'), "the header box is not left out on the home page"


def test_header_box_has_no_second_filters_link():
    jsp = read("web/search/smartBox.jsp")
    m = re.search(r'<% if \("smart_box_home"\.equals\(smartBoxClassValue\)\) \{ %><a class="smart_box_filters" href="[^"]*/filters\.do">All filters</a><% \} %>', jsp)
    assert m, "All filters is shown in the header too (the header has Advanced search)"


def test_suggestions_are_readable_on_the_home_page():
    css = read("web/search/smartBox.css").replace(" ", "")
    m = re.search(r"\.smart_box_list\.smart_box_item,\s*\.smart_box_list\.smart_box_item:visited\{([^}]*)\}", css)
    assert m and "color:#222!important" in m.group(1), "suggestions take the home page's white link colour"


if __name__ == "__main__":
    test_one_search_box_on_the_home_page()
    test_header_box_has_no_second_filters_link()
    test_suggestions_are_readable_on_the_home_page()
    print("Smart box: one per page, header links, readable list.")
