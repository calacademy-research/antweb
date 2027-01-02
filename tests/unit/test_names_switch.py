"""The switch Names on View images and Compare images (Brian Fisher, 27 Dec 2026, D-715): the choices of every list of
names, with their numbers; the pages with such a switch hand their choice on, the others do not. The numbers:
ImagedSpeciesAgreeDbTest; the running site: tests/e2e/test_names_switch.py.
Run: python3 tests/unit/test_names_switch.py"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_words_are_those_of_the_lists():
    switch = read("web", "search", "namesSwitch.jsp")
    # D-738: the label says what the numbers count; a field guide counts every name of its choice.
    # The Species list, Map and Specimens of a search count their species with or without images: "Names" too.
    assert ('Boolean.TRUE.equals(request.getAttribute("namesSwitchOfFieldGuide")) || Boolean.TRUE.equals(request.getAttribute("namesSwitchPlain"))'
            ' ? "Names" : "Names (taxa with images)"') in switch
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
    assert heading.count("+ ohNames") == 2 and "String ohChoice = StatusSet.getStatusSet(request, overview);" in heading and "namesParam(ohChoice)" in heading
    assert "Inventory.param(overview)" in heading and "from there it stays a search" in heading


def test_it_is_no_criterion_of_the_search_form():
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    form = read("web", "search", "filters-body.jsp")
    assert "CompareImages.NAMES_VIEW" in links and "namesView: 1" in form


def test_edit_search_says_that_the_list_is_left():
    """Review of #572, 1 Jan 2027: Edit search of View images opened from Reunion's list, then Search, gave 58 taxa for
    59 and said nothing. D-SYS-1: a change from an inventory to a specimen search is explicitly identified."""
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    form = read("web", "search", "filters-body.jsp")
    dropped = links[links.index("NOT_FOR_THE_FORM = Set.of("):]
    assert "Inventory.PARAM" not in dropped[:dropped.index(";")], "the form is not told of the list"
    assert "inventory: 1" in form   # the form sends no inventory on: its result is a specimen search
    assert 'Inventory.listName(request.getParameter(org.calacademy.antweb.search.Inventory.PARAM))' in form
    note = form[form.index('<p id="af_list_note"'):]
    note = note[:note.index("</p>")]
    assert "Html.esc(afList)" in note and "specimen search" in note and "list of names of" in note, note
    assert "#af_kept_note, #af_list_note" in form   # Clear form takes it away


def test_a_result_that_leaves_the_list_says_so():
    """Second review of #572: an address with inventory= that shows a specimen search said nothing of it."""
    summary = read("web", "search", "searchSummary.jsp")   # on every result view
    assert "Inventory.leftLine(request.getParameterMap())" in summary
    assert re.search(r'<p id="list_left"[^>]*><%= org\.calacademy\.antweb\.util\.Html\.esc\(ssLeft\) %></p>', summary)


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
