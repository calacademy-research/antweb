"""The definitions audit of 23 Dec 2026 (Brian Fisher: "The definitions we settled in October are fixed. New code
follows them; it never makes its own."): rows of the audit fixed in the search batch, read from the sources or
played on the page's own script under Node (tests/unit/compare_images_harness.js).

  1. Species list of a search: a morphospecies is decided by the status of the name, not by its spelling.
  2. The numbers beside the form's suggestions are the results of the search a click starts.
  3. The suggested specimen has one rule (Suggestion.BETTER); Compare images has no copy of it.
  4. Place page, the statistics kept from before the image counts: "Imaged specimens" are specimens with an image
     of the ant; the text said "label images included".
  6. The images page header and the browse page's "(M imaged)" count children with any image of the ant.
  7. The search page has a Family box ("Formicidae (ants)"), not a hidden family.
  5. Compare images: a species with only a ventral, field or other image of the ant shows that image in its column,
     the view named, in place of an empty column; Zoom all to one part leaves it alone.

Run: python3 tests/unit/test_definitions_batch.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "compare_images_harness.js")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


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
    assert out.returncode == 0, out.stderr[-2000:]
    return json.loads(out.stdout)


def test_1_morphospecies_by_status_not_by_spelling():
    java = read("src", "org", "calacademy", "antweb", "search", "TaxonTable.java")
    fn = java[java.index("static boolean isMorpho("):]
    fn = fn[:fn.index("\n    }\n")]
    assert "[0-9_]" not in fn, "the Species list still guesses a morphospecies from a digit or underscore"
    # by the status of the name, through the one rule of taxonomic counts (IdentificationLevel, 23 Dec 2026)
    assert "IdentificationLevel.MORPHOSPECIES" in fn, fn
    rule = read("src", "org", "calacademy", "antweb", "search", "IdentificationLevel.java")
    assert "Status.MORPHOTAXON.equals(status) ? MORPHOSPECIES : NAMED_SPECIES" in rule and "[0-9_]" not in rule, \
        "the one rule does not decide a morphospecies by the status of the name"


def test_3_one_rule_of_the_suggested_specimen():
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert "fullSet ? 0 : 1" not in java and "fullSet(s) ? 0 : 1" not in java, "Compare images has its own copy of the rule"
    assert java.count("Suggestion.BETTER") >= 2, "onePerSpecies and setSuggested do not both read Suggestion.BETTER"
    rule = read("src", "org", "calacademy", "antweb", "search", "Suggestion.java")
    assert rule.count("k.fullSet ? 0 : 1") == 1


def test_4_place_page_imaged_specimens_text():
    page = read("web", "overview-body.jsp")
    rows = re.findall(r'<tr data-stat="imaged"[^\n]*', page)
    assert len(rows) == 2, rows
    for row in rows:
        assert "label images included" not in row, "Imaged specimens are said to include label images: " + row[-200:]
        assert "Specimens with at least one image of the ant." in row, row[-200:]
    # the number of that row is the place's imaged_specimen_count: an image of the ant (labels not counted)
    assert "imaged_specimen_count = specimens with at least one image of the ant (labels not counted)" in \
        read("src", "org", "calacademy", "antweb", "home", "PlaceImageCountDb.java")


def test_6_images_header_and_browse_count_any_image_of_the_ant():
    """images.do "N ... imaged (out of M ...)" and browse.do "(M imaged)" counted children with a head, profile or
    dorsal image; both read Taxon.getImagedChildrenCount, which counts by ImageCounts (not a label)."""
    for page in ("taxonChildImages.jsp", "showBrowse-body.jsp"):
        jsp = read("web", page)
        assert 'getUniqueChildImagesCount("p", "h", "d")' not in jsp, page + " still counts head, profile and dorsal only"
        assert "int totalImaged = taxon.getImagedChildrenCount();" in jsp, page
    java = read("src", "org", "calacademy", "antweb", "Taxon.java")
    fn = java[java.index("public int getImagedChildrenCount()"):]
    assert "isImagedChild(child)" in fn[:fn.index("\n    }\n")]
    fn = java[java.index("public static boolean isImagedChild("):]
    assert "ImageCounts.of(" in fn[:fn.index("\n    }\n")], "the count does not read the one rule (ImageCounts)"


def test_2_suggestion_numbers_follow_the_forms_own_search():
    """Brian Fisher, 23 Dec 2026: "the number beside a suggestion must equal the number of results the search
    returns when it's clicked." FieldValues counts among the specimens the form's search finds, with the search's
    own conditions (AdvancedSearch.getPagedWhere), for the family in the form's Family box. This fails when the
    form's defaults change, so the two cannot drift (with a database: SuggestCountsDbTest)."""
    form = read("web", "search", "filters-body.jsp")
    java = read("src", "org", "calacademy", "antweb", "search", "FieldValues.java")
    # the form sends the classic form's red flag option since 23 Dec 2026 (09:54), and formSearch sends it too
    assert ('name="redFlagOption"' in form) == ("search.setRedFlagOption(FORM_RED_FLAG);" in java), \
        "the form and FieldValues.formSearch do not send the same red flag option"
    assert 'name="redFlagOption"' in form, "the search page does not leave out red-flagged specimens"
    match = re.search(r'FORM_MATCH = "([a-z]+)"', java).group(1)
    for box in ("collectedBy", "habitat", "method", "ownedBy"):
        m = re.search(r'<select name="%sSearchType"[^>]*><option value="(\w+)">' % box, form)
        assert m and m.group(1) == match, box + ": the form's first (default) match is not " + match
    assert "formSearch(null).getPagedWhere()" in java, "the list's query does not read the search's own conditions"
    assert "getAntSpecimenCriteria" not in java and "notRedFlagged" not in java


