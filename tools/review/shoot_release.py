#!/usr/bin/env python3
"""shoot_release.py: pictures of production before and after a release, for the review team.

Why: Brian Fisher, 2026-12-23 ("Production review after every release"): after each production deploy a real browser
opens AntWeb as a visitor and takes full-page pictures at desktop and phone width of
  a. a fixed set (home, a genus, a species, a specimen, a country and a small one, the views of one search with their
     count lines, Compare images, a map, the log-in page, a search with only unidentified material);
  b. the pages the release changed and every other page that uses the changed code (pages_for_changed);
  c. the tasks a visitor does, clicked through with a picture after each step (TASKS).
The same pages are taken before the deploy, so the reviewers (claude/review-team.md: task tester, consistency
auditor, layout critic) compare before and after. They get the pictures and the tasks, not the code.

    python3 tools/review/shoot_release.py --base https://www.antweb.org --label after --sha <merge commit> \
        --changed-file changed.txt --out shots [--only home,task_header_box] [--extra '["/about.do"]'] [--scope changed]

READ-ONLY towards production: a visitor without login. Only GET requests leave the browser for the site (any other
method is stopped before it is sent, and listed in index.tsv), no step may name a login, the Feedback dialog's Send,
a password field or a CAPTCHA (check_step), and addresses that sign in or write are refused (FORBIDDEN_PATH). The
log-in page is only looked at (LOGIN_VIEW: /login.do alone or with why= and target=, where a visitor's Download
lands); none of its fields or buttons can be named by a step.

Every picture waits for the page (READY_JS: loaded, and a visible h1 or the count line of a search). A picture that
is nearly all white is taken once more and then marked "blank" in index.tsv. A redirect of the site is answered by
the guard itself (redirect_target, bounce_page): a browser follows a redirect past the guard, to the public address,
where Cloudflare asks for a check (the blank pictures after Enter in the header box, 23 Dec 2026).
tests/unit/test_review_shots_read_only.py guards this; tests/unit/test_review_shots.py tests the pure parts.

Run by .github/workflows/prod-review-shots.yaml (and, to try a branch, by eyetest.yaml with target=production).
Output: JPEG files (quality 80; a page taller than MAX_HEIGHT px is cut there and index.tsv says so), index.tsv
(one line a picture) and meta.json (what was asked, which commit the header showed, what was not covered).
"""
import argparse
import datetime as dt
import json
import os
import posixpath
import re
import sys
import time
import xml.etree.ElementTree as ET
from urllib.parse import parse_qsl, urljoin, urlsplit

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools", "ci"))
import jsp_to_compile  # noqa: E402  (the include graph of the JSP compile check)

WIDTHS = [("desktop", 1440, 900), ("phone", 390, 844)]
MAX_HEIGHT = 12000        # px: a taller page is cut here (index.tsv column "note")
JPEG_QUALITY = 80
MAX_CHANGED_PAGES = 20    # pages shot for the changed files, beyond the fixed set (the cap is printed and in meta.json)

_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
MYSTRIUM_MG = _SEARCH + "&genus=Mystrium&genusSearchType=equals&country=Madagascar"
CODES = ["CASENT01720%02d" % n for n in range(15, 29)]          # CASENT0172015 .. CASENT0172028
CODE_SEARCH = _SEARCH + "&resultRank=specimen&specimenCodeSearchType=equals&specimenCode=" + "%0D%0A".join(CODES)
MYSTRIUM_YT = _SEARCH + "&genus=Mystrium&genusSearchType=equals&country=Mayotte"
# Only unidentified material: every specimen is a "(indet)", which is never a species (docs/definitions.md).
INDET_YT = _SEARCH + "&genus=Pheidole&genusSearchType=equals&species=%28indet%29&speciesSearchType=equals&country=Mayotte"
_FAMILY = _SEARCH + "&familySearchType=equals&resultRank=specimen"
RED_FLAGS = _FAMILY + "&redFlagOption=exclude&method=MaxiWinkler&methodSearchType=contains&output=list"
APIS = _FAMILY + "&genus=Apis&genusSearchType=equals&output=list"
FOUR_NAMES = _SEARCH + "&searchType=equals&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+camillae%0AMystrium+voeltzkowi"

# The fixed set: (key, address, what a visitor should see). Shot for every release.
FIXED = [
    ("home", "/", "home page: search box, AntWeb in numbers, recent images"),
    ("genus", "/description.do?genus=mystrium&rank=genus", "genus page Mystrium: overview, small map, species"),
    ("species", "/description.do?genus=mystrium&species=rogeri&rank=species", "species page Mystrium rogeri: images, map"),
    ("specimen", "/specimen.do?code=casent0172015", "specimen page CASENT0172015: images, data, map"),
    ("country", "/country.do?name=Madagascar", "country page Madagascar: numbers and lists"),
    ("search_specimens", MYSTRIUM_MG + "&resultRank=specimen&output=list", "search Mystrium in Madagascar: Specimens"),
    ("search_species", MYSTRIUM_MG + "&resultRank=species&output=list", "the same search: Species list, with its count line"),
    ("search_images", MYSTRIUM_MG + "&resultRank=specimen&output=viewImages", "the same search: View images"),
    ("search_map", MYSTRIUM_MG + "&resultRank=specimen&output=mapSpecimen", "the same search: Map, with its count line"),
    ("search_compare", MYSTRIUM_MG + "&resultRank=specimen&output=compareImages", "the same search: Compare images"),
    ("search_field_guide", MYSTRIUM_MG + "&resultRank=specimen&output=fieldGuide", "the same search: Field guide, with its count line"),
    ("compare_codes", CODE_SEARCH + "&output=compareImages", "Compare images of 14 pasted codes, in the pasted order"),
    ("map_four_names", FOUR_NAMES + "&resultRank=specimen&output=mapSpecimen", "map of four Mystrium species, one colour each"),
    # 23 Dec 2026: what the reviewers could not judge from the first sets
    ("login", "/login.do", "log-in page: no \"Browse\" button; the sentence that an AntWeb account is free"),
    ("country_small", "/country.do?name=Mayotte", "a small place, Mayotte: its tools, \"View images\" and \"Compare images\""),
    ("indet_specimens", INDET_YT + "&resultRank=specimen&output=list",
     "only unidentified material, Pheidole (indet) in Mayotte: Specimens, count line (specimens, no species)"),
    ("indet_species", INDET_YT + "&resultRank=species&output=list", "the same search: Species list, count line"),
    ("indet_images", INDET_YT + "&resultRank=specimen&output=viewImages", "the same search: View images, count line"),
]

# Other page types: shot when the release changed them or code they use (pages_for_changed), or asked with --only.
OTHER = [
    ("subfamily", "/description.do?subfamily=amblyoponinae&rank=subfamily", "subfamily page"),
    ("images", "/images.do?genus=mystrium&species=rogeri&rank=species", "species images page"),
    ("browse", "/browse.do?genus=mystrium&species=rogeri&rank=species", "specimens of a species"),
    ("adm1", "/adm1.do?name=Diana&country=Madagascar", "adm1 page"),
    ("bioregion", "/bioregion.do?name=Malagasy", "bioregion page"),
    ("genus_list", "/taxonomicPage.do?rank=genus&countryName=Madagascar", "genus list of a country"),
    ("species_list", "/taxonomicPage.do?rank=species&countryName=Comoros", "species list of a country"),
    ("museum", "/museum.do?code=CASC", "museum page"),
    ("filters", "/filters.do", "All filters page"),
    ("classic_search", "/advSearch.do", "classic search form"),
    ("view_images_codes", CODE_SEARCH + "&output=viewImages", "View images of 14 pasted codes"),
    ("big_map", "/bigMap.do?specimen=casent0172015", "map page of a specimen"),
    ("big_picture", "/bigPicture.do?name=casent0172015&shot=h&number=1", "one image, large"),
    ("statistics", "/statsPage.do", "statistics page"),
    ("imaging", "/imagingProgress.do", "imaging progress page"),
    ("about", "/about.do", "about page"),
    ("api", "/api.do", "API page"),
    ("cite", "/citing_antweb.jsp", "How to cite AntWeb"),
    ("endemic", "/endemic.do?geolocaleId=1", "endemic species of a place"),
    ("introduced", "/introduced.do?bioregionName=Malagasy", "introduced species of a bioregion"),
    ("daily_update", "/dailyUpdate.do", "Daily update page"),
    ("not_found", "/description.do?genus=nosuchgenusxyz&rank=genus", "a name AntWeb does not have"),
]
PAGES = FIXED + OTHER

