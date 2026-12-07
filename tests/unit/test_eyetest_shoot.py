"""tools/eyetest/shoot.py without a browser: the page list, the file names, the choice of pages."""
import importlib.util
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
spec = importlib.util.spec_from_file_location("shoot", os.path.join(ROOT, "tools/eyetest/shoot.py"))
shoot = importlib.util.module_from_spec(spec)
spec.loader.exec_module(shoot)


class ShootTest(unittest.TestCase):

    def test_every_main_page_type_is_shot(self):
        keys = [k for k, _, _ in shoot.PAGES]
        for k in ("home", "species", "genus", "specimen", "images", "country", "search", "search_results"):
            self.assertIn(k, keys)
        self.assertEqual(len(keys), len(set(keys)), "keys are unique: they name the files")
        for _, path, what in shoot.PAGES:
            self.assertTrue(path.startswith("/"), path)
            self.assertTrue(what, "each page says what a visitor should see (the reader checks it)")

    def test_laptop_and_phone(self):
        self.assertEqual([n for n, _, _ in shoot.WIDTHS], ["laptop", "phone"])

    def test_file_names_sort_in_page_order(self):
        self.assertEqual(shoot.file_name(3, "genus", "laptop"), "03-genus-laptop.png")
        with self.assertRaises(ValueError):
            shoot.file_name(1, "../x", "laptop")

    def test_only_picks_pages_and_refuses_unknown_ones(self):
        self.assertEqual([k for k, _, _ in shoot.chosen("species,genus")], ["species", "genus"])
        self.assertEqual(len(shoot.chosen("")), len(shoot.PAGES))
        with self.assertRaises(SystemExit):
            shoot.chosen("nosuchpage")

    def test_cells_keep_one_row_per_page(self):
        self.assertEqual(shoot.cell("Cite\nthis\tpage "), "Cite this page")
        self.assertEqual(shoot.cell(None), "")

    def test_the_covered_check_compares_the_element_at_the_middle(self):
        self.assertIn("elementFromPoint", shoot.COVERED_JS)
        self.assertIn("#cite", shoot.CONTROLS)


if __name__ == "__main__":
    unittest.main()