def test_5_the_page_has_no_list_of_view_names_of_its_own():
    """View images called a field image "view f": its script named ventral only. The names come with the page's
    data (CompareImages.toJson viewNames, from ImageShots); a letter without a name is "other view"."""
    page = read("web", "search", "compareImages-body.jsp")
    assert "OTHER_NAMES = { v: 'ventral' }" not in page and "'view ' + k" not in page
    assert "data.viewNames" in page and "'other view'" in page


def test_7_the_search_page_has_a_family_box():
    """Brian Fisher, 23 Dec 2026: "The new search page (filters.do) sends family=formicidae in a hidden field, so
    it finds ants only and never says so ... Keep ants as the default on the new page, and show it: under More
    filters, a Family field filled in as 'Formicidae (ants)' that people can change or clear"."""
    form = read("web", "search", "filters-body.jsp")
    assert '<input type="hidden" name="family"' not in form, "the family is still a hidden field"
    more = form[form.index('<details class="af_wide" id="af_more">'):form.index("</details>", form.index('id="af_more"'))]
    box = re.search(r'<input type="text" id="af_family" name="family" value="<%= ([\w.]+) %>" data-default="<%= ([\w.]+) %>"', more)
    assert box and box.group(1) == box.group(2) == "org.calacademy.antweb.search.OtherFamilies.ANTS_SHOWN", "no Family box under More filters"
    assert '<label for="af_family">Family</label>' in more
    java = read("src", "org", "calacademy", "antweb", "search", "OtherFamilies.java")
    assert 'ANTS_SHOWN = "Formicidae (ants)"' in java
    # Clear form restores the default; the default does not open More filters; an empty box is sent ("family=")
    assert 'querySelectorAll("input[data-default]")' in form[form.index("function afClear("):form.index("function afClear(") + 1500]
    assert 'fields[i].value !== fields[i].getAttribute("data-default")' in form
    assert '!el.value.trim() && n !== "family"' in form
    # the no-results page writes the sentence, and only when nothing was found
    none = read("web", "search", "searchNoResults.jsp")
    assert "if (snrNone && request.getAttribute(\"resultBusy\") == null)" in none and "OtherFamilies.html(request, application" in none


