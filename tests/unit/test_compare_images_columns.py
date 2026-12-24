#!/usr/bin/env python3
"""Compare images: the line under a column's name, and the chooser's button to View images (a tester on the live
site, 22 Dec 2026).

4. On the chooser (more than 10 species with images) the button "View all images (29 specimens)" opened View images
   with one specimen per species. It now says where it goes, "View all images in rows (29 specimens)", with a hint,
   and opens View images with Show = All specimens (one=0), so the number it names is the number shown.
6. With Caste = Worker a column whose species has images, but none of a worker, said "no image" (Mystrium mgm09: its
   only imaged specimen is a male). It now says "no worker of 1 imaged specimen"; "no image" is left for a species
   without any imaged specimen.

Runs the page's own script under Node (tests/unit/compare_images_harness.js, a stand-in for the page).
Run: python3 tests/unit/test_compare_images_columns.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess
import sys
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


def sp(code, caste, shots):
    return {"code": code, "caste": caste, "type": "", "picked": False, "suggested": False, "country": "Madagascar", "shots": shots}


def column(name, specimens):
    return {"name": name, "url": "description.do?x=1", "specimens": specimens}


def columns(*cols):
    return {"columns": list(cols), "imgRoot": "https://static.example", "app": "https://www.example", "truncated": False}


WORKERS = column("Mystrium rogeri", [sp("casent0000001", "worker", {"h": [1], "p": [1]}), sp("casent0000002", "worker", {"h": [1]}),
                                     sp("casent0000003", "queen", {"h": [1]})])
MALE_ONLY = column("Mystrium mgm09", [sp("casent0000010", "male", {"p": [1]})])
MALE_WITH_HEAD = column("Mystrium mgm10", [sp("casent0000020", "male", {"h": [1]}), sp("casent0000021", "queen", {"p": [1]}),
                                           sp("casent0000022", "queen", {"p": [1]})])
WORKER_NO_HEAD = column("Mystrium mgm11", [sp("casent0000030", "worker", {"p": [1]}), sp("casent0000031", "worker", {"d": [1]}),
                                           sp("casent0000032", "male", {"p": [1]})])


def counts(cols, hash_):
    (start,), = play({"data": columns(*cols), "hash": hash_})
    return start["counts"]


# --- fault 6: the line under a column's name ---------------------------------------------------------------------------

def test_6_no_worker_of_the_imaged_specimens():
    got = counts([WORKERS, MALE_ONLY, MALE_WITH_HEAD], "#view=h&caste=worker")
    assert got[0] == "2 workers with a head image of 3 imaged specimens", got
    assert got[1] == "no worker of 1 imaged specimen", got     # it read "no image"
    assert got[2] == "no worker of 3 imaged specimens", got    # a male is shown in its place; it read "no worker image"


def test_6_queen_and_male_likewise():
    got = counts([WORKERS, MALE_WITH_HEAD], "#view=h&caste=male")
    assert got[0] == "no male of 3 imaged specimens", got
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=queen")
    assert got[1] == "no queen of 1 imaged specimen", got


def test_6_workers_without_an_image_of_the_view_are_not_denied():
    got = counts([WORKERS, WORKER_NO_HEAD], "#view=h&caste=worker")
    assert got[1] == "no head image of 2 workers", got
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=all")
    assert got[1] == "no head image of 1 imaged specimen", got


def test_6_caste_all_and_counts_as_before():
    got = counts([WORKERS, MALE_ONLY], "#view=p&caste=all")
    assert got == ["1 with a profile image of 3 imaged specimens", "1 imaged specimen"], got
    got = counts([WORKERS, MALE_ONLY], "#view=all&caste=all")
    assert got == ["3 imaged specimens", "1 imaged specimen"], got


def test_6_no_image_only_without_any_imaged_specimen():
    page = read("web", "search", "compareImages-body.jsp")
    fn = page[page.index("function columnLine("):]
    fn = fn[:fn.index("\n  }\n") + 5]
    assert re.search(r"if \(!imagedAll\) return 'no image';", fn), fn


# --- fault 4: the chooser's button to View images ---------------------------------------------------------------------

def chooser(n=12, **more):
    d = {"columns": [], "chooser": [{"name": "Cataulacus sp%02d" % i, "specimens": 2 if i == 0 else 1} for i in range(n)], "chooserMax": 10,
         "countLine": "29 specimens \u00b7 12 species with images", "imgRoot": "https://static.example", "app": "https://www.example", "truncated": False}
    d.update(more)
    return d


def test_4_the_button_says_where_it_goes_and_opens_all_specimens():
    (start,), = play({"data": chooser(viewAllLabel="View all images in rows (29 specimens)",
                                      viewAllTitle="One row per specimen, with Zoom; to compare species side by side in columns tick up to 10.")})
    b = start["viewAll"]
    assert b["text"] == "View all images in rows (29 specimens)", b
    assert b["title"].startswith("One row per specimen, with Zoom"), b
    assert "output=viewImages" in b["href"] and re.search(r"[?&]one=0(&|$)", b["href"]), b["href"]


def test_4_the_words_come_from_result_counts():
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'data.put("viewAllLabel", ResultCounts.viewAllInRows(' in java and 'data.put("viewAllTitle", ResultCounts.VIEW_ALL_IN_ROWS_TITLE)' in java
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    # the number in the label is what View images, All specimens, then counts: specimens with any image
    assert "compare.setViewAllSpecimens(" in search
    page = read("web", "search", "compareImages-body.jsp")
    assert "'View all images (' +" not in page and "'View all images of this search'" not in page


def test_4_zoom_is_offered_on_the_rows_it_opens():
    row = {"code": "casent0172015", "name": "Cataulacus sp01", "taxonName": "myrmicinaecataulacus sp01", "url": "description.do?x=1", "caste": "worker",
           "country": "Madagascar", "shots": {"h": [1], "p": [1]}, "credits": {}}
    d = {"bySpecimen": True, "fromList": False, "rows": [row, dict(row, code="casent0172016")], "columns": [], "imgRoot": "https://static.example",
         "app": "https://www.example", "page": 1, "pages": 1, "total": 2, "listed": 2, "oneOffered": True}
    (start,), = play({"data": d})
    assert start["zoomShown"], "Zoom all to one part is not offered on View images, All specimens"



# --- A (a visitor on staging, 22 Dec 2026): choosing species in the chooser is ticking them ----------------------------

SEARCH = "?searchMethod=advancedSearch&genus=Mystrium&country=Madagascar&output=compareImages"


def params(href):
    from urllib.parse import parse_qs, urlsplit
    return {k: v[0] for k, v in parse_qs(urlsplit(href).query, keep_blank_values=True).items()}


def test_a_the_chosen_species_are_ticked_names():
    snaps, = play({"data": chooser(), "search": SEARCH,
                   "steps": [["tick", "#ci_chooser input[type=checkbox]", 1], ["tick", "#ci_chooser input[type=checkbox]", 3], ["click", "#ci_compare_chosen"]]})
    q = params(snaps[-1]["wentTo"])
    assert q.get("ticked") == "1", snaps[-1]["wentTo"]
    assert q.get("searchType") == "equals" and q.get("name") == "Cataulacus sp01\nCataulacus sp03", q
    assert "allName" not in q, "the search had no name criterion of its own"
    assert q.get("genus") == "Mystrium" and q.get("country") == "Madagascar" and q.get("output") == "compareImages", q


def test_a_the_search_s_own_name_criterion_is_kept_as_all_name():
    snaps, = play({"data": chooser(), "search": SEARCH + "&searchType=contains&name=Cataulacus",
                   "steps": [["tick", "#ci_chooser input[type=checkbox]", 0], ["click", "#ci_compare_chosen"]]})
    q = params(snaps[-1]["wentTo"])
    assert q.get("ticked") == "1" and q.get("name") == "Cataulacus sp00", q
    assert q.get("allName") == "Cataulacus" and q.get("allSearchType") == "contains", q
    # on a page of ticked names the names in the address are ticks, not the search's own criterion
    snaps, = play({"data": chooser(), "search": SEARCH + "&searchType=equals&name=A%20b%0AC%20d&ticked=1&allName=Cataulacus&allSearchType=contains",
                   "steps": [["tick", "#ci_chooser input[type=checkbox]", 0], ["click", "#ci_compare_chosen"]]})
    q = params(snaps[-1]["wentTo"])
    assert q.get("name") == "Cataulacus sp00" and q.get("allName") == "Cataulacus" and q.get("allSearchType") == "contains", q
    snaps, = play({"data": chooser(), "search": SEARCH + "&searchType=equals&name=A%20b%0AC%20d&ticked=1",
                   "steps": [["tick", "#ci_chooser input[type=checkbox]", 0], ["click", "#ci_compare_chosen"]]})
    assert "allName" not in params(snaps[-1]["wentTo"]), snaps[-1]["wentTo"]


def test_a_change_species_on_any_comparison_of_ticked_names():
    """Not only straight from the chooser (ciBack, which the tool bar does not keep): wherever the visitor came from."""
    ticked = SEARCH + "&searchType=equals&name=Mystrium%20rogeri%0AMystrium%20mgm09&ticked=1"
    (start,), = play({"data": columns(WORKERS, MALE_ONLY), "search": ticked + "&allName=Mystrium&allSearchType=contains", "hash": "#view=h&caste=all"})
    href = start["changeSpecies"]
    assert href, "no Change species on a comparison of ticked names"
    q = params(href)
    assert q.get("name") == "Mystrium" and q.get("searchType") == "contains", href
    assert "ticked" not in q and "allName" not in q and q.get("output") == "compareImages", href
    assert href.endswith("#pick=" + "Mystrium%20rogeri%7CMystrium%20mgm09"), href
    (start,), = play({"data": columns(WORKERS, MALE_ONLY), "search": ticked, "hash": "#view=h&caste=all"})
    q = params(start["changeSpecies"])
    assert "name" not in q and "ticked" not in q and q.get("genus") == "Mystrium", start["changeSpecies"]
    # a search as typed (nothing ticked or chosen) has no species to change
    (start,), = play({"data": columns(WORKERS, MALE_ONLY), "search": SEARCH, "hash": "#view=h&caste=all"})
    assert start["changeSpecies"] is None, start["changeSpecies"]


# --- C: the count line follows Show = One per species -----------------------------------------------------------------

def test_c_the_count_line_follows_one_per_species():
    d = columns(WORKERS, MALE_WITH_HEAD)
    d["countLines"] = {"h|queen": "463 specimens \u00b7 8 queens with images"}
    d["countLinesOne"] = {"h|queen": "463 specimens \u00b7 3 species with images, one queen each"}
    snaps, = play({"data": d, "hash": "#view=h&caste=queen", "steps": [["click", "#ci_show_one"], ["click", "#ci_show_all"]]})
    assert snaps[0]["countLine"] == "463 specimens \u00b7 8 queens with images", snaps[0]["countLine"]
    assert snaps[1]["countLine"] == "463 specimens \u00b7 3 species with images, one queen each", snaps[1]["countLine"]
    assert snaps[2]["countLine"] == snaps[0]["countLine"]
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'data.put("countLinesOne", countLinesOne())' in java


# --- E: numbers that sat side by side and counted different things ----------------------------------------------------

def test_e_the_caste_buttons_say_what_they_count():
    """ "All 40" beside "41 imaged specimens": with View = Head the button counts the specimens with a head image."""
    (start,), = play({"data": columns(WORKERS, WORKER_NO_HEAD), "hash": "#view=h&caste=worker"})
    assert "2 worker specimens with a head image" in start["casteTitles"], start["casteTitles"]
    assert "3 specimens with a head image" in start["casteTitles"], start["casteTitles"]
    (start,), = play({"data": columns(WORKERS, WORKER_NO_HEAD), "hash": "#view=all&caste=worker"})
    assert "4 worker specimens with images" in start["casteTitles"], start["casteTitles"]


def test_e_the_chooser_says_what_its_numbers_count():
    """ "Mystrium eques · 19 specimens" beside the species list's "Imaged 20" (which counts a label image too)."""
    (start,), = play({"data": chooser()})
    assert "its specimens with an image of the ant (label images do not count)" in start["chooserIntro"], start["chooserIntro"]