HEADER_BOX = ".smart_box .smart_box_input"

# Pages whose map must be drawn before the picture (a page of another key with a map is waited for too, but an
# undrawn map there is a note, not a failure).
MAP_KEYS = {"genus", "species", "specimen", "search_map", "map_four_names", "big_map"}
# The hosts a map needs besides AntWeb: the Leaflet library (web/maps/googleMapPreInclude.jsp) and the tiles
# (web/maps/sdk/drawMap.js). Only GET requests go there, as anywhere.
MAP_HOSTS = ("unpkg.com", "tile.openstreetmap.org", "server.arcgisonline.com")
# Drawn: Leaflet made the map, at least one tile arrived, and the dots are there (a canvas, or markers).
MAP_DRAWN_JS = """() => {
  const maps = [...document.querySelectorAll('.leaflet-container')].filter(m => m.getBoundingClientRect().width > 0);
  return maps.length > 0 && maps.every(m => m.querySelector('.leaflet-tile-loaded')
      && m.querySelector('canvas, .leaflet-marker-icon, .leaflet-interactive'));
}"""
HAS_MAP_JS = "() => !!document.querySelector('.leaflet-container') || !!document.querySelector('script[src*=\"drawMap.js\"]')"
# Files any visitor's page loads (a curator's uploaded picture is /web/curator/67/x.jpg): never an action.
STATIC_FILE = re.compile(r"(?i)\.(jpe?g|png|gif|svg|webp|ico|css|js|map|woff2?|ttf|eot|otf|json|txt|pdf)$")


def _box(text):
    """Type into the header box, then Enter: a picture of the suggestions and one of where Enter leads."""
    return [{"do": "goto", "path": "/"},
            {"do": "type", "sel": HEADER_BOX, "text": text, "name": "typed"},
            {"do": "press", "sel": HEADER_BOX, "key": "Enter", "name": "enter"}]


# Brian's tasks (claude/visual-check-before-merge.md), each a list of steps a visitor does. A picture is taken after
# every step except wait_for (and steps with "shot": false). A reviewer asks for another click with --extra.
TASKS = [
    ("task_places_typed", "All filters: Comoros and Mayotte typed on one line, as a species list", [
        {"do": "goto", "path": "/filters.do"},
        {"do": "fill", "sel": "#af_places", "text": "Comoros, Mayotte", "name": "typed"},
        {"do": "click", "sel": "#af_views label:has(input[value='speciesList'])", "name": "species_list_chosen"},
        {"do": "click", "sel": "#af_submit", "name": "search"},
    ]),
    ("task_places_example", "All filters: the example Species of Comoros and Mayotte, then Search", [
        {"do": "goto", "path": "/filters.do"},
        {"do": "click", "sel": "#af_examples .af_example >> nth=0", "name": "example"},
        {"do": "click", "sel": "#af_submit", "name": "search"},
    ]),
    ("task_country_adm1", "All filters: choose country Madagascar, then open the Adm1 list", [
        {"do": "goto", "path": "/filters.do"},
        {"do": "select", "sel": "#af_form select[name='country']", "value": "Madagascar", "name": "country"},
        # a pick list opens outside the page, where no picture reaches (a click on it made the picture hang,
        # 2026-12-23): its choices are written into index.tsv, next to a picture of the form
        {"do": "list_options", "sel": "#af_form select[name='adm1']", "name": "adm1_choices"},
    ]),
    ("task_specimens_to_species", "From a specimen result to the species list of the same search", [
        {"do": "goto", "path": MYSTRIUM_MG + "&resultRank=specimen&output=list"},
        {"do": "click", "sel": "#tb_species", "name": "species_list"},
    ]),
    ("task_box_genus", "Header box: Mystrium", _box("Mystrium")),
    ("task_box_country", "Header box: Madagascar", _box("Madagascar")),
    ("task_box_genus_country", "Header box: Mystrium Madagascar", _box("Mystrium Madagascar")),
    ("task_box_code", "Header box: CASENT0172015", _box("CASENT0172015")),
    ("task_classic_compare", "Classic search form: two names, Compare images", [
        {"do": "goto", "path": "/advSearch.do"},
        {"do": "fill", "sel": "#adv_list_name", "text": "Mystrium rogeri\nMystrium mysticum", "name": "names"},
        {"do": "click", "sel": "#adv_submit_bar label:has(input[value='compareImages']) span", "name": "compare_chosen"},
        {"do": "click", "sel": "#adv_search_button", "name": "search"},
    ]),
    ("task_genus_map", "Genus page Adetomyrma: the small map, then Enlarge Map", [
        {"do": "goto", "path": "/description.do?genus=adetomyrma&rank=genus"},
        {"do": "wait_map"},
        {"do": "scroll_to", "sel": ".leaflet-container", "name": "small_map", "viewport": True},
        {"do": "click", "sel": "a:has-text('Enlarge Map') >> nth=0", "name": "enlarge_map"},
        {"do": "wait_map"},
    ]),
    ("task_compare_zoom", "Compare images: Zoom all to one part, then drag a box on the first image", [
        {"do": "goto", "path": _SEARCH + "&resultRank=specimen&output=compareImages&searchType=equals"
                               "&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+voeltzkowi"},
        {"do": "wait_for", "sel": "#compare_images .ci_tile img"},
        {"do": "click", "sel": "#ci_zoom", "name": "zoom_button"},
        {"do": "drag", "sel": "#compare_images .ci_tile img >> nth=0", "from": [0.3, 0.3], "to": [0.6, 0.6], "name": "box_drawn"},
    ]),
    ("task_view_images_show", "View images of Mystrium in Madagascar: the Show and From switches", [
        {"do": "goto", "path": MYSTRIUM_MG + "&resultRank=specimen&output=viewImages", "shot": False},
        {"do": "click", "sel": "#ci_show_one", "name": "one_all_antweb", "see": "Show: One per species; From: All of AntWeb"},
        {"do": "click", "sel": "#ci_show_all", "name": "all_all_antweb", "see": "Show: All specimens; From: All of AntWeb"},
        {"do": "click", "sel": "#ci_from_search", "name": "all_this_search", "see": "Show: All specimens; From: This search"},
        {"do": "click", "sel": "#ci_show_one", "name": "one_this_search", "see": "Show: One per species; From: This search"},
    ]),
    # 23 Dec 2026: what the reviewers could not judge from the first sets
    ("task_download_visitor", "Download as a visitor", [
        {"do": "goto", "path": MYSTRIUM_YT + "&resultRank=specimen&output=list", "shot": False},
        {"do": "click", "sel": "#tb_download", "name": "from_search",
         "see": "from a search result (Mystrium in Mayotte): the log-in page with \"Please log in to download specimen records. "
                "An AntWeb account is free.\""},
        {"do": "goto", "path": "/description.do?genus=mystrium&species=rogeri&rank=species", "shot": False},
        {"do": "click", "sel": "a[title^='A tab-delimited file of the specimens of this taxon']", "name": "from_species",
         "see": "from the species page Mystrium rogeri: the same log-in page and sentence"},
    ]),
    ("task_filters_more", "All filters", [
        {"do": "goto", "path": "/filters.do", "shot": False},
        {"do": "click", "sel": "#af_more summary", "name": "more_open",
         "see": "More filters opened: the Family field shows \"Formicidae (ants)\""},
        {"do": "type", "sel": "#af_coll", "text": "fisher", "name": "collector_typed",
         "see": "\"fisher\" typed under Collected by: the suggestions, a number beside each"},
        {"do": "wait_for", "sel": "#af_coll_suggest .af_suggest_item", "optional": True},
    ]),
    ("task_red_flags", "A search that leaves red-flagged specimens out (ants collected by MaxiWinkler)", [
        {"do": "goto", "path": RED_FLAGS, "see": "the line \"N red-flagged specimens not shown: show them.\""},
        {"do": "click", "sel": "#red_flags_show", "name": "shown", "see": "after \"show them\": the red-flagged rows are marked"},
    ]),
    ("task_other_families", "A search for ants that finds only another family (genus Apis)", [
        {"do": "goto", "path": APIS, "see": "\"No ants found. N specimens in other families match: show them.\""},
        {"do": "click", "sel": "#other_families_link", "name": "shown", "see": "after \"show them\": the specimens of the other family"},
    ]),
    ("task_compare_views", "Compare images of Mystrium in Madagascar, view by view; where a species lacks the view, "
                           "its column says which view stands in (\"Ventral view\", \"Field view\", \"Other view\")", [
        # more than 10 species with images: the page opens a chooser first, not the columns
        {"do": "goto", "path": MYSTRIUM_MG + "&resultRank=specimen&output=compareImages", "name": "chooser",
         "see": "the chooser: tick up to 10 species"},
        {"do": "wait_for", "sel": "#ci_chooser input[type=checkbox]"},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=0", "name": "tick_1", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=1", "name": "tick_2", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=2", "name": "tick_3", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=3", "name": "tick_4", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=4", "name": "tick_5", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=5", "name": "tick_6", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=6", "name": "tick_7", "shot": False},
        {"do": "click", "sel": "#ci_chooser .ci_chooser_list input[type=checkbox] >> nth=7", "name": "tick_8", "shot": False},
        {"do": "click", "sel": "#ci_compare_chosen", "name": "compare_chosen", "shot": False},
        {"do": "wait_for", "sel": "#ci_views button"},
        {"do": "click", "sel": "#ci_views button:text-is('Head')", "name": "head", "see": "view Head"},
        {"do": "click", "sel": "#ci_views button:text-is('Profile')", "name": "profile", "see": "view Profile"},
        {"do": "click", "sel": "#ci_views button:text-is('Dorsal')", "name": "dorsal", "see": "view Dorsal"},
    ]),
    # the header's link is behind the menu on a phone: not there is a note
    ("task_link_header", "The header's \"Advanced search\"", [
        {"do": "goto", "path": "/", "shot": False},
        {"do": "click", "sel": ".advanced_search_link a", "name": "clicked", "optional": True, "see": "lands on /filters.do (All filters)"},
    ]),
    ("task_link_footer", "The footer's \"Advanced search\"", [
        {"do": "goto", "path": "/", "shot": False},
        {"do": "click", "sel": "#footer a:text-is('Advanced search'), footer a:text-is('Advanced search')", "name": "clicked",
         "see": "lands on /filters.do (All filters)"},
    ]),
    ("task_link_tools", "The Tools page's \"advanced search\"", [
        {"do": "goto", "path": "/tools.do", "shot": False},
        {"do": "click", "sel": "#overview_data a:text-is('advanced search')", "name": "clicked", "see": "lands on /filters.do (All filters)"},
    ]),
    ("task_map_split_dot", "The map of four Mystrium species", [
        {"do": "goto", "path": FOUR_NAMES + "&resultRank=specimen&output=mapSpecimen", "shot": False},
        {"do": "wait_map"},
        {"do": "click_dot", "name": "split_dot", "viewport": True, "see": "one click on a split dot: the popup lists the species of that place"},
        {"do": "map_view", "lat": -19.0, "lon": 46.8, "zoom": 6, "name": "madagascar", "viewport": True,
         "see": "zoomed to Madagascar: one dot per locality, split where species share it"},
        {"do": "wait_map"},
    ]),
]

