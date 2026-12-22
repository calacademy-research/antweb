"""Enter in the search box (reviewers, 2026-12-21). Enter after typing opened the FIRST suggestion silently: the
partial code "CASENT000596" opened specimen CASENT0005960, "campon" opened the genus Camponotus. Now Enter opens a page
at once only when the visitor highlighted a suggestion (arrow keys or mouse) or typed exactly a suggestion's name or
code (any case, spaces around ignored). Otherwise the form goes to the server (description.do?taxonName=), which opens
an exact match or shows the page that lists what matches (search/smartResults.jsp, BrowseAction), with the typed text.

Runs the real web/search/smartBox.js under Node (tests/unit/smart_box_harness.js, a stand-in for the page).
Run: python3 tests/unit/test_smart_box_enter.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "smart_box_harness.js")

NAMES = {"kind": "name", "items": [
    {"label": "Camponotus", "url": "description.do?taxonName=Camponotus"},
    {"label": "Camponotus aro", "url": "description.do?taxonName=Camponotus+aro"},
    {"label": "Camponotus mus", "url": "description.do?taxonName=Camponotus+mus"}]}
CODES = {"kind": "code", "items": [
    {"label": "CASENT0005960", "url": "specimen.do?code=casent0005960"},
    {"label": "CASENT0005961", "url": "specimen.do?code=casent0005961"}]}
GENUS = "https://www.antweb.org/description.do?taxonName=Camponotus"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def play(*scenarios):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
        json.dump(list(scenarios), f)
        name = f.name
    try:
        out = subprocess.run([node, HARNESS, ROOT, name], capture_output=True, text=True, timeout=60)
    finally:
        os.unlink(name)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_enter_on_part_of_a_name_does_not_open_the_first_suggestion():
    r, = play({"typed": "campon", "groups": [NAMES]})
    assert r["shown"][:1] == ["Camponotus"], r
    assert r["went"] is None, "Enter on 'campon' opened %s" % r["went"]
    assert r["submitted"], "the form did not go to the server"


def test_enter_on_part_of_a_code_does_not_open_the_first_specimen():
    r, = play({"typed": "CASENT000596", "groups": [CODES]})
    assert r["went"] is None, "Enter on a partial code opened %s" % r["went"]
    assert r["submitted"]


def test_enter_on_an_exact_name_opens_it_any_case_spaces_around():
    for typed in ("Camponotus", "  camponotus ", "CAMPONOTUS"):
        r, = play({"typed": typed, "groups": [NAMES]})
        assert r["went"] == GENUS and not r["submitted"], (typed, r)
    r, = play({"typed": "casent0005961", "groups": [CODES]})
    assert r["went"] == "https://www.antweb.org/specimen.do?code=casent0005961", r


def test_enter_on_a_choice_highlighted_with_the_arrow_keys_opens_it():
    r, = play({"typed": "campon", "groups": [NAMES], "keys": ["ArrowDown", "ArrowDown"]})
    assert r["went"] == "https://www.antweb.org/description.do?taxonName=Camponotus+aro", r


def test_enter_on_a_choice_highlighted_with_the_mouse_opens_it():
    r, = play({"typed": "campon", "groups": [NAMES], "hover": 2})
    assert r["went"] == "https://www.antweb.org/description.do?taxonName=Camponotus+mus", r


def test_enter_before_the_suggestions_came_goes_to_the_server():
    # no wait for suggest.do and then its first entry: the server opens an exact match or lists the matches
    r, = play({"typed": "campon", "groups": [NAMES], "enterBeforeSuggestions": True, "suggestDelayMs": 30})
    assert r["went"] is None and r["submitted"], r


def test_a_code_typed_with_a_space_opens_its_specimen():
    """"CASENT 0005966", as printed on labels: the suggestion CASENT0005966 is what was typed, spaces left out."""
    one = {"kind": "code", "items": [{"label": "CASENT0005966", "url": "specimen.do?code=casent0005966"},
                                     {"label": "CASENT00059660", "url": "specimen.do?code=casent00059660"}]}
    r, = play({"typed": "CASENT 0005966", "groups": [one]})
    assert r["went"] == "https://www.antweb.org/specimen.do?code=casent0005966" and not r["submitted"], r
    r, = play({"typed": "CASENT 000596", "groups": [one]})
    assert r["went"] is None and r["submitted"], r
    # only a code is compared without its spaces: "Campo notus" is not Camponotus
    r, = play({"typed": "Campo notus", "groups": [NAMES]})
    assert r["went"] is None, r


def test_the_server_reads_a_code_with_spaces():
    suggest = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert "SmartSuggest.codeText(" in suggest, "suggest.do does not look up the text without its spaces"
    with open(os.path.join(ROOT, "src/org/calacademy/antweb/SpecimenAction.java"), encoding="utf-8", newline="") as f:
        specimen = f.read()
    assert "SmartSuggest.squeeze(" in specimen, "specimen.do does not try the code without its spaces"


def test_the_server_lists_the_matches_with_the_typed_text():
    java = read("src/org/calacademy/antweb/BrowseAction.java")
    assert "SmartSearch.answer(" in java, "a name that is no taxon is not answered with the matches"
    config = read("WEB-INF/struts-config.xml")
    assert re.search(r'<forward\s+name="smartResults"\s+path="/search/smartResults.jsp"/>', config), "no smartResults forward"
    body = read("web/search/smartResults-body.jsp")
    assert "awSearchText" in body and "Html.esc(" in body, "the page does not show the typed text (escaped)"
    assert "/filters.do" in body
    box = read("web/search/smartBox.jsp")
    assert 'action="<%= smartBoxApp %>/description.do"' in box and 'name="taxonName"' in box


def test_the_line_of_more_names_is_the_last_of_its_group_and_opens_the_list():
    """A user, 2026-12-21: subspecies did not show when a genus was typed (six names, shortest first). The names are
    now in the order of the alphabet and, when more match, the last line says how many more and opens the page that
    lists them all. The line is never opened by Enter alone, only when it is highlighted."""
    more = {"label": "1,234 more names: show all", "url": "description.do?taxonName=campon&matches=names", "more": True}
    group = {"kind": "name", "items": NAMES["items"] + [more]}
    r, = play({"typed": "campon", "groups": [group]})
    assert r["shown"][-1] == "1,234 more names: show all", r
    assert r["went"] is None and r["submitted"], r
    r, = play({"typed": "campon", "groups": [group], "keys": ["ArrowUp"]})
    assert r["went"] == "https://www.antweb.org/description.do?taxonName=campon&matches=names", r
    r, = play({"typed": "1,234 more names: show all", "groups": [group]})
    assert r["went"] is None, "the line of more names was taken for what was typed"
    js = read("web/search/smartBox.js")
    assert "smart_box_more" in js, "the line of more names has no class of its own"
    suggest = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert "moreNames" in suggest, "suggest.do does not send the line of more names"
    browse = read("src/org/calacademy/antweb/BrowseAction.java")
    assert '"matches"' in browse, "description.do does not read matches=names"
    body = read("web/search/smartResults-body.jsp")
    assert "moreNames" in body, "the list of matches does not link to all names"


def test_an_old_name_typed_exactly_opens_its_page():
    """A user, 2026-12-21: an old name ("Ochetellus itoi abbotti") answered only that nothing matches. It is suggested
    as "<old>: now <current>" (item.name holds the old name); typed exactly, in any case, Enter opens its page, which
    says what the name is. The marked line itself is not a name."""
    old = {"kind": "name", "items": [
        {"label": "Ochetellus itoi: now Ochetellus glaber", "name": "Ochetellus itoi", "url": "description.do?taxonName=Ochetellus+itoi"},
        {"label": "Ochetellus itoi abbotti: now Ochetellus glaber", "name": "Ochetellus itoi abbotti",
         "url": "description.do?taxonName=Ochetellus+itoi+abbotti"}]}
    r, = play({"typed": "ochetellus itoi abbotti", "groups": [old]})
    assert r["went"] == "https://www.antweb.org/description.do?taxonName=Ochetellus+itoi+abbotti" and not r["submitted"], r
    assert r["shown"][1] == "Ochetellus itoi abbotti: now Ochetellus glaber", r
    r, = play({"typed": "ochetellus itoi abb", "groups": [old]})
    assert r["went"] is None and r["submitted"], r
    suggest = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert "TaxonMgr::getOldNames" in suggest, "suggest.do does not look up old names"
    assert '"name"' in suggest, "suggest.do does not send the old name of a marked line"
    mgr = read("src/org/calacademy/antweb/util/TaxonMgr.java")
    assert "TaxonPages.oldNameEntry(" in mgr, "the old names in memory are not chosen by TaxonPages.oldNameEntry"


def test_a_name_antweb_does_not_have_is_answered_with_a_link_to_antcat():
    smart = read("src/org/calacademy/antweb/search/SmartSearch.java")
    assert "NotFound.name(" in smart, "the not-found page of a typed name has no link to AntCat's search"
    browse = read("src/org/calacademy/antweb/BrowseAction.java")
    # 2026-12-22: one sentence for every path (NotFound.taxon holds AntCat's link; NotFound.name is the search box's way to it)
    assert browse.count("NotFound.taxon(typedTaxon)") >= 3, "description.do?genus=&species= of a name AntWeb does not have still says only Taxon not found"
    assert "not_found_antcat" in read("src/org/calacademy/antweb/util/NotFound.java")
    note = read("web/common/nameNote.jsp")
    assert "TaxonPages.antcatUrl(" in note, "the note of an old name has no link to the name in AntCat"
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "SearchHints.oldNames(" in action, "a search for an old name that finds nothing gives no hint"


def test_a_bioregion_typed_exactly_opens_its_page():
    """Brian Fisher, 2026-12-21: a bioregion name ("Malagasy") did nothing in the box. It is a place suggestion
    labelled "Malagasy (bioregion)" (item.name: Malagasy); typed exactly, Enter opens bioregion.do?name=Malagasy."""
    places = {"kind": "place", "items": [
        {"label": "Malagasy (bioregion)", "name": "Malagasy", "url": "bioregion.do?name=Malagasy"}]}
    r, = play({"typed": "malagasy", "groups": [places]})
    assert r["went"] == "https://www.antweb.org/bioregion.do?name=Malagasy" and not r["submitted"], r
    r, = play({"typed": "malag", "groups": [places]})
    assert r["went"] is None and r["submitted"], r
    suggest = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert "BioregionMgr.getBioregionNames()" in suggest, "suggest.do does not look up bioregions"


if __name__ == "__main__":
    test_enter_on_part_of_a_name_does_not_open_the_first_suggestion()
    test_enter_on_part_of_a_code_does_not_open_the_first_specimen()
    test_enter_on_an_exact_name_opens_it_any_case_spaces_around()
    test_enter_on_a_choice_highlighted_with_the_arrow_keys_opens_it()
    test_enter_on_a_choice_highlighted_with_the_mouse_opens_it()
    test_enter_before_the_suggestions_came_goes_to_the_server()
    test_a_code_typed_with_a_space_opens_its_specimen()
    test_the_server_reads_a_code_with_spaces()
    test_the_server_lists_the_matches_with_the_typed_text()
    test_the_line_of_more_names_is_the_last_of_its_group_and_opens_the_list()
    test_an_old_name_typed_exactly_opens_its_page()
    test_a_name_antweb_does_not_have_is_answered_with_a_link_to_antcat()
    test_a_bioregion_typed_exactly_opens_its_page()
    print("Search box Enter: a highlighted or exact choice opens; otherwise the matches are listed.")
