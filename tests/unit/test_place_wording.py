"""Place pages, small points of the design review of 2026-12-11: a museum's specimens are "held by" it, not "collected
in" it; subfamily names in the charts wrap on phones instead of being cut ("Pseudomyrme..."). Run: python3 tests/unit/test_place_wording.py"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class PlaceWording(unittest.TestCase):

    def test_museum_specimens_are_held_by_it(self):
        body = (ROOT / "web/overview-body.jsp").read_text(encoding="utf-8")
        line = next(l for l in body.splitlines() if "List all specimens" in l and "specimenListLink =" in l)
        self.assertIn("isMuseum", line)
        self.assertIn("held by", line)

    def test_chart_labels_wrap_on_phones(self):
        src = (ROOT / "src/org/calacademy/antweb/util/PlaceCharts.java").read_text(encoding="utf-8")
        media = src[src.index("@media (max-width:480px)"):]
        self.assertIn(".pc_label{white-space:normal", media[:300])


if __name__ == "__main__":
    unittest.main()
