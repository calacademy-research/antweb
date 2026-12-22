"""Place pages, small points of the design review of 2026-12-11: a museum's specimens are "held by" it, not "collected
in" it; subfamily names in the charts wrap on phones instead of being cut ("Pseudomyrme..."). Run: python3 tests/unit/test_place_wording.py"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class PlaceWording(unittest.TestCase):

    def test_museum_specimens_are_held_by_it(self):
        # the words come from PlaceTaxonNotes.allSpecimensLabel since 2026-12-21 (tests/unit/test_specimen_list_links.py)
        body = (ROOT / "web/overview-body.jsp").read_text(encoding="utf-8")
        line = next(l for l in body.splitlines() if "specimenListLink =" in l and "<a " in l)
        self.assertIn("PlaceTaxonNotes.allSpecimensLabel(overview)", line)
        notes = (ROOT / "src/org/calacademy/antweb/PlaceTaxonNotes.java").read_text(encoding="utf-8")
        self.assertIn('if (overview instanceof Museum) return "List all specimens held by "', notes)

    def test_chart_labels_wrap_on_phones(self):
        src = (ROOT / "src/org/calacademy/antweb/util/PlaceCharts.java").read_text(encoding="utf-8")
        media = src[src.index("@media (max-width:480px)"):]
        self.assertIn(".pc_label{white-space:normal", media[:300])


if __name__ == "__main__":
    unittest.main()
