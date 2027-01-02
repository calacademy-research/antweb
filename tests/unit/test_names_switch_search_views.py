"""The switch Names on the Species list, the Map and the Specimens of a search (Brian Fisher, 29 Dec 2026, the page
inventory: agreed; 1 Jan 2027: "I though we had a cool way to switch all these views from valide, curated to all
specimens? I think it would be useful here"). The choice restricts the search itself, so every number of the page,
each place column, the dots of the map and the downloads are of the names chosen (D-SYS-1: "Every view preserves the
underlying selection"). The numbers and the rows: SearchNamesChoiceDbTest; the running site:
tests/e2e/test_names_switch_search_views.py. Here: the wiring a database test cannot see.
Run: python3 tests/unit/test_names_switch_search_views.py"""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


SEARCH = ("src", "org", "calacademy", "antweb", "search")


def test_the_three_pages_show_the_switch_on_their_count_line():
    for page, row in (("web/search/advancedSearchResultsByTaxon-body.jsp", 'id="tt_count_row"'),
                      ("web/search/advancedSearchResults-body.jsp", 'id="search_count_row"'),
                      ("web/dynamicMap-body.jsp", 'id="map_summary"')):
        text = read(*page.split("/"))
        assert text.count('<%@ include file="/search/namesSwitch.jsp" %>') == 1, page
        after = text[text.index(row):]
        assert after.index("/search/namesSwitch.jsp") < 2500, page + ": the switch stands on the count line"


def test_the_choice_restricts_the_search_itself():
    search = read(*SEARCH, "AdvancedSearch.java")
    # both ways a search reads its specimens take the restriction: the whole result and the paged one
    assert 'String where = buildWhere() + namesRestriction;' in search
    assert search.count("w += namesRestriction;") == 1
    assert "public java.util.Map<String, Integer> restrictToNames(String choice)" in search
    body = search[search.index("restrictToNames(String choice)"):]
    body = body[:body.index("\n    }\n")]
    # the numbers of the switch are of the whole search: counted before the restriction is set
    assert body.index('namesRestriction = "";') < body.index("curatedNames(whereAll)") < body.index("namesRestriction = CompareImages.namesSql(c, curated);")
    assert "CompareImages.namesSql(" in body and "IdentificationLevel.speciesSql(" in body, "the rule of the other views, not a copy"


def test_which_views_take_the_choice():
    action = read(*SEARCH, "SearchAction.java")
    rule = action[action.index("public static boolean namesOfViews("):]
    rule = rule[:rule.index("\n    }\n")]
    assert 'if ("1".equals(ticked)) return false;' in rule, "ticked names are what was asked for"
    assert "Output.MAP_LOCALITY.equals(output) || Output.MAP_SPECIMEN.equals(output)" in rule
    assert "ResultRank.SPECIES.equals(resultRank)" in rule and "Output.DOWNLOAD.equals(output)" in rule
    assert 'request.setAttribute("namesSwitchPlain", Boolean.TRUE);' in action
    # the specimen list, its download and the marks of the map follow the same choice
    paged = action[action.index("private ActionForward doPagedSpecimenSearch("):]
    assert "namesSwitch(request, search.restrictToNames(namesChoice));" in paged[:6000]
    download = action[action.index("private ActionForward doDownloadSpecimens("):action.index("private ActionForward doFieldGuide(")]
    assert "search.restrictToNames(request.getParameter(CompareImages.NAMES_VIEW));" in download
    assert "marksSearch.restrictToNames(request.getParameter(CompareImages.NAMES_VIEW));" in action


def test_a_large_search_is_not_counted_on_every_page():
    """Without a choice the names are counted only when the result is not cut at the limit of rows."""
    rows = read(*SEARCH, "AdvancedSearchAction.java")
    # the site's own limit, not the raised one of an administrator (review of #578)
    assert "searchResults.size() < Math.min(SearchAction.NAMES_COUNT_MAX, SearchAction.getSpecimenSearchLimit())" in rows
    action = read(*SEARCH, "SearchAction.java")
    assert "(namesChoice != null || total < NAMES_COUNT_MAX)" in action
    assert "public static final int NAMES_COUNT_MAX = 50000;" in action


def test_the_links_of_a_view_keep_the_choice():
    links = read(*SEARCH, "SearchLinks.java")
    view = links[links.index("static final Set<String> VIEW_PARAMS"):]
    assert "namesView" not in view[:view.index(";")] and "NAMES_VIEW" not in view[:view.index(";")], "baseQuery keeps namesView"


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