VERBS = {
    "goto": ("path",), "fill": ("sel", "text"), "type": ("sel", "text"), "click": ("sel",), "press": ("key",),
    "select": ("sel", "value"), "drag": ("sel", "from", "to"), "wait_for": (), "scroll_to": ("sel",),
    "hover": ("sel",), "list_options": ("sel",), "wait_map": (),
    "click_dot": (),                        # one click on the first split dot of the page's map that is in view
    "map_view": ("lat", "lon", "zoom"),     # the map moved and zoomed there, as dragging and the + button do
}
WAITS = ("wait_for", "wait_map")      # no picture of their own: the picture of the step before is taken after them
# "optional": the control may be missing (a feature not live everywhere): a note and a picture, not a failure.
# "see": what this step's picture should show (index.tsv what_to_see: the task's words, then these).
STEP_KEYS = {"do", "path", "sel", "text", "key", "value", "from", "to", "ms", "name", "shot", "viewport", "optional",
             "see", "lat", "lon", "zoom"}

# Addresses a review run never opens: they sign in or out, write, upload, or belong to curators and admins.
FORBIDDEN_PATH = re.compile(
    r"(?i)/(log(in|out)|loginAs|editLogin|curat|admin|upload|feedback|save|delete|remove|edit|create|update|register"
    r"|apiKey|forgot|changePassword|password|util\.do|query\.do|descEdit|recalc|compute|schedule|manager|logMgr)")
# (may_send lets a GET of a public file through whatever its folder: STATIC_FILE)
# The log-in page may be looked at: /login.do alone, or with the two parameters of the address a visitor's Download
# leads to (util.DownloadLogin: why=download, target=<the page to return to>). Any other parameter could sign in.
LOGIN_VIEW_PATH, LOGIN_VIEW_KEYS = "/login.do", {"why", "target"}


def is_login_view(path, query):
    """Only a look at the log-in page: exactly /login.do, no parameter but why and target."""
    if path != LOGIN_VIEW_PATH:
        return False
    try:
        pairs = parse_qsl(query or "", keep_blank_values=True, strict_parsing=bool(query))
    except ValueError:
        return False
    return all(k in LOGIN_VIEW_KEYS for k, _ in pairs)


def forbidden(path, query):
    """An address of the site a review run never opens."""
    return bool(FORBIDDEN_PATH.search(path)) and not STATIC_FILE.search(path) and not is_login_view(path, query)
# Words no selector or typed text of a step may hold: the Feedback dialog and its Send, sign-in fields, a CAPTCHA.
FORBIDDEN_STEP = re.compile(r"(?i)feedback|fb_|password|passwd|login|log_in|sign.?in|turnstile|captcha|type=.?file|upload")


def check_path(path):
    """A site path a visitor may open: starts with one slash, names no sign-in or writing address."""
    if not isinstance(path, str) or not path.startswith("/") or path.startswith("//") or re.search(r"[\s\\]", path):
        raise ValueError("not a site path (must start with /): %r" % (path,))
    if forbidden(urlsplit(path).path, urlsplit(path).query):
        raise ValueError("a review run never opens this address (sign-in, curator or writing page): %r" % path)
    return path


def check_step(step):
    """One step of a task: a known verb with its fields, no forbidden address, selector or text."""
    if not isinstance(step, dict) or step.get("do") not in VERBS:
        raise ValueError("a step needs \"do\": one of %s: %r" % (", ".join(sorted(VERBS)), step))
    unknown = set(step) - STEP_KEYS
    if unknown:
        raise ValueError("unknown field(s) %s in step %r" % (", ".join(sorted(unknown)), step))
    missing = [f for f in VERBS[step["do"]] if f not in step]
    if missing:
        raise ValueError("step %r lacks %s" % (step, ", ".join(missing)))
    if "optional" in step and not isinstance(step["optional"], bool):
        raise ValueError("optional is true or false: %r" % (step,))
    if step["do"] == "wait_for" and "sel" not in step and "ms" not in step:
        raise ValueError("wait_for needs sel or ms: %r" % (step,))
    if "path" in step:
        check_path(step["path"])
    for field in ("sel", "text", "value", "key"):
        if FORBIDDEN_STEP.search(str(step.get(field, ""))):
            raise ValueError("a review run never touches this (Feedback, sign-in, CAPTCHA, upload): %r" % (step,))
    if "name" in step and not re.fullmatch(r"[a-z0-9_]{1,40}", str(step["name"])):
        raise ValueError("a step name is lower-case letters, digits and _: %r" % (step,))
    if "see" in step and not isinstance(step["see"], str):
        raise ValueError("see is a sentence: %r" % (step,))
    for f, low, high in (("lat", -90, 90), ("lon", -180, 180), ("zoom", 1, 18)):
        if f in step and not (isinstance(step[f], (int, float)) and not isinstance(step[f], bool) and low <= step[f] <= high):
            raise ValueError("%s is a number from %d to %d: %r" % (f, low, high, step))
    for f in ("from", "to"):
        if f in step and not (isinstance(step[f], list) and len(step[f]) == 2 and all(0 <= float(v) <= 1 for v in step[f])):
            raise ValueError("%s is [x, y] as parts of the element's width and height (0 to 1): %r" % (f, step))
    return step


