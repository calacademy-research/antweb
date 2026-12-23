#!/usr/bin/env python3
"""tools/review/shoot_release.py without a browser: the fixed set, the tasks, the choice of pages for a release's
changed files, the reviewer's extra pages and clicks, the file names.

Run: python3 tests/unit/test_review_shots.py   (also in .github/workflows/tests.yaml)
"""
import importlib.util
import json
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
spec = importlib.util.spec_from_file_location("shoot_release", os.path.join(ROOT, "tools/review/shoot_release.py"))
sr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sr)
with open(os.path.join(ROOT, "tools/review/shoot_release.py"), encoding="utf-8") as _f:
    SRC = _f.read()

USERS = {
    "common/antweb-defs.jsp": {"taxonPage.jsp", "specimen.jsp", "search/filters.jsp", "curate/curate.jsp"},
    "layouts/layout.jsp": {"common/antweb-defs.jsp"},
    "common/responsive.css": {"layouts/layout.jsp"},
    "taxonPage-body.jsp": {"taxonPage.jsp"},
    "search/filters-body.jsp": {"search/filters.jsp"},
    "curate/curate-body.jsp": {"curate/curate.jsp"},
    "maps/sdk/drawMap.js": {"maps/googleMapInclude.jsp"},
    "maps/googleMapInclude.jsp": {"taxonPage-body.jsp", "specimen.jsp"},
}
BY_JSP = {"taxonPage.jsp": {"/description"}, "specimen.jsp": {"/specimen"}, "search/filters.jsp": {"/filters"},
          "curate/curate.jsp": {"/curate"}}
BY_CLASS = {"org.calacademy.antweb.BrowseAction": {"/description", "/images"},
            "org.calacademy.antweb.curate.CurateAction": {"/curate"}}


def mapped(files, limit=sr.MAX_CHANGED_PAGES):
    return sr.pages_for_changed(files, USERS, BY_JSP, BY_CLASS, limit=limit)


class Pages(unittest.TestCase):

    def test_the_fixed_set_is_the_one_brian_named(self):
        keys = [k for k, _, _ in sr.FIXED]
        for k in ("home", "genus", "species", "specimen", "country", "search_specimens", "search_species",
                  "search_images", "search_map", "search_compare", "search_field_guide", "compare_codes", "map_four_names"):
            self.assertIn(k, keys)
        paths = dict((k, p) for k, p, _ in sr.FIXED)
        self.assertIn("genus=mystrium", paths["genus"])
        self.assertIn("species=rogeri", paths["species"])
        self.assertIn("casent0172015", paths["specimen"])
        self.assertIn("Madagascar", paths["country"])
        for k in ("search_specimens", "search_species", "search_images", "search_map", "search_compare", "search_field_guide"):
            self.assertIn("genus=Mystrium", paths[k])
            self.assertIn("country=Madagascar", paths[k])
        self.assertEqual(sr.CODES[0], "CASENT0172015")
        self.assertEqual(sr.CODES[-1], "CASENT0172028")
        self.assertEqual(len(sr.CODES), 14)
        for name in ("rogeri", "mysticum", "camillae", "voeltzkowi"):
            self.assertIn("Mystrium+" + name, paths["map_four_names"])

    def test_keys_are_unique_and_every_address_is_a_visitor_page(self):
        keys = [k for k, _, _ in sr.PAGES] + [k for k, _, _ in sr.TASKS]
        self.assertEqual(len(keys), len(set(keys)))
        for _, path, what in sr.PAGES:
            sr.check_path(path)
            self.assertTrue(what)

    def test_desktop_and_phone_full_page_with_a_height_cap(self):
        self.assertEqual([(n, w) for n, w, _ in sr.WIDTHS], [("desktop", 1440), ("phone", 390)])
        self.assertEqual(sr.MAX_HEIGHT, 12000)
        src = SRC
        self.assertIn("full_page=True", src)
        self.assertIn("cut at", src)

    def test_file_names(self):
        self.assertEqual(sr.file_name("home", "desktop"), "fixed-home-desktop.jpg")
        self.assertEqual(sr.file_name("filters", "phone"), "changed-filters-phone.jpg")
        self.assertEqual(sr.file_name("task_box_genus", "phone", 2, "enter"), "task-task_box_genus-02-enter-phone.jpg")
        self.assertEqual(sr.file_name("extra_1", "desktop"), "extra-extra_1-desktop.jpg")
        with self.assertRaises(ValueError):
            sr.file_name("../x", "desktop")

    def test_cell_keeps_a_row_on_one_line(self):
        self.assertEqual(sr.cell("a\tb\nc"), "a b c")


