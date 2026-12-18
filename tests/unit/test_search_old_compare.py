"""The old Compare Images of the search results (select rows, Compare Selected: getComparison.do) stays until its
replacement is live (Brian Fisher, 2026-12-18: "we should not remove a tool with a different function until we have a
replacement").

Removed by mistake on 2026-12-14 (#471): curators such as Michele Esposito use it after an imaging upload to check
each specimen's images, label and photographer, which the new Compare images (up to 10 species side by side) does not
do. Each search tool bar must offer the link, and its panel and button must be there.
Run: python3 tests/unit/test_search_old_compare.py
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def main():
    for rel, button in (("web/common/pageToolsSearch.jsp", "compare_form"), ("web/common/pageToolsTaxonSearch.jsp", "taxon_compare_form")):
        s = open(os.path.join(ROOT, rel), encoding="utf-8").read()
        assert re.search(r"""<a href="#" onclick="showTools\('compare_tools'\); return false;">Compare Images</a>""", s), \
            rel + ": no Compare Images link in the tool bar"
        assert 'id="compare_tools"' in s, rel + ": no compare_tools panel"
        assert 'id="%s"' % button in s, rel + ": no Compare Selected button"
    js = open(os.path.join(ROOT, "web/common/specimen_list.js"), encoding="utf-8").read()
    assert '$("#compare_form").click' in js and '$("#taxon_compare_form").click' in js, "Compare Selected has no handler"
    print("search results: the old Compare Images is offered (link, panel, button, handler)")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