def parse_extra(text):
    """--extra: a JSON list. A string is a page address; a list is a task's steps; {"key":..,"steps":[..]} names it.
    Returns (pages, tasks) in the form of PAGES and TASKS, keys extra_1, extra_2, ..."""
    if not text or not text.strip():
        return [], []
    try:
        items = json.loads(text)
    except ValueError as e:
        raise ValueError("--extra is not JSON: %s" % e)
    if isinstance(items, (str, dict)):
        items = [items]
    if not isinstance(items, list):
        raise ValueError("--extra must be a JSON list")
    if items and all(isinstance(i, dict) and "do" in i for i in items):
        items = [items]            # one bare list of steps
    pages, tasks = [], []
    for n, item in enumerate(items, 1):
        key = "extra_%d" % n
        if isinstance(item, str):
            pages.append((key, check_path(item), "asked by a reviewer"))
            continue
        if isinstance(item, dict) and "steps" in item:
            if "key" in item:
                key = "extra_" + str(item["key"])
                if not re.fullmatch(r"[a-z0-9_]{1,40}", key):
                    raise ValueError("an extra key is lower-case letters, digits and _: %r" % (item["key"],))
            item = item["steps"]
        if not isinstance(item, list) or not item:
            raise ValueError("an extra item is an address, a list of steps or {\"key\":..,\"steps\":[..]}: %r" % (item,))
        steps = [check_step(s) for s in item]
        if steps[0]["do"] != "goto":
            raise ValueError("the first step of a task is a goto: %r" % (steps[0],))
        tasks.append((key, "asked by a reviewer", steps))
    return pages, tasks


# --- b. the pages a release changed -------------------------------------------------------------------------------

DYNAMIC_JSP = re.compile(r'<(?:jsp:include|tiles:put|tiles:insert|tiles:definition)\b[^>]*?(?:page|value|template)\s*=\s*"(/[^"<%]+\.jsp)"')


def jsp_users(web):
    """{file under web/: set of JSPs that use it}: static includes (the JSP compile check's graph), jsp:include and
    tiles pages, and for a script or stylesheet the JSPs that name its path."""
    users = {k: set(v) for k, v in jsp_to_compile.static_includers(web).items()}
    assets, texts = [], {}
    for root, _, files in os.walk(web):
        for name in files:
            rel = os.path.relpath(os.path.join(root, name), web).replace(os.sep, "/")
            if name.endswith(".jsp"):
                try:
                    with open(os.path.join(root, name), encoding="utf-8", errors="replace") as fh:
                        texts[rel] = fh.read()
                except OSError:
                    pass
            elif name.endswith((".js", ".css")) and not rel.startswith(("ckeditor/", "web/")):
                assets.append(rel)
    for rel, text in texts.items():
        for target in DYNAMIC_JSP.findall(text):
            users.setdefault(target.lstrip("/"), set()).add(rel)
    by_name = {}
    for a in assets:
        by_name.setdefault(posixpath.basename(a), []).append(a)
    for rel, text in texts.items():
        for m in re.finditer(r"([\w./-]*/)?([\w.-]+\.(?:js|css))\b", text):
            for a in by_name.get(m.group(2), ()):
                # the path as written must end the asset's path ("/common/antweb.css", "sdk/drawMap.js"); a bare
                # file name counts only next to the JSP ("smartBox.js" in search/smartBox.jsp)
                written = (m.group(1) or "") + m.group(2)
                if written.startswith("web/"):
                    continue    # a comment naming the source file (web/maps/sdk/drawMap.js), not a use
                tail = written.lstrip("./")
                if ("/" in tail and ("/" + a).endswith("/" + tail)) or \
                        ("/" not in tail and posixpath.dirname(a) == posixpath.dirname(rel)):
                    users.setdefault(a, set()).add(rel)
    return users


def struts_actions(*config_files):
    """({JSP under web/: set of action paths that forward to it}, {Java class: set of action paths})."""
    by_jsp, by_class = {}, {}
    for path in config_files:
        try:
            root = ET.parse(path).getroot()
        except (OSError, ET.ParseError):
            continue
        for action in root.iter("action"):
            a = action.get("path")
            if not a:
                continue
            if action.get("type"):
                by_class.setdefault(action.get("type"), set()).add(a)
            targets = [action.get("input"), action.get("forward")] + [f.get("path") for f in action.iter("forward")]
            for t in targets:
                if t and t.split("?")[0].endswith(".jsp"):
                    by_jsp.setdefault(t.split("?")[0].lstrip("/"), set()).add(a)
    return by_jsp, by_class


def top_jsps(start, users):
    """Every JSP that uses `start` (a file under web/), directly or through others, and `start` itself."""
    seen, todo = {start}, [start]
    while todo:
        for parent in users.get(todo.pop(), ()):
            if parent not in seen:
                seen.add(parent)
                todo.append(parent)
    return seen


# Java that is not a Struts action: which page types show its work. First match wins; no match: every page.
JAVA_AREAS = [
    (r"/search/", ["search_specimens", "search_species", "search_images", "search_map", "search_compare",
                   "search_field_guide", "compare_codes", "map_four_names", "filters", "classic_search", "view_images_codes"]),
    (r"/geolocale/|Geolocale|Country|Adm1|Bioregion|Museum", ["country", "adm1", "bioregion", "museum", "genus_list",
                                                              "species_list", "endemic", "introduced"]),
    (r"Map", ["search_map", "map_four_names", "big_map", "genus", "species", "specimen"]),
    (r"Specimen", ["specimen", "browse", "search_specimens", "big_map"]),
    (r"Image|Photo|Picture", ["images", "big_picture", "search_images", "search_compare", "compare_codes", "specimen", "species"]),
    (r"Taxon|Browse|Species|Genus|Subfamily|Homonym", ["genus", "species", "subfamily", "images", "browse", "genus_list", "species_list"]),
    (r"/upload/|/curate/|/admin/|/util/(?!AntwebProps|Asset|GitCommit)|Login|Upload|/test/", []),
]
NOT_SHOWN = re.compile(r"^(\.github/|tests?/|tools/|docs?/|release-notes/|db/|bin/|docker/|api/|etc/|[^/]*\.md$|\.)")
EVERY_PAGE = "(every page)"


def _action_of(path):
    """'/description.do?genus=x' -> '/description'; '/citing_antweb.jsp' -> None."""
    p = urlsplit(path).path
    return p[:-3] if p.endswith(".do") else None


def pages_for_changed(changed, users, by_jsp, by_class, pages=None, limit=MAX_CHANGED_PAGES):
    """The page keys to shoot for a release's changed files, in the order of PAGES, and what could not be mapped.

    Returns {"keys": [...], "cut": [keys left out by the cap], "why": {key: [files]}, "unmapped": [(file, reason)],
    "not_shown": [files no page shows]}. A file every page uses (the layout, antweb.css, a class no rule knows)
    maps to every page; beyond the fixed set (shot anyway) at most `limit` pages are kept, in the order of PAGES.
    """
    pages = PAGES if pages is None else pages
    by_action, by_file = {}, {}
    for key, path, _ in pages:
        if _action_of(path):
            by_action.setdefault(_action_of(path), []).append(key)
        else:
            by_file.setdefault(urlsplit(path).path.lstrip("/"), []).append(key)
    by_file.setdefault("index.jsp", []).extend(k for k, p, _ in pages if urlsplit(p).path == "/")
    why, unmapped, not_shown = {}, [], []

    def add(keys, f):
        for k in keys:
            why.setdefault(k, [])
            if f not in why[k]:
                why[k].append(f)

    for f in changed:
        f = f.strip()
        if not f:
            continue
        if NOT_SHOWN.search(f):
            not_shown.append(f)
        elif f.startswith("web/") and f.endswith((".jsp", ".js", ".css")):
            rel, keys, actions = f[len("web/"):], [], set()
            for jsp in top_jsps(rel, users):
                actions |= by_jsp.get(jsp, set())
                keys += by_file.get(jsp, [])
            for a in sorted(actions):
                keys += by_action.get(a, [])
            if keys:
                add(keys, f)
            elif actions:
                unmapped.append((f, "used by %s, of which no example page is listed" % ", ".join(sorted(a + ".do" for a in actions)[:6])))
            else:
                unmapped.append((f, "no page that uses it was found"))
        elif f.startswith("web/"):
            add([k for k, _, _ in pages], f + " " + EVERY_PAGE) if f.endswith((".png", ".gif", ".svg", ".ico")) and "/common/" in f \
                else not_shown.append(f)
        elif f.startswith("src/") and f.endswith(".java"):
            cls = f[len("src/"):-len(".java")].replace("/", ".")
            keys = [k for a in sorted(by_class.get(cls, ())) for k in by_action.get(a, [])]
            if keys:
                add(keys, f)
            elif cls in by_class:
                unmapped.append((f, "the action of %s, of which no example page is listed" % ", ".join(sorted(a + ".do" for a in by_class[cls])[:6])))
            else:
                for pattern, area in JAVA_AREAS:
                    if re.search(pattern, f):
                        add(area, f) if area else not_shown.append(f)
                        break
                else:
                    add([k for k, _, _ in pages], f + " " + EVERY_PAGE)
        elif f.startswith("WEB-INF/") or f == "build.xml":
            add([k for k, _, _ in pages], f + " " + EVERY_PAGE)
        else:
            not_shown.append(f)
    fixed = {k for k, _, _ in FIXED}        # shot for every release anyway: they do not count towards the cap
    order = [k for k, _, _ in pages if k in why]
    others = [k for k in order if k not in fixed]
    keep = set(others[:limit])
    return {"keys": [k for k in order if k in fixed or k in keep], "cut": others[limit:], "why": why,
            "unmapped": unmapped, "not_shown": not_shown}


