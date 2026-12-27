"""Big places: rows whose small map is not shown say so in plain words, and the page says it once (22 Dec 2026).

On the Images tab of a big place with maps (Madagascar by species: 1,219 species on one page) the page has more map
points than its one query reads (ImageRowMaps.MAX_POINTS), so some rows had a grey box "Map not loaded: this page has
too many places for its small maps. Open Bigger map." beside rows with maps, which read as broken. Now each such row
says "Map not shown here: this page has too many map points to load at once. Bigger map" (a link, the row's own),
and ONE line above the first row says how many of the page's maps are not shown and what to do. The words and the
count are in web/common/smallMap.js (AntwebSmallMap.NOT_SHOWN, notShownNotice, notShownKeys), run here under Node.

Run: python3 tests/unit/test_small_map_not_shown.py   (also in .github/workflows/tests.yaml; needs node)
"""
import json
import os
import re
import shutil
import subprocess

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
JS = os.path.join(ROOT, "web", "common", "smallMap.js")

HARNESS = r"""
const fs = require('fs');
global.window = {};
const M = new Function('window', fs.readFileSync(process.argv[1], 'utf8') + '; return AntwebSmallMap;')(global.window);
const calls = JSON.parse(process.argv[2]);
console.log(JSON.stringify({ NOT_SHOWN: M.NOT_SHOWN,
  notices: calls.notices.map(c => M.notShownNotice(c[0], c[1])),
  keys: calls.keys.map(c => M.notShownKeys(c[0], c[1])) }));
"""


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8") as f:
        return f.read()


def place_page():
    """The body of a place's Images tab with the two shared pieces where it includes them (2026-12-27: the switch and the
    script of the small maps are also on a taxon's Images tab)."""
    page = read("web", "taxonomicPageImages-body.jsp")
    for include, piece in (('<%@ include file="/common/fourthImageSwitch.jsp" %>', "fourthImageSwitch.jsp"),
                           ('<jsp:include page="/common/rowMaps.jsp" />', "rowMaps.jsp")):
        assert page.count(include) == 1, include
        page = page.replace(include, read("web", "common", piece))
    return page


def run(notices=(), keys=()):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    out = subprocess.run([node, "-e", HARNESS, JS, json.dumps({"notices": list(notices), "keys": list(keys)})],
                         capture_output=True, text=True, timeout=60)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_the_row_says_it_in_plain_words():
    r = run()
    assert r["NOT_SHOWN"] == "Map not shown here: this page has too many map points to load at once.", r["NOT_SHOWN"]
    page = place_page()
    assert "Map not loaded" not in page and "too many places for its small maps" not in page
    assert "AntwebSmallMap.NOT_SHOWN" in page
    # the row's own Bigger map link, written as text and an address, never as HTML
    assert "'Bigger map'" in page and "innerHTML" not in page.split('id="row_maps_data"')[1]


def test_one_line_for_the_page_counts_the_maps_not_shown():
    r = run(notices=[(412, 1219), (1, 1219), (0, 1219), (2, 2), (1, 1)])
    tail = " Use Bigger map on those rows, or choose a smaller place or one genus."
    assert r["notices"][0] == ("412 of the 1,219 maps on this page are not shown, because the page has too many map points "
                               "to load at once." + tail), r["notices"][0]
    assert r["notices"][1] == ("1 of the 1,219 maps on this page is not shown, because the page has too many map points "
                               "to load at once. Use Bigger map on that row, or choose a smaller place or one genus."), r["notices"][1]
    assert r["notices"][2] is None, "no line when every map is shown"
    assert r["notices"][3].startswith("2 of the 2 maps on this page are not shown,")
    assert r["notices"][4].startswith("1 of the 1 maps on this page is not shown,")


def test_the_count_comes_from_the_data_of_the_page():
    points = {"camponotus aro": [[-18.9, 47.5]], "camponotus mus": [[-19.0, 47.0], [-12.0, 49.0]], "empty": []}
    rows = ["camponotus aro", "camponotus mus", "camponotus zoro", "empty", "tetramorium zenatum"]
    r = run(keys=[({"points": points, "cut": True}, rows), ({"points": points, "cut": False}, rows),
                  ({"cut": True}, rows), ({"points": points, "cut": True}, [])])
    assert r["keys"][0] == ["camponotus zoro", "empty", "tetramorium zenatum"], r["keys"][0]
    assert r["keys"][1] == [], "nothing was left out: rows without places have no georeferenced specimens"
    assert r["keys"][2] == rows and r["keys"][3] == []


def test_the_page_has_one_place_for_the_line_above_the_first_row():
    page = place_page()
    assert page.count('id="row_maps_notice"') == 1
    notice = page.index('id="row_maps_notice"')
    assert notice < page.index('<%@include file="/taxonChildImageSet.jsp" %>'), "the line belongs above the first row"
    assert re.search(r'<p id="row_maps_notice"[^>]*style="display:none', page), "hidden until a map is not shown"
    script = page.split('id="row_maps_data"')[1]
    assert "AntwebSmallMap.notShownKeys(" in script and "AntwebSmallMap.notShownNotice(" in script
    assert "boxes.length" in script, "M is the number of maps of the page"
    assert "textContent" in script
    # a map of the specimen is never cut (one query by code): its rows keep their own words
    assert "No coordinates for this specimen" in page and "No georeferenced specimens here" in page


def test_the_flow_document_has_the_new_words():
    doc = read("docs", "flows", "places.md")
    assert "Map not shown here" in doc and '"Map not loaded"' not in doc


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