# --- B: Clear ticks and Show all species of the search on a list of ticked names ---------------------------------------

def test_b_clear_ticks_on_a_ticked_list_goes_back_to_the_whole_list_unticked():
    page = read("web", "search", "advancedSearchResultsByTaxon-body.jsp")
    clear = page[page.index("document.getElementById('tt_clear').addEventListener('click'"):]
    clear = clear[:clear.index('window.addEventListener("pageshow"')]
    assert "TICKED_VIEW" in clear and "back_to_all" in clear and "location.href = " in clear, clear
    assert "sessionStorage.setItem(wholeKey(href), '[]')" in clear, "the whole search's ticks are cleared before going there"
    assert '"Tick species to narrow further."' not in page
    assert "Clear ticks goes back to all species of the search" in page


def test_b_show_all_species_keeps_the_ticked_names_ticked():
    bar = read("web", "search", "compareImagesLink.jsp")
    assert "function tbTicksKey(" in bar
    assert re.search(r'id="back_to_all"[^>]*onclick="return tbKeepTicks\(this\);"', bar), "Show all species of the search does not store the ticked names"
    assert re.search(r'id="back_to_all"[^>]*data-ticked="<%= ', bar)
    fn = bar[bar.index("function tbKeepTicks("):]
    assert "sessionStorage.setItem(tbTicksKey(" in fn[:fn.index("\n}\n")]
    assert bar.index("function tbTicksKey(") < bar.index("if (rtTools) {"), "the key is there on every view, ticked or not"
    # one rule for the key: the species list uses the tool bar's
    page = read("web", "search", "advancedSearchResultsByTaxon-body.jsp")
    assert "var key = tbTicksKey(location.search);" in page