def changed_pages(changed, root=ROOT, limit=MAX_CHANGED_PAGES):
    """pages_for_changed with the repository's own JSPs and Struts configuration."""
    web = os.path.join(root, "web")
    configs = [os.path.join(root, "WEB-INF", n) for n in ("struts-config.xml", "struts-configDb.xml", "struts-configDbAnt.xml")]
    by_jsp, by_class = struts_actions(*configs)
    return pages_for_changed(changed, jsp_users(web), by_jsp, by_class, limit=limit)


# --- what to shoot -------------------------------------------------------------------------------------------------

def plan(scope, only, changed_keys, extra_pages=(), extra_tasks=()):
    """(pages, tasks) to shoot. scope "all": the fixed set, the changed pages and every task; "changed": only the
    changed pages (the quick run before a deploy); "extra": only what --extra asks. --only (page and task keys,
    comma separated) replaces the choice; unknown keys stop the run."""
    page_by = {k: (k, p, w) for k, p, w in PAGES}
    task_by = {k: (k, w, s) for k, w, s in TASKS}
    if only and only.strip():
        want = [w.strip() for w in only.split(",") if w.strip()]
        unknown = [w for w in want if w not in page_by and w not in task_by]
        if unknown:
            raise SystemExit("unknown page or task: %s (pages: %s; tasks: %s)" % (
                ", ".join(unknown), ", ".join(page_by), ", ".join(task_by)))
        pages = [page_by[w] for w in want if w in page_by]
        tasks = [task_by[w] for w in want if w in task_by]
    elif scope == "all":
        fixed = [k for k, _, _ in FIXED]
        pages = list(FIXED) + [page_by[k] for k in changed_keys if k not in fixed]
        tasks = list(TASKS)
    elif scope == "changed":
        pages, tasks = [page_by[k] for k in changed_keys], []
    elif scope == "extra":
        pages, tasks = [], []
    else:
        raise SystemExit("unknown scope: %s (all, changed, extra)" % scope)
    return pages + list(extra_pages), tasks + list(extra_tasks)


def group_of(key):
    fixed = [k for k, _, _ in FIXED]
    if key.startswith("extra_"):
        return "extra"
    if key.startswith("task_"):
        return "task"
    return "fixed" if key in fixed else "changed"


def file_name(key, width_name, n=None, step_name=None):
    """'fixed-home-desktop.jpg', 'task-task_box_genus-02-enter-phone.jpg': sorted by name, a task's pictures follow
    each other in the order of its steps."""
    for part in (key, width_name, step_name or "x"):
        if not re.fullmatch(r"[a-z0-9_]+", part):
            raise ValueError("bad name part: %r" % (part,))
    middle = "" if n is None else "-%02d-%s" % (n, step_name or "step")
    return "%s-%s%s-%s.jpg" % (group_of(key), key, middle, width_name)


def cell(text):
    """One index.tsv cell: tabs and line breaks would split the row."""
    return re.sub(r"[\t\r\n]+", " ", str(text if text is not None else "")).strip()


def may_send(method, url, site_hosts):
    """The guard on every request the browser makes: only GET (and the browser's own HEAD/OPTIONS never to the site),
    and on the site itself no forbidden address. Returns None when allowed, else the reason."""
    parts = urlsplit(url)
    if parts.scheme not in ("http", "https"):
        return None                      # data:, blob:, about: never leave the browser
    on_site = (parts.hostname or "").lower() in site_hosts
    if method.upper() != "GET":
        return "%s request stopped (a review run only reads)" % method.upper()
    if on_site and forbidden(parts.path, parts.query):
        return "address not opened (sign-in, curator or writing page)"
    return None


HEADER_COMMIT_JS = "() => { const a = document.querySelector('.aw-commit a'); return a ? a.textContent.trim() : ''; }"
OPTIONS_JS = "(e) => [...e.options].slice(0, 400).map(o => o.textContent.trim()).join(' | ')"


# One split dot of the page's map that is in view, away from the map's edge and its controls: where to click.
# (The dots are painted on a canvas: web/maps/sdk/drawMap.js keeps the split ones in antwebMapSplit.markers.)
SPLIT_DOT_JS = """() => {
  const all = ((window.antwebMapSplit || {}).markers || []).filter(m => m._map);
  for (const m of all) {
    const map = m._map, p = map.latLngToContainerPoint(m.getLatLng()), size = map.getSize();
    if (p.x < 70 || p.y < 90 || p.x > size.x - 70 || p.y > size.y - 40) continue;
    map.getContainer().scrollIntoView({block: 'center'});
    const r = map.getContainer().getBoundingClientRect();
    if (r.top + p.y < 0 || r.top + p.y > window.innerHeight) continue;
    return {x: r.left + p.x, y: r.top + p.y, n: all.length};
  }
  // none away from the edge (a phone's small map): the map moves to the first one, which is then in its middle
  if (!all.length) return {n: 0};
  const m = all[0], map = m._map;
  map.setView(m.getLatLng(), map.getZoom(), {animate: false});
  map.getContainer().scrollIntoView({block: 'center'});
  const p = map.latLngToContainerPoint(m.getLatLng()), r = map.getContainer().getBoundingClientRect();
  return {x: r.left + p.x, y: r.top + p.y, n: all.length, moved: true};
}"""
MAP_VIEW_JS = """([lat, lon, zoom]) => {
  const m = ((window.antwebMapSplit || {}).markers || []).find(m => m._map);
  if (!m) return false;
  m._map.closePopup();
  m._map.setView([lat, lon], zoom, {animate: false});
  m._map.getContainer().scrollIntoView({block: 'center'});
  return true;
}"""

# Every picture waits for this: the page is loaded, it is not the guard's own redirect page, and its main heading (or
# the count line of a search; the home page has no h1: its band of three columns) is seen.
BOUNCE_MARK = "data-review-redirect"
READY_JS = """() => {
  if (document.readyState !== 'complete' || document.documentElement.hasAttribute('%s')) return false;
  const seen = e => { const r = e.getBoundingClientRect(), s = getComputedStyle(e);
                      return r.width > 0 && r.height > 0 && s.visibility !== 'hidden' && s.display !== 'none'; };
  return [...document.querySelectorAll('h1, #search_summary_text, #home_band')].some(seen);
}""" % BOUNCE_MARK
READY_MS = 15000
BLANK = "blank"           # index.tsv status of a picture that stayed nearly all white
MAX_REDIRECTS = 5


def what_of(what, step):
    """index.tsv what_to_see of a step's picture: the task's words, then the step's own."""
    return what + ": " + step["see"] if step.get("see") else what


def pictures_of(pages, tasks):
    """How many pictures a run of these pages and tasks takes (every width)."""
    n = len(pages)
    for _, _, steps in tasks:
        n += len([s for s, _ in groups(steps) if s.get("shot") is not False])
    return n * len(WIDTHS)


