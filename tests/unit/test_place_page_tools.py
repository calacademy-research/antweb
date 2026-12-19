"""Place pages (country, adm1, project) offer View images of the place's specimens, and Compare species when the
place has few species (results tools plan, Brian Fisher 18 Dec), built from CompareImages.placeSearch so a museum,
region or subregion page gives no world-wide search under its name.
Run: python3 tests/unit/test_place_page_tools.py
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def main():
    src = open(os.path.join(ROOT, "web/common/overviewHeading.jsp"), encoding="utf-8").read()
    assert re.search(r'<a id="place_view_images"[^>]*href="<%= Html\.escAttr\(', src), "no escaped View images link"
    assert 'id="place_compare_species"' in src and "getSpeciesCount() <= 10" in src, "Compare species not limited"
    assert "CompareImages.placeSearch(overview.getSearchCriteria())" in src
    assert "fieldGuide.do?" in src and "speciesListDownload.do?" in src, "the old tools are gone"
    print("place pages: View images and Compare species")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
