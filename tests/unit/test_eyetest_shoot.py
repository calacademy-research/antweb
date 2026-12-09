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

    def test_file_numbers_do_not_depend_on_only(self):
        keys = [k for k, _, _ in shoot.PAGES]
        self.assertEqual(shoot.number("species"), keys.index("species") + 1)
        src = open(os.path.join(ROOT, "tools/eyetest/shoot.py")).read()
        self.assertIn("file_name(number(key)", src)
        self.assertNotIn("enumerate(pages", src)

    def test_a_page_without_screenshot_fails_the_run(self):
        src = open(os.path.join(ROOT, "tools/eyetest/shoot.py")).read()
        branch = src.split('"(page failed:', 1)[1].split("if not status", 1)[0]
        self.assertIn("failed.append(name)", branch)

    def test_a_failed_covered_check_is_not_reported_as_a_page_that_did_not_load(self):
        # review of #451: the run's error line said "did not load" for a page that loaded and was photographed
        src = open(os.path.join(ROOT, "tools/eyetest/shoot.py")).read()
        inner = src.split('"(covered check failed:', 1)[1].split('"(page failed:', 1)[0]
        self.assertIn("unchecked.append(name)", inner)
        self.assertNotIn("failed.append(name)", inner)
        self.assertIn("covered check failed on", src)

    def test_publish_does_nothing_when_the_run_made_no_screenshots(self):
        # review of #451: an eyetest job that fails before its first screenshot uploads no artifact; the download
        # step then failed and the run showed two red jobs
        wf = open(os.path.join(ROOT, ".github/workflows/eyetest.yaml")).read()
        publish = wf.split("\n  publish:", 1)[1]
        self.assertIn("continue-on-error: true", publish)
        self.assertIn("steps.shots.outcome == 'success'", publish)

    def test_controls_below_the_first_screen_are_checked(self):
        self.assertIn("scrollIntoView", shoot.COVERED_JS)
        self.assertNotIn("x >= innerWidth || y >= innerHeight) continue", shoot.COVERED_JS)

    def test_own_queue_so_no_waiting_e2e_run_is_cancelled(self):
        wf = open(os.path.join(ROOT, ".github/workflows/eyetest.yaml")).read()
        e2e = open(os.path.join(ROOT, ".github/workflows/e2e.yaml")).read()
        self.assertIn("group: e2e-", e2e)
        self.assertNotIn("group: e2e-", wf)
        self.assertIn("group: eyetest-", wf)

    def test_screenshots_reach_a_branch_from_a_job_without_secrets(self):
        # 2026-12-08: the reviewer's session cannot download a run's artifact; it can fetch a branch.
        wf = open(os.path.join(ROOT, ".github/workflows/eyetest.yaml")).read()
        shoot_job, publish = wf.split("\n  publish:", 1)
        self.assertIn("contents: read", shoot_job)
        self.assertNotIn("contents: write", shoot_job)
        self.assertIn("contents: write", publish)
        self.assertNotIn("secrets.", publish)
        self.assertNotIn("actions/checkout", publish, "runs no code of the repository")
        self.assertIn("eyetest-shots", publish)

    def test_the_screenshot_is_taken_before_the_covered_check_scrolls(self):
        src = open(os.path.join(ROOT, "tools/eyetest/shoot.py")).read()
        self.assertLess(src.index("pg.screenshot("), src.index("pg.evaluate(COVERED_JS"))

    def test_publish_job_runs_only_with_screenshots_and_in_its_own_queue(self):
        # Review of #449: with always() the job ran after a cancel or with no artifact and failed a second time;
        # two runs' publish jobs could finish in the wrong order and leave the older screenshots on the branch.
        wf = open(os.path.join(ROOT, ".github/workflows/eyetest.yaml")).read()
        publish = wf.split("\n  publish:", 1)[1]
        self.assertNotIn("if: always()", publish)
        self.assertIn("!cancelled()", publish)
        self.assertIn("group: eyetest-publish", publish)
        self.assertIn("cancel-in-progress: false", publish)
        self.assertIn("git diff --cached --quiet", publish)
        self.assertIn("branch eyetest-shots", wf.split("\non:", 1)[0], "the header says where the screenshots go")

    def test_a_failed_covered_check_is_not_called_a_failed_page(self):
        src = open(os.path.join(ROOT, "tools/eyetest/shoot.py")).read()
        self.assertIn("(covered check failed:", src)

    def test_pages_whose_open_div_was_closed_are_on_the_list(self):
        keys = [k for k, _, _ in shoot.PAGES]
        for key in ("cite", "endemic", "map", "introduced"):
            self.assertIn(key, keys)

    def test_cells_keep_one_row_per_page(self):
        self.assertEqual(shoot.cell("Cite\nthis\tpage "), "Cite this page")
        self.assertEqual(shoot.cell(None), "")

    def test_the_covered_check_compares_the_element_at_the_middle(self):
        self.assertIn("elementFromPoint", shoot.COVERED_JS)
        self.assertIn("#cite", shoot.CONTROLS)


if __name__ == "__main__":
    unittest.main()
