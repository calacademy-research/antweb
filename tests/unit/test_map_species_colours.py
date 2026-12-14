"""A search's specimen map colours the dots by species and says which colour is which (no server needed).

Lucas Ralambo, 2026-12-14, mapped six Malagasy Pheidole species from Advanced Search: every dot was the same red,
so the map could not show where one species stops and the next begins. Map.java now calls
drawGoogleMapSpecimensBySpecies for a search's specimen map (test/org/calacademy/antweb/maps/MapPopupDataTest.java);
this runs the real web/maps/sdk/drawMap.js and web/maps/drawGoogleMap.js under Node
(tests/unit/map_species_harness.js, a stand-in for Leaflet) and checks:
  - one colour per species, the same for all its dots, and a legend naming each species with its number of dots,
    the species with most dots first;
  - more than eight species: the seven with most dots keep a colour, the rest are grey "other species";
  - two species at the same coordinates are both seen (the dot drawn first is the larger one);
  - one species, and every other map (taxon, place, field guide pages): red dots and no legend, as before;
  - a name is shown as text in the legend, never as markup.

Run: python3 tests/unit/test_map_species_colours.py   (also in .github/workflows/tests.yaml; needs node)
"""
import html
import json
import os
import re
import shutil
import subprocess
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "map_species_harness.js")
DOMAIN = "'https://www.antweb.org/'"
RED = "#ff3b3b"


def run(calls):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False) as f:
        f.write("\n".join(calls) + "\n")
        name = f.name
    try:
        out = subprocess.run([node, HARNESS, ROOT, name], capture_output=True, text=True, timeout=60)
    finally:
        os.unlink(name)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def array(values):
    return "new Array(" + ",".join(v if isinstance(v, str) and v.startswith("'") else repr(v) for v in values) + ")"


def call(function, points):
    """points: (lat, lon, species name); the call as Map.java writes it."""
    lats = array([p[0] for p in points])
    lons = array([p[1] for p in points])
    names = array(["'" + p[2].replace("'", "\\'") + "'" for p in points])
    codes = array(["'casent%07d'" % i for i in range(len(points))])
    images = array(["''" for _ in points])
    return f"{function}('big', 'map1',{lats},{lons},{names},{codes},{images}, {DOMAIN});"


def legend_rows(legend):
    """(species as shown, number of dots, colour) for each row of the legend."""
    rows = re.findall(r'<li[^>]*>.*?background:\s*(#[0-9a-fA-F]{6}).*?<(?:i|span) class="antweb-map-legend-name">(.*?)</(?:i|span)>'
                      r'.*?(\d[\d,]*)\s*(?:</span>)?\s*</li>', legend["html"], re.S)
    return [(html.unescape(name), int(n.replace(",", "")), colour.lower()) for colour, name, n in rows]


SIX = ([(-18.9, 47.5 + i / 10, "Pheidole ala") for i in range(5)]
       + [(-19.9, 47.5 + i / 10, "Pheidole avaratra") for i in range(9)]
       + [(-20.9, 47.5 + i / 10, "Pheidole goavana") for i in range(2)])


def test_one_colour_per_species_and_a_legend():
    (result,) = run([call("drawGoogleMapSpecimensBySpecies", SIX)])
    dots, legends = result["dots"], result["legends"]
    assert len(dots) == len(SIX), len(dots)
    colour = {}
    for dot, point in zip(sorted(dots, key=lambda d: (d["lat"], d["lon"])), sorted(SIX)):
        colour.setdefault(point[2], set()).add(dot["style"]["fillColor"].lower())
    assert all(len(c) == 1 for c in colour.values()), f"a species has dots of several colours: {colour}"
    used = [next(iter(c)) for c in colour.values()]
    assert len(set(used)) == 3, f"species share a colour: {colour}"
    assert len(legends) == 1, f"expected one legend, got {len(legends)}"
    rows = legend_rows(legends[0])
    assert [(r[0], r[1]) for r in rows] == [("Pheidole avaratra", 9), ("Pheidole ala", 5), ("Pheidole goavana", 2)], rows
    for name, _, c in rows:
        assert colour[name] == {c}, f"the legend's colour for {name} is not its dots' colour"
    print("Search map: one colour per species, legend with the number of dots, most dots first.")


def test_more_than_eight_species_group_the_rest():
    points = []
    for s in range(11):                      # species 0 has 12 dots, species 10 has 2
        points += [(-12.0 - s, 45.0 + i / 10, "Pheidole sp%02d" % s) for i in range(12 - s)]
    (result,) = run([call("drawGoogleMapSpecimensBySpecies", points)])
    rows = legend_rows(result["legends"][0])
    assert len(rows) == 8, rows
    assert [r[0] for r in rows[:7]] == ["Pheidole sp%02d" % s for s in range(7)], rows
    assert rows[7][0] == "4 other species" and rows[7][1] == 5 + 4 + 3 + 2, rows[7]
    assert len({r[2] for r in rows}) == 8, f"two legend rows share a colour: {rows}"
    grey = rows[7][2]
    others = [d for d in result["dots"] if d["lat"] <= -19.0]
    assert others and all(d["style"]["fillColor"].lower() == grey for d in others), "the other species are not grey"
    print("More than eight species: seven colours and one grey row for the rest.")


def test_two_species_at_one_place_are_both_seen():
    points = [(-18.9, 47.5, "Pheidole ala"), (-18.9, 47.5, "Pheidole avaratra"), (-19.5, 47.0, "Pheidole ala")]
    (result,) = run([call("drawGoogleMapSpecimensBySpecies", points)])
    same = [d for d in result["dots"] if d["lat"] == -18.9]
    assert len(same) == 2 and same[0]["style"]["fillColor"] != same[1]["style"]["fillColor"], same
    assert same[0]["style"]["radius"] > same[1]["style"]["radius"], "the second dot hides the first: draw the first larger"
    alone = [d for d in result["dots"] if d["lat"] == -19.5][0]
    assert alone["style"]["radius"] == same[1]["style"]["radius"], "a dot alone keeps the usual size"
    print("Two species at the same coordinates: a ring of the first around the second.")


def test_other_maps_are_unchanged():
    one = [(-18.9, 47.5 + i / 10, "Pheidole ala") for i in range(4)]
    by_species_one, plain = run([call("drawGoogleMapSpecimensBySpecies", one), call("drawGoogleMapSpecimens", SIX)])
    for result, what in ((by_species_one, "a search of one species"), (plain, "a taxon or place map")):
        assert result["legends"] == [], f"{what} has a legend"
        assert {d["style"]["fillColor"].lower() for d in result["dots"]} == {RED}, f"{what} is not red"
        assert {d["style"]["radius"] for d in result["dots"]} == {6}, f"{what}: dot size changed"
    assert all("specimen.do?name=casent" in d["popup"] for d in plain["dots"]), "popups lost their link"
    print("One species, and the maps of taxon and place pages: red dots, no legend.")


def test_legend_shows_names_as_text():
    points = [(-18.9, 47.5, "Pheidole <img src=x onerror=alert(1)>"), (-19.5, 47.0, "Pheidole ala")]
    (result,) = run([call("drawGoogleMapSpecimensBySpecies", points)])
    legend = result["legends"][0]["html"]
    assert "<img" not in legend and "&lt;img" in legend, legend
    print("Legend: a name is text, never markup.")


def main():
    test_one_colour_per_species_and_a_legend()
    test_more_than_eight_species_group_the_rest()
    test_two_species_at_one_place_are_both_seen()
    test_other_maps_are_unchanged()
    test_legend_shows_names_as_text()


if __name__ == "__main__":
    main()
