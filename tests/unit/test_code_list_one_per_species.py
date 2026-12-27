#!/usr/bin/env python3
"""A pasted list of specimen codes gets the switch "Show: One per species | All specimens" (Brian Fisher, 23 Dec 2026).

He pasted six codes of five species into View images and asked: "how can you switch from viewing all specimens to
just viewing species ... I don't see the option". The rule had been: a pasted list of codes shows all its specimens,
no switch. Now the switch is offered whenever One per species would show fewer rows than All specimens (the list's
imaged specimens are of fewer species); the page still opens with all specimens in the pasted order. One per species
shows, for each species, the specimen of the list that stands for it (the page's data names it for each row: stand),
at the place where the species first appears in the list; codes without images or without a match keep their rows.
The choice is the address parameter one (1, or 0), as everywhere.

Runs the page's own script under Node (tests/unit/compare_images_harness.js).
Run: python3 tests/unit/test_code_list_one_per_species.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "compare_images_harness.js")
ONE_LINE = "5 species with images, one specimen each"


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def row(code, name, stand=None, picked=False, suggested=False):
    return {"code": code, "name": name, "taxonName": "x" + name.lower(), "url": "description.do?x=1", "caste": "worker",
            "country": "Madagascar", "shots": {"h": [1], "p": [1]}, "credits": {}, "stand": stand or code,
            "picked": picked, "suggested": suggested}


# Six codes of five species, as pasted; the second Mystrium rogeri (the fifth code) stands for its species.
SIX = [row("casent0000011", "Mystrium rogeri", "casent0000015"), row("casent0000012", "Camponotus hova"),
       row("casent0000013", "Pheidole ala", suggested=True), row("casent0000014", "Tetramorium bicarinatum"),
       row("casent0000015", "Mystrium rogeri", picked=True), row("casent0000016", "Strumigenys exiguaevitae")]


def data(rows, one=False, offered=True, extra_entries=()):
    entries = [{"code": r["code"], "status": "imaged"} for r in rows]
    for at, code, status in extra_entries:
        entries.insert(at, {"code": code, "status": status})
    n = len(entries)
    d = {"bySpecimen": True, "fromList": True, "rows": rows, "columns": [], "imgRoot": "https://static.example", "app": "https://www.example",
         "page": 1, "pages": 1, "total": n, "listed": n, "entries": entries,
         "report": {"pasted": n, "repeated": 0, "unmatched": sum(1 for e in entries if e["status"] == "noMatch"),
                    "noImages": sum(1 for e in entries if e["status"] == "noImages"), "labelOnly": 0,
                    "imaged": len(rows), "species": len({r["name"] for r in rows})}}
    if offered:
        d["oneOffered"] = True
        d["oneLine"] = ONE_LINE
    if one:
        d["onePerSpecies"] = True
    return d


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


def codes(snap):
    """The code of each row under the head row, in order."""
    out = []
    for n in snap["names"]:
        at = n.upper().rfind("CASENT")
        out.append(n[at:at + 13].lower() if at >= 0 else n)
    return out


SEARCH = "?searchMethod=advancedSearch&specimenCode=x&output=viewImages"


def test_the_switch_is_offered_and_the_page_opens_with_all_specimens():
    (start,), = play({"data": data(SIX), "search": SEARCH})
    assert start["showShown"], "a list of six codes of five species has no Show switch"
    assert start["showPressed"] == "all", start["showPressed"]
    assert codes(start) == [r["code"] for r in SIX], codes(start)
    assert start["countLine"] == "6 codes pasted. 6 specimens with images \u00b7 5 species. In the order of your list.", start["countLine"]
    assert all("list" in t for t in start["showTitles"]), start["showTitles"]


def test_the_line_counts_species_only_and_says_indet_specimens_apart():
    """Brian Fisher, 23 Dec 2026, the audit rows: "Pasted code list: "(5 species)" counts species only. The "(indet)"
    specimens stay in the list and get their own part of the line." The server counts (report.species) and words the
    part (report.others, ResultCounts); the page writes them."""
    rows = SIX[:4] + [row("casent0000016", "Strumigenys exiguaevitae"), row("casent0000017", "Lioponera (indet)")]
    d = data(rows, offered=False)
    d["report"]["species"] = 5
    d["report"]["others"] = ["1 specimen identified only to genus"]
    (start,), = play({"data": d, "search": SEARCH})
    assert codes(start)[-1] == "casent0000017", "the (indet) specimen is not in the list: %s" % codes(start)
    assert start["countLine"] == ("6 codes pasted. 6 specimens with images \u00b7 5 species \u00b7 1 specimen identified only to genus."
                                  " In the order of your list."), start["countLine"]
    body = read("web", "search", "compareImages-body.jsp")
    assert "' specimens with images (' + f(nsp) + ' species)" not in body, "a line still counts every name of the rows as a species"


def test_no_switch_when_every_specimen_is_of_another_species():
    five = [r for r in SIX if r["code"] != "casent0000011"]
    for d in (data(five, offered=False), data(five, offered=False, one=True)):
        (start,), = play({"data": d, "search": SEARCH})
        assert not start["showShown"], "nothing to switch between: every species has one specimen"
        assert codes(start) == [r["code"] for r in five]


def test_one_per_species_keeps_the_order_of_first_appearance():
    (start,), = play({"data": data(SIX, one=True), "search": SEARCH + "&one=1"})
    assert start["showShown"] and start["showPressed"] == "one", start["showPressed"]
    # Mystrium rogeri first appears as the first code: its standing specimen (the fifth code) takes that place
    assert codes(start) == ["casent0000015", "casent0000012", "casent0000013", "casent0000014", "casent0000016"], codes(start)
    assert start["countLine"] == "6 codes pasted. " + ONE_LINE + ". In the order of your list.", start["countLine"]
    assert start["marks"] == ["picked", "suggested"], start["marks"]
    assert "of your list" in start["help"] and start["help"].startswith("One row a species"), start["help"]


def test_codes_without_images_or_match_are_reported_in_both_states():
    extra = [(1, "NO-MATCH-EXAMPLE", "noMatch"), (3, "casent0000099", "noImages")]
    (all_,), (one,) = play({"data": data(SIX, extra_entries=extra), "search": SEARCH},
                           {"data": data(SIX, one=True, extra_entries=extra), "search": SEARCH + "&one=1"})
    assert len(all_["names"]) == 8 and "NO-MATCH-EXAMPLE" in all_["names"][1], all_["names"]
    assert len(one["names"]) == 7, one["names"]
    assert "NO-MATCH-EXAMPLE" in one["names"][1] and "CASENT0000099" in one["names"][3], one["names"]
    assert one["countLine"] == ("8 codes pasted. " + ONE_LINE + " \u00b7 1 with no match in this search \u00b7 1 found without images."
                                " In the order of your list."), one["countLine"]


def test_a_choice_is_the_address_parameter_one():
    steps = [["click", "#ci_show_one"]]
    start, after = play({"data": data(SIX), "search": SEARCH + "&page=1", "hash": "#x=ms", "steps": steps})[0]
    assert after["wentTo"] == "/advancedSearch.do" + SEARCH + "&page=1&one=1#x=ms", after["wentTo"]
    start, after = play({"data": data(SIX, one=True), "search": SEARCH + "&one=1", "steps": [["click", "#ci_show_all"]]})[0]
    assert after["wentTo"].startswith("/advancedSearch.do" + SEARCH + "&one=0"), after["wentTo"]
    start, after = play({"data": data(SIX), "search": SEARCH, "steps": [["click", "#ci_show_all"]]})[0]
    assert after["wentTo"] == "", "the pressed choice went somewhere"


def test_zoom_is_offered_in_both_states():
    (all_,), (one,) = play({"data": data(SIX), "search": SEARCH}, {"data": data(SIX, one=True), "search": SEARCH + "&one=1"})
    assert all_["zoomShown"] and one["zoomShown"]
    steps = [["click", "#ci_zoom"], ["box", "#compare_images .ci_srow img[data-view=p]", 1, 50, 30, 150, 90]]
    zoomed = play({"data": data(SIX, one=True), "search": SEARCH + "&one=1", "steps": steps})[0][-1]
    profiles = [i for i in zoomed["imgs"] if i["view"] == "p"]
    assert len(profiles) == 5 and all(i["zoomed"] for i in profiles), profiles


def test_the_controls_of_a_code_list_with_the_switch_fit_one_row():
    """Review of #514: the controls row of the pages of rows was tightened twice to stay on one row of the page's
    column (976 px). A code list with the new Show switch has Show, Zoom all to one part and Image size, no From and
    no order note (its order is said in the count line). By the estimate of commit 66f7eb43 (the site's 13 px font,
    about 7.5 px a character at most, buttons 7 px padding and 1 px border each side, 4 px between the parts of a
    group, 10 px between groups, the slider 90 px) that is far inside 976 px."""
    (start,), = play({"data": data(SIX), "search": SEARCH})
    assert start["sorted"] == "", "a code list got an order note at the end of its controls: %r" % start["sorted"]
    assert start["showShown"] and start["zoomShown"]
    page = read("web", "search", "compareImages-body.jsp")
    assert "#ci_controls.ci_one_row { gap:4px 10px; }" in page and "#ci_controls.ci_one_row button { padding:5px 7px; }" in page
    assert "#ci_controls.ci_one_row #ci_size { width:80px; }" in page
    char, button, inner, outer = 7.5, 16, 4, 10
    groups = [("Show", ["One per species", "All specimens"], 0), ("", ["Zoom all to one part"], 0), ("Image size", [], 90)]
    width = outer * (len(groups) - 1)
    for label, buttons, fixed in groups:
        parts = ([len(label) * char + 4] if label else []) + [len(b) * char + button for b in buttons] + ([fixed] if fixed else [])
        width += sum(parts) + inner * (len(parts) - 1)
    assert width < 976 - 120, "the controls of a code list need about %d px of 976" % width


def test_no_browser_test_file_gives_one_name_two_values():
    """The full run of 23 Dec 2026: tests/e2e/test_browser.py set CODE_LIST twice, the second time (for the six codes
    of the Show switch) to an address without codes. The tests of the curator's 14 codes, written above it, read the
    name when they ran: Compare images of every ant opened the chooser and no row ever came (three timeouts), and the
    View images variants passed on a search of every ant, not on a code list. A name of a test file has one value."""
    import ast
    import glob
    twice = []
    for path in sorted(glob.glob(os.path.join(ROOT, "tests", "e2e", "*.py"))):
        seen = {}
        for node in ast.parse(read(path)).body:
            names = [t.id for t in node.targets if isinstance(t, ast.Name)] if isinstance(node, ast.Assign) \
                else [node.name] if isinstance(node, (ast.FunctionDef, ast.ClassDef)) else []
            for name in names:
                if name in seen:
                    twice.append("%s: %s at lines %d and %d" % (os.path.basename(path), name, seen[name], node.lineno))
                seen[name] = node.lineno
    assert not twice, "set twice in one test file, so tests above read the later value: " + "; ".join(twice)


def test_the_http_test_of_a_code_list_reads_the_switch_from_the_rows():
    """A pasted list opens with all its specimens; the switch is offered exactly when a row's stand is another
    specimen (the full run of 23 Dec 2026: the test still said a list never has oneOffered)."""
    src = read("tests", "e2e", "test_compare_images.py")
    body = src[src.index("def test_view_images_of_one_species_and_of_pasted_codes_open_with_all_specimens"):]
    body = body[:body.index("\ndef ", 10)]
    assert '"oneOffered" not in pasted' not in body, "the test still says a pasted list never offers One per species"
    assert '"onePerSpecies" not in pasted' in body and 'row["stand"]' in body and "one=1" in body, \
        "the test does not check: all specimens at first, the switch by the rows' stand, one=1"


def test_the_action_passes_the_choice_for_compare_images_too():
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "search.compareImages(imagesPage, request.getParameter(CompareImages.ONE), imagesFrom)" in action, \
        "Compare images of a pasted list of codes does not read one= from the address"
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    assert "compare.setListOne(CompareImages.isOne(oneParam))" in search, "the list's choice does not reach the page's data"


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except AssertionError as e:
                failed += 1
                print("FAIL", name, "-", str(e)[:300])
    sys.exit(1 if failed else 0)
