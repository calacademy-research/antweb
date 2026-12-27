"""The Map link of a row of "Possible distribution outliers" opens the species' map as bigMap.do reads it.

The taxon map page was reworked on 2026-12-21 (one tab row, the place from the page's own address). The row's link
is /bigMap.do?taxonName=<the species, URL-encoded> with nothing else: BigMapAction still reads taxonName, an address
that names no place is about All AntWeb (OverviewMgr), and the Map tab of a taxon page (common/taxonTabs.jsp) builds
the same form. The link's text: OutlierReviewActionTest.testTheMapLinkIsTheSpeciesMapOfAllAntweb.

Run: python3 tests/unit/test_outlier_map_link.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def _read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace") as f:
        return f.read()


def test_the_row_builds_its_map_link_in_one_place():
    src = _read("src", "org", "calacademy", "antweb", "curate", "OutlierReviewAction.java")
    assert src.count('"/bigMap.do?') == 1, "one place builds the map link"
    m = re.search(r"public static String mapHref\(String domainApp, String taxonName\) \{\s*return ([^;]+);", src)
    assert m, "OutlierReviewAction.mapHref(domainApp, taxonName)"
    assert re.sub(r"\s+", " ", m.group(1)) == 'domainApp + "/bigMap.do?taxonName=" + Html.url(taxonName)', m.group(1)
    assert "mapHref(domainApp, r.taxonName)" in src, "the row uses it"


def test_bigmap_reads_taxon_name_and_an_address_without_a_place_is_all_antweb():
    action = _read("src", "org", "calacademy", "antweb", "BigMapAction.java")
    assert 'String taxonName = (String) df.get("taxonName");' in action, "bigMap.do reads taxonName"
    assert re.search(r"getMap\(project, taxonName, ", action), "and maps that taxon"
    config = _read("WEB-INF", "struts-config.xml")
    assert re.search(r'<action path="/bigMap"\s+type="org\.calacademy\.antweb\.BigMapAction"', config)
    overview = _read("src", "org", "calacademy", "antweb", "util", "OverviewMgr.java")
    assert re.search(r"if \(PageScope\.placeKind\(request::getParameter, isAdm1Page\(request\)\) == null\) return allAntweb\(\);",
                     overview), "an address that names no place is about All AntWeb"


def test_the_taxon_pages_map_tab_has_the_same_form():
    tabs = _read("web", "common", "taxonTabs.jsp")
    assert '"/bigMap.do?taxonName=" + org.calacademy.antweb.util.Html.url(taxon.getTaxonName())' in tabs, \
        "the Map tab of a taxon page: bigMap.do?taxonName=<URL-encoded name>"


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
