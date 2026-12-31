"""Taxon pages offer the new tools beside the old ones (results tools plan, Brian Fisher 18 Dec): View images (every
image of the taxon's specimens, one row each) and Compare species (the new Compare images: up to 10 side by side, a
chooser above that), both as an Advanced Search of the taxon within the page's place or project. The old Compare
Images stays until its replacement is live and checked (Brian 18 Dec).
Run: python3 tests/unit/test_taxon_page_tools.py
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def main():
    src = open(os.path.join(ROOT, "web/common/pageToolLinks.jsp"), encoding="utf-8").read()
    # D-739 (29 Dec 2026): Overview of all species opens the Images tab
    assert '<a id="taxon_overview_of_all" href="images.do?' in src, "no Overview of all species to the Images tab"
    vi = re.search(r'<a id="taxon_view_images"[^>]*href="([^"]+)"', src)
    ci = re.search(r'<a id="taxon_compare_species"[^>]*href="([^"]+)"', src)
    assert vi and ci, "no View images or Compare species link"
    assert "output=viewImages" in src and "output=compareImages" in src
    assert "overview.getSearchCriteria()" in src, "the page's place or project is not kept"
    assert src.index('id="taxon_view_images"') < src.index('id="taxon_overview_of_all"'), "the new tools should come first"
    # 27 Dec 2026: from the Images page both tools take the page's address along, and the result views link back to it
    assert src.count("+ tqImagesPage") == 3, "View images, Compare images and the field guide of a genus do not take the Images page along"
    # 27 Dec 2026: red-flagged specimens stay out of the searches these tools open (D-571), and the field guide of a
    # genus is that of the search, with the page's names (D-715): it listed every name
    assert 'tq.append("&redFlagOption=")' in src and src.index('tq.append("&redFlagOption=")') < src.index("String tqBase")
    assert 'ptSpeciesGuide = tqBase + "&output=fieldGuide" + tqNames' in src
    top = open(os.path.join(ROOT, "web/search/searchSummary.jsp"), encoding="utf-8").read()
    assert 'id="back_to_images_page"' in top and "SearchLinks.imagesPage(" in top, "no way back to the Images page"
    print("taxon pages: View images and Compare species beside the old tools")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