# --- F: a phone (390 px) ----------------------------------------------------------------------------------------------

def test_f_compare_images_is_not_wider_than_a_phone():
    """The table is as wide as the window by an offset from the middle of its column (left 50%, width 99vw); on a
    phone that put it past the right edge (the page scrolled sideways by 5 px, the left column was cut). There it
    keeps the width of its column and scrolls inside its own box."""
    page = read("web", "search", "compareImages-body.jsp")
    phone = page[page.index("@media (max-width: 700px) {\n  #ci_size"):]
    phone = phone[:phone.index("\n}\n")]
    rule = re.search(r"#compare_images \{([^}]*)\}", phone).group(1)
    for needed in ("left:0", "width:auto", "margin-left:0", "max-width:100%"):
        assert needed in rule, (needed, rule)


def test_f_the_map_of_a_search_has_its_legend_on_a_phone():
    """The legend was left off every map under 400 px wide, a rule made for the small maps beside a page (232 and
    262 px): the map of a search on a phone (about 370 px) lost it too."""
    js = read("web", "maps", "sdk", "drawMap.js")
    fn = js[js.index("function addLegend("):js.index("// --- Specimens ---")]
    # the width under which a map is a small one is in isSmallMap (23 Dec 2026: the split dots ask it too)
    small = js[js.index("function isSmallMap("):js.index("function placeKey(")]
    m = re.search(r"box\.offsetWidth < (\d+)\);", small)
    assert m and 262 < int(m.group(1)) <= 320, "the legend is left off maps as wide as a phone"
    assert "if (isSmallMap(bucket)) return;" in fn
    assert "narrow" in fn and "max-height:" in fn, "on a narrow map the legend is kept low, so the dots stay in view"