def looks_blank(size, width, height):
    """Is a JPEG of this many bytes and pixels nearly all white? White costs about 0.0065 bytes a pixel at quality 80
    (8,453 bytes at 1,440 x 900); a header alone adds tens of thousands."""
    return size <= 0.0066 * width * height + 1500


def redirect_target(status, headers, url):
    """The address a redirect answer leads to (relative ones resolved), else None."""
    if status not in (301, 302, 303, 307, 308):
        return None
    where = next((v for k, v in headers.items() if k.lower() == "location"), "")
    return urljoin(url, where.strip()) if where and where.strip() else None


def bounce_page(url):
    """The page the guard gives the browser in place of a redirect: it goes to the address itself, as a new request,
    which passes the guard again (a redirect the browser follows does not)."""
    safe = json.dumps(url).replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
    return ("<!doctype html><html %s><head><meta charset=\"utf-8\"><title>redirect</title></head>"
            "<body><script>location.replace(%s);</script></body></html>" % (BOUNCE_MARK, safe))


class Missing(Exception):
    """The control a step needs is not on the page."""


class MapNotDrawn(Exception):
    pass


def missing_is_a_note(step, label):
    """A control that is not there: a note when the step is optional, or on "before" pictures (the release may be
    what adds it); otherwise the task failed."""
    return bool(step.get("optional")) or label == "before"


def groups(steps):
    """[(step, [the waits right after it])]: the picture of a step is taken after its waits."""
    out = []
    for step in steps:
        if step["do"] in WAITS and out:
            out[-1][1].append(step)
        else:
            out.append((step, []))
    return out


