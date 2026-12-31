"""Source checks of the 2026-10-27 fixes of search, collection and locality numbers (docs/numbers.md rows 65, 66, 69;
findings B50 to B53). They need no server or database; the end-to-end tests are in tests/e2e/test_numbers_search.py.

B50  After Compare or Map of a search by species, the header counts the species listed (the preparation's count),
     not the search's species (advancedSearchResultsByTaxon-body.jsp).
B51  The locality page lists one row per collection code (LocalityDb: group by the code, no "select distinct" over
     the habitat, method, coordinates and dates; specimens without a code are no collection).
B52  The collection page's "of M species" leaves out names not identified to genus (PlaceTotals.isIdentifiedToGenus).
B53  Map preparation reads coordinates as decimals (getDouble), not whole degrees (getInt).
B54  The species list of a search by species (AdvancedSearchResults.getSpeciesList; also the list of its Compare, Map
     and field guide) leaves out names not identified to genus; the page says how many specimens that is and links to
     the specimen view of the same search (the filtering itself: test/.../search/SearchSpeciesListTest.java).

Run: python3 tests/unit/test_numbers_search_fixes.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read().replace("\r\n", "\n")


def test_by_taxon_header_after_preparation():
    jsp = read("web/search/advancedSearchResultsByTaxon-body.jsp")
    assert 'request.getAttribute("resultSetModifier")' in jsp, "the by-taxon page ignores the preparation's count (B50)"
    i = jsp.index('request.getAttribute("resultSetModifier")')
    assert jsp.index('<h2 class="display_count"><%= resultSetModifier %>') > i, "the header is written before the prepared count is read"
    print("B50: the by-taxon header uses the count of Compare or Map preparation.")


def test_locality_lists_each_collection_once():
    src = read("src/org/calacademy/antweb/home/LocalityDb.java")
    body = src[src.index("String collectionQuery"):]
    body = body[:body.index("executeQuery(collectionQuery)")]
    assert "select distinct" not in body, "the collection query is a select distinct over several columns (B51)"
    assert "group by sp.collectioncode" in body, body[:600]
    assert "sp.collectioncode is not null" in body and "sp.collectioncode != ''" in body, body[:600]
    for column in ("habitat", "method", "decimal_longitude", "decimal_latitude", "collectedby", "microhabitat",
                   "datecollectedstart", "datecollectedend"):
        assert re.search(r"as " + column + r"\b", body), f"{column}: not an aggregate with its own name (Collection.makeCollectionFromRset reads it)"
    print("B51: one row per collection code on the locality page.")


def test_locality_leaves_red_flagged_specimens_out():
    """D-NUM-6 and D-571 (28 Dec 2026, Galoko_520: 464 on the locality page, 461 in the list of localities)."""
    src = read("src/org/calacademy/antweb/home/LocalityDb.java")
    body = src[src.index("String collectionQuery"):]
    body = body[:body.index("executeQuery(collectionQuery)")]
    assert 'SpecimenDb.notRedFlagged("sp")' in body, "the locality's collections count red-flagged specimens (D-NUM-6)"
    assert "setRedFlagged(" in src and "setSpecimenCount(" in src, "the page cannot say how many red-flagged specimens are left out"
    jsp = read("web/locality-body.jsp")
    assert jsp.count("SpecimenShow.localitySearchHref(") >= 3, "Show All Species, Show All Specimens and 'show them' use the one link"
    assert 'red_flags_not_shown' in jsp and "ResultCounts.redFlaggedNotShown(" in jsp, "no line for the red-flagged specimens left out"
    # found by its name the page covers every locality of that name: its searches go by the name too
    assert "locality.isFoundByName() ? null : locality.getLocalityCode()" in jsp
    print("D-NUM-6: the locality page and its searches leave red-flagged specimens out and say so.")


def test_collection_leaves_red_flagged_specimens_out():
    """The page a row of the locality page opens says the same number (review of 28 Dec 2026); the map keeps them, marked (D-718)."""
    assert "collection.addRedFlagged(" in read("src/org/calacademy/antweb/home/CollectionDb.java")
    action = read("src/org/calacademy/antweb/CollectionAction.java")
    assert action.index("getResults().isEmpty()") < action.index("collection.leaveOutRedFlagged()") < action.index('setAttribute("advancedSearchResults", collection)')
    jsp = read("web/collection-body.jsp")
    assert 'id="red_flags_not_shown"' in jsp and "ResultCounts.redFlaggedNotShown(" in jsp and jsp.count("SpecimenShow.collectionSearchHref(") == 2
    print("D-NUM-6: the collection page leaves red-flagged specimens out and says so.")


def test_collection_species_are_identified_to_genus():
    jsp = read("web/collection-body.jsp")
    loop = jsp[jsp.index("HashSet speciesSet"):jsp.index("speciesCount = speciesSet.size()")]
    assert "isIdentifiedToGenus(resultItem.getGenus())" in loop, loop
    print("B52: the collection's species count leaves out names not identified to genus.")


def test_map_preparation_reads_decimal_coordinates():
    src = read("src/org/calacademy/antweb/search/PrepareMapResultsAction.java")
    body = src[src.index("private boolean hasGeoRefInfo"):]
    assert "getInt(" not in body, "hasGeoRefInfo reads coordinates as whole degrees (B53)"
    assert "getDouble(1)" in body and "getDouble(2)" in body and "wasNull()" in body, body[:1500]
    print("B53: map preparation reads coordinates as decimals.")


def test_search_species_list_leaves_out_names_not_identified_to_genus():
    src = read("src/org/calacademy/antweb/search/AdvancedSearchResults.java")
    body = src[src.index("public ArrayList<ResultItem> getSpeciesList()"):]
    assert "return names(true);" in body[:body.index("}")], "getSpeciesList is not the list of species"
    body = body[body.index("private ArrayList<ResultItem> names(boolean speciesOnly)"):]
    body = body[:body.index("return specList;")]
    assert "speciesOnly ? !countsAsSpecies(thisItem)" in body, "getSpeciesList counts names that are not species (B54; 23 Dec 2026)"
    # the one rule of taxonomic counts (Brian Fisher, 23 Dec 2026): IdentificationLevel, which reads the place pages'
    # rule for a genus (PlaceTotals.isIdentifiedToGenus)
    assert "IdentificationLevel.of(item).countsAsSpecies()" in src, "countsAsSpecies is not the one rule (IdentificationLevel)"
    assert "PlaceTotals.isIdentifiedToGenus(g)" in read("src/org/calacademy/antweb/search/IdentificationLevel.java"), \
        "IdentificationLevel does not read the place pages' rule for a genus"
    # Every consumer takes the same list: the search page, Compare and Map preparations (field guide, Compare and Map
    # choose from the session's taxonList by index).
    for rel in ("src/org/calacademy/antweb/search/SearchAction.java",
                "src/org/calacademy/antweb/search/PrepareCompareResultsAction.java",
                "src/org/calacademy/antweb/search/PrepareMapResultsAction.java"):
        assert "getSpeciesList()" in read(rel), rel
    for rel in ("src/org/calacademy/antweb/search/FieldGuideResultsAction.java",
                "src/org/calacademy/antweb/search/CompareResultsAction.java"):
        assert 'session.getAttribute("taxonList")' in read(rel), rel
    # What is not a species is shown apart under the list (23 Dec 2026; it was one line, "N specimens not identified
    # to genus (not counted as species), listed in the specimen view"): the section Unidentified material, each name
    # with its specimens linked, from the tally of the search's specimens; not on a Compare or Map preparation.
    jsp = read("web/search/advancedSearchResultsByTaxon-body.jsp")
    assert 'id="not_identified_to_genus"' not in jsp, "the line of 2026-10-27 is still there beside the section"
    assert jsp.index('id="taxon_table"') < jsp.index('id="unidentified_material"') < jsp.index('id="names_not_recognized"'), \
        "the sections are not under the list"
    assert "<h2>Unidentified material</h2>" in jsp
    # (24 Dec 2026: a list by genus above the limit reads the tally of the whole search, else the rows held)
    assert re.search(r'request\.getAttribute\("resultSetPrepared"\) == null\s*\? \(ttWhole != null .*? : SearchTally\.of\(ttSpecimens\)\) : null', jsp, re.S), \
        "the sections show on the Compare or Map preparation too"
    section = jsp[jsp.index('id="unidentified_material"'):jsp.index('id="names_not_recognized"')]
    assert "SearchLinks.narrowed(ttQuery, ttCriteria, false)" in section and "SearchLinks.narrowed(ttQuery, ttCriteria, true)" in section, \
        "the specimens and the imaged specimens of a name are not links to those specimens"
    print("B54: the search's species list leaves out names not identified to genus and says how many specimens they have.")


def _e2e_function(name):
    """A helper of tests/e2e/test_numbers_search.py, taken from its source (the module itself needs a server)."""
    import ast
    src = read("tests/e2e/test_numbers_search.py")
    node = next(n for n in ast.parse(src).body if isinstance(n, ast.FunctionDef) and n.name == name)
    scope = {"re": re}
    exec(compile(ast.Module(body=[node], type_ignores=[]), "test_numbers_search.py", "exec"), scope)
    return scope[name]


def test_row_number_of_a_row_added_from_specimens_is_not_its_global_number():
    """2026-12-29 (full run of #558, Galapagos Islands): a row added from specimens collected in the place has a title
    on its place cell and no "numbers" span; the reader skipped that cell and took the Global cell (2,059), so the rows
    added up to 2,801 against a column total of 740. Such a row reads 0: the check number leaves it out."""
    row_number = _e2e_function("_row_number")
    own = ('<div class="list_extras specimens"> <a href=\'x\'><span class=\'numbers\'>775</span> Specimens</a></div>'
           '<div class="list_extras specimens"> <a href=\'x\'><span class=\'numbers\'>3</span> Specimens</a></div>')
    added = ('<div class="list_extras specimens"><a href=\'x\'><span class=\'numbers\'>2059</span> Specimens</a></div>'
             '<div class="list_extras specimens" title="Not on the list: from specimens collected here">'
             '<a href=\'x\'>3 Specimens</a></div>')
    genus = '<div class="list_extras specimens genus-col"> <a href=\'x\'><span class=\'numbers\'>12</span></a></div>'
    assert row_number(own) == 3
    assert row_number(added) == 0, "the Global cell of an added row is read as the place's number"
    assert row_number(genus) == 12
    assert row_number("<div class='other'>No cells</div>") == 0
    jsp = read("web/taxonReportBody.jsp")
    assert 'title="Not on the list: from specimens collected here"><%= addedCount %>' in jsp, \
        "the added row's place cell changed: check _row_number of tests/e2e/test_numbers_search.py against it"


def main():
    test_by_taxon_header_after_preparation()
    test_locality_lists_each_collection_once()
    test_locality_leaves_red_flagged_specimens_out()
    test_collection_leaves_red_flagged_specimens_out()
    test_collection_species_are_identified_to_genus()
    test_map_preparation_reads_decimal_coordinates()
    test_search_species_list_leaves_out_names_not_identified_to_genus()
    test_row_number_of_a_row_added_from_specimens_is_not_its_global_number()   # was left out of this list (#558)


if __name__ == "__main__":
    main()
