"""A species page reads its specimens' image rows and specimen rows in a few queries for all specimens, not two
queries a specimen (2026-12-07, Brian Fisher: slow species pages; Pheidole megacephala, 2,452 specimens: about 4,900
queries, 2.4 s on production). Species.setChildren must not call the one-specimen queries inside its loop. Source
check, no build; test/org/calacademy/antweb/SpecimenBatchTest.java holds what a specimen makes of its rows."""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SPECIES = os.path.join(ROOT, "src", "org", "calacademy", "antweb", "Species.java")


def set_children():
    with open(SPECIES, encoding="utf-8") as f:
        text = f.read()
    start = text.index("public void setChildren(Connection connection, Overview overview, StatusSet statusSet")
    end = text.index("private java.util.Set<String> getPlaceCodes", start)
    body = text[start:end]
    return "\n".join(l for l in body.splitlines() if not l.strip().startswith("//"))


class SpeciesPageBatch(unittest.TestCase):
    def test_no_query_per_specimen(self):
        body = set_children()
        for call in ("child.setImages(connection", "child.setHasImages(connection", "child.setTaxonomicInfo(connection"):
            self.assertNotIn(call, body, call + ": one query a specimen; use the rows read for all specimens")

    def test_the_rows_are_read_for_all_specimens(self):
        body = set_children()
        self.assertIn("Specimen.loadImageRows(connection", body)
        self.assertIn("Specimen.loadTaxonomicInfo(connection", body)
        self.assertTrue(re.search(r"child\.applyImages\(", body) and re.search(r"child\.applyHasImages\(", body))


if __name__ == "__main__":
    unittest.main()
