"""Red-flagged specimens on the search page (Brian Fisher, 23 Dec 2026, 09:54): "the new search page leaves out
red-flagged specimens by default, in every view, count, suggestion number, map and download. This is my 30 October
rule: a red-flagged specimen never counts, in any view, on any list. When some are left out, say so in one line with
a link, for example '12 red-flagged specimens not shown: show them.' When shown, each row is marked as red-flagged.
A pasted list of specimen codes always shows every code, with red-flagged ones marked."

Read from the sources (with a database: RedFlagDefaultDbTest, SuggestCountsDbTest; the words: ResultCountsTest,
ResultViewsTest; on the pages: tests/e2e/test_browser.py, the tests named test_red_flagged_...):

  1. the search page sends the classic form's own option (redFlagOption=exclude), and the suggestion numbers are
     counted with the search the page starts;
  2. one rule: every query of the search reads the red flag condition from one place (AdvancedSearch.redFlagCriteria,
     which asks SpecimenDb.getFlagCriteria), where a list of specimen codes shows every code;
  3. the line and its link stand in the one top part of the result views, once;
  4. shown rows are marked with one word (ResultCounts.RED_FLAGGED) on the Specimens rows, View images, Compare
     images, the map's popups and in a column of the download;
  5. the map of a search follows the search's option; Edit search goes back to the page's default.

Run: python3 tests/unit/test_red_flag_default.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
SEARCH = ("src", "org", "calacademy", "antweb", "search")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def test_1_the_search_page_sends_the_classic_forms_option():
    form = read("web", "search", "filters-body.jsp")
    classic = read("web", "search", "advancedSearch-body.jsp")
    values = read(*SEARCH, "FieldValues.java")
    assert 'property="redFlagOption" value="exclude"' in classic, "the classic form's default changed"
    assert re.search(r'public static final String FORM_RED_FLAG = (org\.calacademy\.antweb\.home\.)?SpecimenDb\.FLAG_EXCLUDE;', values)
    assert re.search(r'<input type="hidden" name="redFlagOption" value="<%= org\.calacademy\.antweb\.search\.FieldValues\.FORM_RED_FLAG %>"', form), \
        "the search page does not send the red flag option"
    assert form.count('name="redFlagOption"') == 1
    form_search = values[values.index("public static AdvancedSearch formSearch("):]
    form_search = form_search[:form_search.index("\n    }\n")]
    assert "search.setRedFlagOption(FORM_RED_FLAG);" in form_search, "the suggestion numbers are not counted with the page's search"
    # the header box's "name in place" suggestions open the same kind of search
    assert "&redFlagOption=\" + FieldValues.FORM_RED_FLAG" in read(*SEARCH, "SmartSuggest.java")


def test_2_one_rule_for_every_query_of_the_search():
    java = read(*SEARCH, "AdvancedSearch.java")
    uses = re.findall(r"SpecimenDb\.getFlagCriteria\(([^)]*)\)", java)
    assert uses == ["redFlagOptionUsed("], "the red flag condition is read in more than one place: %s" % uses
    assert java.count("redFlagCriteria()") >= 5, "the queries of the views do not read the one condition"
    used = java[java.index("public static String redFlagOptionUsed(String option"):]
    used = used[:used.index("\n    }\n")]
    assert "isSpecimenCodeList(" in used and "SpecimenDb.FLAG_INCLUDE" in used and "SpecimenDb.FLAG_ONLY" in used
    assert "public int countRedFlaggedNotShown()" in java
    # the count asked once for a request, not for a download
    action = read(*SEARCH, "SearchAction.java")
    assert action.count('request.setAttribute("redFlaggedNotShown"') == 1


def test_3_the_line_stands_once_in_the_one_top_part():
    top = read("web", "search", "resultTop.jsp")
    # twice in the file, once on a page: the Map says that they are marked there and has no link (27 Dec 2026, D-718)
    assert top.count('id="red_flags_not_shown"') == 2 and "ResultCounts.redFlaggedOnMap(" in top and top.count('id="red_flags_show"') == 1
    assert top.index('<%@ include file="/search/compareImagesLink.jsp" %>') < top.index('id="red_flags_not_shown"'), \
        "the line is not under the tools, next to the count line"
    assert "ResultCounts.redFlaggedNotShown(" in top and "ResultCounts.redFlaggedShowLink(" in top and "SearchLinks.withRedFlagged(" in top
    for view in ("advancedSearchResults-body.jsp", "advancedSearchResultsByTaxon-body.jsp", "compareImages-body.jsp",
                 "fieldGuide-body.jsp"):
        assert "red_flags_not_shown" not in read("web", "search", view), view + " writes the line itself"
    counts = read(*SEARCH, "ResultCounts.java")
    assert '" not shown:"' in counts and '"show them"' in counts and '"show it"' in counts
    # the Searched line: nothing by default, "Red-flagged specimens shown" when they are
    assert '"Red-flagged specimens shown"' in read(*SEARCH, "AdvancedSearchAction.java")


def test_4_shown_rows_are_marked_with_one_word():
    counts = read(*SEARCH, "ResultCounts.java")
    assert 'public static final String RED_FLAGGED = "Red-flagged";' in counts
    rows = read("web", "specimenReport.jsp")
    assert "class='red_flagged_mark'" in rows and "ResultCounts.RED_FLAGGED" in rows
    assert ".red_flagged_mark {" in read("web", "search", "resultTop.jsp")
    # the taxon pages' rows keep their star: the word is for the rows of a search
    assert "isAdvancedSearchPage" in rows[rows.index("String redFlagged ="):rows.index("class='red_flagged_mark'")]
    images = read("web", "search", "compareImages-body.jsp")
    assert "ci_red_flag" in images and images.count("redFlagged") >= 3, "View images or Compare images does not mark the specimens"
    assert 'm.put("redFlagged"' in read(*SEARCH, "CompareImages.java")
    # the map's popups: a line of detail for a red-flagged dot
    assert "ResultCounts.RED_FLAGGED" in read("src", "org", "calacademy", "antweb", "Map.java")
    # the download: a column when red-flagged specimens are in the file
    action = read(*SEARCH, "SearchAction.java")
    download = action[action.index("private ActionForward doDownloadSpecimens("):]
    download = download[:download.index("\n    }\n")]
    assert "RED_FLAG_DOWNLOAD_HEADER" in download and "isRedFlagged()" in download
    assert 'RED_FLAG_DOWNLOAD_HEADER = "\\tRedFlagged"' in action


def test_5_the_map_follows_the_search_and_edit_search_returns_to_the_default():
    map_java = read("src", "org", "calacademy", "antweb", "Map.java")
    points = map_java[map_java.index("public void setPoints(ArrayList<String> specimens, int specimenCount"):]
    points = points[:points.index("theQuery += \" and code in \"")]
    assert "SpecimenDb.getFlagCriteria(redFlagOption)" in points, "the map of a search drops the red-flagged specimens the search shows"
    assert 'private String redFlagOption = SpecimenDb.FLAG_EXCLUDE;' in map_java, "the stored maps of places and museums changed"
    action = read(*SEARCH, "SearchAction.java")
    assert "AdvancedSearch.redFlagOptionUsed(searchParameters" in action
    form = read("web", "search", "filters-body.jsp")
    prefill = form[form.index("function afPrefill("):]
    assert 'name === "redFlagOption"' in prefill, "Edit search keeps red-flagged specimens shown without saying so"


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print(len(tests), "tests passed")