def test_7_the_family_box_as_the_search_reads_it():
    """searchForm.js familyValue and familyShown (the same rule as search.OtherFamilies.family), and the family sent
    with a suggestion request, so that its numbers are those of the family in the box."""
    node = shutil.which("node")
    assert node, "node is needed"
    js = """
const F = require(process.argv[1]);
const box = v => ({ form: { elements: { family: { value: v } } } });
console.log(JSON.stringify({
  values: ["Formicidae (ants)", " formicidae ", "ANTS", "Apidae", "", null].map(F.familyValue),
  shown: ["formicidae", "Formicidae", "Apidae", ""].map(F.familyShown),
  params: [F.familyParam(box("Formicidae (ants)")), F.familyParam(box("Apidae")), F.familyParam(box("")), F.familyParam({})] }));
"""
    out = subprocess.run([node, "-e", js, os.path.join(ROOT, "web", "search", "searchForm.js")], capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    got = json.loads(out.stdout)
    assert got["values"] == ["formicidae", "formicidae", "formicidae", "Apidae", "", ""], got
    assert got["shown"] == ["Formicidae (ants)", "Formicidae (ants)", "Apidae", ""], got
    assert got["params"] == ["&family=formicidae", "&family=Apidae", "&family=", ""], got


def sp(code, caste, shots):
    return {"code": code, "caste": caste, "type": "", "picked": False, "suggested": False, "country": "Madagascar", "shots": shots}


def data():
    return {"columns": [
        {"name": "Mystrium rogeri", "url": "description.do?x=1", "specimens": [sp("casent0000001", "worker", {"h": [1], "p": [1]})]},
        {"name": "Mystrium onlyventral", "url": "description.do?x=2", "specimens": [],
         "other": {"code": "casent0000073", "shot": "v", "number": 1, "view": "ventral", "caste": "worker", "country": "Madagascar"}},
        {"name": "Mystrium none", "url": "description.do?x=3", "specimens": []}],
        "imgRoot": "https://static.example", "app": "https://www.example", "truncated": False}


def test_5_a_column_with_only_another_view_shows_it_with_the_view_named():
    for hash_ in ("#view=h&caste=all", "#view=all&caste=worker", "#view=p&caste=all&one=1"):
        (start,), = play({"data": data(), "hash": hash_})
        others = start["otherViews"]
        assert len(others) == 1, (hash_, others)
        o = others[0]
        assert o["column"] == 1 and "ventral" in o["text"].lower() and "CASENT0000073" in o["text"], o
        assert o["imgs"] == ["https://static.example/images/casent0000073/casent0000073_v_1_med.jpg"] \
            or re.fullmatch(r"https://static\.example/images/casent0000073/casent0000073_v_1_\w+\.jpg", o["imgs"][0]), o
        assert o["views"] == [None], "the image of another view takes part in Zoom all to one part: %s" % o
        assert start["counts"][1] == "no head, profile or dorsal image", start["counts"]
        assert start["counts"][2] == "no image", start["counts"]


def test_5_zoom_all_to_one_part_leaves_it_alone():
    snaps, = play({"data": data(), "hash": "#view=h&caste=all", "steps": [
        ["click", "#ci_zoom", 0], ["box", ".ci_other_view img", 0, 10, 10, 60, 60], ["click", "#ci_zoom", 0],
        ["box", ".ci_tile img", 0, 10, 10, 60, 60]]})
    assert not any(i["zoomed"] for i in snaps[2]["imgs"]), "a box drawn on the other view zoomed the images"
    assert len(snaps[-1]["otherViews"]) == 1 and snaps[-1]["otherViews"][0]["views"] == [None], snaps[-1]["otherViews"]


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print(len(tests), "tests passed")