def test_the_map_of_a_search_cut_at_its_limit_says_so():
    """Camponotus alone: the map gave "50,000 specimens" as if that were the search (66,393)."""
    java = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'map.setSubtitle(ResultCounts.truncated(map.getSubtitle(), (Integer) request.getAttribute("resultTruncatedAt")));' in java
    assert java.index('request.setAttribute("resultTruncatedAt"') < java.index("map.setSubtitle(ResultCounts.truncated(")



# --- fault 3, corrected: View images, All specimens, keeps This search as its default ---------------------------------

def view_rows(**more):
    row = {"code": "casent0172015", "name": "Mystrium voeltzkowi", "taxonName": "amblyoponinaemystrium voeltzkowi", "url": "description.do?x=1",
           "caste": "worker", "country": "Madagascar", "shots": {"h": [1], "p": [1]}, "credits": {}}
    d = {"bySpecimen": True, "fromList": False, "rows": [row], "columns": [], "imgRoot": "https://static.example", "app": "https://www.example",
         "page": 1, "pages": 1, "total": 1, "listed": 1, "countLine": "1 species with images \u00b7 1 specimen with images"}
    d.update(more)
    return d


def test_3_the_from_switch_writes_its_choice_where_this_search_is_the_default():
    where = "?searchMethod=advancedSearch&genus=Mystrium&country=Mayotte&output=viewImages&one=0"
    snaps, = play({"data": view_rows(imagesFrom="search", imagesFromExplicit=True), "search": where, "steps": [["click", "#ci_from_all"]]})
    assert params(snaps[-1]["wentTo"]).get("imagesFrom") == "all", snaps[-1]["wentTo"]
    snaps, = play({"data": view_rows(imagesFrom="all", imagesFromExplicit=True), "search": where, "steps": [["click", "#ci_from_search"]]})
    assert params(snaps[-1]["wentTo"]).get("imagesFrom") == "search", snaps[-1]["wentTo"]
    # Compare images and One per species: All of AntWeb is the default and is not written, as before
    snaps, = play({"data": view_rows(imagesFrom="search", onePerSpecies=True), "search": where + "&imagesFrom=search", "steps": [["click", "#ci_from_all"]]})
    assert "imagesFrom" not in params(snaps[-1]["wentTo"]), snaps[-1]["wentTo"]


