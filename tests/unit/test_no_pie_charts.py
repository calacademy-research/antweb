"""No page draws a pie chart (Brian Fisher, 2026-12-29 18:13: "this still has pie charts and they should have been
converted to bar charts - make sure we have no more [pie] charts and make the data presenation uniform, like we do now
for countries and adm1").

The place pages got bars on 2026-12-10 (web/chart/placeCharts.jsp); the lists of places (countries.do, museums.do,
projects.do, bioregions.do ..., web/overviews-body.jsp) kept two d3pie pies until 2026-12-29. They now show the same
bars, drawn on the server from the numbers of the table on the page (PlaceCharts.richness). This test checks the code;
the pages themselves: tests/e2e/test_place_charts.py::test_list_of_places_shows_bars_of_its_table.

Run: python3 tests/unit/test_no_pie_charts.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
WEB = os.path.join(ROOT, "web")
PIE = re.compile(r"d3pie|pieChart|new\s+d3\.pie|type\s*:\s*['\"](?:pie|doughnut)['\"]", re.I)


def _pages():
    for folder, _dirs, files in os.walk(WEB):
        for name in files:
            if name.endswith((".jsp", ".jspf", ".html", ".js", ".tag")) and not name.endswith(".min.js"):
                yield os.path.join(folder, name)


def test_the_pie_code_is_gone():
    for rel in ("web/chart/pieChart.jsp", "web/chart/d3pie.min.js"):
        assert not os.path.exists(os.path.join(ROOT, rel)), rel + " is back: pages show bars (PlaceCharts), not pies"


def test_no_page_loads_or_draws_a_pie():
    found = []
    for path in _pages():
        with open(path, encoding="utf-8", errors="replace") as f:
            for n, line in enumerate(f, 1):
                # a comment may say what the bars replaced
                code = re.sub(r"<%--.*?--%>|//.*$", "", line)
                if PIE.search(code) and not line.lstrip().startswith(("*", "<%--", "//")) and "Replaced the d3pie" not in line \
                        and "removed 2026-12-29" not in line:
                    found.append(f"{os.path.relpath(path, ROOT)}:{n}: {line.strip()[:100]}")
    assert not found, "a page draws a pie chart; use the bars of PlaceCharts:\n" + "\n".join(found)


def test_lists_of_places_draw_the_bars_of_their_table():
    jsp = open(os.path.join(WEB, "overviews-body.jsp"), encoding="utf-8").read()
    assert jsp.count("PlaceCharts.richness(") == 2, "the list of places shows two charts: specimens and image files"
    assert "overview.getSpecimenCount())" in jsp and "overview.getImageCount())" in jsp
    assert 'id="place_charts"' in jsp and "PlaceCharts.CSS" in jsp, "the same look as a place page"
    assert "cdnjs.cloudflare.com/ajax/libs/d3" not in jsp, "the list of places still loads d3"
    # the bars leave out what the table leaves out or shows as "-"
    chart = jsp[jsp.index("ocSpecimens = new"):]
    assert '"Antarctica_region".equals(overview.getName())' in chart
    assert "isSpeciesListOnly()" in chart
    # the names and addresses of the bars are escaped where they are written (a curator can edit a museum's name)
    java = open(os.path.join(ROOT, "src/org/calacademy/antweb/util/PlaceCharts.java"), encoding="utf-8").read()
    row = java[java.index("private static void richnessRow("):]
    row = row[:row.index("\n    }")]
    assert "Html.escAttr(x.url)" in row and "Html.esc(x.label)" in row and "Html.escAttr(x.label)" in row


def main():
    test_the_pie_code_is_gone()
    test_no_page_loads_or_draws_a_pie()
    test_lists_of_places_draw_the_bars_of_their_table()
    print("no page draws a pie chart; the lists of places draw the bars of their table")


if __name__ == "__main__":
    main()
