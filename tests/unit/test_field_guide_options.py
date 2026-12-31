#!/usr/bin/env python3
"""The options at the top of the field guide of a search (2026-12-22, Brian Fisher).

One row of switches under the tool bar: "Names: Valid | All names", "Only taxa with images",
"Caste: Worker | Queen | Male". The choices are parameters of the address (fgNames=valid, fgImaged=1,
fgCaste=queen|male; the defaults write nothing), kept by the switches' own links and not carried to the other views
of the tool bar. The 200-species limit and its sentence apply after the filters. Source checks; the logic is
tested by FieldGuideOptionsTest (JUnit), the page by tests/e2e/test_field_guide_compare.py.
"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read()


OPTIONS = "src/org/calacademy/antweb/search/FieldGuideOptions.java"
BODY = "web/search/fieldGuide-body.jsp"
ACTION = "src/org/calacademy/antweb/search/SearchAction.java"


def test_the_words_and_parameters():
    src = read(OPTIONS)
    for const, value in [("NAMES", "fgNames"), ("IMAGED", "fgImaged"), ("CASTE", "fgCaste"),
                         ("ALL_NAMES_LABEL", "All specimen names"),
                         ("IMAGED_LABEL", "Only taxa with images"), ("CASTE_LABEL", "Caste")]:
        assert re.search(r'String %s = "%s";' % (const, re.escape(value)), src), "%s is not %r" % (const, value)
    assert 'List.of("worker", "queen", "male")' in src, "the castes offered are Worker, Queen, Male in that order"


def test_the_row_of_switches_is_on_the_field_guide_of_a_search_only():
    body = read(BODY)
    assert 'id="fg_options"' in body
    row = body[body.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    for id_ in ("fg_imaged", "fg_caste_"):
        assert id_ in row, "no %s in the row of options" % id_
    for const in ("IMAGED_LABEL", "CASTE_LABEL"):
        assert "FieldGuideOptions." + const in row, "the row does not take %s from FieldGuideOptions" % const
    # the switch Names is the one of every view, on the count line (27 Dec 2026, D-715)
    assert body.index('id="fg_counts"') < body.index('/search/namesSwitch.jsp') < body.index('id="fg_options"')
    # why Valid can be smaller than species + subspecies of the count line: under the switch, with the switch only
    assert body.index('/search/namesSwitch.jsp') < body.index('id="fg_entries"') < body.index('id="fg_options"')
    # only where the guide is of a search run from its address (the taxon and place field guides have no options)
    before = body[:body.index('id="fg_options"')]
    assert before.rindex("if (fgOptions != null") > before.rindex("fgOfSearch"), "the options are not tied to the field guide of a search"
    assert 'request.getAttribute("fieldGuideOptions")' in body
    # under the tool bar, above the notes
    assert body.index('include file="/search/resultTop.jsp"') < body.index('id="fg_options"') < body.index('id="field_guide_note"')


def test_the_switches_look_like_the_other_switches_and_wrap():
    body = read(BODY)
    row = body[body.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    assert row.count('class="fourth_switch"') == 2, "each option is a switch in the look of the place Images tab and View images"
    assert "view-switch-label" in row
    # the row of controls of every result view (resultTop.jsp, 22 Dec 2026): it wraps, each group whole
    assert 'id="fg_options" class="result_controls"' in row
    assert ".result_controls { clear:both; display:flex; flex-wrap:wrap;" in read("web/search/resultTop.jsp"), "the row does not wrap at phone width"
    assert "/common/smallMap.css" in body, "the page does not load the switch's style"
    assert 'aria-current=\\"true\\"' in body or "aria-current=\"true\"" in body
    assert "<style" not in row, "no new visual style for the options"


def test_the_choices_come_from_the_address_and_the_limit_applies_after_the_filters():
    action = read(ACTION)
    guide = action[action.index("private ActionForward doFieldGuide("):]
    guide = guide[:guide.index("\n    }\n") + 7]
    for p in ("CompareImages.NAMES_VIEW", "FieldGuideOptions.NAMES", "FieldGuideOptions.IMAGED", "FieldGuideOptions.CASTE"):
        assert "request.getParameter(%s)" % p in guide, "%s is not read from the address" % p
    assert "getSession" not in guide and "session." not in guide
    assert guide.index(".filter(") < guide.index("subList(0, FIELD_GUIDE_MAX_SPECIES)"), "the 200 limit is applied before the filters"
    assert "FieldGuideOptions.note(" in guide
    # the numbers of the switch Names are of the whole search (27 Dec 2026, D-715); ticked names have no switch
    assert "search.speciesOfSearch(Integer.MAX_VALUE)" in guide and "search.curatedNames()" in guide
    assert 'setAttribute("namesSwitch", namesSwitch)' in guide and guide.count('"1".equals(request.getParameter("ticked"))') == 2


def test_the_filters_cost_one_query_a_page_not_one_a_species():
    src = read("src/org/calacademy/antweb/search/FieldGuideResultsAction.java")
    info = src[src.index("public static void speciesInfo("):]
    info = info[:info.index("\n    }\n")]
    assert "t.genus in (" in info and "taxarank = 'species'" in info
    assert info.count("executeQuery") == 1, "the status and images of the names are read in one query"
    assert "for (String[] row" not in info[info.index("executeQuery"):], "no query per species"
    castes = src[src.index("public static java.util.Map<String, String[]> castesOf("):]
    castes = castes[:castes.index("\n    }\n")]
    assert castes.count("executeQuery") == 1


def test_other_views_drop_the_choices_without_touching_the_tick_key():
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert "FieldGuideOptions.PARAMS.contains(name)" in links, "the tool bar would carry fgNames, fgImaged, fgCaste to other views"
    view = re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
    for name in ("fgNames", "fgImaged", "fgCaste"):
        assert '"%s"' % name not in view, "%s in VIEW_PARAMS needs the species list's tick key changed too" % name


def test_another_caste_is_named():
    body = read(BODY)
    assert 'class="fg_other_caste"' in body
    assert 'request.getAttribute("fieldGuideCasteNotes")' in body
    src = read(OPTIONS)
    assert '"No image of a "' in src and '" is shown."' in src, "the words of Compare images' missing caste note"


def test_docs_say_it():
    doc = read("docs/flows/search.md")
    for word in ("fgNames", "fgImaged", "fgCaste", "FieldGuideOptions"):
        assert word in doc, "docs/flows/search.md does not mention %s" % word


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except Exception as e:   # a missing file is a failure too
            failed += 1
            print("FAIL", t.__name__, "-", repr(e)[:300])
    sys.exit(1 if failed else 0)
