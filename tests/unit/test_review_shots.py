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
        for bad in ({"do": "goto", "path": "/login.do?userName=x"},
                    {"do": "goto", "path": "/login.do?why=download&value=Login"},
                    {"do": "goto", "path": "/loginAs.do"},
                    {"do": "goto", "path": "/login.do/x"},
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
        for path in ("/login.do?userName=a", "/logout.do", "/feedback.do", "/curate.do", "/upload.do", "/util.do?action=x", "/editGeolocale.do"):
            self.assertIsNotNone(sr.may_send("GET", "https://www.antweb.org" + path, site), path)

    def test_public_files_under_web_are_loaded(self):
        # first real run, 2026-12-23: a curator's uploaded picture on the genus page was stopped as a "curator page"
        site = {"www.antweb.org"}
        for path in ("/web/curator/67/Mystrium11-L.jpg", "/web/curator/67/style.css", "/common/admin_style.css",
                     "/web/curator/1/a.PNG", "/web/upload/x.js", "/fonts/login.woff2"):
            self.assertIsNone(sr.may_send("GET", "https://www.antweb.org" + path, site), path)
            self.assertIsNotNone(sr.may_send("POST", "https://www.antweb.org" + path, site), path)
        for path in ("/curate.do", "/web/curator/67/", "/login.do?userName=x.jpg", "/upload.do", "/curatorFiles.do", "/adminAlert.do"):
            self.assertIsNotNone(sr.may_send("GET", "https://www.antweb.org" + path, site), path)

    def test_map_hosts_are_named_and_allowed(self):
        pre = open(os.path.join(ROOT, "web/maps/googleMapPreInclude.jsp"), encoding="utf-8").read()
        draw = open(os.path.join(ROOT, "web/maps/sdk/drawMap.js"), encoding="utf-8").read()
        import re
        hosts = set(re.findall(r"https://(?:\{s\}\.)?([a-z0-9.-]+)/", pre + draw))
        for h in hosts:
            self.assertTrue(any(h == m or h.endswith("." + m) for m in sr.MAP_HOSTS), h + " is not in MAP_HOSTS")
            self.assertIsNone(sr.may_send("GET", "https://%s/x.png" % h, {"www.antweb.org"}))
        self.assertTrue(hosts)

    def test_a_map_is_waited_for_before_its_picture(self):
        for k in ("genus", "species", "specimen", "search_map", "map_four_names", "big_map"):
            self.assertIn(k, sr.MAP_KEYS)
        self.assertIn("leaflet-tile-loaded", sr.MAP_DRAWN_JS)
        self.assertIn("canvas", sr.MAP_DRAWN_JS)
        self.assertIn("MAP NOT DRAWN", SRC)
        steps = dict((k, st) for k, _, st in sr.TASKS)["task_genus_map"]
        self.assertEqual([s["do"] for s in steps], ["goto", "wait_map", "scroll_to", "click", "wait_map"])

    def test_the_picture_of_a_step_comes_after_its_waits(self):
        g = sr.groups([{"do": "goto", "path": "/"}, {"do": "wait_map"}, {"do": "wait_for", "ms": 5}, {"do": "click", "sel": "#a"}])
        self.assertEqual([(s["do"], [w["do"] for w in ws]) for s, ws in g], [("goto", ["wait_map", "wait_for"]), ("click", [])])

    def test_a_missing_control_is_a_note_when_optional_or_before_the_release(self):
        self.assertTrue(sr.missing_is_a_note({"do": "click", "sel": "#x", "optional": True}, "after"))
        self.assertTrue(sr.missing_is_a_note({"do": "click", "sel": "#x"}, "before"))
        self.assertFalse(sr.missing_is_a_note({"do": "click", "sel": "#x"}, "after"))
        self.assertIn("CONTROL NOT PRESENT", SRC)
        # notes alone leave the run green: only failures set the exit code
        self.assertIn("return 1 if s.failed else 0", SRC)
        self.assertNotIn("self.failed.append", SRC.split("if missing_is_a_note(step, self.a.label):", 1)[1].split("else:", 1)[0])
        with self.assertRaises(ValueError):
            sr.check_step({"do": "click", "sel": "#x", "optional": "yes"})

    def test_no_step_clicks_a_pick_list_open(self):
        # a native list opens outside the page and the picture hung (first real run): its choices are listed instead
        for key, _, steps in sr.TASKS:
            for s in steps:
                self.assertFalse(s["do"] == "click" and "select" in s.get("sel", ""), key)
        adm1 = dict((k, st) for k, _, st in sr.TASKS)["task_country_adm1"]
        self.assertEqual([s["do"] for s in adm1], ["goto", "select", "list_options"])

    def test_a_search_on_its_way_is_waited_for_and_the_tunnel_is_named_as_the_site(self):
        self.assertIn('getattr(pg, "_going", False)', SRC)
        self.assertIn("context was destroyed", SRC)
        self.assertIn('headers["Host"] = urlsplit(self.base).netloc', SRC)
        self.assertIn("parts.netloc == urlsplit(origin).netloc", SRC)

    def test_extra_takes_addresses_and_steps(self):
        pages, tasks = sr.parse_extra('["/about.do", [{"do": "goto", "path": "/filters.do"}, {"do": "click", "sel": "#af_submit"}],'
                                      ' {"key": "adm1", "steps": [{"do": "goto", "path": "/adm1.do?name=Diana"}]}]')
        self.assertEqual([(k, p) for k, p, _ in pages], [("extra_1", "/about.do")])
        self.assertEqual([k for k, _, _ in tasks], ["extra_2", "extra_adm1"])
        self.assertEqual(sr.parse_extra(""), ([], []))
        # one bare list of steps is one task
        pages, tasks = sr.parse_extra('[{"do": "goto", "path": "/"}, {"do": "click", "sel": "#x"}]')
        self.assertEqual((pages, len(tasks), len(tasks[0][2])), ([], 1, 2))
        for bad in ('not json', '["/login.do?password=x"]', '["/logout.do"]', '[[{"do": "click", "sel": "#x"}]]', '[[{"do": "goto", "path": "/"}, {"do": "click", "sel": "#fb_send"}]]', '[5]'):
            with self.assertRaises(ValueError, msg=bad):
                sr.parse_extra(bad)


class Widened(unittest.TestCase):
    """23 Dec 2026: the reviewers could not judge the log-in page, Download as a visitor, the Family field, a red-flag
    search, another family, a fallback view, the Advanced search links, a split dot, the Show and From switches, the
    count lines and a search with only unidentified material: the set shows them now."""

    def setUp(self):
        self.pages = dict((k, (p, w)) for k, p, w in sr.PAGES)
        self.tasks = dict((k, (w, st)) for k, w, st in sr.TASKS)
        self.fixed = [k for k, _, _ in sr.FIXED]

    def sels(self, key):
        return [s.get("sel") for s in self.tasks[key][1] if s["do"] in ("click", "type", "fill")]

    def test_the_log_in_page_is_looked_at_and_nothing_else_of_it(self):
        self.assertIn("login", self.fixed)
        path, what = self.pages["login"]
        self.assertEqual(path, "/login.do")
        self.assertIn("Browse", what)
        self.assertIn("free", what)
        site = {"www.antweb.org"}
        for ok in ("/login.do", "/login.do?why=download", "/login.do?why=download&target=%2FadvancedSearch.do%3Fgenus%3DMystrium"):
            sr.check_path(ok)
            self.assertIsNone(sr.may_send("GET", "https://www.antweb.org" + ok, site), ok)
        for bad in ("/login.do?userName=a&password=b", "/login.do?value=Login", "/login.do?why=download&userName=a",
                    "/loginAs.do", "/logout.do", "/login.do;jsessionid=1", "/x/login.do", "/Login.do?userName=a"):
            self.assertIsNotNone(sr.may_send("GET", "https://www.antweb.org" + bad, site), bad)
            with self.assertRaises(ValueError, msg=bad):
                sr.check_path(bad)
        self.assertIn("stopped", sr.may_send("POST", "https://www.antweb.org/login.do", site))
        # no step of any task names a field or a button of that page
        for key, (_, steps) in self.tasks.items():
            for s in steps:
                self.assertIsNone(sr.FORBIDDEN_STEP.search(str(s.get("sel", "")) + str(s.get("text", ""))), key)

    def test_download_as_a_visitor_from_a_search_and_from_a_species_page(self):
        what, steps = self.tasks["task_download_visitor"]
        self.assertIn("Please log in to download specimen records. An AntWeb account is free.", what + " ".join(s.get("see", "") for s in steps))
        gotos = [s["path"] for s in steps if s["do"] == "goto"]
        self.assertEqual(len(gotos), 2)
        self.assertIn("genus=Mystrium", gotos[0])
        self.assertIn("country=Mayotte", gotos[0])
        self.assertIn("output=list", gotos[0])
        self.assertIn("/description.do?", gotos[1])
        self.assertIn("#tb_download", self.sels("task_download_visitor"))
        self.assertEqual(len([s for s in steps if s["do"] == "click"]), 2)

    def test_more_filters_open_and_the_collector_suggestions(self):
        _, steps = self.tasks["task_filters_more"]
        self.assertEqual(steps[0]["path"], "/filters.do")
        self.assertIn("#af_more summary", self.sels("task_filters_more"))
        typed = [s for s in steps if s["do"] == "type"]
        self.assertEqual([(s["sel"], s["text"]) for s in typed], [("#af_coll", "fisher")])
        self.assertIn("Formicidae (ants)", " ".join(s.get("see", "") for s in steps))

    def test_red_flagged_left_out_and_shown(self):
        _, steps = self.tasks["task_red_flags"]
        self.assertEqual(steps[0]["path"], "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&familySearchType=equals&resultRank=specimen&redFlagOption=exclude&method=MaxiWinkler"
                         "&methodSearchType=contains&output=list")
        self.assertEqual(self.sels("task_red_flags"), ["#red_flags_show"])

    def test_another_family_is_offered(self):
        _, steps = self.tasks["task_other_families"]
        self.assertIn("genus=Apis", steps[0]["path"])
        self.assertIn("family=formicidae", steps[0]["path"])
        self.assertEqual(self.sels("task_other_families"), ["#other_families_link"])

    def test_compare_images_in_each_view(self):
        _, steps = self.tasks["task_compare_views"]
        self.assertIn("genus=Mystrium", steps[0]["path"])
        self.assertIn("country=Madagascar", steps[0]["path"])
        self.assertIn("output=compareImages", steps[0]["path"])
        # more than 10 species: the page opens a chooser first (first real run, 23 Dec 2026: the columns never came).
        # The task ticks species with the page's own boxes and presses Compare the chosen species.
        waits = [s.get("sel") for s in steps if s["do"] == "wait_for"]
        self.assertEqual(waits[0], "#ci_chooser input[type=checkbox]")
        clicks = [s for s in steps if s["do"] == "click"]
        ticks = [s for s in clicks if "#ci_chooser .ci_chooser_list input" in s["sel"]]
        self.assertTrue(3 <= len(ticks) <= 10)
        self.assertTrue(all(s.get("shot") is False for s in ticks))
        self.assertEqual(clicks[len(ticks)]["sel"], "#ci_compare_chosen")
        self.assertEqual([s["name"] for s in clicks[len(ticks) + 1:]], ["head", "profile", "dorsal"])
        self.assertLess(steps.index(clicks[len(ticks)]), [s.get("sel") for s in steps].index("#ci_views button"))

    def test_a_split_dot_out_of_view_is_brought_into_view(self):
        # a phone's map showed none of its 38 split dots away from the edge (first real run): the map moves to one
        self.assertIn("setView", sr.SPLIT_DOT_JS)
        self.assertIn("getLatLng", sr.SPLIT_DOT_JS.split("setView", 1)[1])

    def test_the_advanced_search_links_and_a_small_place(self):
        for key in ("task_link_header", "task_link_footer", "task_link_tools"):
            _, steps = self.tasks[key]
            self.assertEqual(steps[-1]["do"], "click", key)
            self.assertIn("/filters.do", steps[-1]["see"], key)
        self.assertIn("country_small", self.fixed)
        self.assertEqual(self.pages["country_small"][0], "/country.do?name=Mayotte")
        self.assertIn("Compare images", self.pages["country_small"][1])

    def test_one_click_on_a_split_dot_and_the_map_on_madagascar(self):
        _, steps = self.tasks["task_map_split_dot"]
        self.assertEqual(steps[0]["path"], dict((k, p) for k, p, _ in sr.FIXED)["map_four_names"])
        self.assertEqual([s["do"] for s in steps].count("click_dot"), 1)
        view = [s for s in steps if s["do"] == "map_view"]
        self.assertEqual(len(view), 1)
        self.assertTrue(-26 < view[0]["lat"] < -11 and 43 < view[0]["lon"] < 51)
        for bad in ({"do": "map_view", "lat": 95, "lon": 0, "zoom": 5}, {"do": "map_view", "lat": 0, "lon": 0},
                    {"do": "map_view", "lat": "x", "lon": 0, "zoom": 5}, {"do": "map_view", "lat": 0, "lon": 0, "zoom": 40}):
            with self.assertRaises(ValueError, msg=str(bad)):
                sr.check_step(bad)
        self.assertIn("antwebMapSplit", SRC)

    def test_the_show_and_from_switches_four_pictures(self):
        _, steps = self.tasks["task_view_images_show"]
        self.assertIn("output=viewImages", steps[0]["path"])
        self.assertIn("country=Madagascar", steps[0]["path"])
        clicks = [s for s in steps if s["do"] == "click"]
        self.assertEqual([s["sel"] for s in clicks], ["#ci_show_one", "#ci_show_all", "#ci_from_search", "#ci_show_one"])
        self.assertEqual(len([s for s in steps if s.get("shot") is not False]), 4)

    def test_the_count_lines_and_only_unidentified_material(self):
        for key in ("search_species", "search_map", "search_field_guide"):
            self.assertIn("count line", self.pages[key][1], key)
        for key, output in (("indet_specimens", "resultRank=specimen&output=list"), ("indet_species", "resultRank=species&output=list"),
                            ("indet_images", "output=viewImages")):
            self.assertIn(key, self.fixed)
            path = self.pages[key][0]
            self.assertIn("genus=Pheidole", path)
            self.assertIn("species=%28indet%29", path)
            self.assertIn("country=Mayotte", path)
            self.assertIn(output, path)

    def test_every_picture_says_what_to_see(self):
        self.assertIn("see", sr.STEP_KEYS)
        self.assertEqual(sr.what_of("the task", {"do": "click", "sel": "#a", "see": "the page"}), "the task: the page")
        self.assertEqual(sr.what_of("the task", {"do": "click", "sel": "#a"}), "the task")
        with self.assertRaises(ValueError):
            sr.check_step({"do": "click", "sel": "#a", "see": 5})

    def test_a_run_stays_under_220_pictures(self):
        self.assertLessEqual(sr.pictures_of(sr.FIXED, sr.TASKS), sr.pictures_of(sr.PAGES, sr.TASKS))
        self.assertLessEqual(sr.pictures_of(sr.PAGES, sr.TASKS), 220)
        self.assertEqual(sr.pictures_of([("a", "/", "x")], [("t", "x", [{"do": "goto", "path": "/", "shot": False}, {"do": "wait_map"},
                                                                         {"do": "click", "sel": "#a"}])]), 4)


class EnterAndBlank(unittest.TestCase):
    """The pictures after Enter in the header box were blank (23 Dec 2026): the server answered with a redirect, the
    browser followed it by itself, past the guard, to the public address, where Cloudflare asked for a check."""

    def test_a_redirect_is_never_handed_to_the_browser(self):
        self.assertEqual(sr.redirect_target(302, {"location": "https://www.antweb.org/country.do?name=Madagascar"},
                                            "https://www.antweb.org/place.do?placeName=Madagascar"),
                         "https://www.antweb.org/country.do?name=Madagascar")
        self.assertEqual(sr.redirect_target(301, {"Location": "description.do?genus=mystrium&rank=genus"},
                                            "https://www.antweb.org/description.do?taxonName=Mystrium"),
                         "https://www.antweb.org/description.do?genus=mystrium&rank=genus")
        self.assertEqual(sr.redirect_target(303, {"location": "/a.do"}, "https://www.antweb.org/x/y.do"), "https://www.antweb.org/a.do")
        self.assertIsNone(sr.redirect_target(200, {"location": "/a.do"}, "https://www.antweb.org/"))
        self.assertIsNone(sr.redirect_target(302, {}, "https://www.antweb.org/"))
        self.assertIsNone(sr.redirect_target(304, {"location": "/a.do"}, "https://www.antweb.org/"))
        page = sr.bounce_page("https://www.antweb.org/country.do?name=Mada\"gascar</script>&x=1")
        self.assertIn("location.replace(", page)
        self.assertIn(sr.BOUNCE_MARK, page)
        self.assertNotIn("</script>&", page)
        self.assertNotIn('Mada"gascar', page)
        # wired in: the guard answers a redirect itself, and never follows more than a few
        guard = SRC.split("def guard(self, route):", 1)[1].split("\n    def settle", 1)[0]
        self.assertIn("redirect_target(", guard)
        self.assertIn("bounce_page(", guard)
        self.assertIn("is_navigation_request()", guard)
        self.assertIn("may_send(", guard.split("redirect_target(", 1)[1])
        self.assertIn("MAX_REDIRECTS", guard)

    def test_every_picture_waits_for_the_page_and_its_heading(self):
        self.assertIn("document.readyState", sr.READY_JS)
        self.assertIn("h1, #search_summary_text", sr.READY_JS)
        self.assertIn(sr.BOUNCE_MARK, sr.READY_JS)
        run = SRC.split("def run_steps(", 1)[1].split("\n    def header_commit", 1)[0]
        self.assertLess(run.index("self.wait_ready(pg"), run.index("self.shot(pg, name"))

    def test_a_blank_picture_is_retaken_once_and_then_marked(self):
        # the two blank pictures of 23 Dec: 8,453 bytes at 1,440 x 900 and 2,745 bytes at 390 x 844
        self.assertTrue(sr.looks_blank(8453, 1440, 900))
        self.assertTrue(sr.looks_blank(2745, 390, 844))
        self.assertTrue(sr.looks_blank(0, 1440, 900))
        # the smallest real pictures of that run, and a tall page that is mostly white
        self.assertFalse(sr.looks_blank(63934, 390, 2400))
        self.assertFalse(sr.looks_blank(77678, 1440, 900))
        self.assertFalse(sr.looks_blank(160000, 1440, 12000))
        run = SRC.split("def run_steps(", 1)[1].split("\n    def header_commit", 1)[0]
        self.assertEqual(run.count("self.retake_if_blank("), 1)
        retake = SRC.split("def retake_if_blank(", 1)[1].split("\n    def ", 1)[0]
        self.assertEqual(retake.count("self.shot("), 1)
        self.assertIn('"blank"', retake)
        self.assertEqual(sr.BLANK, "blank")
        self.assertIn('meta["blank"]', SRC)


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


def _wf(name):
    with open(os.path.join(ROOT, ".github/workflows", name), encoding="utf-8") as f:
        return f.read()


class Workflow(unittest.TestCase):

    def test_it_runs_after_a_successful_deploy_and_cannot_delay_one(self):
        import yaml
        text = _wf("prod-review-shots.yaml")
        wf = yaml.safe_load(text)
        on = wf[True]
        self.assertEqual(on["workflow_run"]["workflows"], ["Deploy"])
        self.assertEqual(on["workflow_run"]["types"], ["completed"])
        self.assertEqual(on["workflow_run"]["branches"], ["master"])
        self.assertIn("workflow_run.conclusion == 'success'", wf["jobs"]["shoot"]["if"])
        for job in wf["jobs"].values():
            self.assertNotEqual(job["concurrency"]["group"], "deploy-production")
            self.assertFalse(job["concurrency"]["cancel-in-progress"])
        # the Deploy workflow itself knows nothing of the pictures: nothing of them can fail or slow a deploy
        self.assertNotIn("review", _wf("deploy.yaml").lower())
        self.assertNotIn("shoot_release", open(os.path.join(ROOT, ".github/scripts/deploy.sh")).read())

    def test_a_reviewer_can_ask_for_one_more_page_or_click(self):
        import yaml
        wf = yaml.safe_load(_wf("prod-review-shots.yaml"))
        for trigger in ("workflow_dispatch", "workflow_call"):
            self.assertEqual(sorted(wf[True][trigger]["inputs"]), ["extra", "label", "only", "route", "scope", "sha"], trigger)
        text = _wf("prod-review-shots.yaml")
        for arg in ('--only "$ONLY"', '--extra "$EXTRA"', '--label "$REVIEW_LABEL"', '--sha "$REVIEW_SHA"', "--changed-file changed.txt"):
            self.assertIn(arg, text)
        # the inputs reach the shell through env, never pasted into the script
        for job in wf["jobs"].values():
            for step in job["steps"]:
                self.assertNotIn("${{ inputs.", step.get("run", ""), step.get("name"))
                self.assertNotIn("${{ github.event.", step.get("run", ""), step.get("name"))

    def test_only_the_publish_job_may_write_and_it_has_no_ssh_secrets(self):
        import yaml
        text = _wf("prod-review-shots.yaml")
        wf = yaml.safe_load(text)
        self.assertEqual(wf["permissions"], {"contents": "read"})
        self.assertNotIn("permissions", wf["jobs"]["shoot"])
        self.assertEqual(wf["jobs"]["publish"]["permissions"], {"contents": "write"})
        shoot, publish = text.split("\n  publish:", 1)
        self.assertNotIn("secrets.", publish)
        self.assertIn("secrets.SSH_PRIVATE_KEY", shoot)
        self.assertIn("rm -f ~/.ssh/id_rsa", shoot)
        self.assertLess(shoot.index("rm -f ~/.ssh/id_rsa"), shoot.index("shoot_release.py --base"))
        self.assertIn("StrictHostKeyChecking=yes", shoot)
        self.assertIn(".github/known_hosts", shoot)
        self.assertIn("x-access-token:${GH_TOKEN}@github.com/${REPO}.git", publish)     # as eyetest.yaml pushes
        self.assertIn("tools/review/publish_release.py", publish)
        self.assertIn("!cancelled()", publish)
        self.assertNotIn("persist-credentials: true", text)

    def test_it_waits_for_antweb_as_the_smoke_run_does(self):
        text = _wf("prod-review-shots.yaml")
        self.assertIn("python3 tests/smoke/prod_smoke.py wait --max-seconds 420", text)
        self.assertIn("-L 18081:127.0.0.1:8081", text)
        self.assertIn("--wait-commit", text)
        self.assertLess(text.index("prod_smoke.py wait"), text.index("shoot_release.py --base"))

    def test_a_branch_can_be_tried_through_the_eyetest_workflow(self):
        import yaml
        wf = yaml.safe_load(_wf("eyetest.yaml"))
        inputs = wf[True]["workflow_dispatch"]["inputs"]
        self.assertEqual(inputs["target"]["options"], ["staging", "production"])
        self.assertEqual(inputs["target"]["default"], "staging")
        for name in ("label", "sha", "scope", "extra", "route", "only"):
            self.assertIn(name, inputs)
        job = wf["jobs"]["production-review"]
        self.assertEqual(job["uses"], "./.github/workflows/prod-review-shots.yaml")
        self.assertEqual(job["if"], "${{ inputs.target == 'production' }}")
        self.assertEqual(job["secrets"], "inherit")
        self.assertEqual(wf["jobs"]["eyetest"]["if"], "${{ inputs.target != 'production' }}")
        self.assertIn("needs.eyetest.result != 'skipped'", wf["jobs"]["publish"]["if"])

    def test_the_runbook_says_where_the_pictures_are_and_how_to_ask_for_more(self):
        with open(os.path.join(ROOT, "docs/runbook.md"), encoding="utf-8") as f:
            text = f.read()
        self.assertIn("## Production review pictures", text)
        section = text.split("## Production review pictures", 1)[1].split("\n## ", 1)[0]
        for part in ("git fetch origin release-shots", "prod-review-shots.yaml", "inputs[extra]", "inputs[label]=before",
                     "newest 10", "index.tsv", "README.md"):
            self.assertIn(part, section, part)
        self.assertNotIn("\u2014", section)


if __name__ == "__main__":
    unittest.main(verbosity=1)
