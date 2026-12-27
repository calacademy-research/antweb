"""The All filters page (filters.do) after the reviewers' round of 2026-12-21: pasted lists of specimen codes and
taxon names with the classic form's parameters, several codes pasted into the search box, More filters, stored values
suggested under Collector, Method, Habitat and Owned by, a year alone as a date, Enter in a pick list, the place
check, the cleaned Adm1 list and three small things. The plain functions of web/search/searchForm.js run in node; the
page and the Java wiring are read as text.

Run: python3 tests/unit/test_search_form_lists.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
JS = os.path.join(ROOT, "web", "search", "searchForm.js")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read()


def page():
    return read("web/search/filters-body.jsp")


def js(expression):
    """The value of an expression over F = the functions of searchForm.js."""
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    assert os.path.exists(JS), "web/search/searchForm.js is missing"
    script = "const F = require(" + json.dumps(JS) + ");\nprocess.stdout.write(JSON.stringify(" + expression + "));\n"
    out = subprocess.run([node, "-e", script], capture_output=True, text=True, timeout=30)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


# 1. pasted lists

def test_paste_a_list_group_sends_the_classic_parameters():
    jsp = page()
    assert "<legend>Paste a list</legend>" in jsp
    assert '<textarea id="af_codes" name="specimenCode"' in jsp and 'name="specimenCodeSearchType" value="equals"' in jsp
    assert '<textarea id="af_names" name="name"' in jsp and 'name="searchType" value="equals"' in jsp
    classic = read("web/search/advancedSearch-body.jsp")
    for prop in ("specimenCode", "specimenCodeSearchType", "name", "searchType"):
        assert 'property="%s"' % prop in classic, prop
    assert 'data-for="af_codes" data-unit="codes"' in jsp and 'data-for="af_names" data-unit="names"' in jsp
    # the match types go only with their box, so an empty box adds nothing to the address
    assert "specimenCode: 1" in jsp and 'n === "searchType"' in jsp


def test_list_counts_as_the_search_reads_them():
    assert js('F.listCount("casent0005966, casent0101240\\ncasent0101670\\tcasent0104561 casent0103190", "codes")') == 5
    assert js('F.listCount("  ", "codes")') == 0
    assert js('F.listCount("Mystrium rogeri\\nMystrium mysticum, Mystrium camillae", "names")') == 3
    assert js('F.listCount("Mystrium rogeri Forel, 1899\\nMystrium mysticum Roger, 1862", "names")') == 2
    assert js('F.listCount("Mystrium\\trogeri", "names")') == 1   # genus and species in two cells are one name


def test_examples_for_the_lists():
    jsp = page()
    codes = re.search(r"data-fill='(\{[^']*\})'>Images of five specimens by code<", jsp)
    names = re.search(r"data-fill='(\{[^']*\})'>Compare four Mystrium species<", jsp)
    assert codes and names, "the two list examples are missing"
    c, n = json.loads(codes.group(1)), json.loads(names.group(1))
    assert c["output"] == "viewImages" and len(c["specimenCode"].split("\n")) == 5
    assert n["output"] == "compareImages" and len(n["name"].split("\n")) == 4
    assert all(line.startswith("Mystrium ") for line in n["name"].split("\n"))


# 2. several codes in the search box

def test_several_codes_in_the_search_box_are_a_code_list():
    assert js('F.codeList("casent0005966, casent0101240")') == ["casent0005966", "casent0101240"]
    assert js('F.codeList("CASENT0005966\\ncasent0101240  ANTWEB1008123;jtl202")') == ["CASENT0005966", "casent0101240", "ANTWEB1008123", "jtl202"]
    for one in ("casent0005966", "Mystrium Madagascar", "Mystrium casent0005966", "Camponotus mg001", "2007 2008", ""):
        assert js("F.codeList(%s)" % json.dumps(one)) is None, one
    url = js('F.codeListUrl("casent0005966, casent0101240", "/app")')
    assert url.startswith("/app/advancedSearch.do?searchMethod=advancedSearch&advanced=true"), url
    assert "specimenCodeSearchType=equals&specimenCode=casent0005966%0Acasent0101240" in url and url.endswith("output=viewImages"), url
    assert js('F.codeListUrl("Mystrium", "")') is None


def test_both_search_boxes_call_the_code_list_check():
    box = read("web/search/smartBox.js")
    assert "AntwebSearchForm.codeListUrl(q, app)" in box
    bar = read("web/common/searchBar.jsp")
    assert bar.index('"/search/searchForm.js"') < bar.index('"/search/smartBox.js"'), "searchForm.js must load before smartBox.js"
    assert bar.index('"/search/searchForm.js"') < bar.index('request.getAttribute("awPageSearchBox") == null'), \
        "the helpers must load on pages with their own box too (home page, All filters page)"


# 3. more filters

def test_more_filters_group_with_the_classic_names():
    jsp = page()
    assert '<details class="af_wide" id="af_more">' in jsp and "<summary>More filters</summary>" in jsp
    more = jsp[jsp.index('id="af_more"'):jsp.index("</details>")]
    classic = read("web/search/advancedSearch-body.jsp")
    for field in ("localityName", "adm2", "microhabitat", "lifeStage", "medium", "locatedAt", "specimenNotes",
                  "dnaExtractionNotes", "created"):
        assert 'name="%s"' % field in more, field
        assert 'name="%sSearchType"' % field in more, field + "SearchType"
        assert 'property="%s"' % field in classic and 'property="%sSearchType"' % field in classic, field
        assert re.search(r"\b%s: 1" % field, jsp), "%s's match type would be sent without a value" % field
    # the classic form offers only "contains" for these three
    for field in ("lifeStage", "specimenNotes", "dnaExtractionNotes"):
        assert '<input type="hidden" name="%sSearchType" value="contains">' % field in more, field
    for value in ("equals", "greaterThanOrEqual", "lessThanOrEqual"):
        assert value in more[more.index('name="createdSearchType"'):more.index('name="created"')], value
    assert "more.open = true" in jsp, "the group does not open when one of its fields is filled"
    # statuses and the Red Flag choice stay on the classic form; this page sends the classic form's default in a
    # hidden field (red-flagged specimens left out, 23 Dec 2026; tests/unit/test_red_flag_default.py)
    assert 'name="statusSet"' not in jsp
    assert jsp.count('name="redFlagOption"') == 1 and '<input type="hidden" name="redFlagOption"' in jsp


def test_genus_list_output():
    jsp = page()
    assert jsp.index('name="output" value="speciesList"') < jsp.index('name="output" value="genusList"') < jsp.index('name="output" value="viewImages"')
    assert 'genusList: "genus"' in jsp and 'speciesList: "species"' in jsp
    assert '<html:option value="genus">' in read("web/search/advancedSearch-body.jsp")


def test_every_form_field_has_a_setter():
    # setlifeStage (small l) hid the property from tests/unit/test_filters_page.py
    form = read("src/org/calacademy/antweb/search/AdvancedSearchForm.java")
    assert "public void setLifeStage(" in form and "setlifeStage" not in form


# 4. stored values

def test_stored_values_are_suggested_from_memory():
    jsp = page()
    for field_id, kind in (("af_coll", "collectedBy"), ("af_meth", "method"), ("af_hab", "habitat"), ("af_owner", "ownedBy")):
        assert 'F.attachValueSuggest(document.getElementById("%s"), "%s", app)' % (field_id, kind) in jsp, kind
    action = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert "FieldValues.isField(type)" in action and "FieldValues.find(type, q, " in action
    values = read("src/org/calacademy/antweb/search/FieldValues.java")
    find = values[values.index("public static List<Value> find(String field"):]
    assert "onnection" not in find and "select " not in find, "find() must only search the lists in memory"
    assert values.count("from specimen") == 1 and "group by" in values and "limit \" + ALL_MAX" in values
    assert re.search(r"KEEP = 5000\b", values) and re.search(r"SHOW = 12\b", values)
    # built at startup and after the daily update: postInitialize runs after every reload of the caches
    mgr = read("src/org/calacademy/antweb/util/AntwebMgr.java")
    post = mgr[mgr.index("public static void postInitialize(Connection connection)"):]
    post = post[:post.index("s_isPostInitialized = true")]
    assert "FieldValues.populate(connection)" in post
    assert "callPostInitialize();" in mgr[mgr.index("public static void populateMgrs("):mgr.index("public static String reload(")]


def test_a_chosen_value_replaces_the_entry_being_typed():
    assert js('F.withChosen("fis", "Brian L. Fisher")') == "Brian L. Fisher"
    assert js('F.withChosen("Malaise, sift", "sifted litter (leaf mold, rotten wood)")') == 'Malaise, "sifted litter (leaf mold, rotten wood)"'
    assert js('F.lastEntry("Malaise, sift")') == {"before": "Malaise, ", "entry": "sift"}


# 5. a year alone

def test_a_year_alone_becomes_a_date_or_a_message():
    assert js('F.expandYear("greaterThanOrEqual", "2007")') == {"value": "2007-01-01"}
    assert js('F.expandYear("lessThanOrEqual", " 2007 ")') == {"value": "2007-12-31"}
    on = js('F.expandYear("equals", "2007")')
    assert on["error"] == "Give a full date, yyyy-mm-dd, or use on or after / on or before with a year", on
    assert js('F.expandYear("equals", "2007-03-15")') == {"value": "2007-03-15"}
    assert js('F.expandYear("greaterThanOrEqual", "")') == {"value": ""}
    jsp = page()
    assert jsp.count("(yyyy-mm-dd, or a year)") == 2 and 'id="af_date_msg"' in jsp and 'id="af_created_msg"' in jsp
    assert "if (!checkDates()) { e.preventDefault(); return; }" in jsp
    # Date collected: the search reads a year alone as the whole year (SearchHints.yearCondition, merged 2026-12-21
    # with the result views), so "on 2007" is sent as typed and is not stopped by the form; Date uploaded is compared
    # as one date, so there the message stays.
    assert js('F.expandYear("equals", "2007", true)') == {"value": "2007"}
    assert js('F.expandYear("greaterThanOrEqual", "2007", true)') == {"value": "2007-01-01"}
    assert '[["dateCollected", "af_date_msg", true], ["created", "af_created_msg", false]]' in jsp
    assert "expandYear(type.value, field.value, d[2])" in jsp
    search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    assert search.count('getDateSearchString("sp.datecollectedstart", dateCollectedSearchType, dateCollected)') == 1
    assert 'getSearchString("sp.created", createdSearchType, created)' in search, "Date uploaded now reads a year: let the form send it"
    generic = read("src/org/calacademy/antweb/search/GenericSearch.java")
    date = generic[generic.index("String getDateSearchString("):]
    assert "SearchHints.yearCondition(property, searchType, value)" in date[:1200], "the search no longer reads a year alone"


def test_edit_search_fills_the_pasted_lists_and_more_filters():
    """Edit search (afPrefill) finds a field by its parameter name; a parameter with no field becomes a hidden input
    named in the "This search also has" note. Every field of Paste a list and More filters, and its match type, is a
    named element of the form, so none of them is treated as a criterion without a field."""
    jsp = page()
    form = jsp[jsp.index('<form id="af_form"'):jsp.index("</form>")]
    fill = jsp[jsp.index("function afPrefill("):jsp.index("// Adm1 lists only the chosen country's")]
    assert "form.querySelector(\"[name='\" + name.replace(/'/g, \"\") + \"']\")" in fill
    for name in ("specimenCode", "specimenCodeSearchType", "name", "searchType", "localityName", "localityNameSearchType",
                 "adm2", "adm2SearchType", "microhabitat", "microhabitatSearchType", "lifeStage", "lifeStageSearchType",
                 "medium", "mediumSearchType", "locatedAt", "locatedAtSearchType", "specimenNotes",
                 "specimenNotesSearchType", "dnaExtractionNotes", "dnaExtractionNotesSearchType", "created",
                 "createdSearchType"):
        assert re.search(r'<(?:input|select|textarea)\b[^>]*\bname="%s"' % name, form), name + " has no field: Edit search would keep it as a hidden extra"
    # the match type of the Taxon names box is "searchType": it goes with "name"
    assert 'return name === "searchType" ? "name" : name.replace(/SearchType$/, "")' in fill
    # More filters opens when one of its fields was filled in from the address: the prefill runs while the page is
    # read, the opening when it is ready
    assert jsp.index("afPrefill(document.getElementById(\"af_form\"), location.search") < jsp.index('document.addEventListener("DOMContentLoaded"')
    ready = jsp[jsp.index('document.addEventListener("DOMContentLoaded"'):]
    assert "function openMore()" in ready and "refresh();" in ready


# 6. Enter in a pick list

def test_enter_in_a_pick_list_does_not_send_the_form():
    jsp = page()
    assert re.search(r'form\.addEventListener\("keydown", function \(e\) \{\s*if \(e\.key === "Enter" && e\.target && e\.target\.tagName === "SELECT"\) e\.preventDefault\(\);', jsp)


# 7. places

def test_places_are_checked_before_the_search():
    jsp = page()
    assert 'id="af_places_msg"' in jsp and "suggest.do?type=place&q=" in jsp
    assert "splitPlaces().then(checkPlaces).then(function (problems) {" in jsp
    assert '"No place called " + r.entry + "."' in jsp and '" Did you mean "' in jsp
    assert 'id="af_places_anyway"' in jsp or '"af_places_anyway"' in jsp
    action = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert '"place".equals(type)' in action and "PlaceCheck.checkAll(q, places)" in action


# 8. adm1 list

def test_adm1_list_is_cleaned_and_sorted():
    jsp = page()
    assert "new org.calacademy.antweb.search.Adm1Options()" in jsp
    assert "adm1Options.add(a1.getParent(), a1.getName(), a1.getSpecimenCount())" in jsp
    assert 'group.label = "No specimens yet"' in jsp
    assert "new java.util.TreeSet<>()).add(a1.getName())" not in jsp, "the names still go into the list as stored"


# 9. small things

def test_small_things():
    jsp = page()
    placeholder = re.search(r'id="af_species" name="species" placeholder="([^"]*)"', jsp).group(1)
    assert len(placeholder) <= 20, "the Species placeholder is cut off: " + placeholder
    assert re.search(r"#af_caste\{[^}]*max-width:320px", jsp), "the Caste list is narrower than its neighbours"
    intro = jsp[jsp.index('<p class="af_intro">'):jsp.index("</p>", jsp.index('<p class="af_intro">'))]
    assert "af_quiet" not in intro, "the classic form link is still small"
    assert "(statuses, list boxes for collection codes and more fields)" in intro


def test_braces_and_tags_balance():
    jsp = page()
    assert jsp.count("<%") == jsp.count("%>")
    for tag in ("div", "fieldset", "details", "script", "select", "textarea", "span", "label", "form", "button"):
        assert len(re.findall(r"<%s\b" % tag, jsp)) == jsp.count("</%s>" % tag), tag
    for script in re.findall(r"<script>(.*?)</script>", jsp, re.S):
        code = re.sub(r"<%=.*?%>", "0", re.sub(r"(?s)<%[^=].*?%>", "", script))
        node = shutil.which("node")
        out = subprocess.run([node, "--check", "-"], input=code, capture_output=True, text=True, timeout=30)
        assert out.returncode == 0, out.stderr


if __name__ == "__main__":
    test_paste_a_list_group_sends_the_classic_parameters()
    test_list_counts_as_the_search_reads_them()
    test_examples_for_the_lists()
    test_several_codes_in_the_search_box_are_a_code_list()
    test_both_search_boxes_call_the_code_list_check()
    test_more_filters_group_with_the_classic_names()
    test_genus_list_output()
    test_every_form_field_has_a_setter()
    test_stored_values_are_suggested_from_memory()
    test_a_chosen_value_replaces_the_entry_being_typed()
    test_a_year_alone_becomes_a_date_or_a_message()
    test_edit_search_fills_the_pasted_lists_and_more_filters()
    test_enter_in_a_pick_list_does_not_send_the_form()
    test_places_are_checked_before_the_search()
    test_adm1_list_is_cleaned_and_sorted()
    test_small_things()
    test_braces_and_tags_balance()
    print("All filters page: pasted lists, code lists in the box, more filters, stored values, dates, places, adm1 list OK.")
