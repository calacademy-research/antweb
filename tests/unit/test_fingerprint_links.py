"""tests/e2e/fingerprint.py: a link that changes kind (taxon to specimen) is not a lost link (2026-12-18).

The home page's recent images link to the species, or to the specimen when the image's name is not known yet. On
2026-12-18 one recent image did that: specimen_links 0 -> 1 and taxon_links 7 -> 6, and the snapshot test failed the
full run of #484 although the page was whole. Links that only moved from one kind to the other (the total of the two
the same) are no difference; any other change is reported as before.
Run: python3 tests/unit/test_fingerprint_links.py
"""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "e2e"))
from fingerprint import differences  # noqa: E402

BASE = {"title": "AntWeb", "headings": ["h3:AntWeb Community"], "images": 14, "specimen_links": 0,
        "taxon_links": 7, "table_rows": 2, "text_length": 9593}


def main():
    moved = dict(BASE, specimen_links=1, taxon_links=6)
    assert differences(BASE, moved) == [], differences(BASE, moved)
    lost = dict(BASE, specimen_links=0, taxon_links=5)
    assert any("taxon_links" in d for d in differences(BASE, lost)), differences(BASE, lost)
    gained = dict(BASE, specimen_links=3, taxon_links=7)
    assert any("specimen_links" in d for d in differences(BASE, gained)), differences(BASE, gained)
    print("ok")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
