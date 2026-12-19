"""The site link check reads page addresses written in a page's JavaScript; a string that the script continues with +
(data.app + '/specimen.do?code=' + code) is the start of an address, not one to request (the View images page,
2026-12-19: its three such strings were reported as broken links).
Run: python3 tests/unit/test_linkcheck_templates.py
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tests", "e2e"))

import linkcheck  # noqa: E402


def main():
    page = "https://staging.antweb.org/advancedSearch.do?x=1"
    html = """<script>
      a.href = data.app + '/specimen.do?code=' + encodeURIComponent(r.code);
      b.href = data.app + "/bigMap.do?taxonName=" +encodeURIComponent(r.taxonName);
      var whole = '/locality.do?code=KSU_Market_660';
    </script>"""
    found = [u for u, _ in linkcheck.links_in(html, page)]
    assert not any("specimen.do" in u or "bigMap.do" in u for u in found), found
    assert any("locality.do?code=KSU_Market_660" in u for u in found), found
    print("link check: script address prefixes are not requested")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