class Tasks(unittest.TestCase):

    def test_brians_tasks_are_all_there(self):
        keys = [k for k, _, _ in sr.TASKS]
        for k in ("task_places_typed", "task_places_example", "task_country_adm1", "task_specimens_to_species",
                  "task_box_genus", "task_box_country", "task_box_genus_country", "task_box_code",
                  "task_classic_compare", "task_genus_map", "task_compare_zoom", "task_view_images_show"):
            self.assertIn(k, keys)
        typed = {k: [s.get("text") for s in steps if s["do"] == "type"] for k, _, steps in sr.TASKS}
        self.assertEqual(typed["task_box_genus"], ["Mystrium"])
        self.assertEqual(typed["task_box_country"], ["Madagascar"])
        self.assertEqual(typed["task_box_genus_country"], ["Mystrium Madagascar"])
        self.assertEqual(typed["task_box_code"], ["CASENT0172015"])

    def test_every_task_starts_with_a_page_and_every_step_is_allowed(self):
        for key, what, steps in sr.TASKS:
            self.assertEqual(steps[0]["do"], "goto", key)
            self.assertTrue(what)
            names = [s.get("name") for s in steps if s.get("name")]
            self.assertEqual(len(names), len(set(names)), key)
            for s in steps:
                sr.check_step(s)

    def test_a_step_cannot_sign_in_send_feedback_or_touch_a_captcha(self):
        for bad in ({"do": "goto", "path": "/login.do"},
                    {"do": "goto", "path": "/curate.do"},
                    {"do": "goto", "path": "https://example.org/"},
                    {"do": "goto", "path": "//example.org/"},
                    {"do": "click", "sel": "#feedback_send"},
                    {"do": "click", "sel": "button:has-text('Send feedback')"},
                    {"do": "fill", "sel": "input[type=password]", "text": "x"},
                    {"do": "fill", "sel": "#x", "text": "my password"},
                    {"do": "click", "sel": ".cf-turnstile"},
                    {"do": "click", "sel": "a[href*='login']"},
                    {"do": "post", "path": "/x.do"},
                    {"do": "click"},
                    {"do": "click", "sel": "#a", "method": "POST"},
                    {"do": "drag", "sel": "#a", "from": [0, 2], "to": [1, 1]},
                    {"do": "wait_for"}):
            with self.assertRaises(ValueError, msg=str(bad)):
                sr.check_step(bad)

    def test_only_get_leaves_the_browser(self):
        site = {"www.antweb.org"}
        self.assertIsNone(sr.may_send("GET", "https://www.antweb.org/description.do?genus=mystrium", site))
        self.assertIsNone(sr.may_send("GET", "https://tile.openstreetmap.org/1/1/1.png", site))
        self.assertIsNone(sr.may_send("GET", "data:image/png;base64,AAAA", site))
        for method in ("POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS"):
            self.assertIn("stopped", sr.may_send(method, "https://www.antweb.org/advancedSearch.do", site))
            self.assertIn("stopped", sr.may_send(method, "https://elsewhere.example/collect", site))
        for path in ("/login.do", "/logout.do", "/feedback.do", "/curate.do", "/upload.do", "/util.do?action=x", "/editGeolocale.do"):
            self.assertIsNotNone(sr.may_send("GET", "https://www.antweb.org" + path, site), path)

    def test_extra_takes_addresses_and_steps(self):
        pages, tasks = sr.parse_extra('["/about.do", [{"do": "goto", "path": "/filters.do"}, {"do": "click", "sel": "#af_submit"}],'
                                      ' {"key": "adm1", "steps": [{"do": "goto", "path": "/adm1.do?name=Diana"}]}]')
        self.assertEqual([(k, p) for k, p, _ in pages], [("extra_1", "/about.do")])
        self.assertEqual([k for k, _, _ in tasks], ["extra_2", "extra_adm1"])
        self.assertEqual(sr.parse_extra(""), ([], []))
        # one bare list of steps is one task
        pages, tasks = sr.parse_extra('[{"do": "goto", "path": "/"}, {"do": "click", "sel": "#x"}]')
        self.assertEqual((pages, len(tasks), len(tasks[0][2])), ([], 1, 2))
        for bad in ('not json', '["/login.do"]', '[[{"do": "click", "sel": "#x"}]]', '[[{"do": "goto", "path": "/"}, {"do": "click", "sel": "#fb_send"}]]', '[5]'):
            with self.assertRaises(ValueError, msg=bad):
                sr.parse_extra(bad)


