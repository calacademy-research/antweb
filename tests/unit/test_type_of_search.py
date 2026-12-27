#!/usr/bin/env python3
"""The type search (Brian Fisher, 2026-12-21): "every protonym has a type; a type search must let the user give the
protonym and the type status; not every protonym is a current valid name." Both search forms have the field "Type of
(protonym)" (typeOf=), the rows of a type search show Protonym, Type status and Current valid name, and nothing says
"Filed under". The SQL and the words are tested in TypeOfSearchTest (JUnit).

These tests read the sources. Run: python3 tests/unit/test_type_of_search.py
"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
HINT = "The name as first described, or a later combination of it, without subgenus, var. or subsp."


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read().replace("\r\n", "\n")


def test_the_new_search_page_has_the_field_beside_type_status():
    src = read("web/search/filters-body.jsp")
    assert '<label for="af_typeof">Type of (protonym)</label>' in src
    assert re.search(r'<input type="text" id="af_typeof" name="typeOf"', src)
    assert HINT in src
    assert src.index('id="af_type"') < src.index('id="af_typeof"') < src.index('name="types"'), "not between Type status and Type specimens only"


def test_the_classic_form_has_the_field_near_type():
    src = read("web/search/advancedSearch-body.jsp")
    assert 'property="typeOf"' in src and 'styleId="typeOf"' in src and "Type of (protonym):" in src
    assert HINT in src
    assert src.index('property="type"/>') < src.index('property="typeOf"') < src.index('name="types"')


def test_the_example_of_the_hint_is_a_name_the_tests_know():
    assert "Syntype of Cataulacus regularis Forel, 1892" in read("test/org/calacademy/antweb/util/SpecimenShowTest.java")


def test_the_form_carries_the_field_to_the_search():
    assert "public void setTypeOf(String typeOf)" in read("src/org/calacademy/antweb/search/AdvancedSearchForm.java")
    assert "typeOf = asForm.getTypeOf();" in read("src/org/calacademy/antweb/search/SearchParameters.java")
    assert "search.setTypeOf(searchParameters.getTypeOf());" in read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")


def test_rows_of_a_type_search_show_protonym_type_status_and_current_valid_name():
    src = read("web/specimenReport.jsp")
    # decided from the request's own parameters, not the session
    # 2026-12-24: a Type category (typeCategory=A, B or C) makes the search a type search too
    assert ('TypeOf.isTypeSearch(org.calacademy.antweb.TypeStatus.typesOrCategory(request.getParameter("types"), '
            'request.getParameter("typeCategory")), request.getParameter("type"), srTypeOf)') in src
    line = src[src.index('class="sd_type_line"'):]
    line = line[:line.index("</div>")]
    assert line.index("Protonym:") < line.index("Type status:") < line.index("Current valid name:")
    assert "Html.esc(org.calacademy.antweb.search.TypeOf.protonym(thisChild.getTypeStatus(), srTypeOf, thisChild.getTaxonName()))" in line
    # the full type status, escaped; a historical type label in two rows (SpecimenShowTest)
    assert "org.calacademy.antweb.util.SpecimenShow.typeStatusCell(thisChild.getTypeStatus())" in line
    assert "TypeOf.currentValidLink(thisChild.getTaxonName(), thisChild.getStatus())" in line


def test_the_download_of_a_type_search_has_both_columns():
    src = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "Specimen.getDataHeader() + (typeSearch ? TypeOf.DOWNLOAD_HEADER : \"\")" in src
    assert "TypeOf.downloadColumns(" in src
    assert 'DOWNLOAD_HEADER = "\\tProtonym\\tCurrentValidName"' in read("src/org/calacademy/antweb/search/TypeOf.java")


def test_nothing_says_filed_under_or_any_name():
    for rel in ("web/search/filters-body.jsp", "web/search/advancedSearch-body.jsp", "web/specimenReport.jsp",
                "src/org/calacademy/antweb/search/TypeOf.java"):
        src = read(rel)
        assert "Filed under" not in src and "filed under" not in src, rel
        assert "anyName" not in src, rel


def test_a_red_flagged_type_record_has_no_type_mark_in_its_row():
    """The red T of a row is the specimen's own mark (Specimen.getIsType: group A or B and not red-flagged; D-TYP-2),
    never the type status text alone (review of #532)."""
    src = read("web/specimenReport.jsp")
    assert src.count("<% if (thisChild.getIsType()) { %><img") == 2
    assert "TypeStatus.isType(" not in src


def test_the_museum_page_lists_types_by_the_shared_rule():
    """The two type links of a museum page: "Type specimens only", without red-flagged records; not the letters "type"
    in the type status ("not labelled as type")."""
    src = read("web/overview-body.jsp")
    links = [line for line in src.split("\n") if "types at the museum" in line or "type specimen records from the museum" in line]
    assert len(links) == 2
    for line in links:
        assert "&types=on&redFlagOption=exclude&" in line and "&type=type" not in line, line


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except Exception as e:   # a missing file is a failure too
            failed += 1
            print("FAIL", t.__name__, "-", e)
    sys.exit(1 if failed else 0)