class Shooter:
    def __init__(self, a, out):
        self.a, self.out = a, out
        self.base = a.base.rstrip("/")
        self.site_hosts = {urlsplit(self.base).hostname, "www.antweb.org", "antweb.org", "127.0.0.1", "localhost"}
        self.rows = ["key\twidth\tlabel\tpath\tstatus\tjs_errors\tfile\tstep\tnote\twhat_to_see"]
        self.failed, self.blocked, self.unanswered, self.notes = [], [], [], []
        self.blank, self.no_heading, self.pixels = [], set(), (0, 0)

    # every request of the page passes here
    def guard(self, route):
        req = route.request
        reason = may_send(req.method, req.url, self.site_hosts)
        if reason:
            self.blocked.append("%s %s: %s" % (req.method, req.url[:160], reason))
            return route.abort()
        origin = self.a.origin
        parts = urlsplit(req.url)
        # AntWeb also writes addresses from the request's own host ("https://" + server name: the Show switch,
        # Compare images' links): through the tunnel that is the tunnel's address, which the browser must not
        # open as https. So Tomcat is told the public name (as Caddy tells it), and the tunnel's own address,
        # should a page still name it, is answered the same way.
        if origin and ((parts.hostname or "").lower() in ("www.antweb.org", "antweb.org") or parts.netloc == urlsplit(origin).netloc):
            # --origin: the site's own addresses are answered by Tomcat's local port through the tunnel (the pages
            # name https://www.antweb.org for their styles, scripts, links and forms; Cloudflare would challenge)
            try:
                target = origin.rstrip("/") + parts.path + ("?" + parts.query if parts.query else "")
                headers = {k: v for k, v in req.headers.items() if k.lower() in ("accept", "accept-language", "cookie", "user-agent")}
                headers["Host"] = urlsplit(self.base).netloc
                headers["X-Forwarded-Proto"] = urlsplit(self.base).scheme
                headers["X-Forwarded-Host"] = urlsplit(self.base).netloc
                ctx = route.request.frame.page.context
                resp = ctx.request.get(target, headers=headers, max_redirects=0, timeout=120000)
                # A redirect is never handed to the browser: it would follow it by itself, past this guard, to the
                # public address (Cloudflare's check; the blank pictures after Enter in the header box, 23 Dec 2026).
                url = req.url
                for _ in range(MAX_REDIRECTS):
                    url = redirect_target(resp.status, resp.headers, url)
                    if not url:
                        return route.fulfill(response=resp)
                    reason = may_send("GET", url, self.site_hosts)
                    if reason:
                        self.blocked.append("GET %s: %s" % (url[:160], reason))
                        return route.abort()
                    if req.is_navigation_request():
                        # a page: the browser asks for the new address itself (its address bar then shows it)
                        return route.fulfill(status=200, content_type="text/html; charset=utf-8", body=bounce_page(url))
                    to = urlsplit(url)
                    if (to.hostname or "").lower() not in ("www.antweb.org", "antweb.org") and to.netloc != urlsplit(origin).netloc:
                        return route.fulfill(response=resp)       # a file elsewhere: only a GET, as any other
                    resp = ctx.request.get(origin.rstrip("/") + to.path + ("?" + to.query if to.query else ""),
                                           headers=headers, max_redirects=0, timeout=120000)
                self.unanswered.append("GET %s: more than %d redirects" % (req.url[:160], MAX_REDIRECTS))
                return route.abort()
            except Exception as e:
                if "has been closed" not in str(e):       # a picture still loading when its page was closed is no fault
                    self.unanswered.append("GET %s: no answer from %s (%s)" % (req.url[:160], origin, str(e).splitlines()[0][:80]))
                try:
                    return route.abort()
                except Exception:
                    return None
        return route.continue_()

    def settle(self, pg, ms=12000):
        # A click that sends a search: the next page is on its way but not there yet (the old one still counts as
        # loaded; a picture taken now failed with "context was destroyed", 2026-12-23). Wait for it first.
        end = time.time() + 90
        while getattr(pg, "_going", False) and time.time() < end:
            pg.wait_for_timeout(250)
        try:
            pg.wait_for_load_state("load", timeout=60000)
        except Exception:
            pass
        try:
            pg.wait_for_load_state("networkidle", timeout=ms)
        except Exception:
            pass

    def shot(self, pg, name, viewport=False):
        """A full-page JPEG, cut at MAX_HEIGHT. Returns a note for the index ('' or 'cut at ...')."""
        for attempt in (1, 2, 3):
            try:
                return self._shot(pg, name, viewport)
            except Exception as e:
                if attempt == 3 or not re.search(r"(?i)navigat|context was destroyed", str(e)):
                    raise
                self.settle(pg)       # the page changed under the camera: wait for the new one

    def _shot(self, pg, name, viewport):
        path = os.path.join(self.out, name)
        width = pg.viewport_size["width"]
        if viewport:
            self.pixels = (width, pg.viewport_size["height"])
            pg.screenshot(path=path, type="jpeg", quality=JPEG_QUALITY)
            return "the screen only (not the full page)"
        height = pg.evaluate("() => Math.max(document.documentElement.scrollHeight, document.body ? document.body.scrollHeight : 0)")
        self.pixels = (width, max(min(height, MAX_HEIGHT), pg.viewport_size["height"]))
        if height > MAX_HEIGHT:
            pg.screenshot(path=path, type="jpeg", quality=JPEG_QUALITY, full_page=True,
                          clip={"x": 0, "y": 0, "width": width, "height": MAX_HEIGHT})
            return "cut at %s px of %s px" % (format(MAX_HEIGHT, ","), format(height, ","))
        pg.screenshot(path=path, type="jpeg", quality=JPEG_QUALITY, full_page=True)
        return ""

    def wait_ready(self, pg):
        """Before every picture: the page is loaded and shows its main heading (READY_JS). Returns a note."""
        try:
            where = urlsplit(pg.url).path
        except Exception:
            where = ""
        try:
            # a page type known to have no heading is not waited for again at length
            pg.wait_for_function(READY_JS, timeout=2000 if where in self.no_heading else READY_MS)
            return ""
        except Exception:
            self.no_heading.add(where)
            return "no main heading (h1 or the count line of a search) seen"

    def is_blank(self, name):
        try:
            return looks_blank(os.path.getsize(os.path.join(self.out, name)), *self.pixels)
        except OSError:
            return False

    def retake_if_blank(self, pg, name, viewport):
        """A nearly all-white picture is taken once more; still white: ("blank", note), else ("", note)."""
        if not name or not self.is_blank(name):
            return "", ""
        pg.wait_for_timeout(3000)
        self.settle(pg)
        self.wait_ready(pg)
        self.shot(pg, name, viewport)
        if self.is_blank(name):
            return "blank", "BLANK PICTURE: nearly all white, also when taken again"
        return "", "the first picture was nearly all white; taken again"

    def row(self, key, width_name, pg, status, errors, name, step, note, what):
        path = ""
        try:
            u = urlsplit(pg.url)
            path = u.path + ("?" + u.query if u.query else "") + ("#" + u.fragment if u.fragment else "")
        except Exception:
            pass
        self.rows.append("\t".join(cell(x) for x in [key, width_name, self.a.label, path, status, " | ".join(errors), name, step, note, what]))
        print(name or "(no picture)", status, "errors:%d" % len(errors), note, flush=True)

    @staticmethod
    def el(pg, sel):
        """The first element of the selector that a visitor sees (a page may hold a hidden twin, e.g. a second box)."""
        return pg.locator(sel).locator("visible=true").first

    def wait_map(self, pg, required):
        """Wait until the page's maps are drawn (tiles and dots). Not drawn: MapNotDrawn when required, else a note."""
        try:
            if not required and not pg.evaluate(HAS_MAP_JS):
                return ""
            pg.wait_for_function(MAP_DRAWN_JS, timeout=30000)
            pg.wait_for_timeout(1200)        # the last tiles fade in
            return ""
        except Exception:
            if required:
                raise MapNotDrawn()
            return "a map on this page was not drawn after 30 s"

    def do_step(self, pg, step):
        """One step. Returns (HTTP status or '', note)."""
        do, sel, timeout = step["do"], step.get("sel"), 30000
        if do == "goto":
            r = pg.goto(self.base + step["path"], wait_until="load", timeout=90000)
            self.settle(pg)
            return (str(r.status) if r else ""), ""
        el = self.el(pg, sel) if sel and do != "wait_for" else None
        if el is not None:
            try:
                el.wait_for(state="visible", timeout=10000)
            except Exception:
                raise Missing(sel)
        if do == "wait_map":
            return "", self.wait_map(pg, required=True)
        if do == "click_dot":
            at = pg.evaluate(SPLIT_DOT_JS)
            if "x" not in at:
                raise Missing("a split dot in view (the map has %d)" % at["n"])
            pg.wait_for_timeout(1500 if at.get("moved") else 300)
            pg.mouse.click(at["x"], at["y"])
            pg.wait_for_timeout(900)
            return "", "" if pg.locator(".leaflet-popup .antweb_map_split").count() else "the click opened no popup of a split dot"
        if do == "map_view":
            if not pg.evaluate(MAP_VIEW_JS, [step["lat"], step["lon"], step["zoom"]]):
                raise Missing("a map with split dots")
            pg.wait_for_timeout(800)
            return "", ""
        if do == "fill":
            el.fill(step["text"], timeout=timeout)
        elif do == "type":
            el.click(timeout=timeout)
            el.press_sequentially(step["text"], delay=40)
            pg.wait_for_timeout(1500)        # the suggestion list
        elif do == "click":
            el.scroll_into_view_if_needed(timeout=timeout)
            el.click(timeout=timeout)
            pg.wait_for_timeout(400)
            self.settle(pg)
        elif do == "press":
            (el.press(step["key"], timeout=timeout) if el else pg.keyboard.press(step["key"]))
            pg.wait_for_timeout(400)
            self.settle(pg)
        elif do == "select":
            el.select_option(step["value"], timeout=timeout)     # the choice's value or its text
            pg.wait_for_timeout(500)
        elif do == "hover":
            el.hover(timeout=timeout)
            pg.wait_for_timeout(500)
        elif do == "scroll_to":
            el.scroll_into_view_if_needed(timeout=timeout)
            pg.wait_for_timeout(1500)
        elif do == "drag":
            el.scroll_into_view_if_needed(timeout=timeout)
            b = el.bounding_box()
            (fx, fy), (tx, ty) = step["from"], step["to"]
            pg.mouse.move(b["x"] + b["width"] * fx, b["y"] + b["height"] * fy)
            pg.mouse.down()
            pg.mouse.move(b["x"] + b["width"] * tx, b["y"] + b["height"] * ty, steps=6)
            pg.mouse.up()
            pg.wait_for_timeout(600)
            self.settle(pg)
        elif do == "wait_for":
            if sel:
                try:
                    pg.wait_for_selector(sel, timeout=10000 if step.get("optional") else timeout)
                except Exception:
                    if not step.get("optional"):
                        raise
                    return "", "NOT SEEN after 10 s: %s" % sel
            if step.get("ms"):
                pg.wait_for_timeout(min(int(step["ms"]), 20000))
        elif do == "list_options":
            # a native pick list opens outside the page and is in no picture: its choices go into the index
            return "", "choices: " + el.evaluate(OPTIONS_JS, timeout=timeout)[:3000]
        return "", ""

    def run_steps(self, ctx, width_name, key, what, steps):
        pg = ctx.new_page()
        errors, trouble = [], []
        pg.on("pageerror", lambda e: errors.append(str(e)[:160]))
        # what a reader of a broken picture needs: the console's errors and the files that did not arrive
        pg.on("console", lambda m: trouble.append("console: " + m.text[:140]) if m.type == "error" else None)
        pg.on("requestfailed", lambda r: trouble.append("not loaded: " + r.url[:120]) if not r.url.startswith("data:") else None)

        def going(r):
            if r.is_navigation_request() and r.frame == pg.main_frame:
                pg._going = True

        def arrived(frame):
            if frame == pg.main_frame:
                pg._going = False
        pg.on("request", going)
        pg.on("framenavigated", arrived)
        pg.on("requestfailed", lambda r: setattr(pg, "_going", False) if r.is_navigation_request() and r.frame == pg.main_frame else None)

        todo = groups(steps)
        single = len(todo) == 1
        for n, (step, waits) in enumerate(todo, 1):
            label = step.get("name") or step["do"]
            said = json.dumps({k: v for k, v in step.items() if k not in ("name", "shot", "see")}, ensure_ascii=False)
            name = file_name(key, width_name) if single else file_name(key, width_name, n, label)
            seen, stopped, heard = len(errors), len(self.blocked), len(trouble)
            status, notes, stop, fault = "", [], False, ""
            try:
                pg._going = False
                status, note = self.do_step(pg, step)
                notes.append(note)
                for w in waits:
                    notes.append(self.do_step(pg, w)[1])
                if step["do"] == "map_view" and not any(w["do"] == "wait_map" for w in waits):
                    notes.append(self.wait_map(pg, required=True))
                elif step["do"] == "goto" and key in MAP_KEYS and not any(w["do"] == "wait_map" for w in waits):
                    notes.append(self.wait_map(pg, required=True))
                elif step["do"] in ("goto", "click", "press"):
                    notes.append(self.wait_map(pg, required=False))
            except Missing as e:
                stop = True                 # the later steps of this task need this one
                if missing_is_a_note(step, self.a.label):
                    notes.append("CONTROL NOT PRESENT: %s is not on this page (%s); the task's later steps were not done"
                                 % (e, "an optional step" if step.get("optional") else "before the release"))
                    self.notes.append("%s %s step %d (%s): control not present" % (key, width_name, n, label))
                else:
                    fault = "STEP FAILED: %s is not on this page" % e
            except MapNotDrawn:
                fault = "MAP NOT DRAWN after 30 s (no tiles or no dots)"      # the later steps can still be tried
            except Exception as e:
                stop = True
                fault = "STEP FAILED: " + str(e).splitlines()[0][:200]
            if fault:
                notes.append(fault + " (the picture shows the page as it was)")
                self.failed.append("%s %s step %d (%s): %s" % (key, width_name, n, label, fault[:60]))
            if step["do"] == "goto" and not status.startswith("2") and not fault:
                self.failed.append("%s %s: HTTP %s" % (key, width_name, status or "none"))
            if len(self.blocked) > stopped:
                notes.append("REQUEST STOPPED: " + " | ".join(self.blocked[stopped:stopped + 3]))
            if step.get("shot") is False and not fault:
                name = ""
            else:
                try:
                    only_screen = bool(step.get("viewport")) and not fault
                    notes.append(self.wait_ready(pg))
                    notes.append(self.shot(pg, name, viewport=only_screen))
                    blank, note = self.retake_if_blank(pg, name, only_screen)
                    notes.append(note)
                    if blank:
                        status = BLANK
                        self.blank.append(name)
                        self.failed.append("%s %s step %d (%s): blank picture" % (key, width_name, n, label))
                except Exception as e:
                    notes.append("NO PICTURE: " + str(e).splitlines()[0][:160])
                    self.failed.append("%s %s step %d (%s): no picture" % (key, width_name, n, label))
                    name = ""
            if fault and trouble[heard:]:
                notes.append("page said: " + " | ".join(trouble[heard:heard + 6]))
            self.row(key, width_name, pg, status, errors[seen:], name, said, "; ".join(x for x in notes if x), what_of(what, step))
            if stop:
                break
        pg.close()

    def header_commit(self, ctx):
        pg = ctx.new_page()
        try:
            pg.goto(self.base + "/", wait_until="domcontentloaded", timeout=90000)
            return pg.evaluate(HEADER_COMMIT_JS)
        except Exception as e:
            return "(not read: %s)" % str(e).splitlines()[0][:80]
        finally:
            pg.close()