class Changed(unittest.TestCase):

    def test_a_body_jsp_maps_to_its_page(self):
        r = mapped(["web/search/filters-body.jsp"])
        self.assertEqual(r["keys"], ["filters"])
        self.assertEqual(r["why"]["filters"], ["web/search/filters-body.jsp"])

    def test_a_script_maps_to_every_page_that_loads_it(self):
        r = mapped(["web/maps/sdk/drawMap.js"])
        for k in ("genus", "species", "specimen", "subfamily"):
            self.assertIn(k, r["keys"])
        self.assertNotIn("filters", r["keys"])

    def test_a_shared_file_maps_to_all_pages_capped_and_the_cap_is_told(self):
        r = mapped(["web/common/responsive.css"], limit=1)
        for k in ("genus", "species", "specimen"):      # the fixed set never counts towards the cap
            self.assertIn(k, r["keys"])
        self.assertIn("subfamily", r["keys"])
        self.assertIn("filters", r["cut"])
        self.assertNotIn("filters", r["keys"])
        src = SRC
        self.assertIn("Left out:", src)

    def test_an_action_class_maps_to_its_pages(self):
        r = mapped(["src/org/calacademy/antweb/BrowseAction.java"])
        for k in ("genus", "species", "subfamily", "images"):
            self.assertIn(k, r["keys"])
        self.assertNotIn("specimen", r["keys"])

    def test_search_code_maps_to_the_search_views(self):
        r = mapped(["src/org/calacademy/antweb/search/Adm1Options.java"])
        self.assertIn("search_species", r["keys"])
        self.assertIn("filters", r["keys"])
        self.assertNotIn("home", r["keys"])

    def test_an_unknown_class_maps_to_every_page(self):
        r = sr.pages_for_changed(["src/org/calacademy/antweb/Formatter.java"], USERS, BY_JSP, BY_CLASS, limit=100)
        self.assertEqual(r["keys"], [k for k, _, _ in sr.PAGES])

    def test_tests_docs_and_tools_show_on_no_page(self):
        r = mapped(["docs/runbook.md", "tests/unit/test_x.py", ".github/workflows/tests.yaml", "tools/review/shoot_release.py", "README.md"])
        self.assertEqual((r["keys"], r["unmapped"]), ([], []))
        self.assertEqual(len(r["not_shown"]), 5)

    def test_a_curator_page_is_named_not_shot(self):
        r = mapped(["web/curate/curate-body.jsp", "src/org/calacademy/antweb/curate/CurateAction.java"])
        self.assertEqual(r["keys"], [])
        self.assertEqual([f for f, _ in r["unmapped"]], ["web/curate/curate-body.jsp", "src/org/calacademy/antweb/curate/CurateAction.java"])
        self.assertIn("/curate.do", r["unmapped"][0][1])

    def test_with_the_repository_itself(self):
        r = sr.changed_pages(["web/search/filters-body.jsp"])
        self.assertEqual(r["keys"], ["filters"])
        r = sr.changed_pages(["web/search/compareImages-body.jsp"])
        self.assertIn("search_compare", r["keys"])
        self.assertIn("compare_codes", r["keys"])
        r = sr.changed_pages(["web/layouts/layout.jsp"])
        self.assertEqual(len(r["keys"]), len(sr.FIXED) + min(sr.MAX_CHANGED_PAGES, len(sr.OTHER)))
        r = sr.changed_pages(["web/common/responsive.css"])
        self.assertIn("home", r["keys"])
        r = sr.changed_pages(["src/org/calacademy/antweb/search/SearchAction.java"])
        self.assertIn("search_specimens", r["keys"])
        self.assertNotIn("home", r["keys"])

    def test_it_uses_the_include_graph_of_the_jsp_compile_check(self):
        src = SRC
        self.assertIn("jsp_to_compile.static_includers(", src)


class Plan(unittest.TestCase):

    def test_all_is_fixed_set_changed_pages_and_tasks(self):
        pages, tasks = sr.plan("all", "", ["home", "filters"])
        self.assertEqual([k for k, _, _ in pages], [k for k, _, _ in sr.FIXED] + ["filters"])
        self.assertEqual(len(tasks), len(sr.TASKS))

    def test_changed_is_only_the_changed_pages(self):
        pages, tasks = sr.plan("changed", "", ["home", "filters"])
        self.assertEqual(([k for k, _, _ in pages], tasks), (["home", "filters"], []))

    def test_only_picks_pages_and_tasks_and_refuses_unknown_keys(self):
        pages, tasks = sr.plan("all", "about, task_box_code", ["filters"])
        self.assertEqual(([k for k, _, _ in pages], [k for k, _, _ in tasks]), (["about"], ["task_box_code"]))
        with self.assertRaises(SystemExit):
            sr.plan("all", "nosuchpage", [])

    def test_extra_is_added_and_can_stand_alone(self):
        ep, et = sr.parse_extra('["/about.do"]')
        pages, tasks = sr.plan("extra", "", ["filters"], ep, et)
        self.assertEqual(([k for k, _, _ in pages], tasks), (["extra_1"], []))

    def test_before_and_after_are_told_apart_by_the_header_commit(self):
        self.assertTrue(sr.same_commit("abc1234", "abc1234def0"))
        self.assertFalse(sr.same_commit("abc1234", "fff1234def0"))
        self.assertFalse(sr.same_commit("", "abc1234"))
        self.assertFalse(sr.same_commit("(not read: x)", "abc1234"))
        src = SRC
        self.assertIn("NOT BEFORE PICTURES", src)


if __name__ == "__main__":
    unittest.main(verbosity=1)
