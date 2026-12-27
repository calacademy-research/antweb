#!/usr/bin/env python3
"""The map of a search colours its species whenever it can show them (Brian Fisher, 22 Dec 2026).

He mapped a typed list of four names (2,078 specimens at 333 localities) and every dot was red, with no legend: "why
are all the dots red and not colored by species with a legend: does the legend still work when there are fewer
species? is it less than 10 species?". The switch to one red dot per locality was the number of specimens (over
1,000). It is now what the map can show clearly (search/MapMode.java): a colour per species with the legend when the
species are no more than the legend's colours (MAX_COLOURED_SPECIES, the length of drawMap.js's SPECIES_PALETTE) and
the dots (one per species at each locality) no more than MAX_COLOURED_DOTS; else one red dot per map point, and the
count line says why (search/ResultCounts.java, the one place of the wording).

This reads the sources. The decision and the words are tested in MapModeTest and ResultCountsTest (Java), the pages in
tests/e2e/test_browser.py (test_map_of_few_species_is_coloured_whatever_the_specimens,
test_map_of_many_species_says_why_it_is_one_dot_per_locality).

Run: python3 tests/unit/test_map_mode.py
"""
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
SEARCH = ("src", "org", "calacademy", "antweb", "search")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def constant(java, name):
    m = re.search(r"public static final int %s = ([\d_]+);" % name, java)
    assert m, "no constant " + name
    return int(m.group(1).replace("_", ""))


def test_1_as_many_species_as_the_legend_has_colours():
    mode = read(*SEARCH, "MapMode.java")
    js = read("web", "maps", "sdk", "drawMap.js")
    palette = re.search(r"const SPECIES_PALETTE = \[(.*?)\];", js, re.S)
    assert palette, "drawMap.js has no SPECIES_PALETTE"
    colours = re.findall(r'"#[0-9a-fA-F]{6}"', palette.group(1))
    assert len(colours) == len(set(colours)) == constant(mode, "MAX_COLOURED_SPECIES"), \
        "MAX_COLOURED_SPECIES is not the number of colours of the legend: a species more would be grey 'other species'"


def test_2_the_dots_stay_under_the_cap_of_a_specimen_map():
    mode = read(*SEARCH, "MapMode.java")
    cap = constant(read("src", "org", "calacademy", "antweb", "Map.java"), "SPECIMEN_LIST_MAX_POINTS")
    assert 0 < constant(mode, "MAX_COLOURED_DOTS") <= cap, "a coloured map could be cut at the map's own cap"


def test_3_the_decision_is_pure():
    mode = read(*SEARCH, "MapMode.java")
    for word in ("java.sql", "Connection", "HttpServletRequest", "HttpSession", "select "):
        assert word not in mode, "MapMode reads the database or the request: " + word
    assert "public static Mode decide(int species, int dots)" in mode
    assert "public static Dots dots(" in mode


def test_4_the_action_asks_the_decision_not_only_the_specimen_count():
    action = read(*SEARCH, "MapResultsAction.java")
    body = action[action.index("public Map getMap(ArrayList<ResultItem> searchResults, ArrayList<ResultItem> taxonList, ArrayList<String> chosenList, String resultRank\n      , String output, String title, boolean withNames"):]
    body = body[:body.index("public static java.util.Map<String, int[]> localityCounts(")]
    assert "MapMode.dots(chosenList, searchResults)" in body
    assert "MapMode.decide(" in body
    assert "MapMode.SMALL_MAP_SPECIMENS" in body and "int maxChosenListSize = 1000;" not in body
    # a coloured map takes its points from the rows held: one specimen per species at each locality, never every specimen
    assert "chosenList = new ArrayList<>(dots.codes);" in body
    assert "ResultCounts.map(names, ticked, counts, map.getPointsDrawn(), !mapLocalities," in body and "ResultCounts.mapWhy(" in body
    # the reason counts the species the line starts with (names), not the names of the legend, which include "(indet)"
    # (the full run of #522: "26 species: ... 27 species are too many to colour")
    assert "ResultCounts.mapWhy(mode, names, manySpecies, ticked, dots.dots)" in body
    # the stored maps of museums and places, and a map of localities that was asked for, are as they were
    assert "withNames && " in body[body.index("MapMode.decide(") - 200:body.index("MapMode.decide(") + 200]
    first = body.index("Output.MAP_LOCALITY.equals(output)")
    assert first < body.index("MapMode.decide(")


def test_5_the_words_are_in_one_place():
    counts = read(*SEARCH, "ResultCounts.java")
    assert "are too many to colour; tick up to \" + n(MapMode.MAX_COLOURED_SPECIES) + \" on the species list" in counts
    assert "n(MapMode.MAX_COLOURED_DOTS)" in counts
    assert '"One dot per map point"' in counts
    for other in ("MapResultsAction.java", "MapMode.java", "SearchAction.java"):
        text = read(*SEARCH, other)
        text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
        text = re.sub(r"//[^\n]*", "", text)
        assert "too many to colour" not in text and "One dot per" not in text, other + " writes the count line itself"


def test_6_the_map_script_still_colours_and_draws_the_rarest_last():
    js = read("web", "maps", "sdk", "drawMap.js")
    assert "order.length <= SPECIES_PALETTE.length ? order" in js
    assert 'L.control({ position: "bottomright" })' in js, "the legend moved"
    assert "The species with fewest sites are drawn last" in js


def test_7_the_flow_doc_says_it():
    doc = read("docs", "flows", "search.md")
    assert "MapMode" in doc and "MAX_COLOURED_SPECIES" in doc and "MAX_COLOURED_DOTS" in doc
    assert "tick up to 10 on the species list" in doc


if __name__ == "__main__":
    tests = [(name, fn) for name, fn in sorted(globals().items()) if name.startswith("test_") and callable(fn)]
    for name, fn in tests:
        fn()
        print("ok", name)
    print("%d tests passed" % len(tests))