def test_3_show_keeps_a_written_from_and_adds_none_of_its_own():
    """The Show switch (One per species, All specimens) keeps a From the visitor chose (it stands in the address) and
    writes none itself: All specimens opened without imagesFrom is This search, its default (22 Dec 2026)."""
    where = "?searchMethod=advancedSearch&genus=Mystrium&country=Mayotte&output=viewImages"
    one = dict(onePerSpecies=True, oneOffered=True)
    snaps, = play({"data": view_rows(imagesFrom="all", **one), "search": where, "steps": [["click", "#ci_show_all"]]})
    went = params(snaps[-1]["wentTo"])
    assert went.get("one") == "0" and "imagesFrom" not in went, snaps[-1]["wentTo"]
    snaps, = play({"data": view_rows(imagesFrom="search", **one), "search": where + "&imagesFrom=search", "steps": [["click", "#ci_show_all"]]})
    went = params(snaps[-1]["wentTo"])
    assert went.get("one") == "0" and went.get("imagesFrom") == "search", snaps[-1]["wentTo"]
    snaps, = play({"data": view_rows(imagesFrom="all", imagesFromExplicit=True, oneOffered=True), "search": where + "&one=0&imagesFrom=all", "steps": [["click", "#ci_show_one"]]})
    went = params(snaps[-1]["wentTo"])
    assert went.get("one") == "1" and went.get("imagesFrom") == "all", snaps[-1]["wentTo"]


def test_3_the_all_specimens_tooltip_is_true_under_both_from_choices():
    page = read("web", "search", "compareImages-body.jsp")
    assert 'title="Every imaged specimen: of this search, or of all of AntWeb, as chosen under From">All specimens</button>' in page


def test_a_the_column_line_says_the_view_its_number_counts():
    """Final review, 24 Dec 2026 (Mystrium): "55 workers of 103 imaged specimens" under View = Head counted the workers
    with a head image, and said so nowhere. With every view the words stay as they were."""
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=worker")
    assert got[0] == "2 workers with a head image of 3 imaged specimens", got
    got = counts([WORKERS, MALE_ONLY], "#view=p&caste=worker")
    assert got[0] == "1 worker with a profile image of 3 imaged specimens", got
    got = counts([WORKERS, MALE_ONLY], "#view=all&caste=worker")
    assert got[0] == "2 workers of 3 imaged specimens", got
    got = counts([WORKERS, MALE_ONLY], "#view=h&caste=all")
    assert got[0] == "3 imaged specimens", got     # every imaged specimen has a head image: nothing to add


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError, KeyError, IndexError, TypeError) as e:
                failed += 1
                print("FAIL", name, "-", str(e)[:600])
    sys.exit(1 if failed else 0)
