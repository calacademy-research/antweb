"""The switch Names on View images and Compare images (Brian Fisher, 27 Dec 2026, D-715): the choices of every list of
names, with their numbers; the pages with such a switch hand their choice on, the others do not. The numbers:
ImagedSpeciesAgreeDbTest; the running site: tests/e2e/test_names_switch.py.
Run: python3 tests/unit/test_names_switch.py"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_words_are_those_of_the_lists():
    switch = read("web", "search", "namesSwitch.jsp")
    # D-738: the label says what the numbers count; a field guide counts every name of its choice.
    assert 'Boolean.TRUE.equals(request.getAttribute("namesSwitchOfFieldGuide")) ? "Names" : "Names (taxa with images)"' in switch
    assert "StatusSet.choiceLabel(" in switch and "ListView.choiceTitle(" in switch and "getNamesCounts()" in switch
    assert switch.count("Html.escAttr(") >= 3, "the address of the request goes escaped into the links"


def test_the_switch_stays_where_there_is_nothing_to_show_and_on_the_chooser():
    page = read("web", "search", "compareImages-body.jsp")
    assert page.count('<%@ include file="/search/namesSwitch.jsp" %>') == 2
    row = page[page.index('<div class="result_count_row">'):]
    assert "/search/namesSwitch.jsp" in row[:row.index('id="ci_count_end"')], "the switch stands on the count line, whose number it changes"


def test_a_page_with_the_switch_hands_its_choice_on():
    tools = read("web", "common", "pageToolLinks.jsp")
    assert tools.count("+ tqNames") == 3 and 'tqTarget.contains("/images.do") || tqTarget.contains("/browse.do")' in tools
    heading = read("web", "common", "overviewHeading.jsp")
    # since D-747 an Overview hands on the choice its list opens with, and the list itself goes along
    assert heading.count("+ ohNames") == 2 and "namesParam(StatusSet.getStatusSet(request, overview))" in heading
    assert "Inventory.param(overview)" in heading and "from there it stays a search" in heading


def test_it_is_no_criterion_of_the_search_form():
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    form = read("web", "search", "filters-body.jsp")
    assert "CompareImages.NAMES_VIEW" in links and "namesView: 1" in form
    # the list a view was opened from (D-747): a search changed on the form is a search again
    assert "Inventory.PARAM" in links and "inventory: 1" in form


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except AssertionError as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