def same_commit(shown, sha):
    """The header shows a short hash: is it the commit `sha`?"""
    shown, sha = (shown or "").strip().lower(), (sha or "").strip().lower()
    return bool(re.fullmatch(r"[0-9a-f]{7,40}", shown)) and bool(sha) and (sha.startswith(shown) or shown.startswith(sha))


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--base", required=True, help="the site as the browser names it (https://www.antweb.org)")
    ap.add_argument("--origin", default="", help="answer the site's addresses from this local address (the tunnel to Tomcat)")
    ap.add_argument("--label", required=True, choices=["before", "after"])
    ap.add_argument("--sha", default="", help="the release's commit (the merge commit; before a merge the head of its branch)")
    ap.add_argument("--changed-file", default="", help="a file with the release's changed files, one per line")
    ap.add_argument("--changed-base", default="", help="the commit the changed files were compared with (for meta.json)")
    ap.add_argument("--scope", default="all", choices=["all", "changed", "extra"])
    ap.add_argument("--only", default="")
    ap.add_argument("--extra", default="")
    ap.add_argument("--out", default="review-shots")
    ap.add_argument("--wait-commit", type=int, default=0, help="after: wait up to this many seconds until the header shows --sha")
    ap.add_argument("--alias", action="append", default=[], help="another commit the release is filed under (the pull request's head)")
    ap.add_argument("--too-late", action="store_true", help="before: the server already holds the release (the workflow compared the commits)")
    ap.add_argument("--plan", action="store_true", help="print what would be shot and stop (no browser)")
    a = ap.parse_args(argv)

    changed = []
    if a.changed_file and os.path.exists(a.changed_file):
        with open(a.changed_file, encoding="utf-8") as fh:
            changed = [line.strip() for line in fh if line.strip()]
    mapped = changed_pages(changed)
    try:
        extra_pages, extra_tasks = parse_extra(a.extra)
        for _, path, _ in PAGES:
            check_path(path)
        for _, _, steps in TASKS:
            [check_step(s) for s in steps]
    except ValueError as e:
        raise SystemExit("::error::%s" % e)
    scope = a.scope
    pages, tasks = plan(scope, a.only, mapped["keys"], extra_pages, extra_tasks)
    if mapped["cut"]:
        print("::warning::The changed files touch more pages than the cap of %d beyond the fixed set (MAX_CHANGED_PAGES). Left out: %s"
              % (MAX_CHANGED_PAGES, ", ".join(mapped["cut"])), flush=True)
    for f, reason in mapped["unmapped"]:
        print("::warning::No example page for %s: %s. Ask for one with the input extra." % (f, reason), flush=True)
    print("To shoot: %d pages (%s), %d tasks (%s): %d pictures" % (len(pages), ", ".join(k for k, _, _ in pages),
          len(tasks), ", ".join(k for k, _, _ in tasks), pictures_of(pages, tasks)), flush=True)
    meta = {
        "label": a.label, "sha": a.sha, "aliases": [x for x in a.alias if x], "scope": scope, "only": a.only, "extra": a.extra,
        "changed_base": a.changed_base, "changed_files": changed,
        "changed_pages": mapped["keys"], "changed_pages_cut": mapped["cut"], "cap": MAX_CHANGED_PAGES,
        "why": {k: v for k, v in mapped["why"].items() if k in mapped["keys"]},
        "unmapped": [list(u) for u in mapped["unmapped"]], "not_shown": mapped["not_shown"],
        "pages": [k for k, _, _ in pages], "tasks": [k for k, _, _ in tasks],
        "widths": [[n, w] for n, w, _ in WIDTHS], "max_height": MAX_HEIGHT,
        "started_utc": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S"),
        "run": os.environ.get("GITHUB_RUN_ID", ""),
    }
    if a.plan:
        print(json.dumps(meta, indent=1))
        return 0

    from playwright.sync_api import sync_playwright
    os.makedirs(a.out, exist_ok=True)
    args = []
    rules = os.environ.get("ANTWEB_BROWSER_HOST_RULES")
    if rules:
        args.append("--host-resolver-rules=" + rules)
    s = Shooter(a, a.out)
    with sync_playwright() as p:
        b = p.chromium.launch(args=args)
        ignore = bool(os.environ.get("ANTWEB_BROWSER_IGNORE_HTTPS_ERRORS"))
        first = True
        for width_name, w, h in WIDTHS:
            ctx = b.new_context(viewport={"width": w, "height": h}, ignore_https_errors=ignore)
            ctx.route("**/*", s.guard)
            if first:
                first = False
                shown = s.header_commit(ctx)
                end = time.time() + a.wait_commit
                while a.label == "after" and a.sha and not same_commit(shown, a.sha) and time.time() < end:
                    print("the header shows %s, not yet %s; waiting" % (shown or "no commit", a.sha[:7]), flush=True)
                    time.sleep(15)
                    shown = s.header_commit(ctx)
                meta["header_commit_at_start"] = shown
                print("The header shows commit: %s" % (shown or "(none)"), flush=True)
            for key, path, what in pages:
                s.run_steps(ctx, width_name, key, what, [{"do": "goto", "path": path}])
            for key, what, steps in tasks:
                s.run_steps(ctx, width_name, key, what, steps)
            last = ctx
            meta["header_commit_at_end"] = s.header_commit(last)
            ctx.close()
        b.close()

    # Are these the pictures they claim to be? "before" must not show the release, "after" must.
    start, end_ = meta.get("header_commit_at_start", ""), meta.get("header_commit_at_end", "")
    doubt = ""
    if a.label == "before" and (a.too_late or (a.sha and same_commit(start, a.sha))):
        doubt = "NOT BEFORE PICTURES: the site already ran the release (header %s) when the run started." % start
    elif a.label == "before" and start != end_:
        doubt = "The site changed during the run (header %s at the start, %s at the end): the later pictures may show the release." % (start, end_)
    elif a.sha and a.label == "after" and not same_commit(end_, a.sha):
        doubt = "The header shows %s, not the release %s: a later release is live, or the deploy has not arrived." % (end_ or "no commit", a.sha[:7])
    meta["doubt"] = doubt
    meta["failed"] = s.failed
    meta["blank"] = s.blank
    meta["notes"] = s.notes
    meta["stopped_requests"] = s.blocked[:200]
    meta["unanswered_requests"] = s.unanswered[:200]
    meta["pictures"] = len([n for n in os.listdir(a.out) if n.endswith(".jpg")])
    with open(os.path.join(a.out, "index.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(s.rows) + "\n")
    with open(os.path.join(a.out, "meta.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, indent=1, ensure_ascii=False)
        f.write("\n")
    if doubt:
        print("::warning::%s" % doubt, flush=True)
    if s.blocked:
        print("::warning::%d request(s) stopped (not GET, or a forbidden address); see meta.json" % len(s.blocked), flush=True)
    if s.failed:
        print("::error::%d page(s) or step(s) failed: %s" % (len(s.failed), "; ".join(s.failed[:30])), flush=True)
    if s.notes:
        print("::notice::%d control(s) not present (a note, not a failure): %s" % (len(s.notes), "; ".join(s.notes[:30])), flush=True)
    return 1 if s.failed else 0


if __name__ == "__main__":
    sys.exit(main())
