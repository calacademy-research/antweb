"""Real-browser checks (Playwright + headless Chromium).

The other tests read HTML with requests and never run its JavaScript, so a script that
breaks in the browser (as the header autocomplete did after the jQuery 3 upgrade, when
browsers kept an old autocomplete.js) passed them. These tests open pages in Chromium and:

  a. type into the header Taxa and Places boxes and wait for the suggestion list;
  b. fail on any uncaught JavaScript error on key pages;
  c. check every local script and stylesheet on those pages loads (200) and carries the
     ?v=<hash> cache-busting token (util/Asset.java), so old copies can't linger;
  d. open the main page types at phone width (390x844, iPhone user agent) and check that they fit the
     screen (no sideways page scroll), that the header search box works and the menu button opens
     the menu (responsive.css / responsive.js), with no JS errors; at 1280 px the menu button stays
     hidden and nothing scrolls sideways;
  e. at phone width, wide lists (a country species list, a specimen list) scroll sideways inside
     their own box (div.aw-list-scroll), not the page: the row shading spans all columns, an edge
     shadow shows more columns to the right, and the name column stays in view after scrolling.
     At 1280 px the lists keep their fixed 1000 px desktop layout;
  f. on the home page (desktop and phone width), every text link looks like a link (underlined or a
     colour other than the body text) with at least 4.5:1 contrast; the band under the subfamily strip
     (Contribute, Community, More; 2026-12-23) is three equal columns at 1280 px and one column at 768 and
     390 px, has its own solid background and touches the footer (no white band).

Read-only: pages are opened and the search boxes typed into, nothing is submitted.
Skipped when Playwright is not installed (pip install -r requirements.txt;
python -m playwright install chromium).

Environment (set by the workflow's staging tunnel step):
  ANTWEB_BROWSER_HOST_RULES          Chromium --host-resolver-rules, e.g. "MAP staging.antweb.org 127.0.0.1"
  ANTWEB_BROWSER_IGNORE_HTTPS_ERRORS 1 = accept the staging origin certificate (Chromium does not read
                                     REQUESTS_CA_BUNDLE); never honoured for production.
"""
import json
import os
import re
from dataclasses import dataclass, field
from urllib.parse import parse_qs, quote_plus, urlsplit

import pytest

from antweb import BASE_URL, IS_PRODUCTION, TIMEOUT

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

PAGE_TIMEOUT_MS = int(max(TIMEOUT, 120) * 1000)
SETTLE_MS = 1500          # after "load", time for late scripts (document ready, timers) to fail
SUGGEST_TIMEOUT_MS = 15000

# (b), (c): one URL per page type; all already used elsewhere in the suite.
KEY_PAGES = {
    "home": "/",
    "genus": "/description.do?genus=camponotus&rank=genus",
    "species": "/description.do?genus=nesomyrmex&species=clavipilis&rank=species",
    "specimen": "/specimen.do?name=casent0103190",
    # Tetraponera (about 560 images), not Camponotus (8,754 images, 5.8 MB): the browser tests check layout and
    # scripts, and waiting for every Camponotus thumbnail under the full run's load passed 2 minutes (2026-10-27).
    # The Camponotus page's speed is its own backlog item (images.do speed).
    "images": "/images.do?genus=tetraponera&rank=genus",
    "bigMap": "/bigMap.do?taxonName=formicinae&project=allantwebants",
    "advancedSearch": "/advSearch.do",
    "login": "/login.do",
    "country": "/country.do?name=Madagascar",
    "museum": "/museum.do?code=CASC",
    "api": "/api.do",
}
# country, museum and api since 2026-12-09: the pie charts were a fixed 590 px and the API page's long addresses
# did not wrap, so these pages scrolled sideways on a phone (eyetest screenshots of 2026-12-08).
PHONE_PAGES = {k: KEY_PAGES[k] for k in ("home", "genus", "species", "specimen", "images", "country", "museum", "api",
                                             "bigMap")}

# Uncaught errors known and accepted (substring of the message). Keep empty; add only with an issue link.
KNOWN_PAGE_ERRORS: list[str] = []

VERSION_TOKEN = re.compile(r"^[0-9a-f]{8}$")
BASE_HOST = urlsplit(BASE_URL).hostname


def _ignore_https_errors() -> bool:
    return os.environ.get("ANTWEB_BROWSER_IGNORE_HTTPS_ERRORS") == "1" and not IS_PRODUCTION


@pytest.fixture(scope="module")
def playwright():
    with sync_api.sync_playwright() as p:
        yield p


@pytest.fixture(scope="module")
def browser(playwright):
    args = []
    rules = os.environ.get("ANTWEB_BROWSER_HOST_RULES")
    if rules:
        args.append(f"--host-resolver-rules={rules}")
    try:
        b = playwright.chromium.launch(args=args)
    except Exception as e:  # browser binary not installed
        if os.environ.get("GITHUB_ACTIONS"):
            raise
        pytest.skip(f"Chromium not available: {str(e).splitlines()[0]}")
    yield b
    b.close()


def _context(browser, **kw):
    ctx = browser.new_context(ignore_https_errors=_ignore_https_errors(), **kw)
    ctx.set_default_timeout(PAGE_TIMEOUT_MS)
    ctx.set_default_navigation_timeout(PAGE_TIMEOUT_MS)
    return ctx


@pytest.fixture(scope="module")
def desktop(browser):
    ctx = _context(browser, viewport={"width": 1280, "height": 900})
    yield ctx
    ctx.close()


@dataclass
class Visit:
    url: str
    status: int | None = None
    errors: list[str] = field(default_factory=list)
    assets: dict[str, int | None] = field(default_factory=dict)       # local js/css url -> status
    cache_control: dict[str, str] = field(default_factory=dict)


def _is_local_asset(url: str) -> bool:
    parts = urlsplit(url)
    return parts.hostname == BASE_HOST and parts.path.lower().endswith((".js", ".css"))


def _goto(page, path):
    """Open a page for the layout and script checks: wait for the document and its scripts and stylesheets
    (DOMContentLoaded), then up to 30 s more for the images ("load"). Image pages fetch hundreds of thumbnails through
    the test tunnel; under the full run's load the last one sometimes came after 2 minutes (2026-10-27), although the
    page finished in 2 s in a browser. The checks do not need the thumbnails."""
    resp = page.goto(BASE_URL + path, wait_until="domcontentloaded")
    try:
        page.wait_for_load_state("load", timeout=30000)
    except sync_api.TimeoutError:
        pass
    return resp


def visit(ctx, path: str) -> Visit:
    v = Visit(path)
    page = ctx.new_page()
    loaded: dict[str, int] = {}
    headers: dict[str, str] = {}

    def on_response(resp):
        if resp.request.resource_type in ("script", "stylesheet") and _is_local_asset(resp.url):
            loaded[resp.url] = resp.status
            headers[resp.url] = resp.headers.get("cache-control", "")

    page.on("pageerror", lambda err: v.errors.append(str(err)))
    page.on("response", on_response)
    try:
        resp = _goto(page, path)
        v.status = resp.status if resp else None
        page.wait_for_timeout(SETTLE_MS)
        referenced = page.eval_on_selector_all(
            "script[src], link[rel~='stylesheet'][href]",
            "els => els.map(e => e.src || e.href)")
        for url in referenced:
            if not _is_local_asset(url):
                continue
            if url not in loaded:  # e.g. served from memory cache without a response event
                r = ctx.request.get(url)
                loaded[url] = r.status
                headers[url] = r.headers.get("cache-control", "")
            v.assets[url] = loaded[url]
            v.cache_control[url] = headers.get(url, "")
    finally:
        page.close()
    return v


def _unexpected(errors: list[str]) -> list[str]:
    return [e for e in errors if not any(k in e for k in KNOWN_PAGE_ERRORS)]


_visits: dict[str, Visit] = {}


@pytest.fixture(scope="module")
def visited(desktop):
    def get(path):
        if path not in _visits:
            _visits[path] = visit(desktop, path)
        return _visits[path]
    return get


# a. header autocomplete -------------------------------------------------------------

# The header's smart box (search/smartBox.jsp, 2026-12-19) replaced the Taxa and Places boxes: one box, grouped
# suggestions from suggest.do; choosing one opens it at once (Brian 2026-12-08: no second step of pressing Go).
# The home page has its larger box and no header box (one search box per page, Brian Fisher 2026-12-19), so the
# tests take the page's smart box, whichever it is.
HEADER_BOX = ".smart_box .smart_box_input"
SMART_ITEM = ".smart_box .smart_box_item:not(.smart_box_example)"   # not the examples shown on an empty box


@pytest.mark.parametrize("typed,expected", [
    ("campon", "Camponotus"),
    ("madag", "Madagascar"),
])
def test_header_autocomplete(desktop, typed, expected):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially(typed, delay=80)
        suggestion = page.locator(SMART_ITEM, has_text=expected).first
        try:
            suggestion.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        except sync_api.TimeoutError:
            shown = page.locator(SMART_ITEM).all_inner_texts()
            pytest.fail(f"header box: no '{expected}' suggestion {SUGGEST_TIMEOUT_MS // 1000}s after typing "
                        f"'{typed}'; list shows {shown[:10]}; JS errors: {errors}")
        assert not _unexpected(errors), f"uncaught JS errors on /: {errors}"
    finally:
        page.close()


@pytest.mark.parametrize("typed,expected,lands", [
    ("campon", "Camponotus", "description.do"),
    ("madag", "Madagascar", "place.do"),
])
def test_choosing_a_suggestion_goes_there(desktop, typed, expected, lands):
    """Choosing a suggestion in the header's box opens that page at once, as on AntCat (Brian 2026-12-08)."""
    page = desktop.new_page()
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially(typed, delay=80)
        suggestion = page.locator(SMART_ITEM, has_text=expected).first
        suggestion.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        with page.expect_navigation(timeout=30000):
            suggestion.click()
        page.wait_for_load_state("load")
        assert lands in page.url or expected.lower() in page.url.lower() or "country.do" in page.url, \
            f"{typed}: landed on {page.url}"
        assert "/index" not in page.url and page.url.rstrip("/") != BASE_URL.rstrip("/"), page.url
    finally:
        page.close()


@pytest.mark.parametrize("typed,first,listed", [
    ("campon", "Camponotus", "description.do?taxonName=Camponotus"),
    ("CASENT010319", "CASENT0103190", "specimen.do?code=casent0103190"),
])
def test_enter_on_part_of_a_name_or_code_lists_the_matches(desktop, typed, first, listed):
    """Reviewers 2026-12-21: Enter after typing opened the first suggestion silently ("campon" the genus Camponotus,
    a partial code the first specimen that starts with it). Enter with nothing highlighted and no exact match opens
    the page that lists the matches, with the typed text."""
    page = desktop.new_page()
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially(typed, delay=80)
        page.locator(SMART_ITEM, has_text=first).first.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        with page.expect_navigation(timeout=PAGE_TIMEOUT_MS):
            field_.press("Enter")
        page.wait_for_load_state("load")
        assert "taxonName=" + typed in page.url, f"{typed} + Enter landed on {page.url}"
        results = page.locator(".aw-smart-results")
        assert results.count() == 1, f"{typed}: no list of matches on {page.url}"
        assert typed in results.inner_text()
        assert results.locator(f'a[href*="{listed}"]').count() >= 1, f"{typed}: {first} is not listed"
        assert page.locator(HEADER_BOX).first.input_value() == typed, "the search box lost the typed text"
    finally:
        page.close()


def test_enter_on_a_highlighted_suggestion_opens_it(desktop):
    """Arrow down to a suggestion, then Enter: that page opens."""
    page = desktop.new_page()
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially("campon", delay=80)
        page.locator(SMART_ITEM, has_text="Camponotus").first.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        field_.press("ArrowDown")
        chosen = page.locator('.smart_box .smart_box_item[aria-selected="true"]').first.inner_text().strip()
        with page.expect_navigation(timeout=PAGE_TIMEOUT_MS):
            field_.press("Enter")
        page.wait_for_load_state("load")
        assert page.locator(".aw-smart-results").count() == 0, f"a highlighted choice ({chosen}) opened the list page"
        assert "taxonName=campon&" not in page.url + "&", page.url
    finally:
        page.close()


def test_the_line_of_more_names_opens_the_list_of_all_names(desktop):
    """A user, 2026-12-21: subspecies did not show under a typed genus. The box's last line of names says how many
    more there are; choosing it opens the page that lists every name, subspecies included."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially("Camponotus", delay=80)
        more = page.locator(".smart_box .smart_box_more").first
        more.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        assert "more names: show all" in more.inner_text(), more.inner_text()
        with page.expect_navigation(timeout=PAGE_TIMEOUT_MS):
            more.click()
        page.wait_for_load_state("load")
        assert "matches=names" in page.url, page.url
        names = page.locator(".aw-smart-results .aw-smart-name li")
        assert names.count() > 500, f"only {names.count()} names listed on {page.url}"
        assert not _unexpected(errors), errors
    finally:
        page.close()


def test_an_old_name_is_suggested_and_opens_its_page(desktop):
    """A user, 2026-12-21: an old name answered only that it is not in the database. The box suggests it marked with
    its current valid name; choosing it opens the old name's page, whose note says what the name is."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        page.goto(BASE_URL + "/", wait_until="load")
        field_ = page.locator(HEADER_BOX).first
        field_.click()
        field_.press_sequentially("Iridomyrmex humilis", delay=80)
        suggestion = page.locator(SMART_ITEM, has_text="Iridomyrmex humilis: now Linepithema humile").first
        suggestion.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        with page.expect_navigation(timeout=PAGE_TIMEOUT_MS):
            suggestion.click()
        page.wait_for_load_state("load")
        assert "description.do" in page.url and "iridomyrmex" in page.url.lower(), page.url
        note = page.locator("#name_note")
        assert note.count() == 1 and "Linepithema humile" in note.inner_text(), "no note of the old name on " + page.url
        assert not _unexpected(errors), errors
    finally:
        page.close()


# b. no uncaught JavaScript errors -------------------------------------------------------

@pytest.mark.parametrize("name", list(KEY_PAGES))
def test_no_uncaught_js_errors(visited, name):
    v = visited(KEY_PAGES[name])
    assert v.status is not None and v.status < 500, f"{v.url}: HTTP {v.status}"
    assert not _unexpected(v.errors), f"{v.url}: uncaught JS errors: {v.errors}"


# c. local scripts and stylesheets load and are versioned -------------------------------

@pytest.mark.parametrize("name", list(KEY_PAGES))
def test_local_assets_load_and_are_versioned(visited, name):
    v = visited(KEY_PAGES[name])
    assert v.assets, f"{v.url}: no local scripts or stylesheets found (page did not render?)"
    problems = []
    for url, status in sorted(v.assets.items()):
        short = url.replace(BASE_URL, "")
        if status != 200:
            problems.append(f"{short}: HTTP {status}")
        token = parse_qs(urlsplit(url).query).get("v", [""])[0]
        if not VERSION_TOKEN.match(token):
            problems.append(f"{short}: no ?v=<8 hex> token (Asset.url)")
        elif "max-age" not in v.cache_control.get(url, ""):
            problems.append(f"{short}: no Cache-Control max-age (AssetCacheFilter)")
    assert not problems, f"{v.url}:\n  " + "\n  ".join(problems)


# d. phone width ---------------------------------------------------------------------

@pytest.fixture(scope="module")
def phone(playwright, browser):
    device = dict(playwright.devices["iPhone 13"])   # 390x844, touch, mobile user agent
    device.pop("default_browser_type", None)
    device["viewport"] = {"width": 390, "height": 844}
    ctx = _context(browser, **device)
    yield ctx
    ctx.close()


@pytest.mark.parametrize("name", list(PHONE_PAGES))
def test_phone_width_no_js_errors(phone, name):
    v = visit(phone, PHONE_PAGES[name])
    assert v.status is not None and v.status < 500, f"{v.url}: HTTP {v.status}"
    assert not _unexpected(v.errors), f"{v.url} at 390x844: uncaught JS errors: {v.errors}"


# Page wider than the screen? antweb.css sets overflow-x on html and body, which can make body its own
# sideways-scrolling box, so both are measured.
OVERFLOW_JS = """() => { const d = document.documentElement, b = document.body;
    const w = Math.max(d.scrollWidth, b ? b.scrollWidth : 0);
    const wide = [...document.querySelectorAll('body *')].filter(e => e.getBoundingClientRect().right > d.clientWidth + 1)
        .slice(0, 5).map(e => e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + (typeof e.className === 'string' && e.className ? '.' + e.className.trim().split(/\\s+/).join('.') : ''));
    return {scrollWidth: w, clientWidth: d.clientWidth, wide}; }"""


def _open_settled(ctx, path):
    page = ctx.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    # every address the page itself went to, for the message of a test that a navigation broke
    page.went_to = []
    page.on("framenavigated", lambda frame: page.went_to.append(frame.url) if frame == page.main_frame else None)
    _goto(page, path)
    page.wait_for_timeout(SETTLE_MS)
    return page


def _assert_fits(page, path, where):
    o = page.evaluate(OVERFLOW_JS)
    assert o["scrollWidth"] <= o["clientWidth"] + 1, \
        f"{path} {where}: page scrolls sideways ({o['scrollWidth']} px content in {o['clientWidth']} px); wide: {o['wide']}"


@pytest.mark.parametrize("name", list(PHONE_PAGES))
def test_phone_page_fits_screen(phone, name):
    page = _open_settled(phone, PHONE_PAGES[name])
    try:
        _assert_fits(page, PHONE_PAGES[name], "at 390 px")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


# 990 px wide on a 390 px screen until 31 Dec 2026, the numbers off the screen (review of 30 Dec 2026).
@pytest.mark.parametrize("path", ["/countries.do", "/museums.do"])
def test_phone_list_of_places_fits_screen(phone, path):
    page = _open_settled(phone, path)
    try:
        _assert_fits(page, path, "at 390 px")
        assert page.locator("#place_list table").count() == 1
        # Brian Fisher, 1 Jan 2027 (D-764): a table wider than the screen scrolls in its own box, the page does not
        # grow: every table that is wider than the screen has an ancestor that scrolls sideways and fits the screen.
        loose = page.evaluate("""() => { const w = document.documentElement.clientWidth;
            return [...document.querySelectorAll('#place_list table')].filter(t => t.scrollWidth > w + 1).filter(t => {
                for (let p = t.parentElement; p && p !== document.body; p = p.parentElement) {
                    const o = getComputedStyle(p).overflowX;
                    if ((o === 'auto' || o === 'scroll') && p.getBoundingClientRect().right <= w + 1) return false;
                }
                return true; }).length; }""")
        assert loose == 0, f"{path}: {loose} wide table(s) outside a scroll box at 390 px"
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


# Review of 1 Jan 2027: the menu of Field guide opened under View images, the first button.
@pytest.mark.parametrize("path", ["/taxonomicPage.do?rank=species&countryName=Reunion", "/country.do?name=Chagos%20Islands"])
def test_phone_field_guide_menu_is_under_its_button(phone, path):
    page = _open_settled(phone, path)
    try:
        page.locator("#place_field_guide").click()
        menu, button = page.locator("#pfg_choices").bounding_box(), page.locator("#project_fg").bounding_box()
        assert menu and button, path
        assert menu["x"] < button["x"] + button["width"] and menu["x"] + menu["width"] > button["x"], (menu, button)
        assert menu["y"] >= button["y"] + button["height"] - 3, (menu, button)
        assert menu["x"] >= 0 and menu["x"] + menu["width"] <= 391, f"{path}: the menu leaves the screen: {menu}"
        other = page.locator("#place_view_images").bounding_box()
        assert abs(menu["x"] - other["x"]) > 20, f"{path}: the menu stands under View images"
    finally:
        page.close()


@pytest.mark.parametrize("name", list(PHONE_PAGES))
def test_phone_header_search_and_menu(phone, name):
    path = PHONE_PAGES[name]
    page = _open_settled(phone, path)
    try:
        box = page.locator(HEADER_BOX).first
        assert box.is_visible(), f"{path}: header search box not visible at 390 px"
        bb = box.bounding_box()
        assert bb and bb["x"] >= 0 and bb["x"] + bb["width"] <= 391 and bb["width"] >= 150, \
            f"{path}: header search box not usable at 390 px: {bb}"
        box.click()
        box.press_sequentially("campon", delay=80)
        suggestion = page.locator(SMART_ITEM, has_text="Camponotus").first
        try:
            suggestion.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        except sync_api.TimeoutError:
            pytest.fail(f"{path}: no 'Camponotus' suggestion at 390 px; JS errors: {page.errors}")
        _assert_fits(page, path, "with the suggestion list open")
        page.keyboard.press("Escape")

        toggle = page.locator("#aw_menu_toggle")
        assert toggle.is_visible(), f"{path}: no menu button at 390 px"
        assert page.locator("#site_footer #site_links").count() == 1, f"{path}: site links not in the site footer"
        assert not page.locator("#browseby").is_visible(), f"{path}: Browse menu should start folded away"
        toggle.click()
        page.locator("#browseby").wait_for(state="visible", timeout=5000)
        assert toggle.get_attribute("aria-expanded") == "true"
        _assert_fits(page, path, "with the menu open")
        toggle.click()
        page.locator("#browseby").wait_for(state="hidden", timeout=5000)
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


@pytest.mark.parametrize("name", list(PHONE_PAGES))
def test_desktop_layout_unchanged(desktop, name):
    """At 1280 px the responsive rules must not apply: no menu button, full header, no sideways scroll."""
    path = PHONE_PAGES[name]
    page = _open_settled(desktop, path)
    try:
        assert not page.locator("#aw_menu_toggle").is_visible(), f"{path}: phone menu button shown at 1280 px"
        assert page.locator("#site_footer #site_links").is_visible(), f"{path}: site footer links hidden at 1280 px"
        assert page.locator("#browseby").is_visible(), f"{path}: Browse menu hidden at 1280 px"
        header = page.locator("#masthead .header").bounding_box()
        assert header and abs(header["width"] - 1000) <= 1, f"{path}: header is no longer 1000 px wide: {header}"
        _assert_fits(page, path, "at 1280 px")
    finally:
        page.close()


SIDE_COLUMN_PAGES = {
    # many castes and subcastes: the "Imaged:" line is long (Brian Fisher 2026-10-28: image and map at the bottom)
    "many castes": "/description.do?genus=camponotus&species=strangulatus&rank=species",
    "one caste": "/description.do?genus=nesomyrmex&species=clavipilis&rank=species",
}


@pytest.mark.parametrize("name", list(SIDE_COLUMN_PAGES))
def test_species_image_and_map_beside_the_text(desktop, name):
    """At 1280 px the species page's image and map column (#page_data > .left) floats beside the text, at its top,
    and the "Imaged:" line wraps inside it instead of widening it."""
    path = SIDE_COLUMN_PAGES[name]
    page = _open_settled(desktop, path)
    try:
        box = page.evaluate("""() => { const d = document.getElementById('page_data');
            const l = d && d.querySelector(':scope > .left'); if (!l) return null;
            const ic = document.getElementById('imaged_castes');
            return {page: d.getBoundingClientRect().top, left: l.getBoundingClientRect().top,
                    width: l.getBoundingClientRect().width, line: ic ? ic.getBoundingClientRect().width : null}; }""")
        if box is None:
            pytest.skip(f"{path}: no image and map column on this page")
        assert box["left"] - box["page"] < 200, f"{path}: the image and map column starts {box['left'] - box['page']:.0f} px below the top of the page text: {box}"
        assert box["width"] <= 300, f"{path}: the image and map column is {box['width']:.0f} px wide: {box}"
    finally:
        page.close()


# e. wide lists at phone width -----------------------------------------------------------

SPECIES_LIST = "/taxonomicPage.do?rank=species&countryName=Reunion"

# Measures the first div.aw-list-scroll box: its size, the frame classes (responsive.js), the first
# stripe row and the first-column cell of the first (or first striped) row.
LIST_JS = """(firstCol) => { const box = document.querySelector('.aw-list-scroll');
    if (!box) return null;
    const cs = getComputedStyle(box);
    const rows = [...box.querySelectorAll('.specimen_layout')];
    const c0 = rows.length && rows[0].querySelector(firstCol);
    if (c0) c0.scrollIntoView({block: 'center', inline: 'nearest'});
    const br = box.getBoundingClientRect();
    const alt = box.querySelector('.specimen_layout.specimen_layout_alt');
    const cell = (row) => row && row.querySelector(firstCol);
    const at = (el) => { if (!el) return null;
        const r = el.getBoundingClientRect();
        const hit = document.elementFromPoint(Math.min(r.left + 8, br.right - 1), r.top + Math.min(8, r.height / 2));
        return {left: r.left, right: r.right, width: r.width, visible: !!hit && (hit === el || el.contains(hit)),
                bg: getComputedStyle(el).backgroundColor}; };
    return {overflowX: cs.overflowX, scrollWidth: box.scrollWidth, clientWidth: box.clientWidth,
        scrollLeft: box.scrollLeft, boxLeft: br.left, boxRight: br.right,
        frame: box.parentNode.className || '', rows: rows.length,
        rowWidth: rows.length ? rows[0].getBoundingClientRect().width : 0,
        first: at(cell(rows[0])), alt: at(cell(alt)),
        altRowBg: alt ? getComputedStyle(alt).backgroundColor : null}; }"""


def _specimen_list_path(ctx) -> str:
    """A specimen list known to have rows: the first Reunion species' Reunion specimens link."""
    page = _open_settled(ctx, SPECIES_LIST)
    try:
        hrefs = page.eval_on_selector_all(
            ".specimen_layout .list_extras.specimens a[href*='browse.do']",
            "els => els.map(a => a.getAttribute('href')).filter(h => !/global=true/.test(h))")
    finally:
        page.close()
    assert hrefs, f"{SPECIES_LIST}: no Reunion specimen links in the species list"
    parts = urlsplit(hrefs[0] if "://" in hrefs[0] else BASE_URL + "/" + hrefs[0].lstrip("/"))
    return parts.path + ("?" + parts.query if parts.query else "")


def _check_wide_list(page, path, first_col):
    _assert_fits(page, path, "at 390 px")
    m = page.evaluate(LIST_JS, first_col)
    assert m, f"{path}: no div.aw-list-scroll around the list"
    assert m["rows"] > 0, f"{path}: no list rows"
    assert m["overflowX"] in ("auto", "scroll"), f"{path}: list box does not scroll sideways: {m}"
    assert m["scrollWidth"] > m["clientWidth"] + 20, f"{path}: list is not wider than its box at 390 px: {m}"
    assert m["rowWidth"] >= m["scrollWidth"] - 1, \
        f"{path}: row shading stops at {m['rowWidth']} px of a {m['scrollWidth']} px wide list"
    assert "aw-more-right" in m["frame"], f"{path}: no edge shadow for the hidden columns: {m['frame']!r}"
    assert m["first"] and m["first"]["visible"], f"{path}: first column not visible before scrolling: {m}"

    page.evaluate("() => { const b = document.querySelector('.aw-list-scroll'); b.scrollLeft = b.scrollWidth; "
                  "b.dispatchEvent(new Event('scroll')); }")
    page.wait_for_timeout(300)
    m = page.evaluate(LIST_JS, first_col)
    assert m["scrollLeft"] > 20, f"{path}: list box did not scroll: {m}"
    f = m["first"]
    assert f and f["left"] >= m["boxLeft"] - 1 and f["right"] <= m["boxRight"] + 1 and f["visible"], \
        f"{path}: first column ({first_col}) scrolled out of view: {m}"
    if m["alt"]:
        assert m["alt"]["bg"] == m["altRowBg"], \
            f"{path}: sticky column background {m['alt']['bg']} does not match the row shading {m['altRowBg']}"
    assert "aw-scrolled" in m["frame"] and "aw-more-right" not in m["frame"], \
        f"{path}: frame classes not updated after scrolling to the end: {m['frame']!r}"
    _assert_fits(page, path, "after scrolling the list")


@pytest.mark.parametrize("kind", ["species list", "specimen list"])
def test_phone_wide_list_scrolls_in_its_own_box(phone, kind):
    path = SPECIES_LIST if kind == "species list" else _specimen_list_path(phone)
    first_col = ".sd_name" if kind == "species list" else ".sd_specimen_code"
    page = _open_settled(phone, path)
    try:
        _check_wide_list(page, path, first_col)
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_desktop_species_list_unchanged(desktop):
    """At 1280 px the list keeps its 1000 px rows and nothing scrolls sideways inside or outside it."""
    page = _open_settled(desktop, SPECIES_LIST)
    try:
        _assert_fits(page, SPECIES_LIST, "at 1280 px")
        m = page.evaluate("""() => { const box = document.querySelector('.aw-list-scroll');
            const d = box && box.querySelector('.specimen_layout .sd_data');
            return box && {frame: box.parentNode.className || '', overflowX: getComputedStyle(box).overflowX,
                sdData: d ? d.getBoundingClientRect().width : 0,
                sticky: d ? getComputedStyle(d.querySelector('.sd_name')).position : ''}; }""")
        assert m, f"{SPECIES_LIST}: no div.aw-list-scroll around the list"
        assert m["overflowX"] == "visible", f"{SPECIES_LIST}: list box scrolls at 1280 px: {m}"
        assert abs(m["sdData"] - 1000) <= 1, f"{SPECIES_LIST}: list rows are no longer 1000 px wide: {m}"
        assert m["sticky"] != "sticky" and "aw-scroll-frame" not in m["frame"], \
            f"{SPECIES_LIST}: phone list rules applied at 1280 px: {m}"
    finally:
        page.close()


# f. home page links (2026-10-19) ---------------------------------------------------------
# The home page text is white on a dark photo and black. Every text link in the page body and the
# footer must look like a link: underlined, or a colour different from the body text, and its colour
# must have at least 4.5:1 contrast against black (WCAG AA). The band under the subfamily strip (2026-12-23) has a
# button-style link, How to participate. The slideshow (image links) is left out.
HOME_LINKS_JS = """() => {
  const rgb = s => (s.match(/[\\d.]+/g) || []).slice(0, 3).map(Number);
  const lum = c => { const v = c.map(x => { x /= 255; return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); });
                     return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]; };
  const ratio = (a, b) => { const la = lum(a), lb = lum(b); return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05); };
  const body = rgb(getComputedStyle(document.querySelector('#mission')).color);
  const out = [];
  document.querySelectorAll('#page_data.home a, #home_lower a').forEach(a => {
    if (a.closest('#slideshow') || !a.textContent.trim() || !a.getClientRects().length) return;
    const cs = getComputedStyle(a);
    const color = rgb(cs.color);
    const underlined = cs.textDecorationLine.includes('underline');
    const distinct = color.join() !== body.join();
    const button = a.classList.contains('home_button');
    const contrast = button ? ratio(color, rgb(cs.backgroundColor)) : ratio(color, [0, 0, 0]);
    out.push({text: a.textContent.trim().slice(0, 40), underlined, distinct, button, contrast});
  });
  return out;
}"""


@pytest.mark.parametrize("where", ["desktop", "phone"])
def test_home_page_links_look_like_links(request, where):
    ctx = request.getfixturevalue(where)
    page = _open_settled(ctx, "/")
    try:
        links = page.evaluate(HOME_LINKS_JS)
        assert len(links) >= 10, f"only {len(links)} text links found on the home page"
        plain = [l["text"] for l in links if not l["button"] and not (l["underlined"] or l["distinct"])]
        assert not plain, f"{where}: home page links that look like body text: {plain}"
        low = [(l["text"], round(l["contrast"], 1)) for l in links if l["contrast"] < 4.5]
        assert not low, f"{where}: home page links below 4.5:1 contrast: {low}"
        # The site footer (black, 2026-12-08) is a block of link columns: its text links need the same contrast.
        footer = page.evaluate("""() => {
          const rgb = s => (s.match(/[\\d.]+/g) || []).slice(0, 3).map(Number);
          const lum = c => { const v = c.map(x => { x /= 255; return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); });
                             return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]; };
          const out = [];
          document.querySelectorAll('#site_footer a').forEach(a => {
            if (!a.textContent.trim() || !a.getClientRects().length) return;
            const l = lum(rgb(getComputedStyle(a).color));
            out.push([a.textContent.trim().slice(0, 40), Math.round((l + 0.05) / 0.05 * 10) / 10]);
          });
          return out;
        }""")
        assert len(footer) >= 6, f"{where}: only {len(footer)} text links in the site footer"
        assert not [f for f in footer if f[1] < 4.5], f"{where}: footer links below 4.5:1 on black: {footer}"
        button = page.locator("#home_band a.home_button", has_text="How to participate")
        assert button.is_visible(), f"{where}: no How to participate button"
        assert button.get_attribute("href").endswith("/documentation.do")
        # the six collections are no longer on the home page (2026-12-23); World Ant Collections lists them
        world = page.locator("#home_more a[href$='/worldants.do']")
        assert world.count() == 1 and world.first.is_visible(), f"{where}: no visible link to /worldants.do"
        if where == "phone":
            _assert_fits(page, "/", "at 390 px")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


# g. home page between phone and desktop width (2026-10-20) --------------------------------------
# Brian: the home page boxes misbehaved when the window was resized (the right box dropped below the
# others and the subfamily strip spilled over). At 900 px the page must not scroll sideways, the three
# top boxes stay in one row, and the strip scrolls inside its own box.
@pytest.fixture(scope="module")
def tablet(browser):
    ctx = _context(browser, viewport={"width": 900, "height": 900})
    yield ctx
    ctx.close()


def test_home_page_at_900px(tablet):
    page = _open_settled(tablet, "/")
    try:
        _assert_fits(page, "/", "at 900 px")
        tops = page.evaluate("""() => ['#stats', '#mission', '#recent_activity'].map(s => {
            const b = document.querySelector(s).getBoundingClientRect(); return [b.top, b.left, b.right]; })""")
        (st, sl, sr), (mt, ml, mr), (rt, rl, rr) = tops
        assert abs(st - rt) < 60 and abs(mt - rt) < 60, f"top boxes not in one row at 900 px: {tops}"
        assert sr <= ml + 1 and mr <= rl + 1, f"top boxes overlap at 900 px: {tops}"
        strip = page.evaluate("""() => { const s = document.querySelector('#slideshow'), c = document.querySelector('#home_upper');
            return [s.getBoundingClientRect().right, c.getBoundingClientRect().right]; }""")
        assert strip[0] <= strip[1] + 1, f"subfamily strip wider than the page box at 900 px: {strip}"
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


# g2. home page: one band of three columns under the subfamily strip (2026-12-23) -----------------
# Brian: "the boxy layout at the bottom could be improved, maybe we have too much text". The lower section was 525 px
# tall, four blocks styled four ways, see-through over the photograph, and a white band showed above the footer.
HOME_BAND_JS = """() => {
  const box = e => { const b = e.getBoundingClientRect(); return {top: b.top, bottom: b.bottom, left: b.left, right: b.right, height: b.height}; };
  const band = document.querySelector('#home_band');
  const inner = document.querySelector('#site_footer .site_footer_inner');
  const cs = getComputedStyle(band);
  return {
    band: box(band),
    cols: [...band.querySelectorAll('.home_band_col')].map(box),
    heads: [...band.querySelectorAll('h2')].map(h => h.textContent.trim()),
    background: cs.backgroundColor, image: cs.backgroundImage,
    footerTop: inner.getBoundingClientRect().top,
    links: [...band.querySelectorAll('a')].map(a => ({text: a.textContent.trim(), href: a.href, height: a.getBoundingClientRect().height})),
  };
}"""


def _home_band(page, where):
    b = page.evaluate(HOME_BAND_JS)
    assert b["heads"] == ["Contribute", "Community", "More"], f"{where}: {b['heads']}"
    assert len(b["cols"]) == 3, f"{where}: {len(b['cols'])} columns"
    # its own solid background: a colour with no transparency and no picture
    assert b["image"] == "none" and re.fullmatch(r"rgb\(\d+, \d+, \d+\)", b["background"]), \
        f"{where}: the band's background is {b['background']} {b['image']}"
    # no white band above the footer: the band ends where the footer's black begins
    assert abs(b["footerTop"] - b["band"]["bottom"]) <= 1, \
        f"{where}: {b['footerTop'] - b['band']['bottom']} px between the band and the footer"
    assert [l["text"] for l in b["links"]] == ["How to participate", "Specimen contributors", "Curators",
                                               "Photographers", "Staff", "World Ant Collections", "Ant Course"], b["links"]
    return b


def test_home_page_band_at_1280px(desktop):
    page = _open_settled(desktop, "/")
    try:
        b = _home_band(page, "1280 px")
        c1, c2, c3 = b["cols"]
        assert abs(c1["top"] - c2["top"]) <= 1 and abs(c2["top"] - c3["top"]) <= 1, f"columns not in one row: {b['cols']}"
        assert c1["right"] <= c2["left"] + 1 and c2["right"] <= c3["left"] + 1, f"columns overlap: {b['cols']}"
        assert max(abs(c1["height"] - c2["height"]), abs(c2["height"] - c3["height"])) <= 1, f"columns differ in height: {b['cols']}"
        widths = [c["right"] - c["left"] for c in b["cols"]]
        assert max(widths) - min(widths) <= 2, f"columns differ in width: {widths}"
        assert b["band"]["height"] < 220, f"the band is {b['band']['height']} px tall at 1280 px (it was 525)"
        upper = page.evaluate("() => { const b = document.querySelector('#home_upper').getBoundingClientRect(); return [b.left, b.right]; }")
        assert abs(upper[0] - b["band"]["left"]) <= 1 and abs(upper[1] - b["band"]["right"]) <= 1, \
            f"the band is not as wide as the rest of the page: {upper} {b['band']}"
        # every link of the band to an AntWeb page answers
        for link in b["links"]:
            if urlsplit(link["href"]).hostname != urlsplit(BASE_URL).hostname:
                continue
            r = page.request.get(link["href"])
            assert r.status == 200, f"{link['text']}: {link['href']} answered {r.status}"
        _assert_fits(page, "/", "at 1280 px")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_home_page_band_at_390px(phone):
    page = _open_settled(phone, "/")
    try:
        b = _home_band(page, "390 px")
        c1, c2, c3 = b["cols"]
        assert c1["bottom"] <= c2["top"] + 1 and c2["bottom"] <= c3["top"] + 1, f"columns not one under the other: {b['cols']}"
        assert abs(c1["left"] - c2["left"]) <= 1 and abs(c2["left"] - c3["left"]) <= 1, f"columns not in one column: {b['cols']}"
        short = [(l["text"], l["height"]) for l in b["links"] if l["height"] < 44]
        assert not short, f"links less than 44 px tall to tap: {short}"
        # production review of 9.5.0 (23 Dec 2026): "· Staff" alone on a line, uneven lines under More
        dots = page.evaluate("() => [...document.querySelectorAll('#home_band .home_band_sep')].filter(e => e.getClientRects().length).length")
        assert dots == 0, "a separating dot is shown on a phone, where it can start a line"
        more = page.evaluate("""() => [...document.querySelectorAll('#home_more p')].map(p => {
            const w = document.createTreeWalker(p, NodeFilter.SHOW_TEXT), boxes = [];
            while (w.nextNode()) { const r = document.createRange(); r.selectNodeContents(w.currentNode); boxes.push(...r.getClientRects()); }
            const tops = [...new Set(boxes.filter(b => b.width > 1).map(b => Math.round(b.bottom)))].sort((a, b) => a - b);
            return tops.slice(1).map((t, i) => t - tops[i]); })""")
        steps = [d for p in more for d in p if d > 4]
        assert steps and max(steps) - min(steps) <= 2, f"the lines under More are unevenly spaced: {more}"
        _assert_fits(page, "/", "at 390 px")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_home_page_band_at_768px(browser):
    """One column from 768 px down (a tablet held upright)."""
    ctx = _context(browser, viewport={"width": 768, "height": 1024})
    try:
        page = _open_settled(ctx, "/")
        b = _home_band(page, "768 px")
        c1, c2, c3 = b["cols"]
        assert c1["bottom"] <= c2["top"] + 1 and c2["bottom"] <= c3["top"] + 1, f"columns not one under the other: {b['cols']}"
        _assert_fits(page, "/", "at 768 px")
    finally:
        ctx.close()


# h. sorting a search result keeps the search (2026-10-26) ------------------------------------

SORT_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
               "&genus=Mystrium&resultRank=specimen")


def _showing(page) -> str:
    """The total of the specimen list: its count line "463 specimens · 1–200 shown · 5 of these with images" carries
    the numbers (22 Dec 2026; it was "Showing 1–200 of 463 specimens"); the old prepare pages keep the old words."""
    line = page.locator("#result_count")
    if line.count() and line.first.get_attribute("data-total"):
        return line.first.get_attribute("data-total")
    m = re.search(r"Showing [\d,]+[^\d]+[\d,]+ of ([\d,]+)", page.inner_text("body"))
    return m.group(1) if m else ""


# Michele Esposito's search of 2026-11-03: a pasted list of specimen codes and sortBy early in the address.
SORT_CODES_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&isIgnoreInsufficientCriteria=false"
                     "&sortBy=taxonname&collGroupOpen=none&family=Formicidae&subfamily=none&genus=none"
                     "&specimenCodeSearchType=contains&specimenCode=casent0040404%0D%0Acasent0040404-d01%0D%0A"
                     "casent0063687%0D%0Acasent0063687-d11%0D%0A&statusSet=complete&redFlagOption=exclude"
                     "&resultRank=specimen&output=list&sortOrder=down")


def test_sort_of_a_pasted_code_list_keeps_the_codes(desktop):
    """Sorting by specimen code a search of pasted codes whose address has sortBy near the start: the same specimens,
    sorted (2026-11-03: "Not enough search criteria"; the script cut the decoded query at its first line break)."""
    page = desktop.new_page()
    try:
        page.goto(BASE_URL + SORT_CODES_SEARCH, wait_until="load")
        before = _showing(page)
        if not before:
            pytest.skip("none of the four specimens is on this server")
        with page.expect_navigation(wait_until="load"):
            page.select_option("#sortBy_select", "code")
        body = page.inner_text("body")
        assert "Not enough search criteria" not in body and "not a complete search" not in body and "Invalid searchType" not in body, page.url
        assert "sortBy=code" in page.url and page.url.count("sortBy=") == 1, page.url
        assert "casent0040404%0D%0Acasent0040404-d01" in page.url, page.url
        assert _showing(page) == before, f"sorted search shows {_showing(page)} specimens, the search {before}"
    finally:
        page.close()


def test_sort_dropdown_keeps_the_search(desktop):
    """The Sort by list runs the same search again, sorted. Until 2026-10-26 the script lost the search criteria
    ($.url(url) returned an empty query) and every sort showed "Invalid searchType: not found"."""
    page = desktop.new_page()
    try:
        page.goto(BASE_URL + SORT_SEARCH, wait_until="load")
        before = _showing(page)
        assert before, "the search shows no 'Showing ... of N'"
        with page.expect_navigation(wait_until="load"):
            page.select_option("#sortBy_select", "code")
        body = page.inner_text("body")
        assert "not a complete search" not in body and "Invalid searchType" not in body, page.url
        assert "sortBy=code" in page.url and "genus=Mystrium" in page.url, page.url
        assert _showing(page) == before, f"sorted search shows {_showing(page)} specimens, the search {before}"
    finally:
        page.close()


# Compare images (2026-12-10, the ant team in Madagascar): the view and caste switches, the size slider and the
# enlarged image work in a browser. The data of the page is checked in test_compare_images.py.
COMPARE_IMAGES = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
                  "&output=compareImages&searchType=equals&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+voeltzkowi")


def test_compare_images_switches(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, COMPARE_IMAGES)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#compare_images .ci_column").count() >= 3
        heads = page.locator("#compare_images .ci_tile img")
        assert heads.count() > 0, "no image shown at first (Head, the first caste with images)"
        assert all("_h_" in src for src in heads.evaluate_all("els => els.map(e => e.getAttribute('src') || e.dataset.src)"))
        # the View switch has the words alone (wording review, 22 Dec 2026: "Head 21 Profile 21 Dorsal 21" said one
        # number three times); the Caste switch says how many specimens each caste has, and its tooltip what it counts
        labels = [t.strip() for t in page.locator("#ci_views button").all_inner_texts()]
        assert labels == ["Head", "Profile", "Dorsal", "All three"], labels
        castes = page.locator("#ci_castes button")
        assert castes.count() >= 1 and all(re.search(r"\s[\d,]+$", t.strip()) for t in castes.all_inner_texts()), castes.all_inner_texts()
        # the tooltip says what the number counts, and that follows the View (a visitor, 22 Dec 2026: "All 40" beside
        # "41 imaged specimens"): with Head chosen "67 worker specimens with a head image", All "84 specimens with a
        # head image"; with All three "... with images" (checked below)
        def caste_titles(what):
            titles = [castes.nth(i).get_attribute("title") or "" for i in range(castes.count())]
            assert titles and all(re.fullmatch(r"[\d,]+ (?:[a-z /]+ )?specimens? with " + what, t) for t in titles), titles
            # the number in the tooltip is the number on the button
            numbers = [re.search(r"([\d,]+)$", t.strip()).group(1) for t in castes.all_inner_texts()]
            assert [t.split(" ")[0] for t in titles] == numbers, (titles, numbers)
            return titles
        head_titles = caste_titles("a head image")
        assert re.fullmatch(r"[\d,]+ specimens? with a head image", head_titles[-1]), "All names a caste: " + head_titles[-1]
        assert page.locator("#ci_zoom").inner_text().strip() == "Zoom all to one part"
        page.click("#ci_views button[data-view='p']")
        profiles = page.locator("#compare_images .ci_tile img")
        assert profiles.count() > 0
        assert all("_p_" in src for src in profiles.evaluate_all("els => els.map(e => e.getAttribute('src') || e.dataset.src)"))
        assert "view=p" in page.evaluate("location.hash")
        caste_titles("a profile image")
        # the address is still the search (the page has a <base>: a bare "#..." would leave the search out)
        assert "output=compareImages" in page.url and "advancedSearch.do" in page.url, page.url
        assert "\u00c2" not in page.locator("#compare_images").inner_text(), "garbled separator in the captions"
        for button in page.locator("#ci_castes button:not([disabled])").all():
            button.click()
            assert page.locator("#compare_images .ci_tile").count() > 0, "an enabled caste shows no image"
        assert page.locator("#ci_castes button[disabled]").count() + page.locator("#ci_castes button:not([disabled])").count() >= 4
        # larger tiles use the high resolution image
        page.eval_on_selector("#ci_size", "e => { e.value = e.max; e.dispatchEvent(new Event('input')); }")
        assert "_high." in page.locator("#compare_images .ci_tile img").first.get_attribute("src")
        # a click enlarges; the arrow keys step to the neighbouring species; Escape closes
        page.locator("#compare_images .ci_tile img").first.click()
        page.wait_for_selector("#ci_enlarged:not([hidden])")
        first = page.locator("#ci_enlarged img").get_attribute("src")
        page.keyboard.press("ArrowRight")
        # the photo changes once it has loaded, together with its caption (Lucas Ralambo 2026-12-14)
        page.wait_for_function("f => document.querySelector('#ci_enlarged img').getAttribute('src') != f", arg=first, timeout=20000)
        code = page.evaluate("() => decodeURIComponent(document.querySelector('#ci_enlarged img').getAttribute('src').split('/images/')[1].split('/')[0])")
        assert code.upper() in page.locator("#ci_enlarged .ci_caption").inner_text(), "the caption names another specimen than the photo"
        page.keyboard.press("Escape")
        assert page.locator("#ci_enlarged").is_hidden()
        # "All three": head, profile and dorsal of the same specimen side by side (Brian Fisher 2026-12-10, an option
        # for the team to judge): one row a specimen, its views in the order head, profile, dorsal
        page.click("#ci_views button[data-view='all']")
        rows = page.locator("#compare_images .ci_tile").evaluate_all(
            "els => els.map(e => [...e.querySelectorAll('img')].map(i => (i.getAttribute('src').match(/_([hpd])_\\d+_/) || [])[1]))")
        assert rows and all(r for r in rows), "a specimen row without an image"
        assert any(r == ["h", "p", "d"] for r in rows), "no specimen shows head, profile and dorsal side by side"
        assert all(r == sorted(r, key="hpd".index) for r in rows), "views out of order in a row"
        assert "view=all" in page.evaluate("location.hash")
        caste_titles("images")
        page.locator("#compare_images .ci_tile img").nth(1).click()
        page.wait_for_selector("#ci_enlarged:not([hidden])")
        page.keyboard.press("ArrowDown")
        page.keyboard.press("Escape")
        assert page.locator("#ci_enlarged").is_hidden()
        # the address keeps the choice: opened again, the same view shows
        page.goto(BASE_URL + COMPARE_IMAGES + "#view=d", wait_until="domcontentloaded")
        page.wait_for_selector("#compare_images .ci_column")
        shown = page.locator("#compare_images .ci_tile img").evaluate_all("els => els.map(e => e.getAttribute('src') || e.dataset.src)")
        assert shown and all("_d_" in src for src in shown)
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


# View images, the fourth column (Brian Fisher 19 Dec): the label, a map of the specimen or a map of its species
# beside the head, profile and dorsal, switched in the column's head (the label by default); a narrow name column;
# "Only rows with something missing" (used for checking an imaging upload) is a quiet link, not a big button.
VIEW_IMAGES = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
               "&output=viewImages&searchType=equals&name=Mystrium+rogeri")


def test_view_images_fourth_column(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, VIEW_IMAGES)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        switch = page.locator("#ci_extra button")
        assert switch.all_inner_texts() == ["Label", "Map of specimen", "Map of species"], switch.all_inner_texts()
        assert page.locator("#ci_extra button[aria-pressed='true']").inner_text() == "Label"
        heads = page.locator("#compare_images .ci_shead > div").all_inner_texts()
        assert heads[:4] == ["Specimen", "Head", "Profile", "Dorsal"], heads
        assert page.locator("#ci_labels").count() == 0, "the old Show labels button is still there"
        # no photographer and date under the images (Brian Fisher 19 Dec: the space is for images); on hover instead
        caps = page.locator("#compare_images .ci_scap").all_inner_texts()
        assert not any(re.search(r"\d{4}-\d{2}-\d{2}", c) for c in caps), caps[:3]
        page.click("#ci_extra button[data-extra='ms']")
        assert "x=ms" in page.evaluate("location.hash")
        page.wait_for_selector("#compare_images .ci_map.leaflet-container", timeout=30000)   # Leaflet marks the map box itself
        page.click("#ci_extra button[data-extra='mt']")
        assert "x=mt" in page.evaluate("location.hash")
        page.wait_for_selector("#compare_images .ci_map .leaflet-marker-pane > *, #compare_images .ci_map path.leaflet-interactive",
                               timeout=30000)
        name_w = page.evaluate("() => document.querySelector('#compare_images .ci_srow:not(.ci_shead) .ci_sname').getBoundingClientRect().width")
        assert name_w <= 190, f"the name column is {name_w:.0f} px wide"
        quiet = page.locator("#ci_only_missing")
        assert quiet.count() == 1 and "ci_quiet" in (quiet.get_attribute("class") or ""), "Only rows with something missing is not a quiet link"
        page.goto(BASE_URL + VIEW_IMAGES + "#x=mt", wait_until="domcontentloaded")
        page.wait_for_selector("#ci_extra button[data-extra='mt'][aria-pressed='true']")
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def test_view_images_headings_stand_over_their_images_on_a_phone(desktop):
    """Production review of 24 Dec 2026 (unit: tests/unit/test_compare_images_feedback.py): Head stood over the profile
    images, Profile over the dorsal ones, Dorsal over the labels."""
    page = desktop.new_page()
    try:
        page.set_viewport_size({"width": 390, "height": 844})
        resp = _goto(page, VIEW_IMAGES)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_srow img[data-view='h']")
        lefts = page.evaluate("""() => {
            const x = e => Math.round(e.getBoundingClientRect().left);
            const out = {};
            document.querySelectorAll('#compare_images .ci_shead > div').forEach(d => {
              const t = d.textContent.trim().toLowerCase();
              const img = document.querySelector("#compare_images .ci_srow img[data-view='" + t.charAt(0) + "']");
              if (['head', 'profile', 'dorsal'].includes(t) && img) out[t] = [x(d), x(img)]; });
            return out; }""")
        assert "head" in lefts and "profile" in lefts, lefts
        assert all(abs(h - i) <= 3 for h, i in lefts.values()), f"a heading stands over another view: {lefts}"
    finally:
        page.close()


# Two reports from a curator through the Feedback button, 22 Dec 2026 (unit: tests/unit/test_compare_images_feedback.py).
# 1. "The Zoom tool in Compare images is not available with the list of specimen codes pasted in Advanced search":
#    a pasted list of codes is shown one row a specimen, and that layout hid "Zoom all to one part".
# 2. "If multiple images (1, 2, 3) ... clicking 2 or 3 takes you to top of page": a shot number drew every row again.
FEEDBACK_CODES = ["CASENT01720%d" % n for n in range(15, 29)]   # the curator's list: CASENT0172015 to CASENT0172028
CODE_LIST = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
             "&specimenCodeSearchType=equals&specimenCode=" + "%0D%0A".join(FEEDBACK_CODES))
ROW_IMAGES = "#compare_images .ci_srow img[data-view]"


def test_compare_images_of_pasted_codes_offers_the_zoom(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, CODE_LIST + "&output=compareImages")
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_srow")
        views = page.locator(ROW_IMAGES).evaluate_all("els => els.map(e => e.dataset.view)")
        view = next((v for v in "hpd" if views.count(v) >= 2), None)
        if not view:
            pytest.skip("the pasted codes have no two images of one view on this server")
        zoom = page.locator("#ci_zoom")
        assert zoom.is_visible(), "Zoom all to one part is not offered for a pasted list of specimen codes"
        assert zoom.is_enabled() and zoom.inner_text().strip() == "Zoom all to one part"
        assert not page.locator("#ci_unzoom").is_visible()
        zoom.click()
        assert zoom.get_attribute("aria-pressed") == "true"
        first = page.locator(ROW_IMAGES + "[data-view='%s']" % view).first
        first.scroll_into_view_if_needed()
        page.wait_for_function("e => e.complete && e.naturalWidth > 0", arg=first.element_handle(), timeout=60000)
        rows_before = page.locator("#compare_images .ci_srow").count()
        b = first.bounding_box()
        page.mouse.move(b["x"] + b["width"] * 0.3, b["y"] + b["height"] * 0.3)
        page.mouse.down()
        page.mouse.move(b["x"] + b["width"] * 0.6, b["y"] + b["height"] * 0.6, steps=5)
        page.mouse.up()
        page.wait_for_selector("#compare_images .ci_srow .ci_zoom img")
        zoomed = page.locator("#compare_images .ci_srow .ci_zoom img").evaluate_all("els => els.map(e => e.dataset.view)")
        assert zoomed == [view] * views.count(view), f"not every {view} image zoomed, or another view did: {zoomed}"
        assert page.locator("#compare_images .ci_srow").count() == rows_before
        assert ("z=%s_" % view) in page.evaluate("location.hash")
        assert page.locator("#ci_unzoom").is_visible()
        page.click("#ci_unzoom")
        assert page.locator("#compare_images .ci_srow .ci_zoom").count() == 0
        assert "z=" not in page.evaluate("location.hash")
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def _another_shot_keeps_the_page_in_place(ctx, paths, size):
    """On the first of paths that has a specimen with several shots of a view: scroll down to the last such image,
    click a shot number that is not on show, and return (path, scrollY before, scrollY after, src before, src after);
    None when no page has one. size: "" for the size the page opens with, or a width in px (address w=)."""
    page = ctx.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        for path in paths:
            _goto(page, path + ("#w=%s&x=l" % size if size else ""))
            page.wait_for_selector("#compare_images .ci_srow")
            other = page.locator("#compare_images .ci_snav button[aria-pressed='false']")
            if other.count() == 0:
                continue
            # the button itself, not "the last button that is not pressed": once clicked it is pressed, and those words
            # would then name the button that was on show before (the run of #514, 23 Dec 2026: 'false' == 'true')
            button = other.last.element_handle()
            button.scroll_into_view_if_needed()
            page.wait_for_timeout(2500)   # the images that came into view are read, the page has its height
            button.scroll_into_view_if_needed()
            page.wait_for_timeout(500)
            img = button.evaluate_handle("b => b.closest('.ci_scell').querySelector('img[data-view]')").as_element()
            assert img is not None, path + ": no image above the shot numbers"
            shot = button.get_attribute("data-shot")
            src = img.get_attribute("src")
            before = page.evaluate("window.scrollY")
            button.click()
            page.wait_for_function("([e, old]) => e.getAttribute('src') !== old && e.complete", arg=[img, src], timeout=60000)
            page.wait_for_timeout(700)
            # the number clicked is the one pressed, alone among the numbers of its image, and the image is that shot
            assert button.get_attribute("aria-pressed") == "true"
            pressed = button.evaluate("b => [...b.parentNode.querySelectorAll('button[aria-pressed=\"true\"]')].map(x => x.getAttribute('data-shot'))")
            assert pressed == [shot], f"{path}: shot {shot} was clicked, pressed: {pressed}"
            assert re.search(r"_%s_(med|high)\.jpg$" % re.escape(shot), img.get_attribute("src")), img.get_attribute("src")
            assert _unexpected(errors) == [], errors
            return path, before, page.evaluate("window.scrollY"), src, img.get_attribute("src")
        return None
    finally:
        page.close()


@pytest.mark.parametrize("output", ["viewImages", "compareImages"])
@pytest.mark.parametrize("size", ["", "800"])
def test_another_shot_of_a_view_does_not_scroll_the_page(desktop, output, size):
    paths = [CODE_LIST + "&output=" + output]
    if output == "viewImages":   # also a search: every specimen of one species
        paths.append(VIEW_IMAGES + "&one=0")
    got = _another_shot_keeps_the_page_in_place(desktop, paths, size)
    if got is None:
        pytest.skip("no specimen with several shots of one view among the rows of %s on this server" % " or ".join(paths))
    path, before, after, src, new_src = got
    if before < 50:
        pytest.skip(f"{path}: the page is too short to scroll down to the specimen with several shots")
    assert new_src != src, "the image did not change"
    assert abs(after - before) <= 4, f"{path}: the page moved from {before:.0f} to {after:.0f} px when another shot was chosen"


# 2026-12-22, Brian Fisher, from the place page of Mayotte: "Images from: All AntWeb | This search only" on Compare
# images of a search with a place (default All AntWeb, kept in the address as imagesFrom=search), "One per species" on
# View images (one=1; on from a place page), and "Fourth image: Label | Map of species" on a place's Images tab.
PLACE_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
ANOCHETUS_COMPARE = PLACE_SEARCH + "&output=compareImages&genusSearchType=equals&genus=Anochetus&places=Comoros%0D%0AMayotte"
MAYOTTE_ONE = PLACE_SEARCH + "&country=Mayotte&output=viewImages"   # one per species is the default (2026-12-22)
MAYOTTE_IMAGES_TAB = "/taxonomicPage.do?rank=species&countryName=Mayotte&images=true&imgView=a"


def test_compare_images_from_all_antweb_switch(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, ANOCHETUS_COMPARE)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ci_from").is_visible(), "no Images from switch on a search with a place"
        # "From: This search | All of AntWeb", the second pressed by default (wording review, 22 Dec 2026)
        assert page.locator("#ci_from .ci_label").inner_text().strip() == "From"
        assert page.locator("#ci_from button").all_inner_texts() == ["This search", "All of AntWeb"]
        assert page.locator("#ci_from button[aria-pressed='true']").inner_text() == "All of AntWeb"
        # said by the switch's tooltip and in Tips, closed at first (22 Dec 2026: it had a line of its own)
        assert page.locator("#ci_from_all").get_attribute("title") == 'Images from all of AntWeb; a specimen this search finds is marked "in this search".'
        assert page.locator("#ci_from_line").text_content() == 'Images from all of AntWeb; a specimen this search finds is marked "in this search".'
        assert not page.locator("#ci_from_line").is_visible(), "Tips is open, or the sentence still has a line of its own"
        assert re.fullmatch(r"[\d,]+ specimens? in this search · [\d,]+ [a-z /]+ with a head image, from all of AntWeb", page.locator("#result_count").inner_text().strip()), page.locator("#result_count").inner_text()
        assert page.locator("#compare_images .ci_insearch").count() >= 1, "no specimen is marked as found by the search"
        assert page.locator("#compare_images .ci_insearch").first.inner_text().strip() == "in this search"
        counts = page.locator("#compare_images .ci_head .ci_count").all_inner_texts()
        assert counts and all(re.fullmatch(r"no (?:[a-z /]+ )?image|(?:[\d,]+ [a-z /]+ of |[\d,]+ of )?[\d,]+ imaged specimens?", c.strip()) for c in counts), counts
        every = page.locator("#compare_images .ci_tile").count()
        page.click("#ci_views button[data-view='p']")   # a choice after "#" is kept when the switch reloads the page
        page.click("#ci_from_search")
        page.wait_for_url("**imagesFrom=search**", timeout=60000)
        page.wait_for_selector("#compare_images .ci_column")
        assert "view=p" in page.evaluate("location.hash"), page.url
        assert page.locator("#ci_from button[aria-pressed='true']").inner_text() == "This search"
        assert page.locator("#ci_from_line").text_content() == "Images of the specimens this search finds."
        assert "from all of AntWeb" not in page.locator("#result_count").inner_text()
        assert page.locator("#compare_images .ci_insearch").count() == 0
        # the tool bar keeps the choice: View images and back
        assert "imagesFrom=search" in (page.locator("#tb_view_images").get_attribute("href") or "")
        page.click("#ci_from_all")
        page.wait_for_url(lambda url: "imagesFrom=" not in url, timeout=60000)
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ci_from button[aria-pressed='true']").inner_text() == "All of AntWeb"
        page.click("#ci_views button[data-view='h']")
        assert page.locator("#compare_images .ci_tile").count() >= every or every == 0
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


# Brian Fisher, 23 Dec 2026: six codes of five species pasted into View images, "how can you switch from viewing all
# specimens to just viewing species ... I don't see the option".
SIX_CODES = ["CASENT0005966", "CASENT0101240", "CASENT0101670", "CASENT0104561", "CASENT0103190", "CASENT0101609"]
# CODES_SEARCH: the search without its codes. Its own name: as a second CODE_LIST it replaced the address of the 14
# codes above for every test of this file (the full run of 23 Dec 2026; tests/unit/test_code_list_one_per_species.py).
CODES_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals&resultRank=specimen"
             "&specimenCodeSearchType=equals&specimenCode=")
LIST_ROWS = "#compare_images .ci_srow:not(.ci_shead)"


def _list_codes(page):
    return [t.strip().lower() for t in page.locator(LIST_ROWS + " .ci_sname a[href*='specimen.do']").all_inner_texts()]


def test_a_code_list_of_fewer_species_than_specimens_has_the_show_switch(desktop):
    """The six codes: Show is there with All specimens pressed and six rows in the pasted order; One per species
    shows five rows (one=1 in the address, the count line in the one-per-species form); All specimens brings the six
    back in the pasted order. The controls stay on one row. Skipped where the data is not that of the report."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, CODES_SEARCH + "%0D%0A".join(SIX_CODES) + "&output=viewImages")
        assert resp and resp.status == 200
        page.wait_for_selector(LIST_ROWS)
        pasted = [c.lower() for c in SIX_CODES]
        codes = _list_codes(page)
        species = set(page.locator(LIST_ROWS + " .ci_sname a:first-child").all_inner_texts())
        if codes != pasted or len(species) != 5:
            pytest.skip("on this server the six codes are not six imaged specimens of five species: %s, %d species" % (codes, len(species)))
        assert page.locator("#ci_show").is_visible(), "six codes of five species: no Show switch"
        assert page.locator("#ci_show_all").get_attribute("aria-pressed") == "true", "a list does not open on All specimens"
        assert page.locator("#ci_show_one").get_attribute("aria-pressed") == "false"
        assert page.locator(LIST_ROWS).count() == 6
        line = page.locator("#result_count").inner_text()
        assert line.startswith("6 codes pasted.") and "6 specimens with images" in line, line
        mids = page.locator("#ci_controls > *:visible").evaluate_all("els => els.map(e => { const r = e.getBoundingClientRect(); return Math.round(r.top + r.height / 2); })")
        assert max(mids) - min(mids) <= 12, "the controls of a code list take more than one row (middles at %s px)" % mids
        page.click("#ci_show_one")
        page.wait_for_url("**one=1**", timeout=60000)
        page.wait_for_selector(LIST_ROWS)
        assert page.locator("#ci_show_one").get_attribute("aria-pressed") == "true"
        assert page.locator(LIST_ROWS).count() == 5
        line = page.locator("#result_count").inner_text()
        assert "5 taxa with images · One specimen per taxon" in line and line.startswith("6 codes pasted."), line
        one = _list_codes(page)
        assert len(one) == 5 and set(one) <= set(pasted), one
        names = page.locator(LIST_ROWS + " .ci_sname a:first-child").all_inner_texts()
        assert len(set(names)) == 5, names
        # a pasted list: the specimen shown is one of the visitor's own, AntWeb suggests nothing (23 Dec 2026)
        assert page.locator("#compare_images .ci_sname .ci_suggested").count() == 0, "a row of a pasted list says suggested"
        assert page.locator("#ci_zoom").is_visible(), "Zoom all to one part is gone with One per taxon"
        # the tool bar keeps the choice from view to view
        assert "one=1" in page.locator("#tb_compare_images").get_attribute("href")
        page.click("#ci_show_all")
        page.wait_for_url("**one=0**", timeout=60000)
        page.wait_for_selector(LIST_ROWS)
        assert page.locator("#ci_show_all").get_attribute("aria-pressed") == "true"
        assert _list_codes(page) == pasted, "back on All specimens the rows are not in the pasted order"
        assert not _unexpected(errors), errors
    finally:
        page.close()


def test_a_code_list_of_different_species_has_no_show_switch(desktop):
    """Five of the six codes, each of another species: nothing to switch between, also with one=1 in the address."""
    page = desktop.new_page()
    try:
        resp = _goto(page, CODES_SEARCH + "%0D%0A".join(SIX_CODES) + "&output=viewImages")
        assert resp and resp.status == 200
        page.wait_for_selector(LIST_ROWS)
        names = page.locator(LIST_ROWS + " .ci_sname a:first-child").all_inner_texts()
        if len(names) != 6 or len(set(names)) != 5:
            pytest.skip("on this server the six codes are not six imaged specimens of five species")
        # the list without the second specimen of the species that has two
        second = [i for i, n in enumerate(names) if names.count(n) == 2][1]
        five = [c for i, c in enumerate(SIX_CODES) if i != second]
        for extra in ("", "&one=1"):
            _goto(page, CODES_SEARCH + "%0D%0A".join(five) + "&output=viewImages" + extra)
            page.wait_for_selector(LIST_ROWS)
            assert page.locator(LIST_ROWS).count() == 5
            assert not page.locator("#ci_show").is_visible(), "every specimen of another species, and a Show switch" + extra
    finally:
        page.close()


def test_view_images_one_per_species_switch(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, MAYOTTE_ONE)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        one = page.locator("#ci_show_one")   # the switch "Show: One per species | All specimens" (was the button #ci_one)
        assert one.is_visible() and one.inner_text() == "One per taxon" and one.get_attribute("aria-pressed") == "true"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert re.match(r"^[\d,]+ tax(?:a|on) with images(?:, from all of AntWeb)? · One specimen per taxon", line), line
        assert page.locator("#ci_from").is_visible() and page.locator("#ci_from button[aria-pressed='true']").inner_text() == "All of AntWeb"
        names = page.locator("#compare_images .ci_srow:not(.ci_shead) .ci_sname a:first-child").all_inner_texts()
        assert names and len(set(names)) == len(names), "a species has two rows"
        assert page.locator("#compare_images .ci_sname .ci_picked, #compare_images .ci_sname .ci_suggested").count() >= 1
        assert page.title().startswith("View images: "), page.title()
        assert "Country is Mayotte" in page.locator("#search_summary, .search_summary").first.inner_text()
        page.click("#ci_show_all")
        page.wait_for_url("**one=0**", timeout=60000)
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        assert page.locator("#ci_show_one").get_attribute("aria-pressed") == "false"
        assert page.locator("#ci_show_all").get_attribute("aria-pressed") == "true"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert re.match(r"^[\d,]+ tax(?:a|on) with images · [\d,]+ specimens? with images", line), line
        # Every specimen of the search stays the specimens of the search, and From is offered (22 Dec 2026, a tester:
        # a search without an image had no way to all of AntWeb; before, the switch was not shown here): This search
        # pressed, no row from elsewhere; All of AntWeb is the visitor's choice, kept in the address, and This search
        # brings the same rows back.
        rows = "#compare_images .ci_srow:not(.ci_shead)"
        assert page.locator("#ci_from").is_visible(), "all specimens of a search with a place: no From switch"
        assert page.locator("#ci_from button").all_inner_texts() == ["This search", "All of AntWeb"]
        assert page.locator("#ci_from button[aria-pressed='true']").all_inner_texts() == ["This search"], "All specimens does not open with From = This search"
        assert "all of AntWeb" not in line, line
        assert page.locator("#compare_images .ci_insearch").count() == 0, "rows marked 'in this search': the rows are not the search's own"
        assert "imagesFrom=" not in page.url, page.url
        own_rows = page.locator(rows).count()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_from_all")
        page.wait_for_selector(rows)
        assert "imagesFrom=all" in page.url and "one=0" in page.url, page.url
        assert page.locator("#ci_from button[aria-pressed='true']").all_inner_texts() == ["All of AntWeb"]
        assert page.locator("#ci_show_all").get_attribute("aria-pressed") == "true"
        wide = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert "from all of AntWeb" in wide and wide != line, wide
        assert page.locator(rows).count() >= own_rows
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_from_search")
        page.wait_for_selector(rows)
        assert "imagesFrom=search" in page.url and "one=0" in page.url, page.url
        assert page.locator("#ci_from button[aria-pressed='true']").all_inner_texts() == ["This search"]
        assert page.locator("#compare_images_page .ci_search").first.inner_text() == line, "This search does not bring the search's own specimens back"
        assert page.locator("#compare_images .ci_insearch").count() == 0
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def test_view_images_opens_one_per_species_with_a_switch_to_all_specimens(desktop):
    """Brian Fisher 2026-12-22: View images of a search opens with one specimen per species and says so; the switch
    "Show: One per species | All specimens" is in sight at desktop width; All specimens (one=0) never has fewer specimens than One per species has rows from the same search, and
    the tool bar keeps the choice. A search of one species opens with all its specimens."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    rows = "#compare_images .ci_srow:not(.ci_shead)"
    try:
        resp = _goto(page, PLACE_SEARCH + "&places=Comoros%0D%0AMayotte&output=viewImages")
        assert resp and resp.status == 200
        page.wait_for_selector(rows)
        assert page.locator("#ci_show button").all_inner_texts() == ["One per taxon", "All specimens"]
        assert page.locator("#ci_show button[aria-pressed='true']").inner_text() == "One per taxon"
        assert page.locator("#ci_one").count() == 0, "the lone button One per species is back"
        # the heading is the view's name alone; the switch and the count line say which (22 Dec 2026)
        assert page.locator("#compare_images_page h1").inner_text().strip() == "View images"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert re.match(r"^[\d,]+ tax(?:a|on) with images(?:, from all of AntWeb)? · One specimen per taxon", line), line
        assert page.locator("#ci_sorted").inner_text().strip() == "Sorted by name"
        box = page.locator("#ci_show_all").bounding_box()
        assert box and box["y"] + box["height"] <= page.viewport_size["height"], f"All specimens is below the fold: {box}"
        assert page.locator("#ci_from").is_visible(), "one per species of a search with a place: no Images from switch"
        one_rows = page.locator(rows).count()
        page.click("#ci_show_all")
        page.wait_for_url("**one=0**", timeout=60000)
        page.wait_for_selector(rows)
        assert page.locator("#ci_show button[aria-pressed='true']").inner_text() == "All specimens"
        assert page.locator("#compare_images_page h1").inner_text().strip() == "View images"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert re.match(r"^[\d,]+ tax(?:a|on) with images · [\d,]+ specimens with images", line), line
        assert page.locator("#ci_sorted").inner_text().strip() == "Sorted by name, then code"
        # all specimens are the search's own by default; From is offered with This search pressed (22 Dec 2026; the
        # switch was not shown here before). What a choice does: test_view_images_one_per_species_switch.
        assert page.locator("#ci_from").is_visible(), "all specimens of a search with a place: no From switch"
        assert page.locator("#ci_from button[aria-pressed='true']").all_inner_texts() == ["This search"], "All specimens does not open with From = This search"
        assert "all of AntWeb" not in line and page.locator("#compare_images .ci_insearch").count() == 0, line
        total = int(re.search(r"· ([\d,]+) specimens with images", line).group(1).replace(",", ""))
        assert "one=0" in (page.locator("#tb_view_images").get_attribute("href") or ""), "the tool bar forgets the choice"
        page.click("#ci_show_one")
        page.wait_for_url("**one=1**", timeout=60000)
        page.wait_for_selector(rows)
        assert page.locator("#ci_show button[aria-pressed='true']").inner_text() == "One per taxon"
        # Like with like: One per species opens with images from all of AntWeb (a species of the search imaged only
        # elsewhere has a row), All specimens with the search's own. From the same specimens (From = This search) one
        # per species never has more rows than All specimens has specimens, nor than One per species of all of AntWeb.
        with page.expect_navigation(timeout=60000):
            page.click("#ci_from_search")
        page.wait_for_selector(rows)
        assert "imagesFrom=search" in page.url and "one=1" in page.url, page.url
        own_rows = page.locator(rows).count()
        assert 0 < own_rows <= total, f"From this search: one per species shows {own_rows} rows, All specimens {total}"
        assert own_rows <= one_rows, f"one per species: {own_rows} from this search, {one_rows} from all of AntWeb"
        # one species: all its imaged specimens, no switch
        _goto(page, PLACE_SEARCH + "&output=viewImages&searchType=equals&name=Mystrium+rogeri")
        page.wait_for_selector(rows)
        assert not page.locator("#ci_show").is_visible()
        assert page.locator("#compare_images_page h1").inner_text().strip() == "View images"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert re.match(r"^1 taxon with images · [\d,]+ specimens? with images", line), line
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def test_place_images_tab_fourth_image_map(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, MAYOTTE_IMAGES_TAB)
        assert resp and resp.status == 200
        switch = page.locator("#fourth_image .fourth_switch a")
        assert switch.all_inner_texts() == ["Label", "Map of specimen", "Map of species"], switch.all_inner_texts()
        assert page.locator("#fourth_image a[aria-current='true']").inner_text() == "Label"
        assert page.locator(".row_map").count() == 0
        page.click("#fourth_map")
        page.wait_for_url("**fourth=map**", timeout=60000)
        assert page.locator("#fourth_image a[aria-current='true']").inner_text() == "Map of species"
        assert page.locator(".row_map").count() >= 1
        page.wait_for_selector(".row_map.leaflet-container", timeout=30000)   # Leaflet marks the map box itself
        page.wait_for_selector(".row_map path.leaflet-interactive", timeout=30000)
        assert page.locator(".row_map .legend, .row_map .leaflet-control-layers").count() == 0, "a small map has a legend"
        # the Shot menu keeps the choice; the label is one click away
        assert "fourth=map" in (page.locator("#img_view_h").get_attribute("href") or "")
        page.click("#fourth_label")
        page.wait_for_url(lambda url: "fourth=" not in url, timeout=60000)
        assert page.locator(".row_map").count() == 0
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def test_place_images_tab_map_choice_from_the_default_shot(desktop):
    """Staging 2026-12-22 (visitor): the Fourth image switch only appeared in Shot All, and the default Shot is Head.
    It is shown at once; "Map of species" opens Shot All with the maps; Genera keeps the Shot and the map."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, MAYOTTE_IMAGES_TAB.replace("&imgView=a", ""))
        assert resp and resp.status == 200
        assert page.locator("#which_view").inner_text().strip() == "Head"
        assert page.locator("#fourth_image .fourth_switch a").all_inner_texts() == ["Label", "Map of specimen", "Map of species"]
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#fourth_map")
        assert "imgView=a" in page.url and "fourth=map" in page.url, page.url
        assert page.locator("#which_view").inner_text().strip() == "All"
        assert page.locator(".row_map").count() >= 1
        href = page.locator("#images_menu_genus").get_attribute("href") or ""
        assert "imgView=a" in href and "fourth=map" in href, href
        resp = _goto(page, href[href.index("/taxonomicPage.do"):])
        assert resp and resp.status == 200
        assert page.locator("#which_view").inner_text().strip() == "All"
        assert page.locator("#fourth_image a[aria-current='true']").inner_text() == "Map of genus"
        assert page.locator(".row_map").count() >= 1
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


# 2026-12-22, Brian Fisher on production: "maps are ugly - too much white space and what about the map of specimen?"
# The map fills its tile (the size of the photograph tile beside it, at every width), "Bigger map" lies over it, and
# "Map of specimen" shows where the specimen of the row's photographs was collected.
ROW_MAP_BOXES_JS = """() => {
    const cell = document.querySelector('.row_map_cell');
    const map = cell.querySelector('.row_map');
    let photo = cell.previousElementSibling;
    while (photo && !(photo.classList.contains('slide') && !photo.classList.contains('row_map_cell'))) photo = photo.previousElementSibling;
    const box = e => { const r = e.getBoundingClientRect(); return {x: r.x, y: r.y, w: r.width, h: r.height}; };
    const link = cell.querySelector('.row_map_link a');
    return {map: box(map), cell: box(cell), photo: photo ? box(photo) : null, link: link ? box(link) : null,
            drawn: map.classList.contains('leaflet-container')}; }"""


def _assert_map_fills_its_tile(page, where):
    page.wait_for_selector(".row_map.leaflet-container", timeout=30000)
    page.wait_for_timeout(500)
    b = page.evaluate(ROW_MAP_BOXES_JS)
    assert b["photo"], where + ": no photograph tile before the map tile"
    for side in ("w", "h"):
        assert abs(b["map"][side] - b["photo"][side]) <= 4, f"{where}: the map is not the size of the photograph tile: {b}"
        assert abs(b["cell"][side] - b["photo"][side]) <= 4, f"{where}: the map tile is not the size of the photograph tile: {b}"
    # Leaflet draws the whole box: its own size is the box's
    size = page.evaluate("""() => { const m = document.querySelector('.row_map.leaflet-container');
        const far = m.querySelector('.leaflet-bottom.leaflet-right').getBoundingClientRect(), r = m.getBoundingClientRect();
        return {tiles: m.querySelectorAll('img.leaflet-tile').length, right: r.right - far.right, bottom: r.bottom - far.bottom}; }""")
    assert size["tiles"] >= 1, where + ": no map tiles"
    assert abs(size["right"]) <= 2 and abs(size["bottom"]) <= 2, f"{where}: Leaflet's own corner is not the tile's corner: {size}"
    # "Bigger map" lies over the map, not under it
    k, m = b["link"], b["map"]
    assert k and m["x"] <= k["x"] and k["x"] + k["w"] <= m["x"] + m["w"] and m["y"] <= k["y"] and k["y"] + k["h"] <= m["y"] + m["h"], \
        f"{where}: Bigger map is not inside the map: {b}"


def test_place_images_tab_map_fills_its_tile(desktop):
    page = _open_settled(desktop, MAYOTTE_IMAGES_TAB + "&fourth=map")
    try:
        _assert_map_fills_its_tile(page, "at 1280 px")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_place_images_tab_map_fills_its_tile_at_400px(browser):
    ctx = _context(browser, viewport={"width": 400, "height": 800})
    try:
        page = _open_settled(ctx, MAYOTTE_IMAGES_TAB + "&fourth=map")
        _assert_map_fills_its_tile(page, "at 400 px")
        _assert_fits(page, MAYOTTE_IMAGES_TAB + "&fourth=map", "at 400 px with the maps")
        assert not _unexpected(page.errors), page.errors
    finally:
        ctx.close()


def test_place_images_tab_small_place_is_the_view_of_every_map(desktop):
    # 2026-12-22: Mayotte (40 km) was tiny in open sea at zoom 8. A small place's own box is the view of every map of
    # the page, so the rows compare at a glance; smallMap.js leaves Leaflet's map on its box (box._antwebMap).
    page = _open_settled(desktop, MAYOTTE_IMAGES_TAB + "&fourth=map")
    try:
        page.wait_for_function(
            "() => [...document.querySelectorAll('.row_map')].filter(m => m._antwebMap && m._antwebMap.getZoom() !== undefined).length >= 2",
            timeout=60000)
        page.wait_for_timeout(500)   # the fit after layout
        views = page.evaluate("""() => [...document.querySelectorAll('.row_map')].filter(m => m._antwebMap).map(m => {
            const c = m._antwebMap.getCenter();
            return {lat: Math.round(c.lat * 1000) / 1000, lng: Math.round(c.lng * 1000) / 1000, zoom: m._antwebMap.getZoom()}; })""")
        assert len(views) >= 2, views
        keys = [(v["lat"], v["lng"], v["zoom"]) for v in views]
        common = max(set(keys), key=keys.count)
        # a species with a place outside the island's box has a wider view of its own; the others share one
        assert keys.count(common) >= 2, "no two maps of the page have the same centre and zoom: " + str(views)
        assert common[2] > 8, "Mayotte's maps are no closer than before: " + str(views)
        assert common[2] <= 11, "closer than the cap: " + str(views)
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_place_images_tab_map_of_specimen(desktop):
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, MAYOTTE_IMAGES_TAB.replace("&imgView=a", "&imgView=p"))
        assert resp and resp.status == 200
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#fourth_specimen")
        assert "imgView=a" in page.url and "fourth=specimen" in page.url, page.url
        assert page.locator("#fourth_image a[aria-current='true']").inner_text() == "Map of specimen"
        assert page.locator(".row_map").count() >= 1
        page.wait_for_selector(".row_map.leaflet-container path.leaflet-interactive", timeout=30000)
        markers = page.evaluate("""() => [...document.querySelectorAll('.row_map.leaflet-container')]
            .map(m => m.querySelectorAll('path.leaflet-interactive').length)""")
        assert markers and all(n == 1 for n in markers), "a specimen's map shows one marker: " + str(markers)
        big = page.locator(".row_map_cell .row_map_link a").first.get_attribute("href") or ""
        assert "bigMap.do?specimen=" in big, big
        # kept by the Shot menu and by Genera, where the other map is "Map of genus"
        assert "fourth=specimen" in (page.locator("#img_view_h").get_attribute("href") or "")
        href = page.locator("#images_menu_genus").get_attribute("href") or ""
        assert "imgView=a" in href and "fourth=specimen" in href, href
        resp = _goto(page, href[href.index("/taxonomicPage.do"):])
        assert resp and resp.status == 200
        assert page.locator("#fourth_image .fourth_switch a").all_inner_texts() == ["Label", "Map of specimen", "Map of genus"]
        assert page.locator("#fourth_image a[aria-current='true']").inner_text() == "Map of specimen"
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


@pytest.mark.parametrize("path", [ANOCHETUS_COMPARE, MAYOTTE_ONE, MAYOTTE_IMAGES_TAB + "&fourth=map"])
def test_image_switches_fit_a_phone(phone, path):
    """The new controls wrap at phone width: the page does not scroll sideways."""
    page = _open_settled(phone, path)
    try:
        _assert_fits(page, path, "with the image switches")
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


# Compare images gives the window to the images (Brian Fisher 2026-12-12: "reduce white space as much as possible
# to maximize the space for images, especially between columns"): at most 10 px between the images of two
# neighbouring columns, and the images of a row take at least 96% of the table's width.
COLUMN_GAPS_JS = """() => {
    const cols = [...document.querySelectorAll('#compare_images .ci_column')];
    const imgs = cols.map(c => c.querySelector('.ci_tile img')).filter(Boolean).map(i => i.getBoundingClientRect());
    const gaps = imgs.slice(1).map((r, i) => Math.round(r.left - imgs[i].right));
    const used = imgs.reduce((s, r) => s + r.width, 0);
    return {gaps, share: used / document.getElementById('compare_images').clientWidth}; }"""


def test_compare_images_columns_leave_little_white_space(desktop):
    page = desktop.new_page()
    try:
        _goto(page, COMPARE_IMAGES)
        page.wait_for_selector("#compare_images .ci_tile img")
        m = page.evaluate(COLUMN_GAPS_JS)
        assert m["gaps"] and max(m["gaps"]) <= 10, f"space between columns: {m['gaps']} px"
        assert m["share"] >= 0.96, f"images take {m['share']:.0%} of the table's width"
    finally:
        page.close()



# Rows without a value (label only) on the specimen, collection and locality pages are hidden; a link at the end
# of the data block shows them again (Brian 2026-12-09). Without JavaScript every row shows, as before.
EMPTY_ROWS_JS = """() => { const rows = [...document.querySelectorAll('#overview_data > ul')].filter(u => {
        const li = [...u.children].filter(e => e.tagName === 'LI');
        return li.length && li[0].textContent.trim() && (li.length > 1 || li[0].querySelector('b'))
            && !li.slice(1).some(l => l.textContent.trim() || l.querySelector('img, a, input, select, textarea, button, form'));
    });
    const shown = rows.filter(u => u.offsetParent !== null).length;
    const link = document.querySelector('#empty_rows_toggle a');
    const marked = [...document.querySelectorAll('.empty_row')];
    const nested = marked.filter(u => u.parentElement.id !== 'overview_data').length;
    const withValue = marked.filter(u => [...u.children].slice(1).some(l => l.textContent.trim())).length;
    const code = [...document.querySelectorAll('#overview_data > ul')].find(u => /^Collection code:/.test(u.textContent.trim()));
    // a section heading (h3) followed, up to the next heading, by hidden rows and nothing else a reader sees
    const bare = [...document.querySelectorAll('#overview_data > h3')].filter(h => {
        if (h.offsetParent === null) return false;
        let rowsSeen = 0, other = false;
        for (let n = h.nextSibling; n && !(n.nodeType === 1 && n.tagName === 'H3'); n = n.nextSibling) {
            if (n.nodeType === 3) { if (n.textContent.trim()) other = true; continue; }
            if (n.nodeType !== 1 || n.id === 'empty_rows_toggle' || n.tagName === 'SCRIPT') continue;
            if (n.tagName === 'UL' && n.classList.contains('empty_row')) { rowsSeen++; continue; }
            if (n.offsetParent !== null && (n.textContent.trim() || n.querySelector('img, a, input, select, textarea'))) other = true;
        }
        return rowsSeen > 0 && !other;
    }).map(h => h.textContent.trim());
    return {empty: rows.length, shown, link: link ? link.textContent.trim() : null, marked: marked.length, nested, withValue,
            codeShown: code ? code.offsetParent !== null : null, bare,
            role: link ? link.getAttribute('role') : null, expanded: link ? link.getAttribute('aria-expanded') : null}; }"""


EMPTY_ROW_PAGES = {"specimen": KEY_PAGES["specimen"], "collection": "/collection.do?name=ANTC2113",
                   "locality": "/locality.do?code=Ngerimel"}


@pytest.mark.parametrize("name", list(EMPTY_ROW_PAGES))
def test_page_hides_empty_rows_and_shows_them_on_request(desktop, name):
    path = EMPTY_ROW_PAGES[name]
    page = _open_settled(desktop, path)
    try:
        if page.locator("#overview_data").count() == 0:
            pytest.skip(f"{path}: no such record on this server")
        before = page.evaluate(EMPTY_ROWS_JS)
        if before["empty"] == 0:
            # casent0103190 had 12 empty rows on 2026-12-09: none found there means the rows' markup changed
            assert name != "specimen", f"{path}: no empty data row found (are the rows still direct children of #overview_data?)"
            pytest.skip(f"{path}: this page has no empty row")
        assert before["marked"] == before["empty"], f"{path}: {before['marked']} rows marked, {before['empty']} are empty"
        assert before["nested"] == 0, f"{path}: a list outside the data rows (notes, name history) is hidden"
        assert before["withValue"] == 0, f"{path}: a row with a value is hidden"
        assert before["codeShown"] is not False, f"{path}: the Collection code row is hidden"
        assert before["shown"] == 0, f"{path}: {before['shown']} empty rows are shown"
        assert before["link"] and str(before["empty"]) in before["link"] and before["link"].startswith("Show"), \
            f"{path}: toggle link is {before['link']!r} for {before['empty']} empty rows"
        # 2026-12-09 (review of #454): no bare heading over hidden rows; the link says what it is and its state
        assert before["bare"] == [], f"{path}: heading shown over hidden rows only: {before['bare']}"
        assert before["role"] == "button" and before["expanded"] == "false", \
            f"{path}: toggle link has role {before['role']!r}, aria-expanded {before['expanded']!r}"
        page.click("#empty_rows_toggle a")
        after = page.evaluate(EMPTY_ROWS_JS)
        assert after["expanded"] == "true", f"{path}: after the click aria-expanded is {after['expanded']!r}"
        assert after["shown"] == after["empty"], f"{path}: after the click {after['shown']} of {after['empty']} empty rows show"
        assert after["link"].startswith("Hide"), f"{path}: the link still reads {after['link']!r}"
        assert not _unexpected(page.errors), f"{path}: uncaught JS errors: {page.errors}"
    finally:
        page.close()


# A map of one point (a specimen's map) opened at the closest zoom: a green tile with a dot (staging screenshots,
# 2026-12-09). It opens at zoom 8, with the surroundings; the zoom is read from the addresses of the map tiles.
TILE_ZOOMS_JS = """() => [...document.querySelectorAll('img.leaflet-tile')].map(i => {
        const m = /\\/(\\d+)\\/\\d+\\/\\d+(\\.png)?(\\?|$)/.exec(i.src); return m ? parseInt(m[1], 10) : null; }).filter(z => z !== null)"""


def test_specimen_map_opens_with_its_surroundings(desktop):
    path = "/bigMap.do?specimen=casent0005904"
    page = _open_settled(desktop, path)
    try:
        if page.locator(".leaflet-container").count() == 0:
            pytest.skip(f"{path}: no map on this server")
        zooms = page.evaluate(TILE_ZOOMS_JS)
        assert zooms, f"{path}: no map tiles found"
        assert max(zooms) <= 10, f"{path}: the map opens at zoom {max(zooms)} (a single point should open at about 8)"
        assert not _unexpected(page.errors), f"{path}: uncaught JS errors: {page.errors}"
    finally:
        page.close()


def test_search_form_choice_and_search_button_stay_in_view(desktop):
    """Brian Fisher 2026-12-10: with names pasted at the top of the long form, the "Show results as" choices and
    the Search button are in view without scrolling; choosing Compare images and Search opens the comparison."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        _goto(page, "/advSearch.do")
        page.wait_for_selector("#adv_submit_bar")
        page.fill("textarea[name='name']", "Mystrium rogeri\nMystrium mysticum")
        box = page.locator("#adv_search_button").bounding_box()
        assert box and 0 <= box["y"] and box["y"] + box["height"] <= page.viewport_size["height"], \
            "the Search button is not in view at the top of the form: %s" % box
        choice = page.locator("label.adv_out", has_text="Compare images")
        cb = choice.bounding_box()
        assert cb and cb["y"] + cb["height"] <= page.viewport_size["height"], "Compare images is not in view"
        choice.click()
        assert page.locator("input[name='output'][value='compareImages']").is_checked()
        with page.expect_navigation(wait_until="domcontentloaded"):
            page.click("#adv_search_button")
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#compare_images .ci_column").count() == 2
        assert _unexpected(errors) == [], errors
    finally:
        page.close()



def test_ticked_species_open_in_compare_images_and_survive_back(desktop):
    """Brian Fisher 2026-12-20: on the Comoros and Mayotte species list, ticking the three Anochetus and pressing
    Compare images must compare those three in the new tool; Back keeps the ticks."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&places=Comoros%0D%0AMayotte&resultRank=species&output=list")
    try:
        rows = page.locator("#taxon_table tr.tt_row", has_text="Anochetus")
        n = rows.count()
        assert n >= 2, "fewer than two Anochetus rows"
        for i in range(n):
            rows.nth(i).locator("input[name='chosen']").check()
        # the count of ticks stands in the controls row; the button keeps its label (one top part, 22 Dec 2026: a
        # label that grew with the ticks made the tool bar wrap and the rows jump; it read "Compare images (3 ticked)")
        assert page.locator("#tt_hint").inner_text().strip() == f"{n} ticked: the buttons above now show only these.", \
            "the species list does not show the count of ticks"
        assert re.sub(r"\s+", " ", page.locator("#tb_compare_images").inner_text()).strip() == "Compare images"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_compare_images")
        assert "output=compareImages" in page.url and "Anochetus" in page.url, page.url
        page.wait_for_selector("#compare_images .ci_column", timeout=30000)
        assert page.locator("#compare_images .ci_column").count() == n
        page.go_back(wait_until="domcontentloaded")
        page.wait_for_selector("#taxon_table tr.tt_row")
        page.wait_for_timeout(1000)
        assert page.locator("#taxon_table input[name='chosen']:checked").count() == n, "Back lost the ticks"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_species_list_tick_made_while_loading_is_kept(desktop):
    """A tick made as soon as the rows are there, before the page has finished loading, is still there when it has
    (the ticks were restored again at "pageshow", which cleared it)."""
    page = desktop.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    try:
        page.goto(BASE_URL + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                  "&places=Comoros%0D%0AMayotte&resultRank=species&output=list", wait_until="domcontentloaded", timeout=90000)
        first = page.locator("#taxon_table tr.tt_row input[name='chosen']").first
        first.check()
        try:
            page.wait_for_load_state("load", timeout=60000)
        except sync_api.TimeoutError:
            pass   # as _goto: the check does not need the last image
        page.wait_for_timeout(500)
        assert first.is_checked(), "the tick made while the page was loading was cleared"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_example_then_one_click_on_search_opens_the_species_list(desktop):
    """Eye check 2026-12-20: on the All filters page, the example "Species of Comoros and Mayotte" filled the form,
    but the first click on Search did nothing (only a second click searched)."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        _goto(page, "/filters.do")
        page.wait_for_selector("#af_examples .af_example")
        page.locator("#af_examples .af_example", has_text="Comoros").click()
        assert page.locator("#af_places").input_value().split() == ["Comoros", "Mayotte"]
        with page.expect_navigation(wait_until="domcontentloaded", timeout=30000):
            page.click("#af_submit")
        assert "advancedSearch.do" in page.url and "resultRank=species" in page.url, page.url
        page.wait_for_selector("#taxon_table tr.tt_row")
        assert _unexpected(errors) == [], errors
    finally:
        page.close()


def test_example_finds_the_type_of_a_junior_synonym(desktop):
    """Brian Fisher 2026-12-26 (D-709): "add a example of search for a type specimen of a name that is currently a
    junior synonym so that it is clear that antweb has this new function"."""
    page = desktop.new_page()
    try:
        _goto(page, "/filters.do")
        page.click("#af_example_synonym")
        assert page.locator("#af_typeof").input_value() == "Iridomyrmex itoi" and page.locator("#af_typeof").is_visible()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        text = " ".join(page.inner_text("body").split())
        assert "CASENT0909545" in text and "Protonym: Iridomyrmex itoi" in text and "Current valid name: Ochetellus glaber" in text, text[:600]
    finally:
        page.close()


def test_small_taxon_map_has_no_legend_enlarged_map_has(desktop):
    """Brian Fisher 2026-12-20: on a genus page the small map was covered by the species legend. The small map shows
    the dots only; Enlarge Map keeps the legend."""
    page = _open_settled(desktop, "/description.do?genus=adetomyrma&rank=genus")
    try:
        # the dots are drawn on a canvas (no .leaflet-interactive elements); wait for the map, then for drawMap
        page.wait_for_selector(".leaflet-container canvas, .leaflet-container .leaflet-interactive", timeout=20000)
        page.wait_for_timeout(1500)
        assert page.locator(".antweb_map_legend").count() == 0, "the small map has a legend"
        big = page.locator("a", has_text="Enlarge Map").first.get_attribute("href")
        page.goto(big if big.startswith("http") else BASE_URL + big, wait_until="domcontentloaded")
        _open_legend(page, 20000)
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_search_results_open_at_their_heading(desktop):
    """Lucas Ralambo 2026-12-14: the results list opened scrolled past its heading and the Compare images button
    (every search carries sortBy, and the page scrolled to the list whenever sortBy was there)."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&resultRank=specimen&output=list&genus=Pheidole&genusSearchType=equals&places=Diana&sortBy=taxonname")
    try:
        page.wait_for_timeout(2500)
        y = page.evaluate("() => window.scrollY")
        assert y < 50, f"the results page opened scrolled {y} px down"
    finally:
        page.close()


def test_compare_images_zoom_to_an_area(desktop):
    """Two students of the Madagascar ant team (2026-12-15): draw a box on one image (the eye) and every image of that
    view zooms to the same part, from the high JPEG; the link keeps the box; Whole images undoes it."""
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, COMPARE_IMAGES)
        assert resp and resp.status == 200
        page.wait_for_selector("#compare_images .ci_tile img")
        page.click("#ci_zoom")
        first = page.locator("#compare_images .ci_tile img").first
        first.scroll_into_view_if_needed()
        b = first.bounding_box()
        page.mouse.move(b["x"] + b["width"] * 0.3, b["y"] + b["height"] * 0.3)
        page.mouse.down()
        page.mouse.move(b["x"] + b["width"] * 0.6, b["y"] + b["height"] * 0.6, steps=5)
        page.mouse.up()
        page.wait_for_selector("#compare_images .ci_zoom img")
        assert re.search(r"z=h_\d+_\d+_\d+_\d+", page.evaluate("location.hash")), "the link does not keep the box"
        srcs = page.locator("#compare_images .ci_zoom img").evaluate_all("els => els.map(e => e.getAttribute('src'))")
        assert len(srcs) > 1 and all(s.endswith("_high.jpg") for s in srcs), srcs
        page.click("#ci_unzoom")
        assert page.locator("#compare_images .ci_zoom").count() == 0
        assert not errors, errors
    finally:
        page.close()


# The result views of one search (2026-12-21, Brian Fisher and the reviewers): the same tool bar on every view, each
# button the same search in another view, so nobody needs the browser's Back. tests/unit/test_result_views.py reads
# the sources; these click.
HSCROLL_JS = """() => { const box = document.getElementById('compare_images'), d = document.documentElement,
    bar = document.getElementById('ci_hscroll'), r = box.getBoundingClientRect(), b = bar && bar.getBoundingClientRect();
    return {scrollWidth: box.scrollWidth, clientWidth: box.clientWidth, overflowX: getComputedStyle(box).overflowX,
            boxBottom: r.bottom, boxLeft: r.left, boxRight: r.right, boxScroll: box.scrollLeft,
            page: d.scrollWidth, window: innerWidth, height: innerHeight,
            bar: bar ? {top: b.top, bottom: b.bottom, left: b.left, right: b.right,
                 scrollWidth: bar.scrollWidth, clientWidth: bar.clientWidth, shown: !bar.hidden && b.height > 0} : null}; }"""


def test_compare_images_sideways_scrollbar_stays_in_the_window(browser):
    """A curator through Feedback (23 Dec 2026): "Compare images: No horizontal scroll slider upon Image size increase.
    View images does have scroll slider." The columns scroll sideways inside their box, whose own scrollbar is at the
    bottom of the box: with large images that is below the window. While it is, a scrollbar at the bottom of the
    window (where View images has the window's) moves the columns; the page itself never scrolls sideways."""
    ctx = _context(browser, viewport={"width": 1280, "height": 420})   # low: the box ends below the window
    page = ctx.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        _goto(page, COMPARE_IMAGES + "#w=1200")   # the Image size slider at its maximum
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ci_size").input_value() == "1200"
        page.wait_for_timeout(400)
        s = page.evaluate(HSCROLL_JS)
        assert s["scrollWidth"] > s["clientWidth"] and s["overflowX"] in ("auto", "scroll"), f"the columns do not scroll sideways: {s}"
        assert s["page"] <= s["window"], f"the page scrolls sideways: {s}"
        assert s["boxBottom"] > s["height"], f"the box ends inside the window, nothing to test: {s}"
        bar = s["bar"]
        assert bar and bar["shown"], f"no sideways scrollbar in the window while the box's own is below it: {s}"
        assert bar["bottom"] <= s["height"] + 1 and bar["top"] >= s["height"] - 40, f"the scrollbar is not at the bottom of the window: {s}"
        assert abs(bar["left"] - s["boxLeft"]) <= 2 and -20 <= bar["right"] - s["boxRight"] <= 1, f"not as wide as the columns' box: {s}"
        assert bar["scrollWidth"] - bar["clientWidth"] == s["scrollWidth"] - s["clientWidth"], f"it does not scroll as far as the box: {s}"
        page.evaluate("document.getElementById('ci_hscroll').scrollLeft = 500")
        page.wait_for_function("document.getElementById('compare_images').scrollLeft === 500")
        page.evaluate("document.getElementById('compare_images').scrollLeft = 900")   # and the other way round
        page.wait_for_function("document.getElementById('ci_hscroll').scrollLeft === 900")
        # the box's own scrollbar in view: no second one
        page.evaluate("window.scrollTo(0, document.documentElement.scrollHeight)")
        page.wait_for_function("document.getElementById('ci_hscroll').hidden === true")
        page.evaluate("window.scrollTo(0, 0)")
        page.wait_for_function("document.getElementById('ci_hscroll').hidden === false")
        # columns that fit the window: nothing to scroll, no scrollbar
        page.evaluate("""() => { const sl = document.getElementById('ci_size'); sl.value = 140; sl.dispatchEvent(new Event('input', {bubbles: true})); }""")
        page.wait_for_function("document.getElementById('ci_hscroll').hidden === true")
        assert _unexpected(errors) == [], errors
    finally:
        ctx.close()


def test_view_images_at_the_largest_size_scrolls_the_window_sideways(browser):
    """View images has no box of its own: at the largest Image size the window scrolls sideways (its scrollbar is
    always at the bottom of the window) and the specimen column is still wide enough to read."""
    ctx = _context(browser, viewport={"width": 1280, "height": 800})
    page = ctx.new_page()
    try:
        _goto(page, RESULT_VIEWS + "&output=viewImages#w=1200")
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        page.wait_for_timeout(400)
        s = page.evaluate("""() => { const d = document.documentElement, box = document.getElementById('compare_images');
            return {page: d.scrollWidth, window: innerWidth, boxOverflow: getComputedStyle(box).overflowX,
                    name: box.querySelector('.ci_sname').getBoundingClientRect().width}; }""")
        assert s["page"] > s["window"] and s["boxOverflow"] == "visible", f"View images does not scroll the window sideways: {s}"
        assert s["name"] >= 150, f"the specimen column is too narrow to read: {s}"
    finally:
        ctx.close()


RESULT_VIEWS = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                "&genus=Mystrium&genusSearchType=equals&country=Madagascar")
TOOL_BAR_IDS_JS = "() => [...document.querySelectorAll('#results_tool_bar a.tb_button')].map(a => a.id)"


def _marked(page):
    return page.locator("#results_tool_bar a[aria-current='page']").get_attribute("id")


def test_tool_bar_leads_through_every_view_of_a_search(desktop):
    """View images, the map and Compare images had no tool bar (the map only a Back link): from each view every other
    view of the same search is one click away, and the view shown is marked."""
    page = _open_settled(desktop, RESULT_VIEWS + "&output=viewImages")
    try:
        page.wait_for_selector("#results_tool_bar")
        ids = page.evaluate(TOOL_BAR_IDS_JS)
        assert ids[:5] == ["tb_list", "tb_species", "tb_view_images", "tb_map", "tb_compare_images"], ids
        assert _marked(page) == "tb_view_images"
        for button, expect, marked in (("#tb_map", "output=mapSpecimen", "tb_map"),
                                       ("#tb_compare_images", "output=compareImages", "tb_compare_images"),
                                       ("#tb_species", "resultRank=species", "tb_species"),
                                       ("#tb_list", "resultRank=specimen", "tb_list")):
            with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
                page.click(button)
            assert expect in page.url and "genus=Mystrium" in page.url and "country=Madagascar" in page.url, page.url
            page.wait_for_selector("#results_tool_bar")
            assert _marked(page) == marked, f"{button}: the bar marks {_marked(page)}"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_result_views_say_what_was_searched_and_edit_search_fills_the_form(desktop):
    """A result view says what was searched in one line, and Edit search opens the form filled in from the same
    address (text boxes, match lists, the places box, tick boxes and the view to open)."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&genus=Mystrium&genusSearchType=equals&places=Diana%0AAnalamanga&collectedBy=Fisher"
                         "&collectedBySearchType=contains&imagesOnly=on&resultRank=species&output=list")
    try:
        line = page.locator("#search_summary_text").inner_text()
        assert "Genus is Mystrium" in line and "Collected by contains Fisher" in line and "Formicidae" not in line, line
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#edit_search")
        assert "/filters.do?" in page.url, page.url
        page.wait_for_selector("#af_form")
        assert page.input_value("#af_genus") == "Mystrium"
        assert page.input_value("#af_form select[name='genusSearchType']") == "equals"
        assert page.input_value("#af_places").split() == ["Diana", "Analamanga"]
        assert page.input_value("#af_coll") == "Fisher"
        assert page.is_checked("#af_form input[name='imagesOnly']")
        assert page.is_checked("#af_form input[name='output'][value='speciesList']"), "the view chosen is not kept"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


NAMES_JS = """() => [...document.querySelectorAll('.specimen_layout .sd_specimen_name')].map(e => e.textContent.replace(/\\s+/g, ' ').trim().toLowerCase()).filter(Boolean)"""


def test_specimen_list_of_a_search_is_by_name_and_keeps_its_sort(desktop):
    """The Sort by box of a new search says Taxon Name: the rows are in that order (names not identified to species
    last in their genus). After a sort, Next and the tool bar keep it, and the page opens at its heading."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&genus=Mystrium&genusSearchType=equals&country=Madagascar&resultRank=specimen&output=list")
    try:
        assert page.input_value("#sortBy_select") == "taxonname"
        names = page.evaluate(NAMES_JS)
        assert len(names) > 20, "too few rows to judge the order"
        # by name: the specimens of a name come together (by code they are scattered), names in brackets last
        runs = [n for i, n in enumerate(names) if i == 0 or names[i - 1] != n]
        assert len(runs) == len(set(runs)), "the rows are not by taxon name: " + ", ".join(runs[:8])
        if any("(" in n for n in runs) and not all("(" in n for n in runs) and page.locator("a.search_pager_next").count() == 0:
            assert "(" in runs[-1], "a name not identified to species is not after the named species: " + ", ".join(runs[-4:])
        assert page.locator(".search_pager_showing").count() == 0, "the count is shown twice"
        with page.expect_navigation(wait_until="load", timeout=90000):
            page.select_option("#sortBy_select", "datecollected")
        page.wait_for_timeout(2500)
        assert page.evaluate("() => window.scrollY") < 50, "after a sort the page opened scrolled past its heading"
        for link in ("#tb_species", "#tb_view_images", "#tb_map"):
            assert "sortBy=datecollected" in page.get_attribute(link, "href"), link + " loses the sort"
        nxt = page.locator("a.search_pager_next")
        if nxt.count():   # more than one page of 200
            assert nxt.count() == 2, "Next is not above and under the list"
            with page.expect_navigation(wait_until="load", timeout=90000):
                nxt.first.click()
            assert "sortBy=datecollected" in page.url and "page=2" in page.url, page.url
            page.wait_for_timeout(2500)
            assert page.evaluate("() => window.scrollY") < 50, "page 2 opened scrolled past its heading"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


VIEW_FIT_JS = """() => { const box = document.getElementById('compare_images'), d = document.documentElement;
    const heads = [...box.querySelectorAll('.ci_shead > div')].map(e => e.getBoundingClientRect());
    const zoom = box.querySelector('.ci_map .leaflet-control-zoom');
    return {inner: box.scrollHeight - box.clientHeight, overflowY: getComputedStyle(box).overflowY,
            pageScroll: Math.max(d.scrollWidth, document.body.scrollWidth) - d.clientWidth,
            left: Math.min(...heads.map(r => r.left)), right: Math.max(...heads.map(r => r.right)), width: d.clientWidth,
            zoomCorner: zoom ? zoom.parentElement.className : ''}; }"""


def test_view_images_scrolls_with_the_page_and_fits_the_window(browser):
    """View images at 1200 px: the rows scroll with the page (no inner scroll box, so one scrollbar), every column
    (the last one too) is inside the window, the page does not scroll sideways, the pager is above and under the rows,
    and the missing-rows choice is kept in the address."""
    ctx = _context(browser, viewport={"width": 1200, "height": 800})
    page = ctx.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        _goto(page, RESULT_VIEWS + "&output=viewImages")
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        fit = page.evaluate(VIEW_FIT_JS)
        assert fit["overflowY"] == "visible" and fit["inner"] <= 1, f"the rows scroll inside their own box: {fit}"
        assert fit["left"] >= 0 and fit["right"] <= fit["width"] + 1, f"a column is outside the window: {fit}"
        assert fit["pageScroll"] <= 1, f"the page scrolls sideways at 1200 px: {fit}"
        pagers = page.locator("#compare_images_page .ci_pager").count()
        assert pagers in (0, 2), f"{pagers} pagers: Page 1 of N must be above and under the rows"
        line = page.locator("#compare_images_page .ci_search").first.inner_text()
        assert (" shown" in line) == (pagers == 2), line   # "· 1–300 shown" only with more than one page
        if pagers:   # the upper pager stands at the right end of the count line
            assert page.locator("#ci_count_end .ci_pager").count() == 1
        page.click("#ci_extra button[data-extra='ms']")
        page.wait_for_selector("#compare_images .ci_map.leaflet-container", timeout=30000)
        page.wait_for_timeout(1500)
        assert "leaflet-bottom leaflet-right" in page.evaluate(VIEW_FIT_JS)["zoomCorner"], "the zoom control is not bottom right"
        fit = page.evaluate(VIEW_FIT_JS)
        assert fit["right"] <= fit["width"] + 1 and fit["pageScroll"] <= 1, f"with a map column the table leaves the window: {fit}"
        # the link stands in Tips, closed at first (one top part, 22 Dec 2026); with the choice on, Tips stays open,
        # also on a page opened from a link that carries the choice, so "Show every row" is in view
        assert not page.locator("#ci_only_missing").is_visible(), "Tips is open at first"
        page.click("#ci_tips > summary")
        page.click("#ci_only_missing")
        assert "m=1" in page.evaluate("location.hash") and "x=ms" in page.evaluate("location.hash")
        assert "something missing" in page.locator("#compare_images_page .ci_search").first.inner_text()
        assert page.locator("#ci_only_missing").inner_text().strip() == "Show every row"
        page.reload(wait_until="domcontentloaded")
        page.wait_for_selector("#compare_images .ci_srow")
        assert page.locator("#ci_tips").evaluate("e => e.open") is True, "a link with m=1 opens with Tips closed: no way back in view"
        assert page.locator("#ci_only_missing").is_visible() and page.locator("#ci_only_missing").inner_text().strip() == "Show every row"
        assert "something missing" in page.locator("#compare_images_page .ci_search").first.inner_text()
        assert _unexpected(errors) == [], errors
    finally:
        ctx.close()


def test_compare_images_chooser_narrows_and_change_species_returns(desktop):
    """Compare images of a search with more than 10 imaged species: the chooser is by name, a box narrows it, the
    button is above and under the list; from the comparison, Change species reopens the chooser with the same ticks."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&genus=Tetramorium&genusSearchType=equals&country=Madagascar&output=compareImages")
    try:
        page.wait_for_selector("#ci_chooser .ci_chooser_list li")
        names = page.locator("#ci_chooser .ci_chooser_list li label span").all_inner_texts()
        assert len(names) > 10 and names == sorted(names, key=str.lower), "the chooser is not by name: " + ", ".join(names[:5])
        assert page.locator("#ci_compare_chosen").count() == 1 and page.locator("#ci_compare_chosen_bottom").count() == 1
        first, second = names[0], names[1]
        page.fill("#ci_filter", first.split()[1][:5])
        shown = page.locator("#ci_chooser .ci_chooser_list li:visible label span").all_inner_texts()
        assert shown and len(shown) < len(names) and first in shown, shown[:5]
        page.fill("#ci_filter", "")
        for name in (first, second):
            page.locator("#ci_chooser .ci_chooser_list li", has_text=name).first.locator("input").check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_compare_chosen_bottom")
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#compare_images .ci_column").count() == 2, page.url
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_change_species")
        page.wait_for_selector("#ci_chooser .ci_chooser_list li")
        ticked = page.locator("#ci_chooser .ci_chooser_list input:checked").count()
        assert ticked == 2, f"Change species came back with {ticked} species ticked"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_map_of_a_search_has_the_tool_bar_and_plain_counts(desktop):
    """The map of a search: the tool bar and what was searched instead of a Back link, and its counts in plain words
    ("1,033 specimens \u00b7 228 unique map points", D-719)."""
    page = _open_settled(desktop, RESULT_VIEWS + "&output=mapSpecimen")
    try:
        page.wait_for_selector("#results_tool_bar")
        assert _marked(page) == "tb_map"
        assert "Genus is Mystrium" in page.locator("#search_summary_text").inner_text()
        # the tab names the view and the search (2026-12-21), so two tabs with two searches can be told apart
        assert page.title().startswith("Map: ") and "Genus is Mystrium" in page.title() and page.title().endswith(" - AntWeb"), page.title()
        body = page.inner_text("body")
        assert "Unique Mappable" not in body and "Specimens:" not in body, "the map's counts are still in the old shorthand"
        assert re.search(r"[\d,]+ specimens \u00b7 [\d,]+ unique map points", body), "no counts line over the map"
        page.wait_for_selector(".leaflet-container canvas, .leaflet-container .leaflet-interactive", timeout=30000)
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


FOUR_MYSTRIUM = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&searchType=equals"
                 "&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+camillae%0AMystrium+voeltzkowi")


# The legend's entries: one line per species (or genus), each with its dot of colour. The legend may also carry note
# lines (the line about split dots, class antweb_map_legend_split, on maps whose count line does not say it): those
# are not entries (the full run of 23 Dec 2026 counted "Split dots: ..." as a fifth species and as a genus).
LEGEND_ENTRIES = ".antweb_map_legend_list > div:not(.antweb_map_legend_split):not(.antweb_map_legend_sum)"


def _open_legend(page, timeout=30000):
    """The legend of a large map is closed at first (Brian Fisher, 27 Dec 2026, D-721); a click opens it."""
    page.wait_for_selector(".antweb_map_legend details", timeout=timeout)
    page.wait_for_timeout(1500)   # it takes its corner once the map stands still (drawMap.js, placeLegend)
    if page.locator(".antweb_map_legend details").get_attribute("open") is None:
        page.locator(".antweb_map_legend summary").click()
    page.wait_for_selector(".antweb_map_legend_list", state="visible")


def _split_dots(page, script):
    """Evaluates script once the map has drawn its split dots (antwebMapSplit.markers). The full run of 23 Dec 2026
    ended here with "Execution context was destroyed, most likely because of a navigation": the wait is repeated by
    Playwright in the new document if the page navigates, and a failure names every address the page went to."""
    try:
        page.wait_for_load_state("domcontentloaded")
        page.wait_for_function("() => document.readyState !== 'loading' && !!window.antwebMapSplit"
                               " && antwebMapSplit.markers.length > 0 && !!antwebMapSplit.markers[0]._renderer", timeout=30000)
        return page.evaluate(script)
    except sync_api.Error as e:
        raise AssertionError("%s; the page went to: %s" % (e, getattr(page, "went_to", "?"))) from e


# what follows the specimens over every map: the map points, and in a line of their own the localities (MapCounts, D-719)
MAP_NUMBERS = r"[\d,]+ unique map points?(?: \u00b7 [\d,]+ specimens? without coordinates)?\n[\d,]+ recorded localit(?:y|ies)\."


def test_map_of_few_species_is_coloured_whatever_the_specimens(desktop):
    """Brian Fisher, 22 Dec 2026: a typed list of four names (2,078 specimens) mapped as red dots without a legend,
    because the switch to one dot per locality was the number of specimens (over 1,000). Four species have a colour
    each and the legend, however many specimens they have."""
    page = _open_settled(desktop, FOUR_MYSTRIUM + "&output=mapSpecimen")
    try:
        line = page.locator("#map_summary").inner_text().strip()
        m = re.fullmatch(r"4 taxa \u00b7 ([\d,]+) specimens \u00b7 " + MAP_NUMBERS + r" One dot per map point, split where species share it\.", line)
        assert m, line
        assert int(m.group(1).replace(",", "")) > 1000, "this search no longer has over 1,000 specimens: " + line
        _open_legend(page, 30000)
        entries = page.locator(LEGEND_ENTRIES)
        assert entries.count() == 4, entries.all_inner_texts()
        texts = entries.all_inner_texts()
        assert all(re.search(r"^Mystrium \w+ \([\d,]+ map points?\)$", t.strip()) for t in texts), texts
        colours = page.locator(LEGEND_ENTRIES + " > span:first-child").evaluate_all(
            "els => els.map(e => getComputedStyle(e).backgroundColor)")
        assert len(set(colours)) == 4, colours   # each species its own colour: the dots are of more than one colour
        # most localities first (the rarest is drawn last and listed last)
        sites = [int(re.search(r"\(([\d,]+) map point", t).group(1).replace(",", "")) for t in texts]
        assert sites == sorted(sites, reverse=True), texts
        assert page.locator("#map_note").count() == 0
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_map_of_many_species_says_why_it_is_one_dot_per_locality(desktop):
    """More species than the legend has colours (Mystrium of Madagascar: 27 species, over 1,000 specimens): one red
    dot per locality, no legend, and the count line says why and what to do."""
    page = _open_settled(desktop, RESULT_VIEWS + "&output=mapSpecimen")
    try:
        line = page.locator("#map_summary").inner_text().strip()
        m = re.fullmatch(r"([\d,]+) tax(?:a|on) · ([\d,]+) specimens \u00b7 " + MAP_NUMBERS + r" One dot per map point: ([\d,]+) tax(?:a|on) are too many to colour; "
                         r"tick up to 10 on the species list to see each in its own colour\."
                         r"( [\d,]+ of the specimens (?:is|are) identified (?:only to (?:genus|subfamily|family)|to genus or higher)\.)?", line)
        assert m, line
        assert m.group(1) == m.group(3) and int(m.group(1)) > 10, line
        assert int(m.group(2).replace(",", "")) > 1000, "this search no longer has over 1,000 specimens: " + line
        page.wait_for_selector(".leaflet-container canvas, .leaflet-container .leaflet-interactive", timeout=30000)
        page.wait_for_timeout(1500)
        assert page.locator(".antweb_map_legend").count() == 0, "a map of one dot per locality has a legend"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_searched_line_reads_names_and_places_as_a_count_and_a_list(desktop):
    """Brian Fisher 2026-12-22: "Name is one of 3 names (...)" was not understood. The Searched line and the tab title
    say "2 places: Comoros, Mayotte". A view of ticked names keeps the Searched line of the whole search (22 Dec
    2026: it read "3 ticked names: A, B, C"); the notice under it names the ticked names."""
    search = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
              "&places=Comoros%0D%0AMayotte")
    page = _open_settled(desktop, search + "&resultRank=species&output=list")
    try:
        assert "2 places: Comoros, Mayotte" in page.locator("#search_summary_text").inner_text()
        assert page.title() == "Species list: 2 places: Comoros, Mayotte - AntWeb", page.title()
        for i in range(3):
            page.locator('#taxon_table input[name="chosen"]').nth(i).check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_map")
        before = "2 places: Comoros, Mayotte"
        line = page.locator("#search_summary_text").inner_text()
        assert line.strip() == before, "ticking changed the Searched line: " + line
        note = page.locator("#ticked_note").inner_text()
        assert re.match(r"Only the 3 ticked names: [A-Z][a-z]+ [^,]+, [A-Z][a-z]+ [^,]+, [A-Z][a-z]+ [^,.]+\.", note), note
        assert "is one of" not in line and "ticked" not in line, line
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_species_list_of_ticked_names_shows_its_rows_ticked(desktop):
    """Wording review, 22 Dec 2026 (decision A): the Species list opened from a view of ticked names said "Showing
    only the 3 ticked names" over three empty tick boxes. Its rows are the ticked names: they are shown ticked, the
    line says what the ticks do, and the ticks of the whole list are still there on the way back."""
    search = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
              "&places=Comoros%0D%0AMayotte")
    page = _open_settled(desktop, search + "&resultRank=species&output=list")
    try:
        assert "Tick taxa, then use the buttons above to see only those." in page.locator("#tt_hint").inner_text()
        for i in range(3):
            page.locator('#taxon_table input[name="chosen"]').nth(i).check()
        # the buttons keep their labels (a longer one made the tool bar wrap and the rows jump); the row says the ticks
        assert page.locator("#tb_map").inner_text().strip() == "Map"
        assert page.locator("#tt_hint").inner_text().strip() == "3 ticked: the buttons above now show only these."
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_map")
        # the tool bar's Species list button of a view of ticked names: the list in its ticked state
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_species")
        assert "ticked=1" in page.url, page.url
        assert page.locator("#ticked_note").inner_text().startswith("Only the 3 ticked names: ")
        boxes = page.locator('#taxon_table input[name="chosen"]')
        assert boxes.count() == 3, boxes.count()
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 3, "the ticked names are not shown ticked"
        assert page.locator("#tt_hint").inner_text().strip() == "3 ticked: the buttons above now show only these."
        assert "Clear ticks goes back to all taxa of the search." in page.locator("#tt_hint").get_attribute("data-hint")
        assert page.locator("#tb_map").inner_text().strip() == "Map"
        back = page.locator("#back_to_all")
        assert back.inner_text().strip().startswith("Show all "), back.inner_text()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            back.click()
        # the whole list again, with its own three ticks kept
        assert page.locator('#taxon_table input[name="chosen"]').count() > 3
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 3
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_map_of_a_search_leads_with_its_number_of_names(desktop):
    """Brian Fisher 2026-12-22: the bold line over the map of a search starts with the number of names mapped
    ("26 names: 4,524 specimens at 401 localities; 373 localities have coordinates"): the number of rows of the
    species list of the same search, and the number of ticked names when the map is of ticked names."""
    search = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
              "&places=Comoros%0D%0AMayotte")
    page = _open_settled(desktop, search + "&resultRank=species&output=list")
    try:
        names = page.locator('#taxon_table input[name="chosen"]').count()
        assert names >= 3, names
        for i in range(3):
            page.locator('#taxon_table input[name="chosen"]').nth(i).check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_map")
        assert "ticked=1" in page.url, page.url
        line = page.locator("#map_summary").inner_text().strip()
        assert line.startswith("3 taxa · "), line
        # "taxa" for a count, of ticked rows too (D-732); "names" only for what was typed
        _goto(page, search + "&resultRank=species&output=mapSpecimen")
        line = page.locator("#map_summary").inner_text().strip()
        m = re.match(r"([\d,]+) tax(?:a|on) · [\d,]+ specimens", line)
        assert m, line
        assert int(m.group(1).replace(",", "")) == names, f"the map says {m.group(1)} species, the species list has {names}"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# The All filters page after the reviewers' round of 2026-12-21 (search/filters-body.jsp, search/searchForm.js).

def _filters_page(desktop):
    page = desktop.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    _goto(page, "/filters.do")
    page.wait_for_selector("#af_submit")
    page.wait_for_function("() => !!window.AntwebSearchForm")
    return page


def test_filters_page_pasted_codes_example_opens_view_images(desktop):
    """The page could not take a pasted list of specimen codes; the example fills five and shows the count."""
    page = _filters_page(desktop)
    try:
        page.click("#af_example_codes")
        page.wait_for_function("() => document.getElementById('af_codes_count').textContent === '5 codes'")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("output") == ["viewImages"] and q.get("specimenCodeSearchType") == ["equals"], page.url
        assert len(q["specimenCode"][0].split()) == 5 and "searchType" not in q and "name" not in q, page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_search_box_takes_several_pasted_codes(desktop):
    """Several codes pasted into the search box said "Specimen:casent0005966, casent0101240 is not in the AntWeb
    database"; now they are a code-list search opened as View images."""
    page = _filters_page(desktop)
    try:
        box = page.locator(HEADER_BOX).first
        box.fill("casent0005966, casent0101240")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            box.press("Enter")
        q = parse_qs(urlsplit(page.url).query)
        assert "advancedSearch.do" in page.url and q.get("output") == ["viewImages"], page.url
        assert q["specimenCode"][0].split() == ["casent0005966", "casent0101240"], page.url
    finally:
        page.close()


def test_filters_page_year_alone_and_enter_in_a_pick_list(desktop):
    """A year alone in Date collected matched nothing; Enter in a pick list sent the whole form."""
    page = _filters_page(desktop)
    try:
        page.fill("#af_genus", "Mystrium")
        page.locator("#af_form select[name='country']").focus()
        page.keyboard.press("Enter")
        page.wait_for_timeout(1500)
        assert "filters.do" in page.url, "Enter in the Country list sent the form: " + page.url
        page.keyboard.press("Escape")
        # Date uploaded is compared as one date: a year alone with "on" stops the search with a message
        page.click("#af_more summary")
        page.fill("#af_created", "2007")
        page.click("#af_submit")
        page.wait_for_selector("#af_created_msg:not([hidden])")
        assert "Give a full date" in page.locator("#af_created_msg").inner_text()
        assert "filters.do" in page.url, page.url
        page.fill("#af_created", "")
        page.fill("#af_date", "2007")
        page.select_option("#af_form select[name='dateCollectedSearchType']", "greaterThanOrEqual")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("dateCollected") == ["2007-01-01"] and q.get("genus") == ["Mystrium"], page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_filters_page_on_a_year_is_sent_and_edit_search_refills_lists(desktop):
    """Date collected "on 2007" is sent as typed (the search reads the whole year, and says so); Edit search then
    opens the form with the year, the pasted codes in their box and More filters open, with no "also has" note."""
    page = _filters_page(desktop)
    try:
        page.fill("#af_date", "2007")
        page.fill("#af_genus", "Mystrium")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("dateCollected") == ["2007"] and q.get("dateCollectedSearchType") == ["equals"], page.url
        assert _unexpected(page.errors) == [], page.errors
        _goto(page, "/filters.do?specimenCode=casent0005966%0Acasent0101240&specimenCodeSearchType=equals"
                    "&adm2=Marin&adm2SearchType=contains&dateCollected=2007&dateCollectedSearchType=equals")
        page.wait_for_selector("#af_submit")
        page.wait_for_function("() => document.getElementById('af_more').open")
        assert page.input_value("#af_codes").split() == ["casent0005966", "casent0101240"]
        assert page.input_value("#af_adm2") == "Marin"
        assert page.input_value("#af_form select[name='adm2SearchType']") == "contains"
        assert page.input_value("#af_date") == "2007"
        assert page.locator("#af_form input.af_kept").count() == 0, "a field of the page was kept as a hidden extra"
        assert page.is_hidden("#af_kept_note")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_search_forms_have_the_feedback_button(desktop):
    """A curator, 22 Dec 2026: "there is no Feedback button on the Advanced Search page". The search page, the classic
    form and the matches of the search box have the button once, at the right end of the heading row; its form opens
    and closes with Cancel, and is not part of the search form."""
    for path, form, heading in (("/filters.do", "#af_form", "#af_heading_row h1"),
                                ("/advSearch.do", "form[action*='advancedSearch']", "h1:has-text('Advanced Search')"),
                                ("/description.do?taxonName=campon", None, ".aw-smart-results h1")):
        page = desktop.new_page()
        page.errors = []
        page.on("pageerror", lambda err, page=page: page.errors.append(str(err)))
        try:
            _goto(page, path)
            page.wait_for_selector("#fb_open")
            assert page.locator("#fb_open").count() == 1 and page.locator("#fb_dialog").count() == 1, path
            assert page.locator("#fb_open").is_visible(), path
            if form:
                assert page.locator(form + " #fb_dialog").count() == 0, path + ": the feedback form is inside the search form"
                assert page.locator(form + " [name='verdict']").count() == 0, path
            button, title = page.locator("#fb_open").bounding_box(), page.locator(heading).first.bounding_box()
            assert button["x"] > title["x"] + title["width"], path + ": the button is not to the right of the heading"
            assert abs((button["y"] + button["height"] / 2) - (title["y"] + title["height"] / 2)) < 30, (path, button, title)
            page.click("#fb_open")
            page.wait_for_function("() => document.getElementById('fb_dialog').open")
            assert page.locator("#fb_title").is_visible(), path
            page.click("#fb_cancel")
            page.wait_for_function("() => !document.getElementById('fb_dialog').open")
            assert _unexpected(page.errors) == [], (path, page.errors)
        finally:
            page.close()


def test_collection_code_in_the_collecting_box(desktop):
    """A curator, 22 Dec 2026: "under Collecting there is no place to add a collection code". The Collecting box has
    the field: a code typed there gives the Searched line and the count of the same search made from the classic
    form's list box (the same parameters), Edit search shows it again in its field, and a list of codes of the classic
    form opens as one line with commas (a text field drops line breaks)."""
    code = "BLF01862"
    page = _filters_page(desktop)
    try:
        box = page.locator("#af_form fieldset", has=page.locator("legend", has_text="Collecting"))
        assert box.locator("#af_ccode").count() == 1 and page.locator("#af_form [name='collectionCode']").count() == 1
        assert page.get_attribute("#af_ccode", "placeholder") == "e.g. BLF01234"
        assert page.input_value("#af_form select[name='collectionCodeSearchType']") == "equals"
        page.fill("#af_ccode", code)
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("collectionCode") == [code] and q.get("collectionCodeSearchType") == ["equals"], page.url
        page.wait_for_selector("#search_summary_text")
        searched, count = page.locator("#search_summary_text").inner_text(), page.locator("#result_count").inner_text()
        assert code in searched, searched
        assert re.match(r"[\d,]+ specimens?", count.strip()), count
        # the same search as the classic form's list box sends it
        other = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true"
                                       "&collectionCodeSearchType=equals&collectionCode=" + code)
        try:
            assert other.locator("#search_summary_text").inner_text() == searched
            assert other.locator("#result_count").inner_text() == count
        finally:
            other.close()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#edit_search")
        page.wait_for_selector("#af_submit")
        assert page.input_value("#af_ccode") == code
        assert page.input_value("#af_form select[name='collectionCodeSearchType']") == "equals"
        assert page.locator("#af_form input.af_kept").count() == 0 and page.is_hidden("#af_kept_note")
        page.click("#af_clear")
        assert page.input_value("#af_ccode") == ""
        # a list from the classic form (one code a line) stays a list of two; so does a list of locality codes
        _goto(page, "/filters.do?collectionCodeSearchType=contains&collectionCode=BLF01862%0ABLF01863"
                    "&localityCodeSearchType=equals&localityCode=zzloc1%0D%0Azzloc2")
        page.wait_for_selector("#af_submit")
        assert page.input_value("#af_ccode") == "BLF01862, BLF01863"
        assert page.input_value("#af_form select[name='collectionCodeSearchType']") == "contains"
        assert page.input_value("#af_loc") == "zzloc1, zzloc2"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()
    # the classic form: Collection Information leads to the one Collection code box
    classic = desktop.new_page()
    try:
        _goto(classic, "/advSearch.do")
        classic.wait_for_selector("#adv_list_collectionCode")
        assert classic.locator("[name='collectionCode']").count() == 1
        classic.evaluate("() => toggleSection('coll')")
        classic.click("#adv_coll_code_link")
        assert classic.evaluate("() => document.activeElement.id") == "adv_list_collectionCode"
    finally:
        classic.close()


def test_filters_page_place_check_and_more_filters(desktop):
    """"Comoros, Madagasgar" searched Comoros only and said nothing; "Georgia" merged the country and the state."""
    page = _filters_page(desktop)
    try:
        assert page.evaluate("() => document.getElementById('af_more').open") is False
        page.fill("#af_places", "Comoros, Madagasgar")
        page.click("#af_submit")
        page.wait_for_selector("#af_places_msg:not([hidden])")
        text = page.locator("#af_places_msg").inner_text()
        assert "No place called Madagasgar." in text and "Did you mean" in text and "Madagascar" in text, text
        assert "filters.do" in page.url, page.url
        page.click("#af_place_fix_0")
        assert page.locator("#af_places").input_value().split("\n") == ["Comoros", "Madagascar"]
        page.fill("#af_places", "Georgia")
        page.click("#af_submit")
        page.wait_for_selector("#af_place_choice_0_0")
        assert "United States" in page.locator("#af_places_msg").inner_text()
        page.click("#af_place_choice_0_0")
        assert page.locator("#af_places").input_value() == "country:Georgia"
        # More filters opens for a field of its own, and the field is sent with its match type
        page.click("#af_more summary")
        page.fill("#af_adm2", "Marin")
        page.fill("#af_places", "")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("adm2") == ["Marin"] and q.get("adm2SearchType") == ["equals"] and "localityNameSearchType" not in q, page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_filters_page_suggests_stored_collectors(desktop):
    """Collector "B.L.Fisher" found nothing because the stored name is "Brian L. Fisher": the stored values that
    contain what is typed are listed with their specimen counts."""
    page = _filters_page(desktop)
    try:
        box = page.locator("#af_coll")
        box.click()
        box.press_sequentially("fisher", delay=80)
        item = page.locator("#af_coll_suggest .af_suggest_item").first
        item.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        assert page.locator("#af_coll_suggest .af_suggest_item").count() <= 12
        assert "specimen" in item.inner_text()
        chosen = item.locator("span").first.inner_text()
        item.click()
        assert chosen.replace('"', "") in page.locator("#af_coll").input_value().replace('"', "")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# The View menu of the images pages is in the address (2026-12-21), and the choice is remembered for the pages whose
# address names no shot (D-702, 2026-12-26). The caste is in the address only.
def test_images_view_choice_is_in_the_address_and_keeps_the_caste(desktop):
    path = "/images.do?subfamily=formicinae&genus=camponotus&rank=genus&project=allantwebants&caste=queen"
    page = desktop.new_page()
    errors = []
    page.on("pageerror", lambda err: errors.append(str(err)))
    try:
        resp = _goto(page, path)
        assert resp and resp.status == 200
        assert page.locator("#which_view").inner_text().strip() == "Head"
        page.click("#change_thumbs")
        page.wait_for_selector("#img_view_p", state="visible")
        with page.expect_navigation(wait_until="domcontentloaded"):
            page.click("#img_view_p")
        assert "imgView=p" in page.url and "caste=queen" in page.url and "genus=camponotus" in page.url, page.url
        assert page.locator("#which_view").inner_text().strip() == "Profile"
        assert page.locator("#which_caste").inner_text().strip().lower() == "queen"
        # a second tab of the same visit, opened without a view: the shot chosen last (D-702), all castes
        other = desktop.new_page()
        try:
            _goto(other, "/images.do?subfamily=formicinae&genus=camponotus&rank=genus&project=allantwebants")
            assert other.locator("#which_view").inner_text().strip() == "Profile", "the choice is forgotten"
            assert other.locator("#which_caste").inner_text().strip().lower() == "all"
        finally:
            other.close()
        assert not _unexpected(errors), errors
    finally:
        page.close()
        desktop.clear_cookies(name="thumbs")   # the other tests open Head


# Place pages, reviews of 21 Dec 2026 --------------------------------------------------------------------------------
PLACE_LIST = "/taxonomicPage.do?rank=species&countryName=Comoros"
LIST_NAMES_JS = """() => [...document.querySelectorAll('.specimen_layout .sd_name a[href*="description.do"]')]
    .map(a => a.textContent.trim()).filter(t => t)"""


def test_place_list_heading_reverses_on_a_second_click(desktop):
    """A second click on a column heading reverses the sort; the heading of the current sort shows an arrow with its
    direction; Map is no sort link; a key of the row icons is visible above the table."""
    page = _open_settled(desktop, PLACE_LIST)
    try:
        first = page.evaluate(LIST_NAMES_JS)
        assert len(first) > 5, f"{PLACE_LIST}: {len(first)} names listed"
        assert page.locator("#sort-taxonName + .sort-arrow").get_attribute("data-dir") == "asc"
        assert page.locator("#list-icon-key").is_visible()
        assert page.locator(".list_extras.map a[href*='orderBy=map']").count() == 0, "Map is still a sort link"
        with page.expect_navigation():
            page.click("#sort-taxonName")
        assert "orderDir=rev" in page.url, page.url
        page.wait_for_selector("#sort-taxonName")
        second = page.evaluate(LIST_NAMES_JS)
        assert sorted(second) == sorted(first) and second != first, (first[:3], second[:3])
        assert second[0].split()[0].lower() >= second[-1].split()[0].lower(), (second[0], second[-1])
        assert page.locator("#sort-taxonName + .sort-arrow").get_attribute("data-dir") == "desc"
        with page.expect_navigation():
            page.click("#sort-taxonName")   # a third click: back to A to Z
        assert "orderBy=taxonName" in page.url and "orderDir" not in page.url, page.url
        assert page.evaluate(LIST_NAMES_JS) == second[::-1]
        # another heading starts in its own first order, and its second click reverses it
        with page.expect_navigation():
            page.click("#sort-specimens")
        assert "orderBy=specimens" in page.url and "orderDir" not in page.url, page.url
        most_first = page.evaluate(LIST_NAMES_JS)
        with page.expect_navigation():
            page.click("#sort-specimens")
        assert "orderBy=specimens" in page.url and "orderDir=rev" in page.url, page.url
        assert page.evaluate(LIST_NAMES_JS) == most_first[::-1]
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


@pytest.mark.parametrize("path,field", [
    ("/region.do?name=Africa", "region=Africa"),
    ("/subregion.do?name=Eastern%20Africa", "subregion=Eastern"),
    ("/bioregion.do?name=Malagasy", "bioregion=Malagasy"),
    ("/country.do?name=Comoros", "country=Comoros"),
])
def test_place_page_tool_row(desktop, path, field):
    """Every kind of place page has the same tools, each for the page's own place: View images (an Advanced Search
    that names the place), Field guide (a menu by rank) and Download, named as on a taxon page."""
    page = _open_settled(desktop, path)
    try:
        href = page.locator("#place_view_images").get_attribute("href")
        assert href and field in href and "output=viewImages" in href, href
        assert page.locator("#project_fg a[href*='fieldGuide.do']").count() >= 2, f"{path}: no field guide links"
        assert page.locator("#download_data").count() == 1
        labels = page.locator("#tools .tool_label").evaluate_all("els => els.map(e => e.textContent.trim().split('\\n')[0].trim())")
        assert "View images" in labels and "Field guide" in labels and "Download" in labels, labels
        assert page.locator("#download_data_overlay a[href*='speciesListDownload.do']").count() == 1
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_region_specimen_search_is_not_all_of_antweb(desktop):
    """List all specimens collected in a region or subregion, and of a project, find the place's specimens (they
    listed all of AntWeb: the search ignored region=, subregion= and project=). A subregion has fewer specimens than
    its region, and a small project fewer than the region."""
    base = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
    totals = {}
    for name, crit in (("region", "&region=Africa"), ("subregion", "&subregion=Eastern%20Africa"), ("project", "&project=floridakeysants")):
        page = _open_settled(desktop, base + crit)
        try:
            body = page.inner_text("body")
            assert "Not enough search criteria" not in body, name
            shown = _showing(page)
            assert shown, f"{name}: no Showing line"
            totals[name] = int(shown.replace(",", ""))
            assert not _unexpected(page.errors), page.errors
        finally:
            page.close()
    assert 0 < totals["subregion"] < totals["region"], totals
    assert 0 < totals["project"] < totals["region"], totals


def test_field_guide_of_a_place_says_where_its_maps_come_from(desktop):
    path = "/fieldGuide.do?countryName=Comoros&rank=genus"
    page = _open_settled(desktop, path)
    try:
        # open to every visitor since 2026-12-22 (until then this test was skipped without a login)
        assert page.locator("#fg_scope_note").count() == 1, "the field guide of a place is not shown to a visitor"
        assert "use all AntWeb specimens of each species, not only those from Comoros." in page.inner_text("#fg_scope_note")
        assert page.locator(".fg_taxon").count() >= 1
    finally:
        page.close()


def test_subregion_images_page_counts_imaged_rows(desktop):
    """A region's or subregion's images page chooses pictures like a country's: it said "0 Genera imaged (out of 143)"
    and "no image" for a subfamily with 148 images."""
    path = "/taxonomicPage.do?rank=subfamily&subregionName=Eastern%20Africa&images=true"
    page = _open_settled(desktop, path)
    try:
        head = page.locator("h2.display_count")
        imaged, total = int(head.get_attribute("data-imaged")), int(head.get_attribute("data-total"))
        assert total > 0 and imaged > 0, f"{path}: {imaged} imaged of {total}"
        assert not _unexpected(page.errors), page.errors
    finally:
        page.close()


def test_subfamily_chart_adds_up_to_the_species_of_the_list(desktop):
    """The species column of "Species and specimens per subfamily" sums to the page's Species / subspecies /
    morphospecies (the list in its default view), once the daily update has stored the list's names."""
    path = "/country.do?name=Comoros"
    page = _open_settled(desktop, path)
    try:
        m = page.evaluate("""() => { const row = document.querySelector('#place-stats tr[data-stat="species"]');
            const cells = [...document.querySelectorAll('#place_charts .pc_row2:not(.pc_head2)')]
                .map(r => r.querySelector('.pc_cell')).map(c => c && c.querySelector('.pc_num')).filter(e => e);
            return {species: row ? Number(row.dataset.n) : -1, fromList: !!document.querySelector('#place_charts [data-from-list]'),
                    sum: cells.reduce((a, e) => a + Number(e.textContent.replace(/,/g, '')), 0),
                    labels: [...document.querySelectorAll('#place_charts .pc_row2 .pc_label')].map(e => e.textContent.trim())}; }""")
        assert not any(l.lower() in ("other", "(formicidae)", "") for l in m["labels"]), m["labels"]
        if not m["fromList"]:
            pytest.skip("the list's names are not stored yet (the daily update stores them)")
        assert m["sum"] == m["species"], m
    finally:
        page.close()


def test_place_that_is_not_live_and_empty_has_a_short_page(desktop):
    path = "/adm1.do?name=Abkhazia&country=Georgia"
    page = _open_settled(desktop, path)
    try:
        assert "tonight" not in page.inner_text("body")
        if page.locator("#place-empty").count() == 0:
            pytest.skip("Abkhazia is live or has records on this server")
        assert "No records currently available in AntWeb." in page.inner_text("#place-empty")
        assert "Not Live" not in page.inner_text("body")       # an internal mark: a visitor is not told (D-765)
        assert page.locator("#place-stats").count() == 0 and page.locator("#place_charts").count() == 0
    finally:
        page.close()


# Taxon pages review, 2026-12-21 --------------------------------------------------------

def _tab_row(page):
    """The labels of the taxon tab row (common/taxonTabs.jsp), in order."""
    return page.locator("#taxon_tabs li").evaluate_all("els => els.map(e => e.textContent.trim())")


def test_family_map_says_why_and_offers_subfamily_maps(desktop):
    """The family's Map tab showed "*This map was cached. Refresh map." and a map of no height. The family is not drawn
    on one map: the page says so and links each subfamily's map."""
    page = _open_settled(desktop, "/bigMap.do?taxonName=formicidae&project=allantwebants")
    try:
        note = page.locator("#map_too_large")
        assert note.count() == 1 and "too many records" in note.inner_text()
        assert note.locator("a[href*='bigMap.do?taxonName=']").count() >= 10, "the subfamily maps are not offered"
        assert "This map was cached" not in page.inner_text("body")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


@pytest.mark.parametrize("params", ["family=formicidae&rank=family", "genus=adetomyrma&rank=genus",
                                    "genus=nesomyrmex&species=clavipilis&rank=species"])
def test_taxon_tabs_are_the_same_on_every_tab(desktop, params):
    """The Map tab came and went from tab to tab (the family had it on its Subfamilies tab only). The row is the same
    on Overview, the list, Images and the map, and Map is there for a taxon with georeferenced specimens."""
    rows = {}
    page = desktop.new_page()
    try:
        for tab in ("description", "browse", "images"):
            _goto(page, "/%s.do?%s&project=allantwebants" % (tab, params))
            rows[tab] = _tab_row(page)
        map_href = page.locator("#taxon_tab_map a").first.get_attribute("href")
        page.goto(map_href if map_href.startswith("http") else BASE_URL + "/" + map_href.lstrip("/"), wait_until="domcontentloaded")
        rows["map"] = _tab_row(page)
    finally:
        page.close()
    first = rows["description"]
    assert first[0] == "Overview" and first[2] == "Images" and first[3] == "Map", rows
    assert all(row == first for row in rows.values()), rows


@pytest.mark.parametrize("params", ["genus=mystrium&rank=genus", "subfamily=amblyoponinae&rank=subfamily"])
def test_genus_page_keeps_its_image_and_small_map_beside_the_text(desktop, params):
    """Production review of 24 Dec 2026: the line under the small map stretched its box from 232 to 500 px, and the
    column with the head image and the map dropped below all the text, with the right side of the page empty."""
    page = _open_settled(desktop, "/description.do?" + params + "&project=allantwebants")
    try:
        page.wait_for_selector("#map_dot_note", timeout=30000)
        box, canvas = page.locator(".small_map").first.bounding_box(), page.locator(".small_map .leaflet-container").first.bounding_box()
        assert box["width"] <= canvas["width"] + 4, f"the box of the small map is {box['width']} px wide, its map {canvas['width']}"
        text = page.locator("#overview_data").first.bounding_box()
        assert canvas["x"] >= text["x"] + 400, f"the small map is not in the right column: {canvas}"
    finally:
        page.close()


def test_enlarged_genus_map_legend_counts_localities_and_stays_narrow(desktop):
    """A reviewer on staging, 23 Dec 2026: the enlarged map of a genus said "Mystrium rogeri (78 localities)", the
    map of the search of the same genus 149 (the legend counted its dots, one per locality whatever the species).
    Production review of 9.5.0, the same day: the counts were gone and the sentence about the dots stretched the
    legend over the dots. The legend lists each name with its localities, counted by the server (as the map of the
    search of the same name counts them) and stays narrow."""
    page = _open_settled(desktop, "/bigMap.do?taxonName=amblyoponinaemystrium&project=allantwebants")
    try:
        _open_legend(page, 30000)
        legend = page.inner_text(".antweb_map_legend")
        entries = page.locator(LEGEND_ENTRIES).all_inner_texts()
        assert len(entries) >= 2, legend
        assert all(re.search(r"\(\d[\d,]* map points?\)$", e.strip()) for e in entries), entries
        # since 24 Dec 2026 (D-655) the dots are those of the map of a search, split where species share a locality
        assert "the dot shows one of them" not in legend, legend
        assert page.locator("#map_dot_note").count() == 0, page.locator("#map_dot_note").inner_text()
        box = page.locator(".antweb_map_legend").bounding_box()
        assert box["width"] <= 280, f"the legend is {box['width']} px wide"
        # the number of a name is its localities with coordinates: the map of the search of that name draws as many dots
        counts = {re.sub(r" \(.*", "", e.strip()): int(re.search(r"\((\d[\d,]*) ", e).group(1).replace(",", "")) for e in entries
                  if not e.strip().startswith("other ")}
        name, n = sorted(counts.items(), key=lambda kv: -kv[1])[0]
        genus, species = name.split()[0], name.split()[1]
        _goto(page, RED_SEARCH + "&genusSearchType=equals&genus=" + genus + "&speciesSearchType=equals&species=" + quote_plus(species)
              + "&subspeciesSearchType=equals&subspecies=&output=mapSpecimen")
        page.wait_for_timeout(SETTLE_MS)
        m = re.search(r"([\d,]+) unique map points?", page.locator("#map_summary").inner_text())
        assert m, page.locator("#map_summary").inner_text()
        if len(name.split()) == 2:   # the same rule on both maps since 27 Dec 2026 (D-719): the same number
            assert int(m.group(1).replace(",", "")) == n, f"{name}: the legend says {n} map points, the map of its search {m.group(0)}"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_enlarged_genus_map_splits_its_dots_as_the_map_of_the_search(desktop):
    """Brian Fisher, 24 Dec 2026 (D-655): "Genus page map: use the same rule as the search map, the split dot." The
    enlarged map of Mystrium has a dot per species at each locality, split where species share it: the places and the
    names of its split dots are those of the map of the search of the genus. The small map beside the genus page keeps
    one plain dot per locality."""
    shared = """() => window.antwebMapSplit.markers.map(m => {
        const p = document.createElement('div'); p.innerHTML = m.getPopup().getContent();
        const ll = m.getLatLng();
        return ll.lat.toFixed(5) + ',' + ll.lng.toFixed(5) + ' ' + [...p.querySelectorAll('b')].map(b => b.textContent).sort().join('; ');
    }).sort()"""
    page = _open_settled(desktop, "/bigMap.do?taxonName=amblyoponinaemystrium&project=allantwebants")
    try:
        _open_legend(page, 30000)
        genus = page.evaluate(shared)
        assert genus, "the enlarged map of Mystrium has no split dot"
        assert all(";" in s for s in genus), genus[:5]
        assert "Split dots: map points that species share." in page.inner_text(".antweb_map_legend")
        _goto(page, RED_SEARCH + "&genusSearchType=equals&genus=mystrium&subfamilySearchType=equals&subfamily=amblyoponinae&output=mapSpecimen")
        page.wait_for_selector(".leaflet-container", timeout=30000)
        page.wait_for_timeout(SETTLE_MS)
        search = page.evaluate(shared)
        if search:   # a search of more names than it colours is drawn with one red dot per locality
            assert search == genus, (sorted(set(search) ^ set(genus)))[:6]
        _goto(page, "/description.do?genus=mystrium&rank=genus&project=allantwebants")
        page.wait_for_selector("#map_dot_note", timeout=30000)
        assert page.evaluate("() => window.antwebMapSplit.markers.length") == 0, "the small map has split dots"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_the_legend_of_a_large_map_is_closed_until_it_is_opened(desktop):
    """Brian Fisher, 27 Dec 2026 (D-721): "for the big map with a big legend ... I think it should be toggled off and if
    someone wants to see it they toggle it on". One line, "Legend (10 names)"; a click shows the names, another hides
    them, and the legend stays in its corner."""
    page = _open_settled(desktop, "/bigMap.do?taxonName=amblyoponinaemystrium&project=allantwebants")
    try:
        page.wait_for_selector(".antweb_map_legend details", timeout=30000)
        page.wait_for_timeout(1500)
        entries = page.locator(LEGEND_ENTRIES).first
        assert not entries.is_visible(), "the legend is open at first"
        summary = page.locator(".antweb_map_legend summary")
        assert re.fullmatch(r"Legend \(\d+ names\)", summary.inner_text().strip()), summary.inner_text()
        corner = "() => document.querySelector('.antweb_map_legend').parentElement.className"
        before = page.evaluate(corner)
        summary.click()
        assert entries.is_visible()
        assert page.evaluate(corner) == before
        summary.click()
        assert not entries.is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_enlarged_genus_map_legend_on_a_phone_is_never_cut(phone):
    """Production review of 9.5.0: at phone width the legend was cut off after 7 of 10 names. It is closed behind
    its heading, and open it lists every name inside the map, scrolling inside when the names are many."""
    page = _open_settled(phone, "/bigMap.do?taxonName=amblyoponinaemystrium&project=allantwebants")
    try:
        page.wait_for_selector(".antweb_map_legend details", timeout=30000)
        assert page.locator(".antweb_map_legend details").get_attribute("open") is None, "the legend opens by itself on a phone"
        heading = page.locator(".antweb_map_legend summary").inner_text().strip()
        assert re.fullmatch(r"Legend \(\d+ names\)", heading), heading
        page.locator(".antweb_map_legend summary").click()
        page.wait_for_timeout(300)
        names = page.locator(".antweb_map_legend details div.antweb_map_legend_list > div:not(.antweb_map_legend_split)").count()
        assert str(names) in heading or "other" in page.inner_text(".antweb_map_legend"), (heading, names)
        fit = page.evaluate("""() => { const l = document.querySelector('.antweb_map_legend').getBoundingClientRect(),
            m = document.querySelector('.leaflet-container').getBoundingClientRect(),
            list = document.querySelector('.antweb_map_legend_list');
            return {inside: l.top >= m.top - 1 && l.bottom <= m.bottom + 1 && l.left >= m.left - 1 && l.right <= m.right + 1,
                    scrolls: getComputedStyle(list).overflowY, cut: list.scrollHeight > list.clientHeight + 1}; }""")
        assert fit["inside"], "the open legend leaves the map"
        assert not fit["cut"] or fit["scrolls"] in ("auto", "scroll"), f"names are cut off and the list does not scroll: {fit}"
        _assert_fits(page, "/bigMap.do", "with the legend open")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_enlarged_map_says_how_much_it_shows(desktop):
    """"466130 Specimens, 5167 Localities, 5000 Mappable (maximum)" is now a sentence with separators; the legend of a
    subfamily's map lists genera (one word each), and the world is drawn once."""
    page = _open_settled(desktop, "/bigMap.do?taxonName=formicinae&project=allantwebants")
    try:
        _open_legend(page, 30000)
        summary = page.inner_text("#map_summary")
        assert re.match(r"^[\d,]+ specimens \u00b7 [\d,]+ unique map points", summary), summary
        assert "Mappable" not in summary and "(maximum)" not in summary
        if "The map shows" in summary:   # the cap is 5,000 in production (more on staging)
            assert re.search(r"The map shows [\d,]+ of the [\d,]+ map points, an even sample \(the most it can draw\), so empty areas may still have records\.", summary), summary
        # the entries only: the legend of a map by genus also has the line "Split dots: localities that genera share."
        names = page.locator(LEGEND_ENTRIES).evaluate_all(
            "els => els.map(e => e.textContent.replace(/\\(\\d[\\d,]* map points?\\)/, '').trim())")
        assert names and all(" " not in n or n.startswith("other genera") for n in names), names
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_old_name_page_says_so_and_links_the_current_name(desktop):
    """A synonym reached from search was a near-empty page with a small red "Note: Not a Valid Taxon Name". It now
    says what the name is in AntCat's words, "<name> is a synonym of <link>." (2026-12-21, a user; before: "is an old
    name. The current name is"), at the top, without redirecting, with a link to the name in AntCat, and offers no
    image or comparison tools when the old name has no specimens of its own."""
    page = _open_settled(desktop, "/description.do?genus=iridomyrmex&species=humilis&rank=species&project=allantwebants")
    try:
        assert "description.do" in page.url and "iridomyrmex" in page.url.lower(), "the page redirected: " + page.url
        note = page.locator("#name_note")
        assert note.count() == 1, "no note at the top of the page"
        text = note.inner_text()
        assert re.search(r"Iridomyrmex humilis( is (a|an|the) [a-z ]+ of|: .+ The current valid name is|: [^.]*) Linepithema humile( \(?[^.]*\d{4}\)?)?[. ]", text), text
        assert note.locator("a", has_text="Linepithema humile").count() == 1   # not the first link when AntCat names the paper (D-764)
        assert "antcat.org/catalog/" in (note.locator("#name_note_antcat").get_attribute("href") or ""), "no link to AntCat"
        assert "Not a Valid Taxon Name" not in page.inner_text("body")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_long_taxonomic_history_opens_on_request(desktop):
    """The AntCat history came first and ran for screens (about 15 on Formicidae). Its first lines stay; the rest
    opens with "Show full taxonomic history"."""
    page = _open_settled(desktop, "/description.do?family=formicidae&rank=family&project=allantwebants")
    try:
        more = page.locator("#taxonomic_history_more")
        assert more.count() == 1
        assert not more.locator("div").first.is_visible(), "the full history is open at page load"
        more.locator("summary").click()
        assert more.locator("div").first.is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_images_tab_menus_open_and_fit(desktop):
    """Camponotus Images tab: "Shot:" and "Names:" (both were "View:"); the word Caste opens the caste menu, whose
    entries fit inside it; the Subgenera menu shows full names inside the window; a species' Images tab has none."""
    page = _open_settled(desktop, "/images.do?genus=tetraponera&rank=genus&project=allantwebants")
    try:
        labels = page.inner_text("#totals_and_tools")
        assert "Shot:" in labels and "Names" in labels and "View:" not in labels, labels[:300]
        page.click("#caste_label")
        page.wait_for_selector("#caste_choices", state="visible")
        fit = page.evaluate("""() => { const box = document.getElementById('caste_choices').getBoundingClientRect();
            const wide = [...document.querySelectorAll('#caste_choices a')].filter(a => a.getBoundingClientRect().right > box.right + 1);
            return { wide: wide.map(a => a.textContent), right: box.right, window: document.documentElement.clientWidth }; }""")
        assert fit["wide"] == [], "entries wider than the caste menu: %s" % fit["wide"]
        assert fit["right"] <= fit["window"] + 1, fit
        assert page.locator("#caste_help").get_attribute("href").endswith("casteDisplayPage.jsp")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()
    page = _open_settled(desktop, "/images.do?genus=camponotus&species=maculatus&rank=species&project=allantwebants")
    try:
        assert page.locator("#subgenera_toggle").count() == 0, "the Subgenera menu is on a species' Images tab"
    finally:
        page.close()


def test_taxon_tool_names(desktop):
    """The tools of a genus page under their new names, the old tools kept."""
    page = _open_settled(desktop, "/description.do?genus=adetomyrma&rank=genus&project=allantwebants")
    try:
        names = page.locator("#tools .tool_label").evaluate_all("els => els.map(e => e.textContent.trim())")
        for name in ("View images", "Compare images", "Overview of all species", "Maps by species", "Field guide", "Download"):
            assert name in names, (name, names)
        for old in ("Compare species", "Compare Images", "Map Species", "Create Field Guide", "Download Data"):
            assert old not in names, (old, names)
    finally:
        page.close()
    page = _open_settled(desktop, "/description.do?subfamily=amblyoponinae&rank=subfamily&project=allantwebants")
    try:
        names = page.locator("#tools .tool_label").evaluate_all("els => els.map(e => e.textContent.trim())")
        assert "Overview of all genera" in names and "Maps by genus" in names, names
        assert "Compare images" not in names, "a subfamily offers every species of it to compare"
    finally:
        page.close()


def test_list_heading_second_click_reverses_the_sort(desktop):
    """browse.do of a genus: sorted by Taxon Name the heading shows an up arrow (A to Z); a click on it reverses the
    list, arrow down (ListSort, orderDir=rev: the same parameter and arrow as the place lists)."""
    page = _open_settled(desktop, "/browse.do?genus=tetraponera&rank=genus&project=allantwebants&orderBy=taxonName")
    try:
        names_js = "els => els.map(e => e.textContent.trim()).filter(t => t)"
        assert page.locator("#sort-taxonName + .sort-arrow").get_attribute("data-dir") == "asc"
        first = page.locator("#page_data .sd_name a[href*='description.do']").evaluate_all(names_js)
        page.click("#sort-taxonName")
        page.wait_for_load_state("domcontentloaded")
        assert "orderBy=taxonName" in page.url and "orderDir=rev" in page.url and "orderRev" not in page.url, page.url
        assert page.locator("#sort-taxonName + .sort-arrow").get_attribute("data-dir") == "desc"
        second = page.locator("#page_data .sd_name a[href*='description.do']").evaluate_all(names_js)
        assert len(first) > 3 and second == first[::-1], (first[:3], second[:3])
    finally:
        page.close()


@pytest.mark.parametrize("path", ["/description.do?genus=mystrium&rank=genus&project=allantwebants",
                                  "/description.do?subfamily=amblyoponinae&rank=subfamily&project=allantwebants"])
def test_genus_and_subfamily_overview_show_head_profile_and_dorsal(desktop, path):
    """As a species page (Brian Fisher, 2026-12-25), and it says which species and specimen are shown."""
    page = _open_settled(desktop, path)
    try:
        assert page.locator("#overview_shots a").count() == 3
        links = page.locator("#overview_specimen a").evaluate_all("els => els.map(e => e.getAttribute('href'))")
        assert len(links) == 2 and "description.do?taxonName=" in links[0] and "specimen.do?code=" in links[1], links
        assert "(indet)" not in page.locator("#overview_specimen").inner_text(), "the example is not a valid species"
        text, shots = (page.locator(s).first.bounding_box() for s in ("#overview_data", "#overview_shots"))
        assert shots["y"] < text["y"] + 200 and shots["x"] > text["x"], "the shots are not beside the text"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_species_overview_shows_head_profile_and_dorsal(desktop):
    """The species Overview showed one cropped head image: now head, profile and dorsal side by side, whole, each
    linked to its big image; the column keeps its width."""
    page = _open_settled(desktop, "/description.do?genus=nesomyrmex&species=clavipilis&rank=species&project=allantwebants")
    try:
        shots = page.locator("#overview_shots a")
        assert shots.count() >= 2, "fewer than two shots beside the text"
        info = page.evaluate("""() => [...document.querySelectorAll('#overview_shots a')].map(a => { const i = a.querySelector('img');
            return { href: a.getAttribute('href'), fit: getComputedStyle(i).objectFit, top: Math.round(a.getBoundingClientRect().top) }; })""")
        assert all("bigPicture.do?name=" in s["href"] and "shot=" in s["href"] for s in info), info
        assert all(s["fit"] == "contain" for s in info), info
        assert len({s["top"] for s in info}) == 1, "the shots are not side by side: %s" % info
        width = page.evaluate("() => document.querySelector('#page_data > .left').getBoundingClientRect().width")
        assert width <= 300, width
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_large_genus_images_tab_is_paged(desktop):
    """Camponotus' Images tab was one page of thousands of images. It shows 100 species a page, with Previous and
    Next at the top and bottom and a letter index; the names without an image open on a click."""
    page = desktop.new_page()
    try:
        _goto(page, "/images.do?genus=camponotus&rank=genus&project=allantwebants")
        assert page.locator("#images_pager_top").count() == 1 and page.locator("#images_pager_bottom").count() == 1
        first = page.locator("#images_pager_top").inner_text()
        assert re.search(r"Page 1 of \d+", first), first
        assert page.locator("#images_pager_top .pager_prev[href]").count() == 0, "Previous is a link on the first page"
        cells = page.locator("#page_data .slide.medium > .name").count()
        assert 0 < cells <= 100, cells
        assert page.locator("#images_pager_top .pager_letters a").count() >= 5, "no letter index"
        unimaged = page.locator("#unimaged_names")
        if unimaged.count():
            assert "..." not in unimaged.inner_text()
            assert not unimaged.locator("a").first.is_visible()
            unimaged.locator("summary").click()
            assert unimaged.locator("a").first.is_visible()
        page.locator("#images_pager_bottom .pager_next").click()
        page.wait_for_load_state("domcontentloaded")
        assert "imgPage=2" in page.url and "Page 2 of" in page.locator("#images_pager_top").inner_text()
        # second review of 2026-12-21: the letters are A to Z, the bold ones are the first letters of the names shown,
        # and another shot keeps the page
        letters = page.locator("#images_pager_top .pager_letters a, #images_pager_top .pager_letters b").evaluate_all("els => els.map(e => e.textContent.trim())")
        assert letters == sorted(letters), letters
        bold = set(page.locator("#images_pager_top .pager_letters b").evaluate_all("els => els.map(e => e.textContent.trim())"))
        shown = set(page.locator("#page_data .slide.medium > .name").evaluate_all(
            "els => els.map(e => e.textContent.trim().split(/\\s+/).pop().charAt(0).toUpperCase())"))
        assert bold and bold <= shown, (bold, shown)
        page.locator("#img_view_p").evaluate("a => a.click()")
        # wait for the new address: "domcontentloaded" is already true of the page being left
        page.wait_for_url(re.compile(r"imgView=p"), timeout=60000)
        assert "imgPage=2" in page.url and "imgView=p" in page.url, page.url
    finally:
        page.close()
        desktop.clear_cookies(name="thumbs")


def test_long_species_list_narrows_as_you_type(desktop):
    """The species list of a large genus: a box narrows the rows as you type, and a letter index jumps down the list."""
    page = _open_settled(desktop, "/browse.do?genus=camponotus&rank=genus&project=allantwebants")
    try:
        rows = page.locator(".aw-list .specimen_layout")
        total = rows.count()
        assert total > 200, total
        assert page.locator("#list_letters a").count() >= 10, "no letter index on a list of %d rows" % total
        page.fill("#list_filter_box", "macul")
        page.wait_for_timeout(400)
        shown = page.evaluate("() => [...document.querySelectorAll('.aw-list .specimen_layout')].filter(r => r.offsetParent !== null).map(r => r.querySelector('.sd_name').textContent.trim())")
        assert 0 < len(shown) < total and all("macul" in s.lower() for s in shown), shown[:5]
        assert "of" in page.inner_text("#list_filter_count")
        page.fill("#list_filter_box", "")
        page.wait_for_timeout(400)
        assert page.evaluate("() => [...document.querySelectorAll('.aw-list .specimen_layout')].filter(r => r.offsetParent !== null).length") == total
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_family_counts_in_fossil_view_say_what_they_count(desktop):
    """Family, Fossil view: the Genera, Species and Specimens under the header do not follow the view; they say so."""
    page = _open_settled(desktop, "/browse.do?family=formicidae&rank=family&project=allantwebants&statusSet=fossil")
    try:
        note = page.locator("#sub_taxon_note")
        assert note.count() == 1 and "all names" in note.inner_text() and "morphospecies" in note.inner_text()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()



# ---- Specimen page: tabs, titles, images of the Overview, type badge (review of 2026-12-20) ----

SPECIMEN_CODE = "casent0103190"
SPECIMEN_VIEWS = {"overview": f"/specimen.do?name={SPECIMEN_CODE}", "images": f"/specimenImages.do?name={SPECIMEN_CODE}",
                  "map": f"/bigMap.do?specimen={SPECIMEN_CODE}"}
SPECIMEN_TABS_JS = """() => { const box = document.getElementById('specimen_tabs');
    if (!box) return null;
    const h1 = document.querySelector('#page_contents h1');
    return {tabs: [...box.querySelectorAll('li')].map(l => l.textContent.trim()),
            current: [...box.querySelectorAll('li[aria-current=page]')].map(l => l.textContent.trim()),
            links: [...box.querySelectorAll('li a')].map(a => a.textContent.trim()),
            title: document.title, tabsTop: box.getBoundingClientRect().top, tabsLeft: box.getBoundingClientRect().left,
            h1Bottom: h1 ? h1.getBoundingClientRect().bottom : null, h1Right: h1 ? h1.getBoundingClientRect().right : null}; }"""


@pytest.mark.parametrize("view", list(SPECIMEN_VIEWS))
def test_specimen_tabs_and_title_on_every_view(desktop, view):
    """Overview, Images and Map of a specimen: the same three tabs, the current one marked and not a link, and titles
    of one pattern ("<Taxon> <CODE> - AntWeb", ": Images", ": Map"). The Map page used to drop its own tab."""
    page = _open_settled(desktop, SPECIMEN_VIEWS[view])
    try:
        got = page.evaluate(SPECIMEN_TABS_JS)
        if got is None and ("No specimen with the code" in page.content() or page.title().startswith("Not found")):
            pytest.skip(f"{SPECIMEN_CODE}: no such specimen on this server")
        assert got, f"{view}: no #specimen_tabs"
        assert got["tabs"] == ["Overview", "Images", "Map"], f"{view}: tabs {got['tabs']}"
        assert got["current"] == [view.capitalize()], f"{view}: current tab {got['current']}"
        assert view.capitalize() not in got["links"] and len(got["links"]) == 2, f"{view}: links {got['links']}"
        suffix = {"overview": "", "images": ": Images", "map": ": Map"}[view]
        assert got["title"].endswith(f"{SPECIMEN_CODE.upper()}{suffix} - AntWeb"), f"{view}: title {got['title']!r}"
        assert not got["title"].startswith(("AntWeb Specimen", "Specimen:", "Map of")), got["title"]
        # beside the title when there is room for both, as on taxon pages (never over it)
        if got["h1Bottom"] is not None:
            assert got["tabsTop"] < got["h1Bottom"] + 40, f"{view}: tabs {got['tabsTop']} far below the title {got['h1Bottom']}"
        assert not _unexpected(page.errors), f"{view}: uncaught JS errors: {page.errors}"
    finally:
        page.close()


def test_specimen_tab_click_opens_the_other_view(desktop):
    page = _open_settled(desktop, SPECIMEN_VIEWS["overview"])
    try:
        if page.locator("#specimen_tabs").count() == 0:
            pytest.skip(f"{SPECIMEN_CODE}: no such specimen on this server")
        page.click("#specimen_tabs a:has-text('Images')")
        page.wait_for_load_state("domcontentloaded")
        assert "specimenImages.do" in page.url, page.url
        assert page.evaluate(SPECIMEN_TABS_JS)["current"] == ["Images"]
        page.click("#specimen_tabs a:has-text('Map')")
        page.wait_for_load_state("domcontentloaded")
        assert "bigMap.do" in page.url and SPECIMEN_CODE in page.url.lower(), page.url
        assert page.evaluate(SPECIMEN_TABS_JS)["current"] == ["Map"]
        page.click("#specimen_tabs a:has-text('Overview')")
        page.wait_for_load_state("domcontentloaded")
        assert "specimen.do" in page.url, page.url
    finally:
        page.close()


def test_specimen_overview_shows_uncropped_images_linked_to_the_big_image(desktop):
    """The Overview showed one image cut to a square (heads and scale bars cut off). Now head, profile, dorsal and
    label, whole (object-fit: contain), each a link to the big image."""
    page = _open_settled(desktop, SPECIMEN_VIEWS["overview"])
    try:
        if page.locator("#overview_data").count() == 0:
            pytest.skip(f"{SPECIMEN_CODE}: no such specimen on this server")
        shots = page.evaluate("""() => [...document.querySelectorAll('#specimen_shots a')].map(a => {
            const img = a.querySelector('img');
            return {shot: a.getAttribute('data-shot'), href: a.getAttribute('href'),
                    fit: img ? getComputedStyle(img).objectFit : null, top: Math.round(a.getBoundingClientRect().top)}; })""")
        if not shots:
            assert page.locator("#specimen_no_images").count() == 1, "no images and no 'No images of this specimen'"
            pytest.skip(f"{SPECIMEN_CODE}: no images on this server")
        kinds = [s["shot"][0] for s in shots]
        assert kinds == [k for k in "hpdl" if k in kinds] and len(set(kinds)) == len(kinds), f"order {kinds}"
        for s in shots:
            assert s["fit"] == "contain", f"{s['shot']}: object-fit {s['fit']}"
            assert "bigPicture.do" in s["href"] and f"shot={s['shot'][0]}" in s["href"], s["href"]
        assert len({s["top"] for s in shots}) == 1, f"not in one row at 1280 px: {[s['top'] for s in shots]}"
        page.click("#specimen_shots a >> nth=0")
        page.wait_for_load_state("domcontentloaded")
        assert "bigPicture.do" in page.url, page.url
    finally:
        page.close()


def test_type_specimen_has_a_labelled_badge_on_every_view(desktop):
    """CASENT0101371 (a paralectotype): "Type status: ..." by the title on Overview, Images and Map; no "Type: yes"
    row, no unexplained red T in the title."""
    code = "casent0101371"
    has_badge = False   # decided on the Overview (the first page); the other views then must have the badge too
    for path in (f"/specimen.do?name={code}", f"/specimenImages.do?name={code}", f"/bigMap.do?specimen={code}"):
        page = _open_settled(desktop, path)
        try:
            if "specimen.do" in path:
                if page.locator("#specimen_tabs").count() == 0:
                    pytest.skip(f"{code}: no such specimen on this server")
                has_badge = page.locator("#type_badge").count() > 0
                if not has_badge:
                    assert "Type status" not in page.content(), f"{path}: type status without the badge"
                    pytest.skip(f"{code} has no type status on this server")
            assert page.locator("#type_badge").count() == 1, f"{path}: no #type_badge (the Overview has one)"
            text = page.locator("#type_badge").inner_text()
            assert text.strip().startswith("Type status:") and "type" in text.lower(), f"{path}: badge {text!r}"
            assert page.locator("#page_contents h1 img[src*='has_type_status_icon']").count() == 0, f"{path}: a red T in the title"
            assert not re.search(r"<b>\s*Type:\s*</b>", page.content()), f"{path}: a Type: yes row"
        finally:
            page.close()


def test_collector_link_opens_a_search(desktop):
    page = _open_settled(desktop, SPECIMEN_VIEWS["overview"])
    try:
        link = page.locator("#specimen_collectors a").first
        if link.count() == 0:
            pytest.skip(f"{SPECIMEN_CODE}: no collector on this server")
        name = link.inner_text().strip()
        assert name and "|" not in page.locator("#specimen_collectors").inner_text()
        href = link.get_attribute("href")
        assert "advancedSearch.do" in href and "collectedBy=" in href, href
        link.click()
        page.wait_for_load_state("domcontentloaded")
        assert "advancedSearch.do" in page.url, page.url
        assert "Invalid" not in page.locator("body").inner_text()[:2000]
    finally:
        page.close()


def test_show_empty_fields_sits_under_the_specimen_information(desktop):
    page = _open_settled(desktop, SPECIMEN_VIEWS["overview"])
    try:
        if page.locator("#empty_rows_toggle").count() == 0:
            pytest.skip(f"{SPECIMEN_CODE}: no empty row on this server")
        got = page.evaluate("""() => { const t = document.getElementById('empty_rows_toggle');
            const amiss = document.getElementById('amiss-report');
            return {size: parseFloat(getComputedStyle(t.querySelector('a')).fontSize),
                    body: parseFloat(getComputedStyle(document.getElementById('overview_data')).fontSize),
                    top: t.getBoundingClientRect().top, amiss: amiss ? amiss.getBoundingClientRect().top : null}; }""")
        assert got["size"] >= got["body"], f"the link is {got['size']} px, the text around it {got['body']} px"
        assert got["amiss"] is None or got["top"] < got["amiss"], "the link is still at the very end of the page"
    finally:
        page.close()


# ---- Collection and locality pages: real tables, sortable, filterable (review of 2026-12-20) ----

COLLECTION_PAGE = "/collection.do?name=BLF01862"      # 464 specimens on 2026-12-20
TABLE_JS = """(id) => { const t = document.getElementById(id);
    if (!t) return null;
    const rows = [...t.tBodies[0].rows];
    const shown = rows.filter(r => r.offsetParent !== null);
    // a cell that wraps stays inside its own column: every cell of a column starts at the same x
    const lefts = shown.slice(0, 60).map(r => [...r.cells].map(c => Math.round(c.getBoundingClientRect().left)));
    const aligned = lefts.every(l => l.join() === lefts[0].join());
    return {heads: [...t.tHead.rows[0].cells].map(c => c.textContent.trim()), rows: rows.length, shown: shown.length, aligned,
            first: shown.slice(0, 40).map(r => r.cells[0].textContent.trim()),
            wide: t.getBoundingClientRect().right > document.documentElement.clientWidth + 1}; }"""
NATURAL_JS = """(codes) => { const key = s => s.toLowerCase().split(/(\\d+)/).filter(x => x !== '').map(x => /^\\d+$/.test(x) ? parseInt(x, 10) : x);
    const cmp = (a, b) => { const x = key(a), y = key(b);
        for (let i = 0; i < Math.min(x.length, y.length); i++) { if (x[i] === y[i]) continue;
            if (typeof x[i] === 'number' && typeof y[i] === 'number') return x[i] - y[i];
            return String(x[i]) < String(y[i]) ? -1 : 1; }
        return x.length - y.length; };
    for (let i = 1; i < codes.length; i++) if (cmp(codes[i - 1], codes[i]) > 0) return codes[i - 1] + ' before ' + codes[i];
    return null; }"""


def _collection_page(desktop, path=COLLECTION_PAGE):
    page = _open_settled(desktop, path)
    if page.locator("#specimen_table").count() == 0:
        gone = "Collection not found" in page.content()
        page.close()
        if gone:
            pytest.skip(f"{path}: no such collection on this server")
        raise AssertionError(f"{path}: no #specimen_table")
    return page


def test_collection_table_columns_and_title(desktop):
    page = _collection_page(desktop)
    try:
        got = page.evaluate(TABLE_JS, "specimen_table")
        assert got["heads"] == ["Code", "Taxon", "Caste", "Type status", "Images", "Owned by"], got["heads"]
        assert got["rows"] >= 1 and got["shown"] == got["rows"]
        assert got["aligned"], "cells of one column start at different x positions: a wrapped cell left its column"
        assert not got["wide"], "the table is wider than the page"
        assert page.title() == "Collection BLF01862 - AntWeb", page.title()
        heading = page.locator("h3:has-text('specimens')").first.inner_text()
        assert str(got["rows"]) in heading.replace(",", ""), f"{heading!r} for {got['rows']} rows"
        assert page.locator("#specimen_table tbody td:nth-child(2) i").count() >= 1, "taxon names not in italics"
        assert not _unexpected(page.errors), f"uncaught JS errors: {page.errors}"
    finally:
        page.close()


def test_collection_table_sorts_by_a_click_on_a_heading(desktop):
    page = _collection_page(desktop)
    try:
        page.click("#specimen_table thead th >> nth=0")
        codes = page.evaluate(TABLE_JS, "specimen_table")["first"]
        assert page.locator("#specimen_table thead th >> nth=0").get_attribute("aria-sort") == "ascending"
        wrong = page.evaluate(NATURAL_JS, codes)
        assert wrong is None, f"codes not in natural order after a click on Code: {wrong}"
        page.click("#specimen_table thead th >> nth=0")
        assert page.locator("#specimen_table thead th >> nth=0").get_attribute("aria-sort") == "descending"
        back = page.evaluate(TABLE_JS, "specimen_table")["first"]
        assert page.evaluate(NATURAL_JS, list(reversed(back))) is None, "second click does not reverse the order"
        # Images: by number, most first on the second click
        page.click("#specimen_table thead th:has-text('Images')")
        page.click("#specimen_table thead th:has-text('Images')")
        counts = page.evaluate("""() => [...document.querySelectorAll('#specimen_table tbody tr')].slice(0, 40)
            .map(r => parseInt(r.cells[r.cells.length - 2].getAttribute('data-v') || '0', 10))""")
        assert counts == sorted(counts, reverse=True), f"Images not sorted by number: {counts[:10]}"
        assert not _unexpected(page.errors), f"uncaught JS errors: {page.errors}"
    finally:
        page.close()


def test_collection_table_filter_and_search_link(desktop):
    page = _collection_page(desktop)
    try:
        before = page.evaluate(TABLE_JS, "specimen_table")
        word = page.locator("#specimen_table tbody tr >> nth=0").locator("td >> nth=1").inner_text().strip().split(" ")[0]
        page.fill("#specimen_filter", word)
        page.wait_for_timeout(400)
        after = page.evaluate(TABLE_JS, "specimen_table")
        assert 1 <= after["shown"] <= before["rows"], after
        texts = page.evaluate("""() => [...document.querySelectorAll('#specimen_table tbody tr')]
            .filter(r => r.offsetParent !== null).map(r => r.textContent.toLowerCase())""")
        assert all(word.lower() in t for t in texts), f"a row without {word!r} is shown"
        assert str(after["shown"]) in page.locator("#specimen_filter_count").inner_text().replace(",", "")
        page.fill("#specimen_filter", "zz no such specimen zz")
        page.wait_for_timeout(400)
        assert page.evaluate(TABLE_JS, "specimen_table")["shown"] == 0
        page.fill("#specimen_filter", "")
        page.wait_for_timeout(400)
        assert page.evaluate(TABLE_JS, "specimen_table")["shown"] == before["rows"]
        # the number of images opens the specimen's Images tab
        link = page.locator("#specimen_table tbody a[href*='specimenImages.do']").first
        if link.count():
            assert re.search(r"specimenImages\.do\?name=", link.get_attribute("href"))
        href = page.locator("#collection_in_search").get_attribute("href")
        assert "advancedSearch.do" in href and "collectionCode=%22BLF01862%22" in href and "collectionCodeSearchType=equals" in href, href
        page.click("#collection_in_search")
        page.wait_for_load_state("domcontentloaded")
        assert "advancedSearch.do" in page.url, page.url
        body = page.locator("body").inner_text()
        assert re.search(r"of\s+%s\s+Specimens" % f"{before['rows']:,}", body) or f"{before['rows']:,}" in body, \
            f"the search does not show the collection's {before['rows']} specimens"
    finally:
        page.close()


def test_collection_and_locality_pages_have_cite_this_page(desktop):
    checked = 0
    for path, title in (("/collection.do?name=ANTC2113", "Collection ANTC2113 - AntWeb"), ("/locality.do?code=Ngerimel", "Locality ")):
        page = _open_settled(desktop, path)
        try:
            if page.locator("#overview_data").count() == 0:
                continue
            checked += 1
            assert page.title().startswith(title) and page.title().endswith(" - AntWeb"), f"{path}: title {page.title()!r}"
            assert page.locator("#cite").count() == 1, f"{path}: no Cite this page"
            page.click("#cite")
            page.wait_for_timeout(500)
            assert page.locator("#citation_overlay").is_visible(), f"{path}: the citation does not open"
            text = page.locator("#citation_overlay").inner_text()
            assert "AntWeb" in text and ("collection.do" in text or "locality.do" in text), f"{path}: citation {text[:200]!r}"
            assert not _unexpected(page.errors), f"{path}: uncaught JS errors: {page.errors}"
        finally:
            page.close()
    if not checked:
        pytest.skip("neither the collection nor the locality is on this server")


def test_locality_collections_table(desktop):
    """The locality of BLF01862: its collections in a table with the date collected and the number of specimens."""
    page = _collection_page(desktop)
    try:
        link = page.locator("#overview_data a[href*='locality.do']").first
        if link.count() == 0:
            pytest.skip("the collection has no locality link")
        link.click()
        page.wait_for_load_state("domcontentloaded")
        page.wait_for_timeout(SETTLE_MS)
        if page.locator("#collection_table").count() == 0:
            assert "No collection codes are recorded" in page.content(), "no #collection_table"
            pytest.skip("the locality lists no collection")
        got = page.evaluate(TABLE_JS, "collection_table")
        assert got["heads"] == ["Collection", "Date collected", "Collected by", "Sampling method", "Habitat", "Specimens"], got["heads"]
        assert got["aligned"] and not got["wide"], got
        heading = page.locator("h3:has-text('collection')").first.inner_text()
        assert str(got["rows"]) in heading.replace(",", ""), f"{heading!r} for {got['rows']} rows"
        counts = page.evaluate("""() => [...document.querySelectorAll('#collection_table tbody tr')]
            .map(r => parseInt(r.cells[5].textContent.replace(/,/g, ''), 10))""")
        assert all(c >= 1 for c in counts), f"a collection with no specimens: {counts[:10]}"
        page.click("#collection_table thead th:has-text('Specimens')")
        page.click("#collection_table thead th:has-text('Specimens')")
        after = page.evaluate("""() => [...document.querySelectorAll('#collection_table tbody tr')]
            .map(r => parseInt(r.cells[5].textContent.replace(/,/g, ''), 10))""")
        assert after == sorted(counts, reverse=True), "Specimens does not sort by number"
        assert page.title().startswith("Locality ") and page.title().endswith(" - AntWeb"), page.title()
        assert not _unexpected(page.errors), f"uncaught JS errors: {page.errors}"
    finally:
        page.close()


# ---- Favorite images, Statistics, Imaging progress (review of 2026-12-20) ----

def test_favorite_images_are_paged_with_captions_under_the_images(desktop):
    """favs.do was one endless page, the name in white over each image. Now 60 tiles a page with Previous and Next at
    the top and the bottom, and under each image its taxon (italic, without the subfamily) and specimen code."""
    page = _open_settled(desktop, "/favs.do")
    try:
        tiles = page.locator(".fav_tile").count()
        if tiles == 0:
            assert page.locator("#favs_none").count() == 1, "no tiles and no 'no favorite images' line"
            pytest.skip("no favorite images on this server")
        assert tiles <= 60, f"{tiles} tiles on one page"
        assert page.locator("#favs_pager_top").count() == 1 and page.locator("#favs_pager_bottom").count() == 1
        got = page.evaluate("""() => { const t = document.querySelector('.fav_tile'); const img = t.querySelector('.slide');
            const cap = t.querySelector('.fav_caption');
            return {below: cap.getBoundingClientRect().top >= img.getBoundingClientRect().bottom - 1,
                    color: getComputedStyle(cap).color, text: cap.textContent.replace(/\\s+/g, ' ').trim(),
                    italic: !!cap.querySelector('i'), code: !!cap.querySelector('a[href*="specimen.do"]')}; }""")
        assert got["below"], "the caption is not under the image"
        assert got["color"] not in ("rgb(255, 255, 255)",), f"caption colour {got['color']}"
        assert got["code"], f"no specimen code in the caption {got['text']!r}"
        assert not re.match(r"^[A-Z][a-z]+inae\b", got["text"]), f"the caption starts with the subfamily: {got['text']!r}"
        nxt = page.locator("#favs_pager_top a.pager_next")
        if nxt.count() == 0:
            assert tiles < 60 or "Page 1 of 1" in page.locator("#favs_pager_top").inner_text()
            return
        first = page.locator(".fav_tile a").first.get_attribute("href")
        nxt.click()
        page.wait_for_load_state("domcontentloaded")
        assert "page=2" in page.url, page.url
        assert "Page 2 of" in page.locator("#favs_pager_top").inner_text()
        assert page.locator(".fav_tile a").first.get_attribute("href") != first, "page 2 shows the tiles of page 1"
        assert page.locator("#favs_pager_bottom a.pager_previous").count() == 1, "no Previous at the bottom of page 2"
        assert not _unexpected(page.errors), f"uncaught JS errors: {page.errors}"
    finally:
        page.close()


def test_statistics_page_explains_its_headline_numbers(desktop):
    """statsPage.do: a line under the image and imaged-species headlines says how they differ from the tables; Sum is a
    footer row (no typed dashes); row labels are left-aligned."""
    page = _open_settled(desktop, "/statsPage.do")
    try:
        if page.locator("#stats_page").count() == 0:
            pytest.skip("statsPage.do without the changes of 2026-12-21 (not deployed yet)")
        for ident in ("stats-images-note", "stats-imaged-note", "stats-images-table-note", "stats-imaged-table-note"):
            assert page.locator(f"#{ident}").count() == 1 and page.locator(f"#{ident}").inner_text().strip(), f"no #{ident}"
        body = page.locator("#stats_page").inner_text()
        assert "-----" not in body, "typed dashes on the page"
        assert "nightly" not in body, "the page says nightly"
        got = page.evaluate("""() => { const rows = [...document.querySelectorAll('#stats_page table tr')].filter(r => r.cells.length > 1 && r.cells[0].tagName === 'TD');
            return {rows: rows.length, right: rows.filter(r => getComputedStyle(r.cells[0]).textAlign === 'right').length,
                    numbersLeft: rows.filter(r => getComputedStyle(r.cells[1]).textAlign === 'left' && /^[\\d,]+$/.test(r.cells[1].textContent.trim())).length,
                    foot: [...document.querySelectorAll('#stats_page tfoot td')].map(c => c.textContent.trim())}; }""")
        assert got["rows"] > 5 and got["right"] == 0, f"{got['right']} of {got['rows']} row labels are right-aligned"
        assert got["numbersLeft"] == 0, "numbers are left-aligned"
        assert got["foot"] and got["foot"][0] == "Sum", got["foot"]
    finally:
        page.close()


def test_imaging_progress_headline_axis_tables_and_definition(desktop):
    page = _open_settled(desktop, "/imagingProgress.do")
    try:
        if page.locator("#ip-not-counted").count():
            pytest.skip("imaging progress not counted on this server")
        if page.locator("#ip-with-fossils").count() == 0:
            assert page.locator("#ip-headline").count() == 0, "a headline without the number with fossils"
            pytest.skip("imagingProgress.do without a headline on this server")
        note = page.locator("#ip-with-fossils").inner_text()
        assert re.search(r"living species; with fossils: [\d,]+ of [\d,]+", note), note
        assert "failed a check" in page.locator("#ip-red-flag-definition").inner_text()
        got = page.evaluate("""() => { const w = document.documentElement.clientWidth;
            const wide = [...document.querySelectorAll('#imaging-progress table')].filter(t => {
                const box = t.closest('.ip-scroll'); const r = (box || t).getBoundingClientRect(); return r.right > w + 1; }).map(t => t.id);
            const svg = document.getElementById('ip-trend');
            const dates = svg ? [...svg.querySelectorAll('text.ip-date')].map(t => t.textContent.trim()) : null;
            const axis = svg ? [...svg.querySelectorAll('text.ip-axis')].map(t => parseInt(t.textContent.replace(/,/g, ''), 10)) : null;
            return {wide, dates, axis, scrollX: document.documentElement.scrollWidth > w + 1}; }""")
        assert got["wide"] == [] and not got["scrollX"], f"tables wider than the page: {got['wide']}"
        if got["dates"] is not None:
            # first, middle and last day (fewer while the trend has fewer than three days)
            assert 1 <= len(got["dates"]) <= 3 and all(re.match(r"\d{4}-\d\d-\d\d$", d) for d in got["dates"]), got["dates"]
            assert got["dates"] == sorted(got["dates"]), got["dates"]
            top, bottom = max(got["axis"]), min(got["axis"])
            assert bottom % 5 == 0 or bottom < 20, f"the axis starts at {bottom}, not a round number"
            days = page.evaluate("""() => [...document.querySelectorAll('#ip-trend-table tbody tr')].map(r => parseInt(r.cells[1].textContent.replace(/,/g, ''), 10))""")
            if days:
                assert bottom <= min(days) and bottom >= min(days) * 0.95 - 1, f"axis from {bottom}, smallest day {min(days)}"
                assert top >= max(days), f"axis to {top}, largest day {max(days)}"
        assert not _unexpected(page.errors), f"uncaught JS errors: {page.errors}"
    finally:
        page.close()


# The type search (Brian Fisher, 2026-12-21; src/.../search/TypeOf.java): "Type of (protonym)" on both search forms, no
# name-status filter in a type search, and a line with Protonym, Type status and Current valid name in every row.

TYPE_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&genus=Strumigenys"
               "&genusSearchType=equals&types=on&resultRank=specimen&output=list")


def _specimen_count(page):
    """The total of a specimen list ("Showing 1-200 of 1,234 Specimens", "12 Specimens"): its last number; 0 without a list."""
    line = page.locator("#result_count")   # the count line of a search's specimen list (22 Dec 2026)
    if line.count() and line.first.get_attribute("data-total"):
        return int(line.first.get_attribute("data-total"))
    if page.locator("h2.display_count").count() == 0:
        return 0
    numbers = re.findall(r"\d[\d,]*", page.locator("h2.display_count").first.inner_text().lower().split("specimens")[0])
    return int(numbers[-1].replace(",", "")) if numbers else 0


def test_type_of_field_searches_and_is_refilled_by_edit_search(desktop):
    page = _filters_page(desktop)
    try:
        assert page.locator("label[for='af_typeof']").inner_text().strip() == "Type of (protonym)"
        hint = page.locator("#af_typeof_hint").inner_text()
        assert hint.strip() == "The name as first described, or a later combination of it, without subgenus, var. or subsp.", hint
        page.fill("#af_typeof", "Cataulacus regularis")
        page.check("#af_form input[name='output'][value='list']")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("typeOf") == ["Cataulacus regularis"], page.url
        assert "Type of Cataulacus regularis" in page.locator("#search_summary_text").inner_text()
        assert "Type of Cataulacus regularis" in page.title(), page.title()
        body = page.locator("body").inner_text()
        assert "Filed under" not in body
        rows = page.locator("div.specimen_layout")
        for i in range(min(rows.count(), 20)):
            line = rows.nth(i).locator(".sd_type_line")
            assert line.count() == 1, "a row of a type search without its type line"
            assert line.locator(".sd_protonym").inner_text().strip().startswith("Protonym: Cataulacus regularis")
            status = line.locator(".sd_type_status").inner_text().replace("Type status:", "").strip()
            assert status, "a row of a type search without a type status"
            stated = "of Cataulacus regularis" in status
            marked = "(not stated in type status)" in line.locator(".sd_protonym").inner_text()
            assert stated != marked, f"type status {status!r}: stated {stated}, marked {marked}"
            assert line.locator(".sd_current_valid").inner_text().strip().startswith("Current valid name:")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#edit_search")
        page.wait_for_selector("#af_submit")
        assert page.input_value("#af_typeof") == "Cataulacus regularis"
        assert page.locator("#af_form input.af_kept").count() == 0, "typeOf was kept as a hidden extra, not put in its field"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_type_search_ignores_the_name_status_filter(desktop):
    """The classic form sends statusSet=all (five statuses) with every search; types under other statuses were left out."""
    counts = []
    for extra in ("", "&statusSet=all", "&statusSet=valid"):
        page = _open_settled(desktop, TYPE_SEARCH + extra)
        try:
            counts.append(_specimen_count(page))
            if extra:
                assert "tatus is" not in page.locator("#search_summary_text").inner_text(), "the line names a status filter that is not applied"
            rows = page.locator("div.specimen_layout")
            if rows.count():
                line = rows.first.locator(".sd_type_line")
                assert line.count() == 1
                text = line.inner_text()
                assert "Protonym:" in text and "Type status:" in text and "Current valid name:" in text, text
                assert line.locator(".sd_type_status").inner_text().replace("Type status:", "").strip()
        finally:
            page.close()
    if counts[0] == 0:
        pytest.skip("no type specimens of Strumigenys on this server")
    assert counts[1] == counts[0] and counts[2] == counts[0], f"type specimens found: no status {counts[0]}, all {counts[1]}, valid {counts[2]}"


def test_an_ordinary_search_has_no_type_line(desktop):
    page = _open_settled(desktop, TYPE_SEARCH.replace("&types=on", ""))
    try:
        assert page.locator("div.specimen_layout").count() > 0
        assert page.locator(".sd_type_line").count() == 0
        assert "Type Status:" in page.locator("div.specimen_layout").first.inner_text()
    finally:
        page.close()


def test_classic_form_has_the_type_of_field(desktop):
    page = _open_settled(desktop, "/advSearch.do")
    try:
        assert page.locator("input#typeOf[name='typeOf']").count() == 1
        assert "The name as first described, or a later combination of it" in page.locator("#typeOf_hint").inner_text()
    finally:
        page.close()


# ---------------------------------------------------------------- second round of the review of 2026-12-21 (PR 508)

_ROUND_TWO_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"


def test_filters_page_offers_a_region_and_clears_the_form(desktop):
    """C4: "africa" in the Places box said "No place called africa": it is named as a region and offered as one.
    C11: Clear form empties every field, also what an example filled; an example shows the fields it filled."""
    page = _filters_page(desktop)
    try:
        page.fill("#af_places", "africa")
        page.click("#af_submit")
        page.wait_for_selector("#af_place_region_0")
        text = page.locator("#af_places_msg").inner_text()
        assert "africa is a region" in text and "No place called" not in text, text
        page.click("#af_place_region_0")
        assert page.locator("#af_places").input_value() == ""
        assert page.locator("#af_form input.af_kept[name='region']").input_value() == "Africa"
        page.click("#af_clear")
        assert page.locator("#af_form input.af_kept").count() == 0, "Clear form keeps a criterion"
        page.locator("#af_examples .af_example").first.click()
        page.wait_for_timeout(800)
        assert page.locator("#af_places").input_value().split() == ["Comoros", "Mayotte"]
        seen = page.evaluate("""() => { const r = document.getElementById('af_places').getBoundingClientRect();
            return r.top >= 0 && r.bottom <= window.innerHeight; }""")
        assert seen, "the field the example filled is not in view"
        page.click("#af_clear")
        assert page.locator("#af_places").input_value() == ""
        # C5: a date that cannot be and an elevation that is no number stop the search with the reason
        page.fill("#af_date", "2020-02-31")
        page.fill("#af_elev", "high")
        page.click("#af_submit")
        page.wait_for_selector("#af_date_msg:not([hidden])")
        assert "February 2020 has 29 days" in page.locator("#af_date_msg").inner_text()
        assert "number of metres" in page.locator("#af_elev_msg").inner_text()
        assert "filters.do" in page.url, page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_specimen_list_pager_has_first_and_last(desktop):
    """C10: First and Last beside Previous and Next, and the page of how many. C3: the list is headed Specimens."""
    page = _open_settled(desktop, _ROUND_TWO_SEARCH + "&country=Comoros&resultRank=specimen&output=list")
    try:
        assert page.locator("#view_heading").inner_text().strip() == "Specimens"
        pager = page.locator(".search_pager").first
        assert re.search(r"Page 1 of [\d,]+", pager.inner_text()), pager.inner_text()
        assert pager.locator("a.search_pager_first").count() == 0, "First is a link on the first page"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            pager.locator("a.search_pager_last").click()
        pager = page.locator(".search_pager").first
        text = pager.inner_text()
        m = re.search(r"Page ([\d,]+) of ([\d,]+)", text)
        assert m and m.group(1) == m.group(2), text
        assert pager.locator("a.search_pager_next").count() == 0 and pager.locator("a.search_pager_first").count() == 1
    finally:
        page.close()


def test_map_comparison_back_link_leads_to_the_taxon(desktop):
    """Staging 2026-12-22 (visitor): on "Map Comparison for Genus Mystrium" the link "Back to Genus Mystrium" could
    not be clicked, the page's data box lay over it. The click is a real one (no force): it fails when covered."""
    page = _open_settled(desktop, "/mapComparison.do?subfamily=amblyoponinae&genus=mystrium&rank=genus")
    try:
        link = page.locator("#map_comparison_back")
        assert "Back to Genus Mystrium" in " ".join(link.inner_text().split())
        box = link.bounding_box()
        top = page.evaluate("p => { var e = document.elementFromPoint(p[0], p[1]); return e ? (e.id || e.tagName) : ''; }",
                            [box["x"] + box["width"] / 2, box["y"] + box["height"] / 2])
        assert top == "map_comparison_back", "the link is covered by " + top
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            link.click(timeout=10000)
        assert "description.do" in page.url and "genus=mystrium" in page.url.lower(), page.url
        assert "Mystrium" in page.title(), page.title()
    finally:
        page.close()


def test_old_name_specimens_tab_leads_on(desktop):
    """Staging 2026-12-22 (visitor): the Specimens tab of a name no longer in use ("Ochetellus itoi abbotti", a
    synonym of Ochetellus glaber) said only "No Specimens". It links to the specimens of the current name and to the
    type search of this name."""
    page = _open_settled(desktop, "/browse.do?subfamily=dolichoderinae&genus=ochetellus&species=itoi&subspecies=abbotti&rank=subspecies")
    try:
        current = page.locator("#current_name_specimens")
        assert current.count() == 1, "no link to the current name under No Specimens"
        assert current.inner_text().strip() == "Specimens are filed under the current name: Ochetellus glaber"
        types = page.locator("#old_name_types")
        assert types.inner_text().strip() == "Type specimens of Ochetellus itoi abbotti"
        q = parse_qs(urlsplit(types.get_attribute("href")).query)
        assert q.get("typeOf") == ["Ochetellus itoi abbotti"] and q.get("output") == ["list"], types.get_attribute("href")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            types.click()
        assert "Type of Ochetellus itoi abbotti" in page.locator("#search_summary_text").inner_text()
        page.go_back(wait_until="domcontentloaded")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.locator("#current_name_specimens").click()
        assert "browse.do" in page.url and "glaber" in page.url.lower(), page.url
        assert "Ochetellus glaber" in page.title(), page.title()
    finally:
        page.close()


def test_views_of_ticked_species_lead_back_to_the_whole_search(desktop):
    """C13: after ticking species and opening the map, every view says it shows the ticked names only and links
    back to the species list of the whole search."""
    page = _open_settled(desktop, _ROUND_TWO_SEARCH + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&resultRank=species&output=list")
    try:
        assert page.locator("#view_heading").inner_text().strip() == "Species list"
        all_rows = page.locator('#taxon_table input[name="chosen"]').count()
        assert all_rows >= 3, all_rows
        assert page.locator("#ticked_note").count() == 0
        for i in range(2):
            page.locator('#taxon_table input[name="chosen"]').nth(i).check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_map")
        assert "ticked=1" in page.url, page.url
        assert page.locator("#ticked_note").inner_text().startswith("Only the 2 ticked names: ")
        assert page.locator("#current_view").count() == 0, "the map of a search has a Current View bar"   # C20
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_species")
        assert page.locator('#taxon_table input[name="chosen"]').count() == 2
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#back_to_all")
        assert page.locator('#taxon_table input[name="chosen"]').count() == all_rows
        assert page.locator("#ticked_note").count() == 0 and "ticked" not in page.url, page.url
        # Staging 2026-12-21 (verifier): the link back writes the same search with its parameters in another order,
        # and the ticks, stored under the page's address, were gone on the first return
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 2, "the ticks were lost on the way back"
        # Staging 2026-12-22 (visitor): coming back from Compare images after "This search only" the address carries
        # imagesFrom=search (the tool bar keeps it between the views); the ticks are those of the same search
        page.goto(page.url + "&imagesFrom=search", wait_until="domcontentloaded")
        assert page.locator('#taxon_table input[name="chosen"]').count() == all_rows
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 2, "the ticks were lost with imagesFrom=search"
    finally:
        page.close()


def test_header_box_offers_close_names_for_a_misspelt_one(desktop):
    """B3: "Madagscar" and Enter said only that nothing matches; the page offers Madagascar."""
    page = _open_settled(desktop, "/description.do?taxonName=Madagscar")
    try:
        link = page.locator("#did_you_mean_1")
        assert link.count() == 1, "no Did you mean on the not-found page"
        assert link.inner_text().strip() == "Madagascar"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            link.click()
        assert page.title() != "Not found - AntWeb" and "Madagascar" in page.title(), page.title()
    finally:
        page.close()


def test_unknown_taxon_and_unknown_output_are_answered_with_a_page(desktop):
    """C17: a taxon that does not exist gets the not-found page with its links. C18: an output the search does not
    know is answered with the list, not a blank page."""
    page = _open_settled(desktop, "/description.do?genus=zzqxnonsense&rank=genus")
    try:
        assert page.title() == "Not found - AntWeb", page.title()
        body = page.locator("body").inner_text()
        assert "AntWeb has no taxon named Zzqxnonsense." in body and "Taxon not found" not in body and "family:null" not in body, body[:300]
        assert page.locator('a[href*="filters.do"]').count() >= 1
        _goto(page, _ROUND_TWO_SEARCH + "&country=Comoros&output=speciesList")
        assert page.locator("#results_tool_bar").count() == 1 and page.locator("#view_heading").count() == 1
    finally:
        page.close()


# One top part for the seven result views of a search (Brian Fisher, 22 Dec 2026) ---------------------------------
# Specimens, Species list, View images, Map, Compare images and Field guide (and what Download gives) share rows 1
# to 4 (search/resultTop.jsp): heading, Searched line with Feedback at its right end, the notice of ticked names,
# the tools; then one count line, one row of controls, and the help closed behind "Tips". Unit: tests/unit/
# test_result_top.py, ResultCountsTest.

TOP_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
              "&genus=Mystrium&genusSearchType=equals&country=Madagascar")
# view name, its button, its count line, its first result
TOP_VIEWS = [
    ("Specimens", "#tb_list", "#result_count", "div.specimen_layout"),
    ("Species list", "#tb_species", "#result_count", "#taxon_table tbody tr"),
    ("View images", "#tb_view_images", "#result_count", "#compare_images .ci_srow:not(.ci_shead)"),
    ("Map", "#tb_map", "#map_summary", "#map .leaflet-container"),
    ("Compare images", "#tb_compare_images", "#result_count", "#compare_images .ci_column"),
    ("Field guide", "#tb_field_guide", "#fg_counts", "h3:has-text('Species:')"),
]
TOP_FIRST_RESULT_MAX = 340   # px from the top of the page at 1280x900 (it was 303 to 532)


def _top_y(page, selector):
    box = page.locator(selector).first.bounding_box()
    assert box, selector + " is not shown"
    return box["y"] + page.evaluate("window.scrollY")


def _tick_three_mystrium(page):
    """Tick the first three rows of the species list that have imaged specimens in the search (the Imaged column:
    the first rows of Mystrium in Madagascar have none, so View images and Compare images of them were empty on
    staging, 22 Dec 2026); their names as the table writes them."""
    imaged = page.evaluate("""() => [...document.querySelectorAll('#taxon_table tbody tr.tt_row')].map((tr, i) =>
        [i, parseInt((tr.querySelectorAll('td.tt_n')[1] || {textContent: '0'}).textContent.replace(/[^0-9]/g, '') || '0', 10)])
        .filter(r => r[1] > 0).map(r => r[0]).slice(0, 3)""")
    assert len(imaged) == 3, f"fewer than three species of the search have imaged specimens: rows {imaged}"
    names = []
    for i in imaged:
        row = page.locator("#taxon_table tbody tr.tt_row").nth(i)
        row.locator('input[name="chosen"]').check()
        names.append(re.sub(r"\s+", " ", row.locator("td.tt_name").inner_text()).strip())
    return names


def test_every_result_view_has_the_same_top_part(desktop):
    """Mystrium in Madagascar, three names ticked: on each of the six views the rows stand in one order (heading,
    Searched line with Feedback, notice, tools, count line), the Searched line is the same and does not hold the
    ticked names, the notice lists the three names once, Download gives the specimen records, and the first result
    starts within 340 px of the top of the page."""
    page = _open_settled(desktop, TOP_SEARCH + "&resultRank=species&output=list")
    try:
        searched = page.locator("#search_summary_text").inner_text().strip()
        assert searched == "Genus is Mystrium · Country is Madagascar", searched
        names = _tick_three_mystrium(page)
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_view_images")
        wrong = []
        tops = []
        for heading, button, count_line, first_result in TOP_VIEWS:
            if page.locator("#view_heading").inner_text().strip() != heading:
                with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
                    page.click(button)
            assert "ticked=1" in page.url, f"{heading}: {page.url}"
            page.wait_for_selector(first_result, timeout=60000)
            page.wait_for_selector(count_line)
            page.evaluate("window.scrollTo(0, 0)")
            assert page.locator("h1").count() == 1, f"{heading}: {page.locator('h1').count()} headings"
            assert page.locator("#view_heading").inner_text().strip() == heading
            # Cite this page at the right end of the heading's line, not over it (1 Jan 2027: a row of 17 px)
            head, cite = page.locator("#view_heading").bounding_box(), page.locator("#cite").bounding_box()
            assert head["y"] <= cite["y"] and cite["y"] + cite["height"] <= head["y"] + head["height"] + 1, \
                f"{heading}: Cite this page has a row of its own: {cite}, heading {head}"
            # rows 1 to 5, top to bottom
            rows = ["#view_heading", "#search_summary", "#ticked_note", "#results_tool_bar", count_line]
            ys = [_top_y(page, r) for r in rows]
            assert ys == sorted(ys) and len(set(ys)) == len(ys), f"{heading}: the rows are not in order: {list(zip(rows, ys))}"
            # the Searched line: the search as typed, the same on every view, without the ticked names
            line = page.locator("#search_summary_text").inner_text().strip()
            assert line == searched, f"{heading}: the Searched line reads {line!r}"
            assert not any(n in line for n in names) and "ticked" not in line, f"{heading}: {line}"
            # Feedback at the right end of the same line
            summary, feedback = page.locator("#search_summary").bounding_box(), page.locator("#fb_open").bounding_box()
            edit = page.locator("#edit_search").bounding_box()
            assert summary["y"] <= feedback["y"] and feedback["y"] + feedback["height"] <= summary["y"] + summary["height"] + 1, \
                f"{heading}: Feedback has a line of its own"
            assert feedback["x"] > edit["x"] + edit["width"] and feedback["x"] + feedback["width"] >= summary["x"] + summary["width"] - 2, \
                f"{heading}: Feedback is not at the right end of the Searched line"
            # the notice: the three names, once each, and the way back
            note = re.sub(r"\s+", " ", page.locator("#ticked_note").inner_text()).strip()
            assert note.startswith("Only the 3 ticked names: " + ", ".join(names) + "."), f"{heading}: {note}"
            assert all(note.count(n) == 1 for n in names), f"{heading}: {note}"
            assert page.locator("#back_to_all").inner_text().strip() == "Show all taxa of the search"
            assert page.locator("#ticked_note i").count() >= 3, f"{heading}: the names are not in italics"
            assert page.locator("text=Showing only the").count() == 0
            # the tools: the same seven, this view marked, Download the specimen records
            assert page.locator("#results_tool_bar a.tb_button:visible").count() == 7
            assert page.locator(button).get_attribute("aria-current") == "page", f"{heading}: its button is not marked"
            download = page.locator("#tb_download").get_attribute("href") or ""
            assert "resultRank=specimen" in download and "output=download" in download, f"{heading}: {download}"
            # a visitor: the file needs a login, and the button says so (23 Dec 2026)
            assert (page.locator("#tb_download").get_attribute("title") or "") == "The specimen records of this search as a tab-delimited file. You need to log in first; it is free."
            # one count line, in one size, with something to say
            text = page.locator(count_line).inner_text().strip()
            assert re.search(r"\d", text) and not text.endswith("·"), f"{heading}: count line {text!r}"
            size = page.locator(count_line).evaluate("e => getComputedStyle(e).fontSize + ' ' + getComputedStyle(e).fontWeight")
            if size != "15px 700":
                wrong.append(f"{heading}: the count line is {size}")
            # the first result
            top = _top_y(page, first_result)
            # View images has one row more than the others above its first result (the column heads Specimen, Head,
            # Profile, Dorsal with the Label / Map switch): measured 371 px with the ticked-names bar on staging,
            # 22 Dec 2026. The limit for the other views was a guess they all met; this one is the measurement plus 9.
            # Compare images: its controls (Show, View, Caste, From, Zoom, Image size) take three rows in the page's
            # column, then Tips: measured 394 px with the ticked-names bar, same day. Limit: the measurement plus 16.
            # Bringing these two down (Tips on the controls row, controls on two rows) is a design task, not this test's.
            # (Run of #514, 23 Dec 2026: Zoom all to one part, new on View images, pushed "Sorted by name" to a row of
            # its own: 394 px. The controls of View images stand closer and stay one row; the limit stays.)
            # Species list (23 Dec 2026, Brian Fisher: its count line has a second line, "3 species with images · 50
            # specimens identified only to genus (4 imaged): show them"): measured 352 px on the local test site with
            # that line, 332 without it. Limit: the measurement plus 8.
            # View images (25 Dec 2026): a second row of controls for the castes: measured 402 px. Limit: plus 8.
            # Species list (D-770, Brian Fisher, 1 Jan 2027: the header "Type specimen records" on two lines): its
            # header row is higher. Staging measured 385 px when Cite this page still had a row of its own over the
            # views (17 px, run 53247793647); beside the heading it takes none: 368 px by that sum. Limit: plus 8.
            limit = {"View images": 410, "Compare images": 410, "Species list": 376}.get(heading, TOP_FIRST_RESULT_MAX)
            if heading == "View images":
                if not page.locator("#ci_zoom").is_visible():
                    wrong.append("View images of three species: no Zoom all to one part")
                shown = page.locator("#ci_controls > *:visible")
                mids = [round(b["y"] + b["height"] / 2) for b in (shown.nth(i).bounding_box() for i in range(shown.count()))]
                # one row; two where it has From and Caste (25 Dec 2026, D-699): the castes stand on the second one
                two = page.locator("#ci_castes").is_visible() and page.locator("#ci_from").is_visible()
                upper = [m for m in mids if m - min(mids) <= 12] if mids else []
                if not mids or max(mids) - min(mids) > (45 if two else 12) or len(upper) < (4 if two else len(mids)):
                    wrong.append(f"View images: the controls take too many rows (middles at {mids} px)")
            tops.append(f"{heading} {top:.0f}")
            if top > limit:
                wrong.append(f"{heading}: the first result starts at {top:.0f} px (limit {limit})")
            assert _unexpected(page.errors) == [], f"{heading}: {page.errors}"
        assert not wrong, "\n".join(wrong) + "\nfirst results at: " + ", ".join(tops)
    finally:
        page.close()


def test_count_lines_of_the_result_views(desktop):
    """Each view's count line in its form: parts joined by " · ", lower case nouns, thousands separators; the species
    list of ticked names leaves the species out and offers its table; Compare images' line follows the Caste."""
    page = _open_settled(desktop, TOP_SEARCH + "&resultRank=species&output=list")
    try:
        line = page.locator("#result_count").inner_text().strip()
        # two lines since 23 Dec 2026 (the general rule of taxonomic counts): "4 species (2 named, 2 morphospecies) ·
        # 220 specimens · 14 imaged specimens", and under it what has images and types and what is not a species:
        # "3 species with images · 50 specimens identified only to genus (4 imaged): show them"
        assert re.fullmatch(r"[\d,]+ tax(?:a|on)( \([^)]+\))? · [\d,]+ specimens?( · [\d,]+ imaged specimens?)?", line), line
        assert "not identified" not in line, "\"(indet)\" is counted among the species again: " + line
        if page.locator("#result_count_more").count():
            more = re.sub(r"\s+", " ", page.locator("#result_count_more").inner_text()).strip()
            assert re.fullmatch(r"([\d,]+ tax(?:a|on) with images)?( · )?([\d,]+ (tax(?:a|on) )?with type specimens)?( · )?"
                                r"([\d,]+ specimens? identified (only to (genus|subfamily|family)|to genus or higher)( \([\d,]+ imaged\))?: (show (them|it)|listed below))?"
                                r"( · )?([\d,]+ (unidentifiable or unrecognized|unidentifiable|unrecognized) names? \([^)]+\): listed below)?", more), more
        assert page.locator("#tb_download_table").inner_text().strip() == "Download this table"
        assert "resultRank=species" in page.locator("#tb_download_table").get_attribute("href")
        assert page.locator("#tt_summary").count() == 0 and page.locator("h2.display_count").count() == 0
        hint = page.locator("#tt_select").inner_text()
        assert "Select all" in hint and "Tick taxa, then use the buttons above to see only those." in hint
        _tick_three_mystrium(page)
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_compare_images")
        page.wait_for_selector("#compare_images .ci_column")
        # Compare images: "463 specimens · 21 workers with images, from all of AntWeb" (the search has a place, so
        # the images come from all of AntWeb and the line says so); All: "... · 40 specimens with images, from ..."
        line = page.locator("#result_count").inner_text().strip()
        assert re.fullmatch(r"[\d,]+ specimens in this search · ([\d,]+ [a-z /]+ with a head image, from all of AntWeb|no [a-z /]+ with a head image)", line), line
        assert page.locator("#compare_images_page").inner_text().count("3 species:") == 0, 'the line "3 species: A, B, C" is back'
        page.click("#ci_castes button[data-caste='all']")
        line = page.locator("#result_count").inner_text().strip()
        assert re.fullmatch(r"[\d,]+ specimens in this search · [\d,]+ specimens? with a head image, from all of AntWeb", line), line
        # the Show switch, with View images' words; all specimens is the default here
        assert page.locator("#ci_one").count() == 0
        assert page.locator("#ci_show button").all_inner_texts() == ["One per taxon", "All specimens"]
        assert page.locator("#ci_show button[aria-pressed='true']").inner_text() == "All specimens"
        tiles = page.locator("#compare_images .ci_tile").count()
        page.click("#ci_show_one")
        assert page.locator("#ci_show button[aria-pressed='true']").inner_text() == "One per taxon"
        assert "one=1" in page.evaluate("location.hash")
        assert page.locator("#compare_images .ci_tile").count() <= tiles
        # the controls in their order as read: row by row, left to right (the column is too narrow for one row;
        # staging run of 22 Dec 2026: Show, View / Caste, From, Zoom / Image size)
        order = page.evaluate("""() => ['ci_show', 'ci_views', 'ci_castes', 'ci_zoom', 'ci_size'].map(id => {
            const e = document.getElementById(id), r = (e.closest('.ci_group') || e).getBoundingClientRect(); return [Math.round(r.top), Math.round(r.left)]; })""")
        assert order == sorted(order) and len(set(map(tuple, order))) == len(order), f"the controls are out of order (top, left): {order}"
        # Tips: closed, opened from the keyboard, the help unchanged inside
        tips = page.locator("#ci_tips")
        assert tips.evaluate("e => e.open") is False and not page.locator("#ci_tips .ci_help").first.is_visible()
        assert page.locator("#ci_tips > summary").inner_text().strip() == "Tips"
        page.locator("#ci_tips > summary").focus()
        page.keyboard.press("Enter")
        assert tips.evaluate("e => e.open") is True
        assert page.locator("#ci_tips .ci_help").first.inner_text().startswith("Click an image to enlarge it")
        # the specimen list and the map of the same three names
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_list")
        line = page.locator("#result_count").inner_text().strip()
        assert re.fullmatch(r"[\d,]+ specimens?( · [\d,]+ with images)?( · [\d,]+–[\d,]+ shown( · [\d,]+ of the [\d,]+ shown with images)?)?", line), line
        if "shown" in line:
            assert page.locator("#search_count_row .search_pager").count() == 1, "the pager is not at the right end of the count line"
            row, pager = page.locator("#result_count").bounding_box(), page.locator("#search_count_row .search_pager").bounding_box()
            assert abs(row["y"] - pager["y"]) < 20 and pager["x"] > row["x"], "the pager is not on the count line"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_map")
        line = page.locator("#map_summary").inner_text().strip()
        assert re.match(r"3 taxa · [\d,]+ specimens \u00b7 [\d,]+ unique map points?", line), line
        assert page.locator("#map_note").count() == 0, "a yellow bar repeats the map's count line"
        assert page.locator("h3#map_summary").count() == 0, "the map's line stands a second time over the map"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_view_images_help_is_behind_tips(desktop):
    page = _open_settled(desktop, TOP_SEARCH + "&output=viewImages")
    try:
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        assert page.locator("#view_heading").inner_text().strip() == "View images"
        assert page.locator("#ci_tips").evaluate("e => e.open") is False
        help_text = page.locator("#ci_tips .ci_help").first.text_content()
        assert "Click an image to enlarge it" in help_text and "Checking an upload? Show only rows with something missing" in help_text
        assert not page.locator("#ci_only_missing").is_visible()
        page.click("#ci_tips > summary")
        assert page.locator("#ci_only_missing").is_visible()
        # the controls row follows the count line, Tips the controls, the rows Tips
        ys = [_top_y(page, s) for s in ("#result_count", "#ci_controls", "#ci_tips", "#compare_images")]
        assert ys == sorted(ys), ys
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_a_search_without_results_has_a_count_line_and_nothing_below(desktop):
    page = _open_settled(desktop, TOP_SEARCH + "&collectedBy=Z.Q.Nobodyatall&collectedBySearchType=equals&resultRank=specimen&output=list")
    try:
        assert page.locator("#view_heading").inner_text().strip() == "Specimens"
        assert page.locator("#search_summary_text").count() == 1 and page.locator("#fb_open").is_visible()
        line = re.sub(r"\s+", " ", page.locator("#search_nothing").inner_text()).strip()
        assert line == "No specimens match this search.", line
        assert page.locator("a", has_text="Edit search").count() == 1, "Edit search stands once, in the Searched line (D-708)"
        assert page.locator("#results_tool_bar").count() == 0 and page.locator("div.specimen_layout").count() == 0
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_result_tools_take_two_rows_on_a_phone(browser):
    """At 400 px the seven tools flow as one run on two rows (the divider forces no break after Map) with short
    labels; the full label stays for a screen reader; the page does not scroll sideways."""
    ctx = _context(browser, viewport={"width": 400, "height": 800})
    page = _open_settled(ctx, TOP_SEARCH + "&resultRank=species&output=list")
    try:
        buttons = page.locator("#results_tool_bar a.tb_button")
        assert buttons.count() == 7
        assert [re.sub(r"\s+", " ", t).strip() for t in buttons.all_inner_texts()] == ["Specimens", "Species", "Images", "Map", "Compare", "Guide", "Download"]
        assert [buttons.nth(i).get_attribute("aria-label") for i in range(7)] == \
            ["Specimens", "Species list", "View images", "Map", "Compare images", "Field guide", "Download"]
        tops = sorted({round(buttons.nth(i).bounding_box()["y"]) for i in range(7)})
        assert len(tops) == 2, f"the tools take {len(tops)} rows at 400 px: {tops}"
        first_row = [i for i in range(7) if round(buttons.nth(i).bounding_box()["y"]) == tops[0]]
        assert first_row[:4] == [0, 1, 2, 3], f"Specimens, Species, Images and Map are not on the first row: {first_row}"
        _assert_fits(page, TOP_SEARCH, "at 400 px")
        # a tick changes no button and moves no row (the ticks are said in the controls row)
        table = page.locator("#taxon_table").bounding_box()["y"]
        page.locator('#taxon_table input[name="chosen"]').first.check()
        assert re.sub(r"\s+", " ", page.locator("#tb_map").inner_text()).strip() == "Map"
        assert page.locator("#tb_view_images").get_attribute("aria-label") == "View images"
        assert page.locator("#tt_hint").inner_text().strip() == "1 ticked: the buttons above now show only these."
        assert abs(page.locator("#taxon_table").bounding_box()["y"] - table) < 1, "the table moved with the first tick at 400 px"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()
        ctx.close()


def test_edit_search_does_not_carry_how_a_view_shows_things(desktop):
    """A visitor, 22 Dec 2026: after switching Show on View images, Edit search opened the form with "This search also
    has: one = 1" and the next search was forced to one per species."""
    page = _open_settled(desktop, TOP_SEARCH + "&output=viewImages&one=1&imagesFrom=search")
    try:
        page.wait_for_selector("#edit_search")
        href = page.locator("#edit_search").get_attribute("href") or ""
        assert "one=" not in href and "imagesFrom=" not in href, href
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#edit_search")
        page.wait_for_selector("#af_submit")
        assert "one =" not in page.locator("body").inner_text() and "imagesFrom" not in page.locator("body").inner_text()
        assert page.locator("#af_form input.af_kept").count() == 0, "a choice of a view is kept as part of the next search"
        # an old link that still carries them
        _goto(page, "/filters.do?" + TOP_SEARCH.split("?", 1)[1] + "&one=1&imagesFrom=search&fgNames=all")
        page.wait_for_selector("#af_submit")
        page.wait_for_timeout(500)
        assert page.locator("#af_form input.af_kept").count() == 0 and not page.locator("#af_kept_note").is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_edit_search_keeps_only_specimens_without_coordinates(desktop):
    """Review of #553, 28 Dec 2026: the link "17 specimens without coordinates" of a map (D-719), then Edit search: the
    form dropped the criterion without a word and the next search showed every specimen."""
    page = _open_settled(desktop, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                         "&genus=Eburopone&genusSearchType=equals&coordinates=none&output=list")
    try:
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#edit_search")
        page.wait_for_selector("#af_kept_note", state="visible")
        note = page.locator("#af_kept_note").inner_text()
        assert "only specimens without coordinates" in note, note
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_submit")
        assert "coordinates=none" in page.url, page.url
        assert "Only specimens without coordinates" in page.locator("body").inner_text(), page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_ticking_a_species_does_not_move_the_rows(browser):
    """A visitor, 22 Dec 2026: the first tick changed the tool buttons to "View images (1 ticked)"; at a content width
    of about 750 px the tool bar wrapped, the table dropped 33 px and the next click ticked a neighbour. The buttons
    keep their labels; the controls row says "1 ticked: ..." and offers Clear ticks."""
    ctx = _context(browser, viewport={"width": 800, "height": 900})
    page = _open_settled(ctx, TOP_SEARCH + "&resultRank=species&output=list")
    try:
        labels = page.locator("#results_tool_bar a.tb_button").all_inner_texts()
        bar = page.locator("#results_tool_bar").bounding_box()["height"]
        table = page.locator("#taxon_table").bounding_box()["y"]
        assert page.locator("#tt_hint").inner_text().strip() == "Tick taxa, then use the buttons above to see only those."
        assert not page.locator("#tt_clear").is_visible()
        boxes = page.locator('#taxon_table input[name="chosen"]')
        for n in (1, 2, 3):
            boxes.nth(n - 1).check()
            assert page.locator("#tt_hint").inner_text().strip() == f"{n} ticked: the buttons above now show only these."
            assert page.locator("#results_tool_bar a.tb_button").all_inner_texts() == labels, "a tick changed a button"
            assert abs(page.locator("#results_tool_bar").bounding_box()["height"] - bar) < 1, "the tool bar changed its height"
            assert abs(page.locator("#taxon_table").bounding_box()["y"] - table) < 1, f"the table moved with tick {n}"
        assert [boxes.nth(i).is_checked() for i in range(3)] == [True, True, True], "a click landed on another row"
        page.click("#tt_clear")
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 0
        assert page.locator("#tt_hint").inner_text().strip() == "Tick taxa, then use the buttons above to see only those."
        assert abs(page.locator("#taxon_table").bounding_box()["y"] - table) < 1
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()
        ctx.close()


# The Feedback pill on taxon and specimen pages (Brian Fisher said yes, 23 Dec 2026): the pill of the result views,
# once, at the right end of the heading row (web/common/pageFeedback.jsp). It opens the same dialog; Cancel closes
# it. The title and the tabs stay where they were, and at phone width the pill wraps without a sideways scroll.
PILL_PAGES = {
    "species": ("/description.do?genus=mystrium&species=rogeri&rank=species", "#taxon_tabs", {"rank": "species", "taxon": "Mystrium rogeri", "code": ""}),
    "species images": ("/images.do?genus=mystrium&species=rogeri&rank=species", "#taxon_tabs", {"rank": "species", "taxon": "Mystrium rogeri", "code": ""}),
    "specimen": ("/specimen.do?name=casent0103190", "#specimen_tabs", {"rank": "", "taxon": "", "code": "casent0103190"}),
}


@pytest.mark.parametrize("name", list(PILL_PAGES))
def test_feedback_pill_on_taxon_and_specimen_pages(desktop, name):
    path, tabs, sent = PILL_PAGES[name]
    page = _open_settled(desktop, path)
    try:
        assert page.locator("#fb_open").count() == 1, f"{path}: {page.locator('#fb_open').count()} Feedback pills"
        assert page.locator("#fb_dialog").count() == 1 and page.locator("#page_feedback").count() == 1
        pill = page.locator("#fb_open")
        assert pill.is_visible() and pill.inner_text().strip() == "Feedback"
        # the heading row: right of the title and the tabs, on their row, at the right end of the page column
        h1 = page.locator("#page_contents h1").first.bounding_box()
        tab_box, box = page.locator(tabs).bounding_box(), pill.bounding_box()
        column = page.locator("#page_contents").bounding_box()
        assert abs(h1["x"] - column["x"]) < 3, f"{path}: the title moved from the left edge"
        assert tab_box["x"] >= h1["x"] + h1["width"] - 1 and abs(tab_box["y"] - h1["y"]) < h1["height"], f"{path}: the tabs left the title's row"
        # On the heading row, right of the tabs, when the title, the tabs and the pill fit the column. A specimen's
        # title is long ("Specimen: CASENT0103190 Polyrhachis amana" was 782 of 976 px on staging, 23 Dec 2026, the
        # tabs 178): the pill (a right float with its margins) has no room beside the tabs and drops just under
        # them, at the column's right end. That is still beside a title that is taller than the tabs, so "under"
        # is measured from the tabs and the title, not from the title alone (the full run of 23 Dec 2026 failed on
        # a pill at y 148, right under the tabs, because it was not under the bottom of the title).
        # The room the pill needs and leaves is read from the page: the box of #page_feedback and its margins, and
        # the margin under the tabs.
        holder = page.locator("#page_feedback").bounding_box()
        gaps = page.evaluate("""t => { const px = (e, p) => parseFloat(getComputedStyle(e)[p]) || 0;
            const f = document.getElementById('page_feedback'), tabs = document.querySelector(t);
            return { left: px(f, 'marginLeft'), top: px(f, 'marginTop'), tabs: px(tabs, 'marginBottom') }; }""", tabs)
        measured = f"title {h1}, tabs {tab_box}, pill {box}, its box {holder}, column {column}, margins {gaps}"
        fits = h1["width"] + tab_box["width"] + gaps["left"] + holder["width"] <= column["width"]
        h1_bottom, tabs_bottom = h1["y"] + h1["height"], tab_box["y"] + tab_box["height"]
        if fits:
            assert box["x"] >= tab_box["x"] + tab_box["width"], f"{path}: the pill is not right of the tabs: {measured}"
            assert box["y"] < h1_bottom and box["y"] + box["height"] > h1["y"], \
                f"{path}: the pill is not on the heading row though there is room: {measured}"
        else:
            # under the tabs (never over them), and no lower than the bottom of the heading row (the lower of the
            # title and the tabs) plus the margins between them
            assert box["y"] >= tabs_bottom - 1, f"{path}: the pill has no room on the heading row but is not under the tabs: {measured}"
            lowest = max(h1_bottom, tabs_bottom + gaps["tabs"]) + gaps["top"] + (box["y"] - holder["y"])
            assert box["y"] <= lowest + 2, f"{path}: the pill is not just under the heading row (at most y {lowest}): {measured}"
            assert abs(box["x"] + box["width"] - (column["x"] + column["width"])) < 3, f"{path}: the wrapped pill is not at the right end: {measured}"
        assert box["x"] + box["width"] <= column["x"] + column["width"] + 1
        assert box["height"] <= 32, f"{path}: the pill is {box['height']} px high"
        # it opens the dialog, with what the page showed (never the query), and Cancel closes it
        assert not page.locator("#fb_dialog").is_visible()
        pill.click()
        assert page.locator("#fb_dialog").is_visible()
        assert page.locator("#fb_title").inner_text().strip() == "Was this page useful?"
        assert page.locator("#fb_page").input_value() == path.split("?")[0]
        assert page.locator("#fb_pageRank").input_value() == sent["rank"]
        assert page.locator("#fb_pageTaxon").input_value() == sent["taxon"]
        assert page.locator("#fb_pageCode").input_value() == sent["code"]
        page.locator("#fb_cancel").click()
        assert not page.locator("#fb_dialog").is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


@pytest.mark.parametrize("name", list(PILL_PAGES))
def test_feedback_pill_fits_a_phone(phone, name):
    path = PILL_PAGES[name][0]
    page = _open_settled(phone, path)
    try:
        assert page.locator("#fb_open").count() == 1
        pill = page.locator("#fb_open")
        assert pill.is_visible()
        box = pill.bounding_box()
        assert box["x"] >= 0 and box["x"] + box["width"] <= 390 + 1, f"{path}: the pill is off the screen at 390 px: {box}"
        h1 = page.locator("#page_contents h1").first.bounding_box()
        assert box["y"] >= h1["y"] - 1, f"{path}: the pill is above the title"
        _assert_fits(page, path, "at 390 px")
        pill.click()
        assert page.locator("#fb_dialog").is_visible()
        dlg = page.locator("#fb_dialog").bounding_box()
        assert dlg["x"] >= 0 and dlg["x"] + dlg["width"] <= 390 + 1, f"{path}: the dialog is wider than the screen: {dlg}"
        page.locator("#fb_cancel").click()
        assert not page.locator("#fb_dialog").is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# --- Faults found by a tester on the live site and a visitor on staging, 22 Dec 2026 -----------------------------------

_SEARCH_22 = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
_CODES_22 = ["CASENT%07d" % n for n in range(172015, 172029)]   # 14 specimens of 8 species


def _tick_two_species_and_open(page, button):
    """On a Species list: tick the first two rows, press a tool; returns the two names."""
    page.wait_for_selector("#taxon_table tr.tt_row")
    names = []
    for i in range(2):
        row = page.locator("#taxon_table tr.tt_row").nth(i)
        row.locator("input[name='chosen']").check()
        names.append(re.sub(r"\s+", " ", row.locator("td.tt_name").inner_text()).strip())
    with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
        page.click(button)
    return names


def test_code_list_narrowed_by_ticks_reports_no_code_as_missing(desktop):
    """Fault 1: 14 pasted codes of 8 species, 2 species ticked, Compare images: the codes of the species not ticked
    were listed as "found no specimens in this search" and shown as "No match in this search"."""
    page = _open_settled(desktop, _SEARCH_22 + "&specimenCode=" + "%0D%0A".join(_CODES_22) + "&resultRank=species&output=list")
    try:
        if page.locator("#taxon_table tr.tt_row").count() < 3:
            pytest.skip("the 14 codes are of fewer than 3 species on this server")
        names = _tick_two_species_and_open(page, "#tb_compare_images")
        assert "ticked=1" in page.url, page.url
        page.wait_for_selector("#compare_images .ci_srow")
        assert page.locator(".search_list_not_found:visible").count() == 0, page.locator(".search_list_not_found").first.inner_text()
        body = page.inner_text("#compare_images")
        assert "No match in this search" not in body
        data = json.loads(page.locator("#compare_images_data").text_content())
        assert {r["name"] for r in data["rows"]} <= set(names), ({r["name"] for r in data["rows"]}, names)
        shown = [e["code"].upper() for e in data["entries"]]
        assert shown and shown == [c for c in _CODES_22 if c in shown], "the rows are not in the order of the pasted list: %s" % shown
        assert len(shown) < len(_CODES_22)
        assert page.locator("#ticked_note").inner_text().startswith("Only the 2 ticked names: ")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_code_list_narrowed_by_ticks_still_reports_a_made_up_code(desktop):
    """Fault 1: a code that matches nothing in the whole search is reported as before, also on a ticked view."""
    codes = _CODES_22 + ["CASENT9999999X"]
    page = _open_settled(desktop, _SEARCH_22 + "&specimenCode=" + "%0D%0A".join(codes) + "&resultRank=species&output=list")
    try:
        if page.locator("#taxon_table tr.tt_row").count() < 3:
            pytest.skip("the 14 codes are of fewer than 3 species on this server")
        _tick_two_species_and_open(page, "#tb_compare_images")
        page.wait_for_selector("#compare_images .ci_srow")
        note = page.locator(".search_list_not_found:visible").first.inner_text()
        assert re.search(r"^1 of 15 specimen codes found no specimens in this search: CASENT9999999X$", note.strip()), note
        data = json.loads(page.locator("#compare_images_data").text_content())
        assert [e["code"].upper() for e in data["entries"] if e["status"] == "noMatch"] == ["CASENT9999999X"]
    finally:
        page.close()


def test_view_images_of_a_ticked_species_without_images_here_shows_antweb_s(desktop):
    """Fault 3: Mystrium in Mayotte, Mystrium voeltzkowi_complex ticked (no image among Mayotte's specimens): View
    images said "0 specimens with images" without a From switch; Compare images showed its images from all of AntWeb."""
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&country=Mayotte&resultRank=species&output=list")
    try:
        row = page.locator("#taxon_table tr.tt_row", has_text="voeltzkowi_complex")
        if row.count() == 0:
            pytest.skip("no Mystrium voeltzkowi_complex in Mayotte on this server")
        row.first.locator("input[name='chosen']").check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_view_images")
        assert "Sorry, nothing matches" not in page.inner_text("body")
        page.wait_for_selector("#compare_images .ci_srow", timeout=30000)
        assert page.locator("#compare_images .ci_srow img").count() > 0, "no image of the ticked species from all of AntWeb"
        assert page.locator("#ci_from").is_visible(), "no From switch on View images of a search with a place"
        assert page.locator("#ci_from_all").get_attribute("aria-pressed") == "true"
        # only because the search has no imaged specimen: the line says why
        assert "showing images of the same taxa from all of AntWeb." in page.locator("#result_count").inner_text()
        assert "imagesFrom=search" not in page.url
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_from_search")
        # From: This search: nothing here, said by the count line under the normal top part, with the way back
        assert page.locator("#view_heading").inner_text().strip() == "View images"
        assert re.search(r"has no images\.|has images\.", page.locator("#search_nothing").inner_text())
        assert page.locator("#ci_empty_from_all a").count() == 1
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_view_images_all_specimens_of_a_place_stays_this_search(desktop):
    """Fault 3, the rule kept: View images with Show = All specimens of a search with a place and images opens with
    From = This search (not thousands of specimens from all of AntWeb); the switch is there to choose all of AntWeb."""
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=viewImages&one=0")
    try:
        page.wait_for_selector("#compare_images .ci_srow")
        assert page.locator("#ci_from").is_visible()
        assert page.locator("#ci_from_search").get_attribute("aria-pressed") == "true", "All specimens does not open with From = This search"
        here = page.locator("#result_count").inner_text()
        assert "all of AntWeb" not in here, here
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_from_all")
        assert "imagesFrom=all" in page.url, page.url
        assert page.locator("#ci_from_all").get_attribute("aria-pressed") == "true"
        assert "from all of AntWeb" in page.locator("#result_count").inner_text()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_chooser_button_says_it_opens_rows_of_all_specimens(desktop):
    """Fault 4: "View all images (29 specimens)" on the chooser opened View images with one specimen per species."""
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Cataulacus&genusSearchType=equals&types=on&output=compareImages")
    try:
        if page.locator("#ci_chooser").count() == 0:
            pytest.skip("no chooser: 10 or fewer Cataulacus species with imaged types on this server")
        button = page.locator("#ci_view_all")
        label = button.inner_text().strip()
        m = re.fullmatch(r"View all images \(([\d,]+) specimens?\)", label)
        assert m, label
        assert button.get_attribute("title").startswith("Opens View images")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            button.click()
        assert "output=viewImages" in page.url and "one=0" in page.url, page.url
        assert page.locator("#view_heading").inner_text().strip() == "View images"
        page.wait_for_selector("#compare_images .ci_srow")
        assert page.locator("#ci_show_all").get_attribute("aria-pressed") == "true", "Show is not All specimens"
        line = page.locator("#result_count").inner_text()
        assert re.search(r"(^|\D)%s specimens? with images" % re.escape(m.group(1)), line), (label, line)
        assert page.locator("#ci_zoom").is_visible(), "no Zoom all to one part on the rows"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_a_column_without_a_worker_says_so(desktop):
    """Fault 6: Mystrium mgm09 (its only imaged specimen is a male) under Caste = Worker said "no image"."""
    names = ["Mystrium mgm09", "Mystrium rogeri", "Mystrium mysticum"]
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=compareImages"
                         "&searchType=equals&name=" + quote_plus("\n".join(names)) + "&ticked=1#view=h&caste=worker")
    try:
        page.wait_for_selector("#compare_images .ci_column")
        column = page.locator("#compare_images .ci_column", has_text="mgm09")
        if column.count() == 0:
            pytest.skip("Mystrium mgm09 has no imaged specimen on this server")
        line = column.first.locator(".ci_count").inner_text().strip()
        if not line.startswith("no "):
            pytest.skip("Mystrium mgm09 has an imaged worker on this server: " + line)
        assert re.fullmatch(r"no worker of \d+ imaged specimens?", line), line
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_species_chosen_in_the_chooser_are_ticked_names(desktop):
    """A: the chosen names stood in the Searched line with no bar of ticked names; C: the count line follows Show."""
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=compareImages")
    try:
        if page.locator("#ci_chooser").count() == 0:
            pytest.skip("no chooser: 10 or fewer Mystrium species with images in Madagascar on this server")
        boxes = page.locator("#ci_chooser .ci_chooser_list input")
        for i in range(3):
            boxes.nth(i).check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_compare_chosen")
        assert "ticked=1" in page.url, page.url
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ticked_note").inner_text().startswith("Only the 3 ticked names: ")
        assert "3 names" not in page.locator("#search_summary_text").inner_text(), "the chosen names are in the Searched line"
        assert page.locator("#ci_change_species").count() == 1
        all_line = page.locator("#result_count").inner_text()
        page.click("#ci_show_one")
        one_line = page.locator("#result_count").inner_text()
        assert re.search(r"[\d,]+ tax(?:a|on) with a head image\b.* · One \w+ per taxon$", one_line), (all_line, one_line)
        # by way of the Species list and back: Change species is still there
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_species")
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 3
        assert re.match(r"3 taxa", page.locator(".result_count_row .result_count").first.inner_text().strip()), "D: the ticked list does not count its species"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_compare_images")
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ci_change_species").count() == 1, "Change species is gone after a visit to the Species list"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_clear_ticks_on_a_ticked_list_returns_to_the_whole_list(desktop):
    """B: on the list of ticked names Clear ticks emptied the boxes, but the bar and its rows stayed."""
    search = _SEARCH_22 + "&places=Comoros%0D%0AMayotte"
    page = _open_settled(desktop, search + "&resultRank=species&output=list")
    try:
        whole = page.locator('#taxon_table input[name="chosen"]').count()
        _tick_two_species_and_open(page, "#tb_map")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tb_species")
        assert page.locator('#taxon_table input[name="chosen"]').count() == 2
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#tt_clear")
        assert "ticked=1" not in page.url, page.url
        assert page.locator("#ticked_note").count() == 0
        assert page.locator('#taxon_table input[name="chosen"]').count() == whole
        assert page.locator('#taxon_table input[name="chosen"]:checked').count() == 0, "Clear ticks left species ticked on the whole list"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_compare_images_and_the_map_fit_a_phone(phone):
    """F: at 390 px Compare images of ticked species scrolled sideways by 5 px, and the map had no legend."""
    page = phone.new_page()
    try:
        names = ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi"]
        query = (_SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&searchType=equals&name="
                 + quote_plus("\n".join(names)) + "&ticked=1")
        _goto(page, query + "&output=compareImages")
        page.wait_for_selector("#compare_images .ci_column")
        wide = page.evaluate("[document.documentElement.scrollWidth, document.documentElement.clientWidth]")
        assert wide[0] <= wide[1], "Compare images scrolls sideways on a phone: %s" % wide
        _goto(page, query + "&output=mapSpecimen")
        _open_legend(page, 60000)
        assert page.locator(".antweb_map_legend").first.is_visible()
    finally:
        page.close()


# ---------------------------------------------------------------- refinements of 23 Dec 2026 (review of PR 514)

def test_map_species_sharing_a_locality_get_a_split_dot(desktop):
    """On the map of four Mystrium names the commonest species lay completely under another's dots wherever both
    were found: three colours on the map, four in the legend. A locality that species share is one split dot (painted
    on the map's canvas: the script lists them in antwebMapSplit.markers), its popup lists every species there, and
    the count line says what a split dot is; the legend does not say it a second time (a reviewer, 23 Dec 2026: the
    count line said "one dot per species at each locality" directly above the legend's line about split dots)."""
    page = _open_settled(desktop, FOUR_MYSTRIUM + "&output=mapSpecimen")
    try:
        _open_legend(page, 30000)
        assert page.locator(LEGEND_ENTRIES).count() == 4
        line = page.locator("#map_summary").inner_text().strip()
        assert line.endswith("One dot per map point, split where species share it."), line
        assert page.locator(".antweb_map_legend .antweb_map_legend_split").count() == 0, "the legend repeats the count line"
        colours = _split_dots(page, "() => antwebMapSplit.markers.map(m => m.options.splitColours.length)")
        assert colours and min(colours) >= 2, "no split dot on a map whose species share localities: %s" % colours[:5]
        # painted as segments, not as a plain dot: the marker draws itself on the map's canvas
        assert _split_dots(page, "() => { const m = antwebMapSplit.markers[0]; return !!(m._renderer && m._renderer._ctx); }")
        _split_dots(page, "() => { antwebMapSplit.markers[0].openPopup(); }")
        page.wait_for_selector(".leaflet-popup-content .antweb_map_split")
        rows = page.locator(".leaflet-popup-content .antweb_map_split > div")
        assert rows.count() >= 2, rows.all_inner_texts()
        assert all(re.search(r"^Mystrium \w+", t.strip()) for t in rows.all_inner_texts()), rows.all_inner_texts()
        links = page.locator(".leaflet-popup-content .antweb_map_split a")
        assert links.count() == rows.count()
        assert all("/specimen.do?name=" in (h or "") for h in links.evaluate_all("els => els.map(e => e.getAttribute('href'))"))
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_zoom_drag_moves_every_image_of_the_view(desktop):
    """With Zoom all to one part on, a drag on one image moved that image only. Every image of the view moves, the
    address follows. Whole images is a plain button (not shown pressed: a reviewer, 23 Dec 2026)."""
    page = _open_settled(desktop, COMPARE_IMAGES + "#view=h&caste=all&z=h_300_300_300_300")
    try:
        page.wait_for_selector("#compare_images .ci_zoom img")
        assert page.get_attribute("#ci_unzoom", "aria-pressed") is None
        page.wait_for_function("() => Array.from(document.querySelectorAll('#compare_images .ci_zoom img')).filter(i => i.style.left).length > 1",
                               timeout=60000)
        read = "els => els.filter(e => e.style.left).map(e => e.style.left + ' ' + e.style.top)"
        before = page.locator("#compare_images .ci_zoom img").evaluate_all(read)
        frame = page.locator("#compare_images .ci_zoom").first
        frame.scroll_into_view_if_needed()
        b = frame.bounding_box()
        page.mouse.move(b["x"] + b["width"] * 0.5, b["y"] + b["height"] * 0.5)
        page.mouse.down()
        page.mouse.move(b["x"] + b["width"] * 0.5 - 40, b["y"] + b["height"] * 0.5 - 30, steps=5)
        page.mouse.up()
        after = page.locator("#compare_images .ci_zoom img").evaluate_all(read)
        assert len(after) == len(before) > 1 and all(x != y for x, y in zip(before, after)), (before, after)
        moved = re.search(r"z=h_(\d+)_(\d+)_300_300", page.evaluate("location.hash"))
        assert moved and (moved.group(1), moved.group(2)) != ("300", "300"), page.evaluate("location.hash")
        assert page.locator("#ci_enlarged").is_hidden(), "a drag is not a click: nothing is enlarged"
        page.click("#ci_unzoom")
        assert page.locator("#ci_unzoom").is_hidden()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_classic_form_search_does_not_say_its_empty_choices(desktop):
    """A search from the classic form with only specimen codes read "Searched: Genus is None \u00b7 Subfamily is None \u00b7
    ... \u00b7 Red flag is exclude", also in the title: the form's blank choices are not criteria."""
    page = _open_settled(desktop, "/advSearch.do")
    try:
        page.wait_for_selector("#adv_list_specimenCode")
        page.fill("#adv_list_specimenCode", "casent0172015\ncasent0172016")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=120000):
            page.click("#adv_search_button")
        page.wait_for_selector("#search_summary_text")
        line = page.locator("#search_summary_text").inner_text()
        assert "Specimen Code" in line or "Specimen code" in line, line
        for word in ("None", "Red flag", "exclude", "Exclude"):
            assert word not in line, line
            assert word not in page.title(), page.title()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# ---- Wording and links settled by Brian Fisher (audit of 2026-12-23, rows 9, 10, 18, 19) ----

def test_advanced_search_links_open_the_new_search_page(desktop):
    """Row 9: the footer's "Advanced search" and /search.do opened the classic form while the header opened the new
    search page. Every "Advanced search" link opens the new page; the classic form is behind "Use the classic form"."""
    page = _open_settled(desktop, "/tools.do")
    try:
        hrefs = page.evaluate("""() => Array.from(document.querySelectorAll('a'))
            .filter(a => /^advanced search$/i.test(a.textContent.trim())).map(a => a.getAttribute('href'))""")
        assert len(hrefs) >= 3, f"header, footer and the Tools page link Advanced search: {hrefs}"
        assert all(h.endswith("/filters.do") for h in hrefs), hrefs
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.locator('a[href$="/filters.do"]', has_text="Advanced search").last.click()
        assert urlsplit(page.url).path.endswith("/filters.do"), page.url
        assert page.locator("#af_views").count() == 1, "not the new search page"
        assert page.locator('#af_views input[name="output"][value="list"]').locator("xpath=..").inner_text().strip() == "Specimens"
        _goto(page, "/search.do")
        assert urlsplit(page.url).path.endswith("/filters.do"), page.url
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            page.click("#af_classic")
        assert urlsplit(page.url).path.endswith("/advSearch.do"), page.url
        assert page.locator("form[action*='advancedSearch']").count() >= 1, "the classic form is gone"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_place_page_names_the_tool_compare_images(desktop):
    """Row 10: a place page with few species named the tool "Compare species"; it is "Compare images" everywhere."""
    page = _open_settled(desktop, "/country.do?name=Comoros")
    try:
        link = page.locator("#place_compare_species")
        if link.count() == 0:
            pytest.skip("Comoros has more than 10 species here: no Compare images on its page")
        assert link.inner_text().strip() == "Compare images"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            link.click()
        assert "output=compareImages" in page.url, page.url
        assert page.locator("#view_heading").inner_text().strip() == "Compare images"
    finally:
        page.close()


def test_favorite_images_page_is_named_as_in_the_footer(desktop):
    """Row 19: the page was titled "AntWeb Curator's Favorite Images"; the footer and the header say "Favorite images"."""
    page = _open_settled(desktop, "/favs.do")
    try:
        assert page.title().startswith("Favorite images"), page.title()
        assert page.locator("h1").first.inner_text().strip() == "Favorite images"
    finally:
        page.close()


# ---- The Family box of the search page, and searches that find other families (Brian Fisher, 23 Dec 2026) ----
APIS = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&resultRank=specimen&genus=Apis&genusSearchType=equals"
OTHER_FAMILIES = r"No ants found\. (1 specimen in another family matches|[\d,]+ specimens in other families match):"


def test_search_page_family_box_defaults_to_ants_and_is_sent(desktop):
    """filters.do sent family=formicidae in a hidden field: it found ants only and never said so. The Family box
    under More filters is filled in "Formicidae (ants)", the search still sends formicidae, Clear form restores it,
    and an emptied box sends "family=" (every family)."""
    page = _open_settled(desktop, "/filters.do")
    try:
        box = page.locator("#af_family")
        assert box.count() == 1 and box.input_value() == "Formicidae (ants)", "no Family box filled in with the ants"
        assert page.locator("#af_more").get_attribute("open") is None, "the default family opens More filters"
        assert page.locator("#af_form input[type=hidden][name=family]").count() == 0, "the family is still sent from a hidden field"
        page.fill("#af_genus", "Apis")
        page.click("#af_submit")
        page.wait_for_url("**advancedSearch.do**", timeout=60000)
        assert "family=formicidae" in page.url and "familySearchType=equals" in page.url, page.url
        # the box cleared: every family, said in the address
        _goto(page, "/filters.do")
        page.wait_for_timeout(SETTLE_MS)
        page.locator("#af_more > summary").click()
        page.fill("#af_family", "")
        page.fill("#af_genus", "Apis")
        page.click("#af_clear")
        assert page.locator("#af_family").input_value() == "Formicidae (ants)", "Clear form does not restore the family"
        page.fill("#af_family", "")
        page.fill("#af_genus", "Apis")
        page.click("#af_submit")
        page.wait_for_url("**advancedSearch.do**", timeout=60000)
        assert re.search(r"[?&]family=(&|$)", page.url) and "familySearchType" not in page.url, page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_genus_apis_with_the_default_with_apidae_and_with_the_family_cleared(desktop):
    """Genus Apis: with the default (ants) nothing is found and one sentence says how many specimens of other
    families match, with a link that shows them; Family Apidae and Family cleared find them, and the Searched line
    names the family ("Family is Apidae", "Any family"; nothing for the ants)."""
    page = _open_settled(desktop, APIS + "&family=")
    try:
        if page.locator("#search_nothing").count():
            pytest.skip("no specimen of genus Apis on this server")
        searched = page.locator("#search_summary, .search_summary").first.inner_text()
        assert "Genus is Apis" in searched and "Any family" in searched, searched
        found = int(re.match(r"([\d,]+) specimens?", page.locator("#result_count").inner_text().strip()).group(1).replace(",", ""))
        assert found >= 1
        # the default: ants only
        _goto(page, APIS + "&family=formicidae&familySearchType=equals")
        page.wait_for_timeout(SETTLE_MS)
        searched = page.locator("#search_summary, .search_summary").first.inner_text()
        assert "Genus is Apis" in searched and "amily" not in searched, searched
        # one sentence (D-568), not "No specimens match this search." and then "12 specimens in other families match"
        # (final review, 24 Dec 2026): the count line is that sentence. Edit search stands once, in the Searched line (D-708)
        nothing = page.locator("#search_nothing").inner_text()
        assert "No specimens match" not in nothing and "No ants found." in nothing, nothing
        assert "Edit search" in searched and page.locator("a", has_text="Edit search").count() == 1, searched
        assert page.locator("#search_nothing #other_families").count() == 1, "the sentence is not the count line"
        other = page.locator("#other_families")
        assert other.count() == 1, "a search for ants that finds nothing does not say that other families match"
        text = re.sub(r"\s+", " ", other.inner_text()).strip()
        m = re.fullmatch(OTHER_FAMILIES + r" show (?:it|them)\.", text)
        assert m, text
        assert str(found) in text.replace(",", ""), (text, found)
        page.click("#other_families_link")
        page.wait_for_load_state("domcontentloaded")
        page.wait_for_timeout(SETTLE_MS)
        assert re.search(r"[?&]family=(&|$)", page.url) and "formicidae" not in page.url, page.url
        assert page.locator("#result_count").inner_text().strip().startswith(f"{found:,} specimen")
        # Family Apidae
        _goto(page, APIS + "&family=Apidae&familySearchType=equals")
        page.wait_for_timeout(SETTLE_MS)
        searched = page.locator("#search_summary, .search_summary").first.inner_text()
        assert "Family is Apidae" in searched, searched
        assert page.locator("#result_count").inner_text().strip().startswith(f"{found:,} specimen")
        assert page.locator("#other_families").count() == 0
        # Edit search shows the family in the box, More filters open
        _goto(page, "/filters.do?" + (APIS + "&family=Apidae&familySearchType=equals").split("?", 1)[1])
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator("#af_family").input_value() == "Apidae"
        assert page.locator("#af_more").get_attribute("open") is not None
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_an_ant_search_that_finds_nothing_says_nothing_of_other_families(desktop):
    """A genus no family has: "No specimens match this search." and no sentence about other families."""
    page = _open_settled(desktop, APIS.replace("genus=Apis", "genus=Zzznotagenus") + "&family=formicidae&familySearchType=equals")
    try:
        assert "No specimens match this search." in page.locator("#search_nothing").inner_text()
        assert page.locator("#other_families").count() == 0
    finally:
        page.close()


# ---- The map of a taxon on a phone (review of #520, 23 Dec 2026): the Feedback pill pushed "View in AntCat" onto a
# line of its own, tight against "Classification:". The link keeps a line of its own there, with room above and below.
GENUS_MAP = "/bigMap.do?taxonName=amblyoponinaemystrium"
ANTCAT_GAPS_JS = """() => { const a = document.querySelector('#antcat_view a'), c = document.querySelector('#classification'),
    tabs = a && a.closest('#page_contents').querySelector('.links');
    if (!a || !c || !tabs) return null;
    const r = a.getBoundingClientRect(), t = {bottom: Math.max(...[...tabs.querySelectorAll('a, li')].map(e => e.getBoundingClientRect().bottom))};
    const first = [...c.querySelectorAll('*')].map(e => e.getBoundingClientRect()).filter(b => b.height > 0)[0] || c.getBoundingClientRect();
    return {above: r.top - t.bottom, below: first.top - r.bottom, left: r.left, right: document.documentElement.clientWidth - r.right,
            float: getComputedStyle(document.getElementById('antcat_view')).float}; }"""


def test_view_in_antcat_on_a_taxon_map_has_room_on_a_phone(phone):
    page = _open_settled(phone, GENUS_MAP)
    try:
        g = page.evaluate(ANTCAT_GAPS_JS)
        if g is None:
            pytest.skip("no View in AntCat link in the body of this map page")
        assert g["float"] == "none" and g["left"] < 30, g
        assert g["above"] >= 4, f"View in AntCat is tight under the tabs: {g}"
        assert g["below"] >= 8, f"View in AntCat is tight against Classification: {g}"
        _assert_fits(page, GENUS_MAP, "at 390 px")
    finally:
        page.close()


def test_view_in_antcat_on_a_taxon_map_is_unchanged_on_a_desktop(desktop):
    page = _open_settled(desktop, GENUS_MAP)
    try:
        box = page.locator("#antcat_view")
        if box.count() == 0:
            pytest.skip("no View in AntCat link in the body of this map page")
        style = box.evaluate("e => { const s = getComputedStyle(e); return [s.float, s.textAlign, s.paddingTop, s.paddingBottom, s.marginBottom]; }")
        assert style == ["right", "right", "6px", "0px", "0px"], style
    finally:
        page.close()


# ---- Country = Port of Entry (Brian Fisher, 23 Dec 2026, 09:54: it stays in the Country list; "If it finds nothing,
# tell me where interceptions are recorded and make the choice search there.") No specimen has that country:
# interceptions are the species list of the project Port of Entry (search.PortOfEntry).
PORT_OF_ENTRY_NOTE = ("AntWeb has no specimen records with the country Port of Entry. Species intercepted at ports of entry"
                      " are listed here: Port of Entry species list.")


@pytest.mark.parametrize("form", ["/filters.do", "/advSearch.do"])
def test_country_port_of_entry_says_where_interceptions_are_listed(desktop, form):
    """Both forms: Port of Entry is in the Country list; chosen, a search that finds nothing says where the
    interceptions are listed, with a link to the project's page. Another country without specimens does not."""
    page = _open_settled(desktop, form)
    try:
        country = page.locator("select[name='country']").first
        assert country.locator("option[value='Port of Entry']").count() == 1, f"{form}: Port of Entry is not in the Country list"
        # the classic form keeps the list in a folded section: the choice is made on the element itself
        with page.expect_navigation(wait_until="domcontentloaded", timeout=60000):
            country.evaluate("s => { s.value = 'Port of Entry'; s.dispatchEvent(new Event('change', {bubbles: true}));"
                             " if (s.form.requestSubmit) s.form.requestSubmit(); else s.form.submit(); }")
        assert "country=Port" in page.url, page.url
        if page.locator("#search_nothing").count() == 0:
            pytest.skip("this server has specimens with the country Port of Entry")
        note = page.locator("#port_of_entry_note")
        assert re.sub(r"\s+", " ", note.inner_text()).strip() == PORT_OF_ENTRY_NOTE
        link = note.locator("#port_of_entry_link")
        assert link.inner_text().strip() == "Port of Entry species list"
        assert link.get_attribute("href").endswith("/project.do?name=poeants"), link.get_attribute("href")
        assert _unexpected(page.errors) == [], page.errors
        _goto(page, urlsplit(page.url).path + "?" + urlsplit(page.url).query.replace("country=Port+of+Entry", "country=Zzznotacountry").replace("country=Port%20of%20Entry", "country=Zzznotacountry"))
        assert page.locator("#search_nothing").count() == 1 and page.locator("#port_of_entry_note").count() == 0
    finally:
        page.close()


# ---- One number on three views (the decisions audit, 23 Dec 2026: "the same number shown on two pages must match") ----
MYSTRIUM_MADAGASCAR = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
                       "&genus=Mystrium&genusSearchType=equals&country=Madagascar")


def test_species_with_images_is_one_number_on_three_views(desktop):
    """Mystrium in Madagascar: the Species list said "9 with images", View images of all specimens 9 species, One
    per species 8. The three count the species of the search (named or morphospecies; a name not identified to
    species, "(indet)", is never a species) with an imaged specimen (an image of the ant, not a label), with the
    images of this search."""
    page = _open_settled(desktop, MYSTRIUM_MADAGASCAR + "&resultRank=species")
    try:
        if page.locator("#search_nothing").count():
            pytest.skip("no Mystrium of Madagascar on this server")
        # "N species with images" is on the second count line since 23 Dec 2026 (the first counts imaged specimens)
        more = page.locator("#species_with_images").inner_text() if page.locator("#species_with_images").count() else ""
        m = re.fullmatch(r"([\d,]+) tax(?:a|on) with images(?: · [\d,]+ with type specimens)?", more.strip())
        assert m, more or page.locator("#result_count").inner_text()
        listed = int(m.group(1).replace(",", ""))
        _goto(page, MYSTRIUM_MADAGASCAR + "&output=viewImages&one=0&imagesFrom=search")
        page.wait_for_selector(LIST_ROWS, timeout=60000)
        line = page.locator("#result_count").inner_text()
        rows = int(re.match(r"([\d,]+) tax(?:a|on) with images", line).group(1).replace(",", ""))
        _goto(page, MYSTRIUM_MADAGASCAR + "&output=viewImages&one=1&imagesFrom=search")
        page.wait_for_selector(LIST_ROWS, timeout=60000)
        line1 = page.locator("#result_count").inner_text()
        one = int(re.match(r"([\d,]+) tax(?:a|on) with images(?:, from all of AntWeb)? · One specimen per taxon", line1).group(1).replace(",", ""))
        assert listed == rows == one, f"Species list {listed}, View images all specimens {rows} ({line!r}), one per species {one} ({line1!r})"
        if one <= 300:
            assert page.locator(LIST_ROWS).count() == one
        # the chooser of Compare images, when the search has over 10 species with images
        _goto(page, MYSTRIUM_MADAGASCAR + "&output=compareImages&imagesFrom=search")
        page.wait_for_timeout(SETTLE_MS)
        if page.locator("#ci_chooser").count():
            chooser = int(re.search(r"([\d,]+) tax(?:a|on) with images", page.locator("#compare_images_page .ci_search").first.inner_text()).group(1).replace(",", ""))
            assert chooser == listed, f"the chooser {chooser}, the Species list {listed}"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_compare_images_shows_another_view_for_a_species_without_head_profile_or_dorsal(desktop):
    """A column of a species with only a ventral or field image shows that image with the view named, and Zoom all
    to one part leaves it alone. Needs such a species on the server (the local test site has two): skipped without."""
    page = _open_settled(desktop, MYSTRIUM_MADAGASCAR.replace("&country=Madagascar", "") + "&output=compareImages&species=zzventral,zzfield,rogeri&speciesSearchType=equals")
    try:
        other = page.locator("#compare_images .ci_other_view")
        if other.count() == 0:
            pytest.skip("no species with only another view of the ant on this server")
        texts = [re.sub(r"\s+", " ", t) for t in other.all_inner_texts()]
        assert any(t.startswith("Field view") for t in texts) and any(t.startswith("Ventral view") for t in texts), texts
        assert other.locator("img[data-view]").count() == 0, "the other view takes part in the view switches and the zoom"
        assert "_l_" not in " ".join(other.locator("img").evaluate_all("els => els.map(e => e.src)")), "a label is shown as an image of the ant"
        page.click("#ci_zoom")
        box = other.first.locator("img").bounding_box()
        page.mouse.move(box["x"] + 20, box["y"] + 20)
        page.mouse.down()
        page.mouse.move(box["x"] + 80, box["y"] + 80, steps=4)
        page.mouse.up()
        assert page.locator("#compare_images .ci_zoom").count() == 0, "a box drawn on the other view zoomed the columns"
        # zoomed by a box on a head image, with Move: One image: the other view has no - / + and does not move
        head = page.locator("#compare_images .ci_tile img[data-view='h']").first
        if head.count():
            hb = head.bounding_box()
            page.mouse.move(hb["x"] + 10, hb["y"] + 10)
            page.mouse.down()
            page.mouse.move(hb["x"] + hb["width"] * 0.6, hb["y"] + hb["height"] * 0.6, steps=4)
            page.mouse.up()
            page.wait_for_selector("#compare_images .ci_zoom")
            page.click("#ci_move_one")
            assert page.locator("#compare_images .ci_zoom .ci_zbtn:visible").count() >= 2
            other = page.locator("#compare_images .ci_other_view")
            assert other.count() >= 1, "the other view went when the columns zoomed"
            assert other.locator(".ci_zbtn").count() == 0 and other.locator(".ci_zoom").count() == 0, "the other view got - / +"
            oimg = other.first.locator("img")
            before = oimg.bounding_box()
            page.mouse.move(before["x"] + 30, before["y"] + 30)
            page.mouse.down()
            page.mouse.move(before["x"] + 70, before["y"] + 60, steps=4)
            page.mouse.up()
            assert oimg.bounding_box() == before and "n=" not in page.evaluate("location.hash"), "the other view moved"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# Red-flagged specimens on the search page (Brian Fisher, 23 Dec 2026, 09:54): "the new search page leaves out
# red-flagged specimens by default, in every view, count, suggestion number, map and download ... When some are left
# out, say so in one line with a link, for example '12 red-flagged specimens not shown: show them.' When shown, each
# row is marked as red-flagged. A pasted list of specimen codes always shows every code, with red-flagged ones marked."
# The tests find a red-flagged ant of Madagascar on the server with the classic form's own option (Red Flag: only);
# the local test site gets two from tools/localsite/red-flag-fixture.sql. Without one they are skipped.
RED_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
RED_LINE = re.compile(r"^([\d,]+) red-flagged specimens? not shown: show (them|it) or show only (?:them|it)\.$")
RED_LINE_MAP = re.compile(r"^([\d,]+) red-flagged specimens? not counted; marked on the map where (it has|they have) coordinates\.$")
RED_VIEWS = [("Specimens", "&resultRank=specimen&output=list"), ("Species list", "&resultRank=species&output=list"),
             ("View images", "&resultRank=specimen&output=viewImages&one=0"), ("Map", "&resultRank=specimen&output=mapSpecimen"),
             ("Compare images", "&resultRank=specimen&output=compareImages"), ("Field guide", "&resultRank=specimen&output=fieldGuide")]


def _red_flagged_case(desktop):
    """A red-flagged ant of Madagascar: its code, genus and name, one with images first; and a specimen of the same
    genus that is not red-flagged."""
    page = _open_settled(desktop, RED_SEARCH + "&country=Madagascar&redFlagOption=only&resultRank=specimen&output=list&sortBy=images&sortOrder=down")
    try:
        rows = page.evaluate("""() => [...document.querySelectorAll('div.specimen_layout')].map(r => ({
            code: ((r.querySelector('.sd_specimen_code a[href*="specimen.do"]') || {}).textContent || '').trim().toLowerCase(),
            name: ((r.querySelector('.sd_specimen_name a[href*="description.do"]') || {}).textContent || '').trim(),
            imaged: !r.classList.contains('no_photos')})).filter(r => r.code && /^[A-Z][a-z]+ [a-z]/.test(r.name))""")
    finally:
        page.close()
    if not rows:
        pytest.skip("no red-flagged ant of Madagascar on this server (local test site: tools/localsite/red-flag-fixture.sql)")
    case = sorted(rows, key=lambda r: not r["imaged"])[0]
    case["genus"] = case["name"].split()[0]
    return case


def _red_total(page):
    """The specimens a Specimens view counts (0 for a search that finds none)."""
    line = page.locator("#result_count[data-total]")
    return int(line.get_attribute("data-total")) if line.count() else 0


def _red_line(page):
    """(specimens not shown, the link's address) of the line, or (0, None) when the page has no line."""
    line = page.locator("#red_flags_not_shown")
    if line.count() == 0:
        return 0, None
    assert line.count() == 1 and line.is_visible(), "the line is there twice or hidden"
    text = re.sub(r"\s+", " ", line.inner_text()).strip()
    on_map = RED_LINE_MAP.match(text)
    if on_map:   # the Map marks them (27 Dec 2026, D-718): no link
        assert "output=map" in page.url and page.locator("#red_flags_show").count() == 0, page.url
        return int(on_map.group(1).replace(",", "")), None
    m = RED_LINE.match(text)
    assert m, text
    n = int(m.group(1).replace(",", ""))
    assert n > 0 and (m.group(2) == "it") == (n == 1), text
    assert page.locator("#red_flags_show").inner_text().strip() == "show " + m.group(2)
    return n, page.locator("#red_flags_show").get_attribute("href")


def test_red_flagged_specimens_are_left_out_by_default_and_one_line_shows_them(desktop):
    """The search page's search of a genus with a red-flagged specimen: the address carries the classic form's
    option, the line says how many are not shown, its link opens the same view with them, the count grows by exactly
    that number, the rows are marked "Red-flagged", the Searched line says "Red-flagged specimens shown", and Edit
    search goes back to the page's default."""
    case = _red_flagged_case(desktop)
    page = _filters_page(desktop)
    try:
        page.fill("#af_genus", case["genus"])
        page.keyboard.press("Escape")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#af_submit")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("redFlagOption") == ["exclude"], page.url
        default = _red_total(page)
        left_out, href = _red_line(page)
        assert left_out > 0, "a genus with a red-flagged specimen: no line says some are not shown"
        only = page.locator("#red_flags_only").get_attribute("href")   # the red-flagged alone (27 Dec 2026)
        assert "redFlagOption=only" in only and "redFlagOption=exclude" not in only, only
        assert "redFlagOption=include" in href and "redFlagOption=exclude" not in href and "page=" not in href, href
        assert page.locator(".red_flagged_mark").count() == 0 and page.locator("div.specimen_layout[data-red-flag]").count() == 0
        summary = page.locator("#search_summary_line").inner_text()
        assert "flag" not in summary.lower(), summary
        if default:   # the line stands with the count line, under the tools
            assert _top_y(page, "#results_tool_bar") < _top_y(page, "#red_flags_not_shown") < _top_y(page, "div.specimen_layout")
            assert abs(_top_y(page, "#red_flags_not_shown") - _top_y(page, "#result_count")) < 60
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#red_flags_show")
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("redFlagOption") == ["include"] and q.get("genus") == [case["genus"]] and q.get("output") == ["list"], page.url
        shown = _red_total(page)
        assert shown - default == left_out, f"the line said {left_out}; shown {shown}, by default {default}"
        assert _red_line(page) == (0, None), "the line stays when they are shown"
        hide = page.locator("#red_flags_shown #red_flags_hide")   # the way back (review of #557, 29 Dec 2026)
        assert hide.count() == 1 and "redFlagOption=exclude" in hide.get_attribute("href"), "no link hides them again"
        assert "Red-flagged specimens shown" in page.locator("#search_summary_line").inner_text()
        if shown <= 200:
            marks = page.locator("div.specimen_layout[data-red-flag] .red_flagged_mark")
            assert marks.count() == left_out == page.locator(".red_flagged_mark").count(), "not every red-flagged row is marked, or another row is"
            assert set(marks.all_inner_texts()) == {"Red-flagged"}
            row = page.locator("div.specimen_layout[data-red-flag]", has=page.locator(f"a[href*='specimen.do?code={case['code']}']"))
            assert row.count() == 1, case["code"] + " is not among the marked rows"
        # Edit search: the page's own default again (the form never says more than it shows)
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#search_summary a[href*='filters.do']")
        page.wait_for_selector("#af_submit")
        assert page.locator("#af_form input[name='redFlagOption']").evaluate_all("els => els.map(e => e.value)") == ["exclude"]
        assert page.locator("#af_genus").input_value() == case["genus"]
        assert not page.locator("#af_kept_note").is_visible()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_red_flagged_line_is_the_same_on_every_view_and_shown_specimens_are_marked(desktop):
    """The six views of one search: by default each has the same line (the number of the Specimens view) and no
    mark; with them shown no view has the line, the map counts no fewer specimens, and View images and Compare
    images mark the red-flagged specimen."""
    case = _red_flagged_case(desktop)
    search = RED_SEARCH + "&searchType=equals&name=" + quote_plus(case["name"])
    counts = {}
    for option in ("exclude", "include"):
        for view, params in RED_VIEWS:
            page = _open_settled(desktop, search + "&redFlagOption=" + option + params)
            try:
                n, href = _red_line(page)
                counts[(option, view)] = n
                if option == "exclude":
                    assert n > 0, f"{view}: no line"
                    assert n == counts[("exclude", "Specimens")], f"{view}: {n} not shown, the Specimens view says {counts[('exclude', 'Specimens')]}"
                    assert (href is None) == (view == "Map"), (view, href)
                    for part in params.split("&")[1:] if href else []:
                        assert part in href, f"{view}: the link leaves the view ({part} is not in {href})"
                    assert page.locator(".red_flagged_mark, .ci_red_flag").count() == 0, f"{view}: a mark although none is shown"
                else:
                    assert n == 0, f"{view}: the line stays when they are shown"
                    assert "Red-flagged specimens shown" in page.locator("#search_summary_line").inner_text(), view
                if view == "Specimens":
                    counts[(option, "total")] = _red_total(page)
                if view == "Map" and page.locator("#map_summary").count():
                    m = re.search(r"([\d,]+) specimens?", page.locator("#map_summary").inner_text())
                    counts[(option, "mapped")] = int(m.group(1).replace(",", "")) if m else 0
                if option == "include" and view == "View images" and case["imaged"]:
                    page.wait_for_selector("#compare_images .ci_srow, #compare_images .ci_column")
                    marks = page.locator("#compare_images .ci_red_flag")
                    assert marks.count() >= 1, f"{view}: the red-flagged specimen {case['code']} is not marked"
                    assert set(t.strip() for t in marks.all_inner_texts()) == {"Red-flagged"}
                if option == "include" and view == "Compare images" and case["imaged"]:
                    # "When shown, each row is marked as red-flagged": a column shows the specimens of the view and
                    # caste chosen, so the red-flagged one may not be among them (staging, 23 Dec 2026: zztest0001
                    # has a dorsal image only and the page opens on Head). Every view and caste, all specimens:
                    # each specimen shown that the page's data calls red-flagged is marked, and no other.
                    _goto(page, search + "&redFlagOption=include" + params + "#view=all&caste=all&one=0")
                    page.reload(wait_until="domcontentloaded")   # the address differs in its part after # only
                    page.wait_for_selector("#compare_images .ci_column")
                    page.wait_for_timeout(SETTLE_MS)
                    data = json.loads(page.locator("#compare_images_data").text_content())
                    flagged = {s["code"].lower() for c in data.get("columns", []) for s in c["specimens"] if s.get("redFlagged")}
                    flagged |= {c["other"]["code"].lower() for c in data.get("columns", []) if c.get("other", {}).get("redFlagged")}
                    read = {s["code"].lower() for c in data.get("columns", []) for s in c["specimens"]} | {c["other"]["code"].lower() for c in data.get("columns", []) if c.get("other")}
                    if case["code"] in read:
                        assert case["code"] in flagged, f"{view}: the data does not say that {case['code']} is red-flagged"
                    tiles = page.evaluate("""() => [...document.querySelectorAll('#compare_images .ci_tile, #compare_images .ci_other_view')].map(f => ({
                        code: ((f.querySelector('figcaption a[href*="specimen.do?code="]') || {}).textContent || '').trim().toLowerCase(),
                        mark: [...f.querySelectorAll('.ci_red_flag')].map(m => m.textContent.trim())}))""")
                    assert tiles, f"{view}: no image shown"
                    for tile in tiles:
                        want = ["Red-flagged"] if tile["code"] in flagged else []
                        assert tile["mark"] == want, f"{view}: {tile['code']} is shown with the marks {tile['mark']}, expected {want}"
                    if case["code"] in read:
                        assert any(tile["code"] == case["code"] for tile in tiles), f"{view}: {case['code']} has images in the page's data and is not shown with every view and caste"
                if option == "include" and view == "Map" and counts[("include", "total")] <= 1000:
                    assert "Red-flagged" in page.content(), "the map's popups do not mark the red-flagged specimens"
                assert _unexpected(page.errors) == [], (view, page.errors)
            finally:
                page.close()
    assert counts[("include", "total")] - counts[("exclude", "total")] == counts[("exclude", "Specimens")]
    if ("include", "mapped") in counts and ("exclude", "mapped") in counts:
        assert 0 <= counts[("include", "mapped")] - counts[("exclude", "mapped")] <= counts[("exclude", "Specimens")], counts


def test_red_flagged_code_in_a_pasted_list_is_shown_and_marked(desktop):
    """A pasted list of specimen codes from the search page: every code is shown, the red-flagged one marked, and no
    line says a specimen is not shown; the same list as Specimens rows."""
    case = _red_flagged_case(desktop)
    other = _open_settled(desktop, RED_SEARCH + "&genusSearchType=equals&genus=" + case["genus"] + "&redFlagOption=exclude&images=on&resultRank=specimen&output=list")
    try:
        plain = other.evaluate("""() => [...document.querySelectorAll('div.specimen_layout .sd_specimen_code a[href*="specimen.do"]')]
            .map(a => a.textContent.trim().toLowerCase())""")
    finally:
        other.close()
    if not plain or not case["imaged"]:
        pytest.skip("no imaged red-flagged specimen with an imaged specimen of its genus on this server")
    codes = [plain[0], case["code"]]
    page = _filters_page(desktop)
    try:
        page.fill("#af_codes", "\n".join(codes))
        page.locator("input[name='output'][value='viewImages']").check()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#af_submit")
        assert "redFlagOption=exclude" in page.url, page.url
        page.wait_for_selector(LIST_ROWS)
        assert sorted(_list_codes(page)) == sorted(codes), "a code of the pasted list is not shown"
        assert _red_line(page) == (0, None), "a pasted list of codes says a specimen is not shown"
        marked = page.locator(LIST_ROWS, has=page.locator(".ci_red_flag"))
        assert marked.count() == 1 and case["code"] in marked.first.inner_text().lower(), "the red-flagged code is not the one marked"
        assert "flag" not in page.locator("#search_summary_line").inner_text().lower()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_list")
        assert _red_total(page) == 2 and _red_line(page) == (0, None)
        marks = page.locator("div.specimen_layout[data-red-flag] .red_flagged_mark")
        assert marks.count() == 1 and marks.first.inner_text().strip() == "Red-flagged"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_red_flagged_specimens_are_not_in_a_suggestion_number(desktop):
    """The number beside a suggestion is the number of results of the search it opens (rule of 23 Dec 2026, 09:06):
    the collector of a red-flagged specimen, chosen from the suggestions with the specimen's genus, finds as many
    specimens as the same search counted by hand without red-flagged ones, and the address leaves them out."""
    _red_flagged_case(desktop)   # skipped on a server without red-flagged specimens
    page = _filters_page(desktop)
    try:
        box = page.locator("#af_coll")
        box.click()
        box.press_sequentially("fisher", delay=80)
        item = page.locator("#af_coll_suggest .af_suggest_item").first
        item.wait_for(state="visible", timeout=SUGGEST_TIMEOUT_MS)
        m = re.search(r"([\d,]+) specimens?", item.inner_text())
        assert m, item.inner_text()
        beside = int(m.group(1).replace(",", ""))
        item.click()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#af_submit")
        assert "redFlagOption=exclude" in page.url, page.url
        assert _red_total(page) == beside, f"{beside} beside the suggestion, {_red_total(page)} results"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_red_flagged_line_and_marks_from_the_classic_form(desktop):
    """The classic form (production review of 23 Dec 2026: since "Red flag is exclude" left the Searched line nothing
    on a result said red-flagged specimens are left out): its default search has the same line with the same link as
    the search page's; with Red Flag set to Include the rows are marked the same way and the count is larger by the
    number the line gave."""
    case = _red_flagged_case(desktop)
    page = _open_settled(desktop, "/advSearch.do")
    try:
        page.wait_for_selector("#adv_list_name")
        assert page.locator("select[name='redFlagOption']").input_value() == "exclude"
        page.fill("#adv_list_name", case["name"])
        with page.expect_navigation(wait_until="domcontentloaded", timeout=120000):
            page.click("#adv_search_button")
        assert "redFlagOption=exclude" in page.url, page.url
        default = _red_total(page)
        left_out, href = _red_line(page)
        assert left_out > 0, "the classic form's search left red-flagged specimens out and no line says so"
        assert "redFlagOption=include" in href and "redFlagOption=exclude" not in href, href
        assert "flag" not in page.locator("#search_summary_line").inner_text().lower()
        assert page.locator(".red_flagged_mark").count() == 0
        # the same search with the form set to Include
        _goto(page, "/advSearch.do")
        page.wait_for_selector("#adv_list_name")
        page.fill("#adv_list_name", case["name"])
        page.select_option("select[name='redFlagOption']", "include")
        with page.expect_navigation(wait_until="domcontentloaded", timeout=120000):
            page.click("#adv_search_button")
        assert "redFlagOption=include" in page.url, page.url
        shown = _red_total(page)
        assert shown - default == left_out, f"the line said {left_out}; with Include {shown}, by default {default}"
        assert _red_line(page) == (0, None)
        assert "Red-flagged specimens shown" in page.locator("#search_summary_line").inner_text()
        if shown <= 200:
            marks = page.locator("div.specimen_layout[data-red-flag] .red_flagged_mark")
            assert marks.count() == left_out and set(marks.all_inner_texts()) == {"Red-flagged"}
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


# ---------------------------------------------------------------- Zoom all to one part: one image moved alone (23 Dec 2026)

def _photo_png(width=400, height=300):
    """A grey photo, so a zoomed image is laid out the same on every site (the local test site has no image files)."""
    import struct
    import zlib

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)
    rows = b"".join(b"\x00" + bytes([90 + (x * 120 // width) for x in range(width)]) for _ in range(height))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 0, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


ZOOMED_JS = "() => [...document.querySelectorAll('#compare_images .ci_zoom img')].map(i => i.style.left + ' ' + i.style.top + ' ' + i.style.width)"
ZOOMED_READY_JS = ("() => { const i = [...document.querySelectorAll('#compare_images .ci_zoom img')];"
                   " return i.length > 1 && i.every(e => e.style.left); }")
# the box away from the photo's edges, so an image can move either way
MOVE_ONE_PAGES = {"compare": COMPARE_IMAGES + "#view=h&caste=all&z=h_300_300_300_300",
                  "view": RESULT_VIEWS + "&output=viewImages#z=h_300_300_300_300"}


def _open_zoomed(ctx, path):
    page = ctx.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    photo = _photo_png()
    page.route("**/*.jpg", lambda route: route.fulfill(status=200, content_type="image/png", body=photo))
    _goto(page, path)
    page.wait_for_function(ZOOMED_READY_JS, timeout=60000)
    return page


def _drag_frame(page, n, dx, dy, shift=False):
    frame = page.locator("#compare_images .ci_zoom").nth(n)
    frame.scroll_into_view_if_needed()
    b = frame.bounding_box()
    x, y = b["x"] + b["width"] * 0.5, b["y"] + b["height"] * 0.6
    if shift:
        page.keyboard.down("Shift")
    page.mouse.move(x, y)
    page.mouse.down()
    page.mouse.move(x + dx, y + dy, steps=5)
    page.mouse.up()
    if shift:
        page.keyboard.up("Shift")


@pytest.mark.parametrize("layout", ["compare", "view"])
def test_zoomed_images_move_together_or_one_alone(desktop, layout):
    """A curator through Feedback, 23 Dec 2026: Zoom all to one part "zooms to same parts of image based on image ratio
    but not same characters within image". While images are zoomed: Move: All together | One image, Reset, Whole
    images. All together (the default) moves every image; One image, or Shift and drag, moves that image alone; + and -
    on an image zoom it alone; Reset puts them back in line; the address keeps each image's place (n=)."""
    page = _open_zoomed(desktop, MOVE_ONE_PAGES[layout])
    try:
        assert page.locator("#ci_zoom_bar").is_visible()
        assert page.locator("#ci_zoom_bar .ci_label").inner_text().strip() == "Move"
        assert [b.strip() for b in page.locator("#ci_zoom_bar button:visible").all_inner_texts()] == ["All together", "One image", "Whole images"]   # "Put back in line" shows only after an image was moved by itself
        assert page.get_attribute("#ci_move_all", "aria-pressed") == "true" and page.get_attribute("#ci_move_one", "aria-pressed") == "false"
        assert page.get_attribute("#ci_unzoom", "aria-pressed") is None, "Whole images looks pressed"
        assert page.locator("#ci_reset").is_disabled() and not page.locator("#ci_reset").is_visible()
        assert page.locator("#compare_images .ci_zbtn:visible").count() == 0
        start = page.evaluate(ZOOMED_JS)
        assert len(set(start)) == 1, start
        # All together: every image moves, the address has no place of one image
        _drag_frame(page, 0, -30, -20)
        together = page.evaluate(ZOOMED_JS)
        assert len(set(together)) == 1 and together[0] != start[0], (start, together)
        assert "n=" not in page.evaluate("location.hash")
        # Shift and drag: that image alone, kept in the address
        _drag_frame(page, 1, 25, 0, shift=True)
        shifted = page.evaluate(ZOOMED_JS)
        assert shifted[1] != together[1] and shifted[:1] + shifted[2:] == together[:1] + together[2:], (together, shifted)
        assert re.search(r"&n=[^&:,]+:-?\d+:-?\d+$", page.evaluate("location.hash")), page.evaluate("location.hash")
        assert page.locator("#ci_enlarged").is_hidden(), "a drag is not a click: nothing is enlarged"
        # Reset: back in line, the address without places
        page.click("#ci_reset")
        assert page.evaluate(ZOOMED_JS) == together
        assert "n=" not in page.evaluate("location.hash") and page.locator("#ci_reset").is_disabled()
        # One image: a plain drag moves that image alone
        page.click("#ci_move_one")
        assert page.get_attribute("#ci_move_one", "aria-pressed") == "true" and page.get_attribute("#ci_move_all", "aria-pressed") == "false"
        _drag_frame(page, 0, 20, 15)
        one = page.evaluate(ZOOMED_JS)
        assert one[0] != together[0] and one[1:] == together[1:], (together, one)
        # + on an image zooms that image alone, in a frame that keeps its size
        frame = page.locator("#compare_images .ci_zoom").nth(1)
        height = frame.bounding_box()["height"]
        frame.locator(".ci_zin").click()
        zoomed = page.evaluate(ZOOMED_JS)
        width = lambda s: float(s.split(" ")[2].replace("px", ""))   # noqa: E731
        assert width(zoomed[1]) > width(one[1]) * 1.2 and zoomed[0] == one[0] and zoomed[2:] == one[2:], (one, zoomed)
        assert abs(frame.bounding_box()["height"] - height) <= 1
        assert page.locator("#ci_enlarged").is_hidden(), "+ opened the enlarged image"
        link = page.evaluate("location.hash")
        assert re.search(r"&n=[^&:,]+:-?\d+:-?\d+,[^&:,]+:0:0:125$", link), link
        # the link opens with every image where it was
        page.reload(wait_until="domcontentloaded")
        page.wait_for_function(ZOOMED_READY_JS, timeout=60000)
        assert page.evaluate(ZOOMED_JS) == zoomed
        assert page.locator("#ci_reset").is_enabled() and page.get_attribute("#ci_move_all", "aria-pressed") == "true"
        # Tips say what the tool does, in one line
        page.click("#ci_tips > summary")
        assert ("Zoom all to one part zooms to the same place in each picture; to line up a part, choose Move: One image and drag that image."
                in page.locator("#ci_tips").inner_text())
        # Whole images: the row of the zoom goes, and the places with it
        page.click("#ci_unzoom")
        assert page.locator("#ci_zoom_bar").is_hidden() and page.locator("#compare_images .ci_zoom").count() == 0
        assert "z=" not in page.evaluate("location.hash") and "n=" not in page.evaluate("location.hash")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def _touch_drag(page, n, dx, dy):
    """A finger pressed on a zoomed image, moved and lifted (touch events of the browser, as on a phone)."""
    frame = page.locator("#compare_images .ci_zoom").nth(n)
    frame.scroll_into_view_if_needed()
    b = frame.bounding_box()
    x, y = b["x"] + b["width"] * 0.5, b["y"] + b["height"] * 0.6
    cdp = page.context.new_cdp_session(page)
    cdp.send("Input.dispatchTouchEvent", {"type": "touchStart", "touchPoints": [{"x": x, "y": y}]})
    for step in range(1, 6):
        cdp.send("Input.dispatchTouchEvent", {"type": "touchMove", "touchPoints": [{"x": x + dx * step / 5, "y": y + dy * step / 5}]})
    cdp.send("Input.dispatchTouchEvent", {"type": "touchEnd", "touchPoints": []})
    cdp.detach()
    page.wait_for_timeout(150)


@pytest.mark.parametrize("layout", ["compare", "view"])
def test_zoomed_images_move_under_a_finger(phone, layout):
    """On a phone or tablet: a finger on a zoomed image moves every image (All together) or that image (One image),
    and the page does not scroll while it does. The row of the zoom does not make the page scroll sideways."""
    if phone.browser.browser_type.name != "chromium":
        pytest.skip("touch events are sent through Chromium's own protocol")
    page = _open_zoomed(phone, MOVE_ONE_PAGES[layout])
    try:
        assert page.locator("#ci_zoom_bar").is_visible()
        wide = page.evaluate("[document.documentElement.scrollWidth, document.documentElement.clientWidth]")
        assert wide[0] <= wide[1] + 1, "the page scrolls sideways with the row of the zoom: %s" % wide
        start = page.evaluate(ZOOMED_JS)
        _touch_drag(page, 0, -30, -40)
        top = page.evaluate("window.scrollY")
        together = page.evaluate(ZOOMED_JS)
        assert len(set(together)) == 1 and together[0] != start[0], (start, together)
        page.locator("#ci_move_one").scroll_into_view_if_needed()
        page.locator("#ci_move_one").tap()
        assert page.get_attribute("#ci_move_one", "aria-pressed") == "true"
        _touch_drag(page, 1, 20, 40)
        top = page.evaluate("window.scrollY")
        _touch_drag(page, 1, 10, 40)
        assert page.evaluate("window.scrollY") == top, "the page scrolled under the finger"
        one = page.evaluate(ZOOMED_JS)
        assert one[1] != together[1] and one[:1] + one[2:] == together[:1] + together[2:], (together, one)
        assert "n=" in page.evaluate("location.hash")
        assert page.locator("#ci_enlarged").is_hidden()
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


ZBTN_JS = """() => [...document.querySelectorAll('#compare_images .ci_zoom')].map(f => {
    const r = f.getBoundingClientRect(), out = {w: r.width, h: r.height, small: f.classList.contains('ci_zsmall'), btns: []};
    for (const b of f.querySelectorAll('.ci_zbtn')) {
        const q = b.getBoundingClientRect(), s = getComputedStyle(b), clip = s.backgroundClip === 'content-box';
        const px = clip ? parseFloat(s.paddingLeft) + parseFloat(s.paddingRight) : 0, py = clip ? parseFloat(s.paddingTop) + parseFloat(s.paddingBottom) : 0;
        out.btns.push({left: q.left - r.left, right: r.right - q.right, top: q.top - r.top, w: q.width, h: q.height, seen: (q.width - px) * (q.height - py), hidden: b.hidden});
    }
    return out; })"""


@pytest.mark.parametrize("layout", ["compare", "view"])
def test_own_zoom_buttons_are_a_touch_size_that_leaves_the_image_free(phone, layout):
    """On a phone, Move: One image: - and + of a zoomed image are big enough for a finger (24 px or more each way),
    stand in the two top corners, do not touch each other, and what is seen of them covers little of the image
    (they were 36 px side by side: an eighth of a column's image; on the rows' small images over a quarter)."""
    page = _open_zoomed(phone, MOVE_ONE_PAGES[layout])
    try:
        page.locator("#ci_move_one").scroll_into_view_if_needed()
        page.locator("#ci_move_one").tap()
        frames = page.evaluate(ZBTN_JS)
        assert frames and all(len(f["btns"]) == 2 and not any(b["hidden"] for b in f["btns"]) for f in frames), frames[:2]
        for f in frames:
            out, zin = f["btns"]
            for b in (out, zin):
                assert b["w"] >= 24 and b["h"] >= 24, f"a button too small for a finger: {f}"
                assert b["w"] <= 34 and b["h"] <= 34, f"a button larger than it needs to be: {f}"
                assert b["top"] <= 2, f
            assert out["left"] <= 2 and zin["right"] <= 2, f"- and + are not in the two top corners: {f}"
            assert out["left"] + out["w"] + 4 <= f["w"] - zin["right"] - zin["w"], f"- and + touch: {f}"
            share = (out["seen"] + zin["seen"]) / (f["w"] * f["h"])
            assert share <= (0.18 if f["small"] else 0.08), f"- and + cover {share:.0%} of the image: {f}"
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_own_zoom_buttons_are_unchanged_on_a_desktop(desktop):
    page = _open_zoomed(desktop, MOVE_ONE_PAGES["compare"])
    try:
        page.click("#ci_move_one")
        f = page.evaluate(ZBTN_JS)[0]
        out, zin = f["btns"]
        assert (out["w"], out["h"], zin["w"], zin["h"]) == (26, 26, 26, 26) and (zin["right"], out["right"], zin["top"]) == (4, 34, 4), f
    finally:
        page.close()


# The general rule of taxonomic counts in the result views of a search (Brian Fisher, 23 Dec 2026, site-wide): "a
# specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no further. Each
# distinct taxon is counted once." "(indet)" is never a species; its specimens are specimens and imaged specimens, and
# are shown apart under the species ("Unidentified material"). The searches he asked for are the specimens of
# tools/localsite/indet-fixture.sql (codes indetfx-*); on a server without them the tests are skipped.
INDET_A = RED_SEARCH + "&genusSearchType=equals&genus=Lioponera"                       # 4 species, and 50 "(indet)"
INDET_B = RED_SEARCH + "&genusSearchType=equals&genus=Parasyscia"                      # only "(indet)" specimens
INDET_C = RED_SEARCH + "&collectionCodeSearchType=equals&collectionCode=INDETFX-C"     # subfamily only, family only, names not recognized
INDET_LIST = "&resultRank=species&output=list"


def _indet_text(page, selector):
    return re.sub(r"\s+", " ", page.locator(selector).inner_text()).strip()


def _indet_species_list(desktop, search, specimens):
    """The Species list of a fixture search; skipped when the server does not have the fixture's specimens."""
    page = _open_settled(desktop, search + INDET_LIST)
    line = page.locator("#result_count[data-specimens]")
    if line.count() == 0 or line.get_attribute("data-specimens") != str(specimens):
        page.close()
        pytest.skip("the specimens of tools/localsite/indet-fixture.sql are not on this server")
    return page


def _indet_rows(page, table):
    """The rows of a table under the species: [name, rank or status, specimens, imaged]."""
    return page.evaluate("""(id) => [...document.querySelectorAll('#' + id + ' tbody tr')].map(tr =>
        [...tr.querySelectorAll('td')].map(td => td.textContent.replace(/\\s+/g, ' ').trim()))""", table)


def _indet_follow(page, selector):
    with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
        page.locator(selector).first.click()
    return _red_total(page)


def test_indet_is_never_a_species_and_its_specimens_are_shown_apart(desktop):
    """2 named species, 2 morphospecies and one "(indet)" (170 specimens of the four species, 10 imaged; 50 "(indet)",
    4 imaged): the two count lines of item 3, four rows of species, the section Unidentified material under them
    with every number a link to those specimens, and "show them" opens the 50 by specimen."""
    page = _indet_species_list(desktop, INDET_A, 220)
    try:
        assert _indet_text(page, "#result_count") == "4 taxa (2 species, 2 morphospecies) · 220 specimens · 14 imaged specimens"
        assert _indet_text(page, "#result_count_more") == "3 taxa with images · 50 specimens identified only to genus (4 imaged): show them"
        names = [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()]
        assert names == ["Lioponera longitarsus", "Lioponera mg001", "Lioponera mg002", "Lioponera vespula"], names
        assert _indet_rows(page, "unidentified_table") == [["Lioponera (indet)", "genus", "50", "4"]]
        assert page.locator("#unidentified_material h2").inner_text().strip() == "Unidentified material"
        assert page.locator("#names_not_recognized").count() == 0
        # under the species, apart from them
        assert _top_y(page, "#unidentified_material") > _top_y(page, "#taxon_table tbody tr:last-child") + 20
        assert page.locator("#unidentified_table input[type=checkbox]").count() == 0, "unidentified material can be ticked as a species"
        assert _unexpected(page.errors) == [], page.errors
        assert _indet_follow(page, "#unidentified_show") == 50
        q = parse_qs(urlsplit(page.url).query)
        assert q.get("species") == ["(indet)"] and q.get("genus") == ["Lioponera"] and q.get("resultRank") == ["specimen"], page.url
        _goto(page, INDET_A + INDET_LIST)
        assert _indet_follow(page, "#unidentified_table a.tt_unidentified_specimens") == 50
        _goto(page, INDET_A + INDET_LIST)
        assert _indet_follow(page, "#unidentified_table a.tt_unidentified_imaged") == 4
        # item 2: the specimens of the search are all its specimens
        _goto(page, INDET_A + "&resultRank=specimen&output=list")
        assert _red_total(page) == 220
    finally:
        page.close()


def test_indet_is_out_of_one_per_species_and_in_all_specimens(desktop):
    """View images of the same search: One per species has the three species with images and no "(indet)" row; All
    specimens has the 14 imaged specimens, the 4 "(indet)" among them; both say the unidentified material apart."""
    page = _indet_species_list(desktop, INDET_A, 220)
    try:
        _goto(page, INDET_A + "&output=viewImages&one=1")
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        assert _indet_text(page, "#result_count") == "3 taxa with images · One specimen per taxon"
        # View images offers the unidentified material that has an image, and says how many (24 Dec 2026)
        assert _indet_text(page, "#result_count_more") == "50 specimens identified only to genus, 4 of them with images: show the 4 with images"
        shown = page.locator(LIST_ROWS).all_inner_texts()
        assert len(shown) == 3 and not any("(indet)" in t for t in shown), shown
        _goto(page, INDET_A + "&output=viewImages&one=0")
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        assert _indet_text(page, "#result_count").startswith("3 taxa with images · 14 specimens with images")
        shown = page.locator(LIST_ROWS).all_inner_texts()
        assert len(shown) == 14 and sum(1 for t in shown if "(indet)" in t) == 4, [t[:40] for t in shown]
        assert _unexpected(page.errors) == [], page.errors
        assert _indet_follow(page, "#unidentified_show") == 4, "the link of View images lists the 4 with images (24 Dec 2026)"
    finally:
        page.close()


def test_a_result_with_only_indet_specimens_shows_them_and_says_so(desktop):
    """37 specimens, all "(indet)", 12 imaged: the Species list says "0 species ... All 37 are identified only to
    genus." and lists the name; View images opens with the 12 imaged specimens; One per species, asked for, says the
    same sentence with a link to All specimens, never "no results" or an empty gallery; Compare images shows them."""
    line = "0 taxa · 37 specimens · 12 imaged specimens. All 37 are identified only to genus."
    page = _indet_species_list(desktop, INDET_B, 37)
    try:
        assert _indet_text(page, "#result_count") == line
        assert page.locator("#result_count_more").count() == 0
        assert not page.locator("#taxon_table").is_visible(), "an empty table of species is shown"
        assert _indet_rows(page, "unidentified_table") == [["Parasyscia (indet)", "genus", "37", "12"]]
        assert page.locator("#search_no_results").count() == 0
        assert _unexpected(page.errors) == [], page.errors
        assert _indet_follow(page, "#unidentified_table a.tt_unidentified_imaged") == 12
        # View images, as the tool bar opens it: the 12 imaged specimens
        _goto(page, INDET_B + "&output=viewImages")
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator(LIST_ROWS).count() == 12
        assert _indet_text(page, "#result_count") == line
        # One per species, chosen: the sentence and the way to the specimens
        _goto(page, INDET_B + "&output=viewImages&one=1")
        page.wait_for_timeout(SETTLE_MS)
        assert _indet_text(page, "#search_nothing") == line
        assert "No specimens match" not in page.content() and "has images." not in _indet_text(page, "#search_nothing")
        assert page.locator("#ci_show_all_link").inner_text().strip() == "Show all specimens"
        assert not page.locator("#compare_images").is_visible(), "an empty gallery is shown under the sentence"
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#ci_show_all_link")
        assert parse_qs(urlsplit(page.url).query).get("one") == ["0"], page.url
        page.wait_for_selector(LIST_ROWS)
        assert page.locator(LIST_ROWS).count() == 12
        # Compare images: the specimens are compared
        _goto(page, INDET_B + "&output=compareImages")
        page.wait_for_selector("#compare_images .ci_column")
        page.wait_for_timeout(SETTLE_MS)
        assert _indet_text(page, "#result_count").startswith("37 specimens · 12 ")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_subfamily_only_family_only_and_names_not_recognized_have_their_own_rows(desktop):
    """A search with a species, an "(indet)", a specimen identified only to subfamily, one only to family, an
    unrecognized and an unidentifiable name: one species; "identified to genus or higher" for the mixed ranks; the
    names not recognized on their own part of the line and in their own section; every row's link finds its
    specimens; a list by genus counts no placeholder as a genus."""
    page = _indet_species_list(desktop, INDET_C, 7)
    try:
        assert _indet_text(page, "#result_count") == "1 taxon (1 species) · 7 specimens · 3 imaged specimens"
        assert _indet_text(page, "#result_count_more") == ("1 taxon with images · 3 specimens identified to genus or higher (1 imaged): show them"
                                                          " · 2 unidentifiable or unrecognized names (2 specimens, 1 imaged): listed below")
        assert [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()] == ["Ooceraea biroi"]
        assert _indet_rows(page, "unidentified_table") == [["Ooceraea (indet)", "genus", "1", "0"], ["Dorylinae (indet)", "subfamily", "1", "1"],
                                                           ["Formicidae (indet)", "family", "1", "0"]]
        assert _indet_rows(page, "not_recognized_table") == [["Ooceraea dubia", "unidentifiable", "1", "1"], ["Ooceraea notinantcat", "unrecognized", "1", "0"]]
        assert _top_y(page, "#names_not_recognized") > _top_y(page, "#unidentified_material") > _top_y(page, "#taxon_table")
        assert page.locator("#not_recognized_show").get_attribute("href") == "#names_not_recognized"
        hrefs = page.locator("#unidentified_table a.tt_unidentified_specimens, #not_recognized_table a.tt_not_recognized_specimens").evaluate_all("els => els.map(e => e.href)")
        assert len(hrefs) == 5, hrefs
        assert _indet_follow(page, "#unidentified_show") == 3
        for href in hrefs:
            _goto(page, href[len(BASE_URL):] if href.startswith(BASE_URL) else href)
            assert _red_total(page) == 1, href
        _goto(page, INDET_C + "&resultRank=genus&output=list")
        assert _indet_text(page, "#result_count").startswith("1 genus · 7 specimens"), _indet_text(page, "#result_count")
        assert [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()] == ["Ooceraea"]
    finally:
        page.close()


def test_indet_species_list_fits_a_phone(phone):
    """The two count lines and the sections under the species fit a phone's screen."""
    for search, specimens in ((INDET_A, 220), (INDET_C, 7)):
        page = _indet_species_list(phone, search, specimens)
        try:
            _assert_fits(page, search + INDET_LIST, "the Species list with unidentified material")
            assert page.locator("#unidentified_material").is_visible()
        finally:
            page.close()


# The audit rows of the general rule of taxonomic counts, part A: search (Brian Fisher, 23 Dec 2026, 15:10: "Fix eight
# of the nine rows and leave one. Class 2, and this is my yes."). The searches are those of collections AUDITFX-D and
# AUDITFX-E of tools/localsite/indet-fixture.sql; a server without them skips.

AUDIT_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true"
AUDIT_D = AUDIT_SEARCH + "&collectionCodeSearchType=equals&collectionCode=AUDITFX-D"   # ants, and specimens of two other families
AUDIT_D_ANY = AUDIT_D + "&family="                                                     # the Family box cleared
AUDIT_D_CRICKETS = AUDIT_D + "&family=gryllidae&familySearchType=equals"
AUDIT_E = RED_SEARCH + "&collectionCodeSearchType=equals&collectionCode=AUDITFX-E"     # ten species, an "(indet)", an unrecognized name
OTHER_FAMILIES_PART = "4 specimens in other families (not ants; 1 imaged)"
ONLY_CRICKETS_LINE = "0 taxa · 3 specimens · 1 imaged specimen. All 3 are in another family (not ants)."


def test_audit_indet_does_not_count_toward_the_ten_species_of_compare_images(desktop):
    """Item 1: ten species with images, an "(indet)" and an unrecognized name: Compare images compares them, twelve
    columns, without its chooser ("Compare images shows up to 10 species": only species count toward the 10)."""
    page = _indet_species_list(desktop, AUDIT_E, 12)
    try:
        assert _indet_text(page, "#result_count").startswith("10 taxa (10 species) · 12 specimens")
        _goto(page, AUDIT_E + "&output=compareImages")
        page.wait_for_selector("#compare_images .ci_column")
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator("#ci_chooser").count() == 0, "ten species and an \"(indet)\" are sent to the chooser"
        names = [t.strip() for t in page.locator("#compare_images .ci_column .ci_head a").all_inner_texts()]
        assert len(names) == 12 and any("(indet)" in n for n in names), names
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


AUDIT_CODES = ["indetfx-a-lioponera-longitarsus-001", "indetfx-a-lioponera-vespula-001", "indetfx-a-lioponera-mg001-001",
               "indetfx-c-ooceraea-biroi-001", "indetfx-e-eusphinctus-e01-001", "indetfx-a-lioponera-indet-001"]


def test_audit_a_pasted_code_list_counts_species_only_and_says_indet_apart(desktop):
    """Item 2: six codes pasted, five species and one "(indet)" specimen, all imaged: "6 codes pasted. 6 specimens
    with images · 5 species · 1 specimen identified only to genus."; the "(indet)" specimen stays in the list."""
    page = desktop.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    try:
        _goto(page, CODES_SEARCH + "%0D%0A".join(AUDIT_CODES) + "&output=viewImages")
        page.wait_for_timeout(SETTLE_MS)
        if page.locator(LIST_ROWS).count() == 0 or _list_codes(page) != AUDIT_CODES:
            pytest.skip("the specimens of tools/localsite/indet-fixture.sql are not on this server")
        assert _indet_text(page, "#result_count") == ("6 codes pasted. 6 specimens with images · 5 taxa · 1 specimen identified only to genus."
                                                      " In the order of your list.")
        shown = page.locator(LIST_ROWS).all_inner_texts()
        assert len(shown) == 6 and "(indet)" in shown[-1], [t[:40] for t in shown]
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_audit_list_by_genus_counts_valid_genera_and_shows_unrecognized_genera_apart(desktop):
    """Item 3: the list by genus of a search with a genus AntCat does not know ("Notagenus", 2 specimens, 1 imaged):
    it is not among the genera or in their count, and is listed under them with its specimens, a link to them."""
    page = _indet_species_list(desktop, AUDIT_D + "&family=formicidae&familySearchType=equals", 4)
    try:
        _goto(page, AUDIT_D + "&family=formicidae&familySearchType=equals&resultRank=genus&output=list")
        assert _indet_text(page, "#result_count").startswith("1 genus · 4 specimens"), _indet_text(page, "#result_count")
        assert [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()] == ["Ooceraea"]
        assert _indet_text(page, "#result_count_more") == "1 unrecognized genus name (2 specimens, 1 imaged): listed below"
        assert page.locator("#genera_apart h2").inner_text().strip() == "Unrecognized genus names"
        assert _indet_rows(page, "genera_apart_table") == [["Notagenus", "unrecognized", "2", "1"]]
        assert page.locator("#genera_apart_show").get_attribute("href") == "#genera_apart"
        assert _top_y(page, "#genera_apart") > _top_y(page, "#taxon_table tbody tr:last-child") + 20
        assert _unexpected(page.errors) == [], page.errors
        assert _indet_follow(page, "#genera_apart_table a.tt_genus_apart_specimens") == 2
        # with the Family box cleared: both parts, each with its section
        _goto(page, AUDIT_D_ANY + "&resultRank=genus&output=list")
        assert _indet_text(page, "#result_count_more") == ("1 unrecognized genus name (2 specimens, 1 imaged): listed below · "
                                                           + OTHER_FAMILIES_PART + ": listed below")
        assert _top_y(page, "#other_families") > _top_y(page, "#genera_apart")
    finally:
        page.close()


def test_audit_field_guide_says_of_n_species_with_the_number_of_the_species_list(desktop):
    """Item 5: the field guide of a search says "N valid species of M species" (it said "of M names"), M the number
    of species of the Species list; All specimen names, the default since 27 Dec 2026: "M species"."""
    for search, specimens in ((INDET_A, 220), (AUDIT_E, 12)):
        page = _indet_species_list(desktop, search, specimens)
        try:
            species = _first_number(_indet_text(page, "#result_count"), r"^([\d,]+) tax(?:a|on)")
            _goto(page, search + "&output=fieldGuide&namesView=valid")
            line = _indet_text(page, "#fg_counts")
            assert "names" not in line.split("Choose")[0], line
            m = re.match(r"[\d,]+ valid species( of ([\d,]+) tax(?:a|on))?", line)
            assert m, line
            if m.group(2):
                assert int(m.group(2).replace(",", "")) == species, f"Field guide: {line!r}; the Species list has {species} species"
            _goto(page, search + "&output=fieldGuide")
            line = _indet_text(page, "#fg_counts")
            assert _first_number(line, r"^([\d,]+) tax(?:a|on)") == species, f"Field guide, All specimen names: {line!r}; the Species list has {species} species"
            assert _unexpected(page.errors) == [], page.errors
        finally:
            page.close()


def test_audit_an_indet_row_leads_to_its_specimens_map_images_and_download(desktop):
    """Item 7: an "(indet)" row is not ticked like a species (its name is not one name AntWeb can search for among
    species, and it stays out of the Compare images chooser); its links do the job. The section says so; the number
    of specimens opens those 50 specimens, where the tool bar's Map, View images and Download are of those 50 alone;
    View images there shows the 4 imaged ones; the Imaged number opens those 4."""
    page = _indet_species_list(desktop, INDET_A, 220)
    try:
        note = _indet_text(page, "#unidentified_material .tt_apart_note")
        assert "A number opens those specimens, where Map, View images and Download work on them alone." in note, note
        assert page.locator("#unidentified_table input[type=checkbox]").count() == 0
        assert _indet_follow(page, "#unidentified_table a.tt_unidentified_specimens") == 50
        for button, output in (("#tb_map", "mapSpecimen"), ("#tb_view_images", "viewImages"), ("#tb_download", "download"), ("#tb_list", "list")):
            q = parse_qs(urlsplit(page.locator(button).get_attribute("href")).query)
            assert q.get("output") == [output] and q.get("genus", [""])[0].lower() == "lioponera" and q.get("species") == ["(indet)"], (button, q)
        _goto(page, page.locator("#tb_view_images").get_attribute("href").replace(BASE_URL, ""))
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        shown = page.locator(LIST_ROWS).all_inner_texts()
        assert len(shown) == 4 and all("(indet)" in t for t in shown), [t[:40] for t in shown]
        _goto(page, INDET_A + INDET_LIST)
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.locator("#unidentified_table a.tt_unidentified_specimens").first.click()
        with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
            page.click("#tb_map")
        page.wait_for_timeout(SETTLE_MS)
        assert "Lioponera" in _indet_text(page, "#page_contents") and page.locator("#search_no_results").count() == 0
        assert _unexpected(page.errors) == [], page.errors
        _goto(page, INDET_A + INDET_LIST)
        assert _indet_follow(page, "#unidentified_table a.tt_unidentified_imaged") == 4
        # the chooser of Compare images: species only
        _goto(page, AUDIT_E + "&output=compareImages")
        page.wait_for_selector("#compare_images .ci_column")
        assert page.locator("#ci_chooser").count() == 0
    finally:
        page.close()


def test_audit_non_ants_are_said_apart_and_never_called_unrecognized_names(desktop):
    """Item 4: Teleogryllus and Pristocera are not ants and are stored with the status "unrecognized". A search with
    the Family box cleared says them apart ("N specimens in other families (not ants)"), lists them with their
    family under the species, every number a link to those specimens, and does not call them unrecognized names or
    unidentified material; the unrecognized name of an ant stays where it was."""
    page = _indet_species_list(desktop, AUDIT_D_ANY, 8)
    try:
        assert _indet_text(page, "#result_count") == "1 taxon (1 species) · 8 specimens · 3 imaged specimens"
        assert _indet_text(page, "#result_count_more") == ("1 taxon with images · 1 unrecognized name (2 specimens, 1 imaged): listed below · "
                                                           + OTHER_FAMILIES_PART + ": listed below")
        assert [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()] == ["Ooceraea biroi"]
        assert _indet_rows(page, "not_recognized_table") == [["Notagenus xyz", "unrecognized", "2", "1"]]
        assert _indet_rows(page, "other_families_table") == [["Pristocera sp1", "Bethylidae", "1", "0"], ["Teleogryllus (indet)", "Gryllidae", "3", "1"]]
        assert page.locator("#other_families h2").inner_text().strip() == "Other families (not ants)"
        assert page.locator("#unidentified_material").count() == 0, "a cricket is listed as unidentified material of the ants"
        assert page.locator("#other_families_show").get_attribute("href") == "#other_families"
        assert _top_y(page, "#other_families") > _top_y(page, "#names_not_recognized") > _top_y(page, "#taxon_table")
        assert _unexpected(page.errors) == [], page.errors
        # still shown: every number leads to those specimens, by specimen
        hrefs = page.locator("#other_families_table a.tt_other_family_specimens").evaluate_all("els => els.map(e => e.href)")
        assert len(hrefs) == 2, hrefs
        for href, specimens in zip(hrefs, (1, 3)):
            _goto(page, href[len(BASE_URL):] if href.startswith(BASE_URL) else href)
            assert _red_total(page) == specimens, href
        _goto(page, AUDIT_D_ANY + INDET_LIST)
        assert _indet_follow(page, "#other_families_table a.tt_other_family_imaged") == 1
        # the list by genus: the genera are the ants'; the others are listed apart there too
        _goto(page, AUDIT_D_ANY + "&resultRank=genus&output=list")
        genera = [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()]
        assert "Teleogryllus" not in genera and "Pristocera" not in genera, genera
        assert OTHER_FAMILIES_PART in _indet_text(page, "#result_count_more")
        assert len(_indet_rows(page, "other_families_table")) == 2
        # View images of all specimens: the imaged cricket is a row, and the line under the count says what it is
        _goto(page, AUDIT_D_ANY + "&output=viewImages&one=0")
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        shown = page.locator(LIST_ROWS).all_inner_texts()
        assert len(shown) == 3 and sum(1 for t in shown if "Teleogryllus" in t) == 1, [t[:40] for t in shown]
        assert _indet_text(page, "#other_families_count") == OTHER_FAMILIES_PART
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_audit_a_search_for_another_family_says_they_are_not_ants_and_shows_them(desktop):
    """Item 4: Family = Gryllidae finds three crickets, one imaged: "0 species ... All 3 are in another family (not
    ants)." on the Species list and on View images, the name listed with its family, the images shown; never
    "unrecognized names", "identified only to genus" or "no results"."""
    page = _indet_species_list(desktop, AUDIT_D_CRICKETS, 3)
    try:
        assert _indet_text(page, "#result_count") == ONLY_CRICKETS_LINE
        assert page.locator("#result_count_more").count() == 0
        assert _indet_rows(page, "other_families_table") == [["Teleogryllus (indet)", "Gryllidae", "3", "1"]]
        assert page.locator("#unidentified_material").count() == 0 and page.locator("#names_not_recognized").count() == 0
        assert page.locator("#search_no_results").count() == 0
        assert not page.locator("#taxon_table").is_visible(), "an empty table of species is shown"
        assert _unexpected(page.errors) == [], page.errors
        _goto(page, AUDIT_D_CRICKETS + "&output=viewImages")
        page.wait_for_selector(LIST_ROWS)
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator(LIST_ROWS).count() == 1
        assert _indet_text(page, "#result_count") == ONLY_CRICKETS_LINE
        _goto(page, AUDIT_D_CRICKETS + "&resultRank=specimen&output=list")
        assert _red_total(page) == 3
    finally:
        page.close()


def test_audit_species_list_with_other_families_fits_a_phone(phone):
    """The line and the section of other families fit a phone's screen."""
    page = _indet_species_list(phone, AUDIT_D_ANY, 8)
    try:
        _assert_fits(page, AUDIT_D_ANY + INDET_LIST, "the Species list with specimens of other families")
        assert page.locator("#other_families").is_visible()
    finally:
        page.close()


# Numbers that must agree between the views of one search (production review of 9.5.0, 23 Dec 2026; Brian Fisher: "The
# same number shown on two pages or two views must match").

def _first_number(text, pattern):
    m = re.search(pattern, text)
    assert m, text
    return int(m.group(1).replace(",", ""))


def test_species_of_a_search_is_one_number_on_every_view(desktop):
    """The species of one search (named and morphospecies; "(indet)" never): the Species list, the Map and the Field
    guide (All names) say the same number; the species with images are one number on the Species list, View images
    (both Show settings) and Compare images' One per species. A reviewer, 23 Dec 2026: "27 species (... 1 not
    identified)", Map "27 species", Field guide "10 valid species of 27 names", with one "(indet)" among the 27.
    Since the audit rows of the same day the guide says "of 26 species"."""
    search = MYSTRIUM_MADAGASCAR + "&imagesFrom=search"
    page = _open_settled(desktop, search + "&resultRank=species&output=list")
    try:
        if page.locator("#search_nothing").count():
            pytest.skip("no Mystrium of Madagascar on this server")
        species = _first_number(page.locator("#result_count").inner_text(), r"^([\d,]+) tax(?:a|on)")
        rows = [t.strip() for t in page.locator("#taxon_table tbody td.tt_name").all_inner_texts()]
        assert len(rows) == species and not any("(indet)" in r for r in rows), rows
        imaged = _first_number(page.locator("#species_with_images").inner_text(), r"^([\d,]+) tax(?:a|on) with images") if page.locator("#species_with_images").count() else 0
        _goto(page, search + "&output=mapSpecimen")
        page.wait_for_timeout(SETTLE_MS)
        line = page.locator("#map_summary").inner_text()
        if re.match(r"[\d,]+ tax(?:a|on)", line):   # a search with no coordinates has no such line
            assert _first_number(line, r"^([\d,]+) tax(?:a|on)") == species, f"Map: {line!r}; the Species list has {species} species"
        _goto(page, search + "&output=fieldGuide")
        line = page.locator("#fg_counts").inner_text()
        assert _first_number(line, r"^([\d,]+) tax(?:a|on)") == species, f"Field guide, All specimen names: {line!r}; the Species list has {species} species"
        _goto(page, search + "&output=fieldGuide&namesView=valid")
        line = page.locator("#fg_counts").inner_text()
        m = re.search(r"of ([\d,]+) tax(?:a|on)", line)
        if m:
            assert int(m.group(1).replace(",", "")) == species, f"Field guide: {line!r}; the Species list has {species} species"
        for one in ("1", "0"):
            _goto(page, search + "&output=viewImages&one=" + one)
            page.wait_for_selector(LIST_ROWS, timeout=60000)
            line = page.locator("#result_count").inner_text()
            assert _first_number(line, r"^([\d,]+) tax(?:a|on) with images") == imaged, f"View images one={one}: {line!r}; the Species list has {imaged} species with images"
        _goto(page, search + "&output=compareImages#view=all&caste=all&one=1")
        page.reload(wait_until="domcontentloaded")
        page.wait_for_timeout(SETTLE_MS)
        line = page.locator("#result_count").inner_text()
        assert _first_number(line, r"([\d,]+) tax(?:a|on) with images") == imaged, f"Compare images: {line!r}; the Species list has {imaged} species with images"
    finally:
        page.close()


def test_view_images_show_switch_keeps_from_and_both_count_the_same_species(desktop):
    """Production review of 9.5.0: View images of one search said "140 species with images" under One per species and
    "122" under All specimens, and the click on All specimens silently moved From from All of AntWeb to This search.
    The Show switch keeps From; a number counted in all of AntWeb says so; with the same From the two N are equal."""
    page = _open_settled(desktop, MYSTRIUM_MADAGASCAR + "&output=viewImages")
    try:
        if page.locator("#search_nothing").count():
            pytest.skip("no Mystrium of Madagascar on this server")
        page.wait_for_selector(LIST_ROWS, timeout=60000)
        if not page.locator("#ci_show").is_visible() or not page.locator("#ci_from").is_visible():
            pytest.skip("this search has no Show switch or no From switch on this server")
        numbers = {}
        for start in ("all", "search"):
            _goto(page, MYSTRIUM_MADAGASCAR + "&output=viewImages&one=1&imagesFrom=" + start)
            page.wait_for_selector(LIST_ROWS, timeout=60000)
            page.wait_for_timeout(SETTLE_MS)
            pressed = page.locator("#ci_from button[aria-pressed='true']").get_attribute("data-from")
            line = page.locator("#result_count").inner_text().strip()
            assert ("from all of AntWeb" in line) == (pressed == "all"), f"From is {pressed}; the line: {line!r}"
            one = _first_number(line, r"^([\d,]+) tax(?:a|on) with images")
            with page.expect_navigation(wait_until="domcontentloaded", timeout=90000):
                page.click("#ci_show_all")
            page.wait_for_selector(LIST_ROWS, timeout=60000)
            page.wait_for_timeout(SETTLE_MS)
            after = page.locator("#ci_from button[aria-pressed='true']").get_attribute("data-from")
            assert after == pressed, f"Show: All specimens moved From from {pressed} to {after}: {page.url}"
            line2 = page.locator("#result_count").inner_text().strip()
            assert ("from all of AntWeb" in line2) == (after == "all"), f"From is {after}; the line: {line2!r}"
            every = _first_number(line2, r"^([\d,]+) tax(?:a|on) with images")
            assert one == every, f"From {pressed}: One per species {one} ({line!r}), All specimens {every} ({line2!r})"
            numbers[pressed] = one
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_compare_images_column_heads_are_the_species_lists_imaged_numbers(desktop):
    """Production review of 9.5.0: Compare images gave rogeri 34, mysticum 29, voeltzkowi 24 imaged specimens, the
    Species list of the same search 33, 25, 22: the first counted in all of AntWeb, the second in the search. With
    From = This search every column head (and every number of the chooser) is the Species list's Imaged number."""
    for search in (INDET_A, MYSTRIUM_MADAGASCAR):
        page = _open_settled(desktop, search + "&imagesFrom=search&resultRank=species&output=list")
        try:
            if page.locator("#taxon_table").count() == 0:
                continue
            listed = dict(page.evaluate("""() => [...document.querySelectorAll('#taxon_table tbody tr.tt_row')].map(tr => [
                tr.querySelector('td.tt_name').textContent.replace(/\\s+/g, ' ').trim(), +tr.querySelectorAll('td.tt_n')[1].textContent.replace(/,/g, '')])"""))
            _goto(page, search + "&imagesFrom=search&output=compareImages#view=all&caste=all&one=0")
            page.reload(wait_until="domcontentloaded")
            page.wait_for_timeout(SETTLE_MS)
            if page.locator("#ci_chooser").count():
                shown = dict(page.evaluate("""() => [...document.querySelectorAll('#ci_chooser .ci_chooser_list li')].map(li => {
                    const t = li.textContent.replace(/\\s+/g, ' ').trim(), m = /^(.*) · ([\\d,]+) specimens?$/.exec(t);
                    return m ? [m[1], +m[2].replace(/,/g, '')] : [t, -1]; })"""))
            else:
                page.wait_for_selector("#compare_images .ci_column")
                shown = dict(page.evaluate("""() => [...document.querySelectorAll('#compare_images .ci_head')].map(h => {
                    const a = h.querySelector('a'), c = h.querySelector('.ci_count'), m = /([\\d,]+) imaged specimens?$/.exec(c ? c.textContent.trim() : '');
                    return [a ? a.textContent.replace(/\\s+/g, ' ').trim() : '', m ? +m[1].replace(/,/g, '') : -1]; })"""))
            assert shown, "Compare images shows no species"
            # (a head without a number: "no head, profile or dorsal image", a species shown by another view)
            wrong = {n: (k, listed.get(n)) for n, k in shown.items() if "(indet)" not in n and k >= 0 and listed.get(n) != k}
            assert not wrong, f"{search}: Compare images (From: This search) and the Species list's Imaged differ: {wrong}"
            assert "from all of AntWeb" not in page.locator("#result_count").inner_text()
        finally:
            page.close()


# All specimen names of a place's species list (Brian Fisher, 23 Dec 2026, 15:10, part B of the audit rows of the
# general rule of taxonomic counts): "the header counts species only, then says what else is listed, for example
# '120 species · 14 names identified only to genus · 2 unidentifiable or unrecognized names'. The parts must add up
# to the rows shown." Until then the header was "N Species (all specimen names)", N every row: "(indet)",
# unidentifiable and unrecognized names counted as species. The local test site gets such names from
# tools/localsite/place-names-fixture.sql; a server has its own.
ALL_NAMES_LIST = "/taxonomicPage.do?rank=species&countryName=Madagascar&statusSet=all"
ALL_NAMES_HEADER = re.compile(
    r"^[\d,]+ (taxa|taxon)( \([^)]*\))?"
    r"( · [\d,]+ unidentifiable or unrecognized names?)?"
    r"( · [\d,]+ other names?)?$")


# 27 Dec 2026 (D-728): "Move specimens identified only to genus to a separate link below the header. Include the number
# of specimen records in that link": the "(indet)" rows are on the list the link opens.
def _all_names_header(page):
    """The header of a species list in the view All specimen names: its text, its parts (id and number) and the
    rows it says it counts."""
    head = page.locator("#list-head h2.display_count")
    assert head.count() == 1, "no list header"
    text = " ".join(head.inner_text().split())
    parts = head.evaluate("h => [...h.querySelectorAll('span[data-n]')].map(s => [s.id, Number(s.dataset.n), s.textContent.trim()])")
    return text, parts, head.get_attribute("data-rows")


def test_all_specimen_names_header_counts_species_and_its_parts_add_up_to_the_rows(desktop):
    """Madagascar's species list in the view All specimen names: the header says the species first, then the names
    identified only to genus and the unidentifiable or unrecognized names; its parts add up to the rows listed (since D-728 those identified only to genus have a list of their own)."""
    page = _open_settled(desktop, ALL_NAMES_LIST)
    try:
        text, parts, said_rows = _all_names_header(page)
        assert ALL_NAMES_HEADER.match(text), text
        assert "all specimen names" not in text.lower(), text
        assert parts and parts[0][0] == "all-names-species", parts
        ids = [p[0] for p in parts]
        assert set(ids) <= {"all-names-species", "all-names-unresolved", "all-names-other"}, ids
        for part_id, n, words in parts:
            shown = re.match(r"([\d,]+) ", words)
            assert shown and int(shown.group(1).replace(",", "")) == n, (part_id, n, words)
            assert n > 0 or part_id == "all-names-species", f"a part with none is left out: {words!r}"
        rows = page.locator("div.specimen_layout").count()
        assert sum(p[1] for p in parts) == rows, f"header {text!r}: its parts add up to {sum(p[1] for p in parts)}, {rows} rows listed"
        assert said_rows is not None and int(said_rows) == rows, (said_rows, rows)
        # the specimens identified only to genus are on the list the link opens, with their number
        assert page.locator("div.specimen_layout", has_text="(indet)").count() == 0, "an (indet) row on the species list"
        link = page.locator("#unidentified-link")
        if link.count():
            said = int(link.get_attribute("data-n"))
            assert re.match(r"^[\d,]+ specimen records? identified (only to genus|to genus or higher|only to subfamily or family)$", link.inner_text().strip()), link.inner_text()
            link.click()
            page.wait_for_load_state("domcontentloaded")
            assert int(page.locator("#unidentified-records").get_attribute("data-n")) == said
            # "(indet)", and a name of its own whose status is indetermined ("Hypoponera amd_indet")
            assert page.locator("div.specimen_layout").count() == page.locator("div.specimen_layout", has_text="indet").count() > 0
        elif len(parts) == 1:
            pytest.skip("Madagascar's list has only species on this server (local test site: tools/localsite/place-names-fixture.sql)")
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_all_specimen_names_header_species_are_at_least_the_curated_list(desktop):
    """The views nest: the species of All specimen names are the Curated list and the other morphospecies; Curated
    keeps its header ("N Species (valid and curated)", N its rows)."""
    page = _open_settled(desktop, ALL_NAMES_LIST.replace("statusSet=all", "statusSet=curated"))
    try:
        head = " ".join(page.locator("#list-head h2.display_count").inner_text().split())
        m = re.match(r"^([\d,]+) tax(?:a|on)(?: \([^)]*\))?, valid and curated$", head)
        assert m, head
        curated = int(m.group(1).replace(",", ""))
        assert page.locator("div.specimen_layout").count() == curated, head
        assert page.locator("#list-head h2.display_count span[data-n]").count() == 0, "only All specimen names says parts"
    finally:
        page.close()
    page = _open_settled(desktop, ALL_NAMES_LIST)
    try:
        text, parts, _ = _all_names_header(page)
        assert parts and parts[0][0] == "all-names-species" and parts[0][1] >= curated, (text, curated)
    finally:
        page.close()


def test_not_curated_view_says_what_its_rows_are_and_unidentifiable_names_apart(desktop):
    """The view Not curated of a genus in Madagascar, reached from the genus row's Not curated number: its header's
    parts are morphospecies, "identified only to genus" and "under (an) unidentifiable or unrecognized name(s)" (until
    23 Dec 2026 unidentifiable names were in "identified only to genus" and unrecognized ones "under other names (not
    in AntCat)"); the rows under it are said as what they are, and those parts add up to the rows."""
    page = _open_settled(desktop, "/taxonomicPage.do?rank=genus&countryName=Madagascar&statusSet=curated")
    try:
        links = page.locator("a[href*='statusSet=notcurated']")
        if links.count() == 0:
            pytest.skip("no Not curated number on Madagascar's genus list on this server (not counted yet; local test site: "
                        "tools/localsite/place-names-fixture.sql)")
        hrefs = [links.nth(i).get_attribute("href") for i in range(min(links.count(), 4))]
    finally:
        page.close()
    for href in hrefs:
        page = _open_settled(desktop, href.replace(BASE_URL, "") if href.startswith(BASE_URL) else href)
        try:
            head = " ".join(page.locator("h2.display_count").first.inner_text().split())
            assert re.match(r"^[\d,]+ specimens? not curated", head), head
            assert "other names" not in head and "not in AntCat" not in head, head
            parts = head.split(" Listed: ")[0].split(": ", 1)
            for part in (parts[1].split(", ") if len(parts) == 2 else []):
                assert re.match(r"^[\d,]+ (morphospecies \([\d,]+ specimens?\)|identified only to genus"
                                r"|under (an unidentifiable or unrecognized name|unidentifiable or unrecognized names))$", part), (part, head)
            listed = page.locator("#not-curated-listed")
            assert listed.count() == 1, head
            numbers = listed.evaluate("e => [...e.querySelectorAll('span[data-n]')].map(s => Number(s.dataset.n))")
            rows = page.locator("div.specimen_layout").count()
            assert sum(numbers) == rows == int(listed.get_attribute("data-rows")), (head, numbers, rows)
            assert "Species (not curated)" not in head, head
        finally:
            page.close()


# ---- the status icon of a genus or subfamily row is the same whatever the search (24 Dec 2026) --------------------
# Brian Fisher, 24 Dec 2026: the icon of a row of a list by genus or by subfamily showed the status of one specimen of
# the result (Comoros: Camponotus red, Tetramorium "M"; Formicinae red for the Comoros and green for Madagascar). It
# is the genus's or subfamily's own status, so two searches that both find a genus show it the same icon, and the key
# under the table has an entry for every icon in the table.

ICON_SEARCHES = [RED_SEARCH, RED_SEARCH + "&country=Madagascar", RED_SEARCH + "&country=Comoros",
                 RED_SEARCH + "&country=Mayotte"]
ICON_ROWS_JS = """() => { const out = {};
    for (const tr of document.querySelectorAll('table.tt tbody tr')) {
        const img = tr.querySelector('img[title]'); const a = tr.querySelector('a[href*="description.do"]');
        if (img && a) out[a.textContent.replace(/\\s+/g, ' ').trim()] = img.getAttribute('title'); }
    return out; }"""


@pytest.mark.parametrize("rank", ["genus", "subfamily"])
def test_a_genus_or_subfamily_row_shows_the_same_icon_whatever_the_search(desktop, rank):
    seen = {}       # name -> {search: icon}
    lists = 0
    for search in ICON_SEARCHES:
        page = _open_settled(desktop, search + "&resultRank=" + rank + "&output=list")
        try:
            rows = page.evaluate(ICON_ROWS_JS)
            if not rows:
                continue
            lists += 1
            for name, icon in rows.items():
                seen.setdefault(name, {})[search.rsplit("&", 1)[-1]] = icon
            # a red icon in the table has its entry in the key, and the key has none without it
            red = [n for n, icon in rows.items() if icon.startswith("Unrecognized")]
            assert (page.locator("#tt_key_unrecognized").count() == 1) == bool(red), \
                f"{rank} list of {search}: the key's red entry does not follow the table (red rows: {red})"
        finally:
            page.close()
    if lists < 2:
        pytest.skip("fewer than two of the searches find ants on this server")
    differ = {name: icons for name, icons in seen.items() if len(set(icons.values())) > 1}
    assert not differ, f"{rank} rows whose icon changes with the search: {differ}"
    # no specimen status on a genus or subfamily row: these are statuses of a species name or of a specimen's identification
    wrong = {name: icons for name, icons in seen.items()
             if any(i.startswith(("Indetermined", "Unidentifiable")) or (rank == "subfamily" and i.startswith("Morphotaxon"))
                    for i in icons.values())}
    assert not wrong, f"{rank} rows that carry the status of a specimen's name: {wrong}"


# ---- lines that say their scope, and the phone layout of taxon pages (24 Dec 2026) --------------------------------
# Brian Fisher, 24 Dec 2026 06:52: "I think you should address these too" (the open faults of the search tools).

FAULT_MADA = RED_SEARCH + "&country=Madagascar"


def _line(page, selector):
    return re.sub(r"\s+", " ", page.locator(selector).first.inner_text()).strip() if page.locator(selector).count() else ""


@pytest.mark.parametrize("rank,many", [("genus", "genera"), ("subfamily", "subfamilies")])
def test_a_genus_or_subfamily_list_names_its_rows_in_the_hint_and_the_count_line(desktop, rank, many):
    page = _open_settled(desktop, FAULT_MADA + "&resultRank=" + rank + "&output=list")
    try:
        if page.locator("#tt_hint").count() == 0:
            pytest.skip("the search finds no ants on this server")
        assert _line(page, "#tt_hint") == f"Tick {many}, then use the buttons above to see only those.", _line(page, "#tt_hint")
        count = _line(page, "#result_count")
        for part in count.split(" · "):
            if part.endswith(("with images", "with type specimens")):
                assert re.match(r"[\d,]+ (genus|genera|subfamily|subfamilies) with ", part), \
                    f"a number without its noun on the {rank} list: {count}"
    finally:
        page.close()


def test_view_images_offers_genus_only_specimens_only_when_some_have_an_image(desktop):
    for search in (FAULT_MADA, RED_SEARCH + "&country=Comoros", INDET_A, INDET_B):
        page = _open_settled(desktop, search + "&resultRank=specimen&output=viewImages&one=1")
        try:
            text = _line(page, "#unidentified_count")
            if not text:
                continue
            m = re.fullmatch(r"([\d,]+) specimens? identified (only to (?:genus|subfamily|family)|to genus or higher), ([\d,]+) of them with images", text)
            assert m and int(m.group(3).replace(",", "")) > 0, f"View images of {search}: {text}"
            link = _line(page, "#unidentified_show")
            # a link only when one search finds them all (every one of them "(indet)"): Comoros and Madagascar have
            # several epithets among theirs and no link, the genus Lioponera has one
            assert re.fullmatch(r"show the [\d,]+ with images|show it" + ("" if search == INDET_A else "|"), link), f"View images of {search}: the link says {link!r}"
        finally:
            page.close()


def test_the_map_names_the_specimens_identified_only_to_genus(desktop):
    species = _open_settled(desktop, FAULT_MADA + INDET_LIST)
    try:
        apart = re.match(r"([\d,]+) specimens? identified only to (genus|subfamily|family)", _line(species, "#unidentified_count"))
    finally:
        species.close()
    if not apart:
        pytest.skip("the search has no specimens identified only to genus on this server")
    page = _open_settled(desktop, FAULT_MADA + "&resultRank=specimen&output=mapSpecimen")
    try:
        body = re.sub(r"\s+", " ", page.locator("body").inner_text())
        n = apart.group(1)
        assert re.search(rf"\b{n} of the specimens (is|are) identified only to {apart.group(2)}\.", body), \
            f"the map does not say the {n} specimens identified only to {apart.group(2)}"
    finally:
        page.close()


def test_the_specimens_line_gives_the_searchs_number_with_images(desktop):
    page = _open_settled(desktop, RED_SEARCH + "&resultRank=specimen&output=list")
    try:
        text = _line(page, "#result_count")
        assert "of these with images" not in text, f"a number of the rows shown that does not say so: {text}"
        if "shown" in text:      # more than one page: the number is the search's, or says that it is of the rows shown
            assert re.search(r"specimens · [\d,]+ with images · |of the [\d,]+ shown with images$|^[\d,]+ specimens · [\d,]+\u2013[\d,]+ shown$", text), text
    finally:
        page.close()


def test_one_per_species_from_all_of_antweb_also_gives_the_searchs_number(desktop):
    page = _open_settled(desktop, FAULT_MADA + "&resultRank=specimen&output=viewImages&one=1")
    try:
        text = _line(page, "#result_count")
        if "from all of AntWeb" not in text:
            pytest.skip("One per species does not count from all of AntWeb here: " + text)
        assert re.search(r"from all of AntWeb · One specimen per taxon · ([\d,]+|none) with images from this search( · [\d,]+–[\d,]+ shown)?$", text), text
    finally:
        page.close()


def test_a_taxon_page_shows_its_image_and_map_before_its_text_on_a_phone(phone, desktop):
    path = "/description.do?genus=mystrium&rank=genus"
    boxes = """() => { const b = s => { const e = document.querySelector(s); return e ? e.getBoundingClientRect() : null; };
        const l = b('#page_data > .left'), r = b('#page_data > #overview_data');
        return l && r ? {left: [l.top, l.bottom, l.left], right: [r.top, r.bottom, r.left]} : null; }"""
    page = _open_settled(phone, path)
    try:
        at = page.evaluate(boxes)
        if not at:
            pytest.skip("the taxon page has no two columns on this server")
        assert at["left"][1] <= at["right"][0] + 1, f"phone: the image and map column is not above the text: {at}"
        _assert_fits(page, path, "at 390 px")
    finally:
        page.close()
    page = _open_settled(desktop, path)       # the desktop layout of #528 is unchanged: two columns side by side
    try:
        at = page.evaluate(boxes)
        assert at and abs(at["left"][0] - at["right"][0]) < 40 and at["left"][2] != at["right"][2], f"desktop: the columns are not side by side: {at}"
    finally:
        page.close()


def test_download_this_table_stays_beside_the_first_count_line_on_a_phone(phone):
    path = FAULT_MADA + INDET_LIST
    page = _open_settled(phone, path)
    try:
        at = page.evaluate("""() => { const b = s => { const e = document.querySelector(s); return e ? e.getBoundingClientRect() : null; };
            const c = b('#result_count'), d = b('#tb_download_table'), m = b('#result_count_more');
            return c && d ? {count: [c.top, c.bottom], link: [d.top, d.bottom, d.height], more: m ? m.top : null} : null; }""")
        if not at:
            pytest.skip("the search finds no ants on this server")
        assert at["link"][0] < at["count"][1], f"Download this table is not beside the count line: {at}"
        assert at["more"] is None or at["link"][1] <= at["more"] + 1, f"Download this table sits between the two count lines: {at}"
        assert at["link"][2] < 30, f"Download this table wraps: {at}"
        _assert_fits(page, path, "at 390 px")
    finally:
        page.close()



def test_view_images_shows_one_caste_and_the_searched_line_opens_its_pages(desktop):
    """D-699 (Brian Fisher, 25 Dec 2026): a caste on View images, and the way from the images back to the species page."""
    page = _open_settled(desktop, _SEARCH_22 + "&genus=Mystrium&genusSearchType=equals&species=rogeri&speciesSearchType=equals&output=viewImages&one=0")
    try:
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        links = page.locator("#search_summary_text a").evaluate_all("els => els.map(e => [e.textContent, e.getAttribute('href')])")
        assert [t for t, _ in links] == ["Mystrium", "rogeri"], links
        assert links[1][1].endswith("description.do?genus=mystrium&species=rogeri&rank=species"), links
        assert page.locator("#ci_castes button[aria-pressed='true']").get_attribute("data-caste") == "all"
        button = page.locator("#ci_castes button[data-caste='queen']")
        if button.count() == 0:
            pytest.skip("no imaged queen on this server")
        number = button.locator(".ci_n").inner_text().replace(",", "")
        with page.expect_navigation():
            button.click()
        page.wait_for_selector("#compare_images .ci_srow:not(.ci_shead)")
        assert "viewCaste=queen" in page.url and "one=0" in page.url, page.url
        assert page.locator("#ci_castes button[aria-pressed='true']").get_attribute("data-caste") == "queen"
        assert page.locator("#compare_images .ci_srow:not(.ci_shead)").count() == min(int(number), 300)
        assert re.search(r"· " + number + r" queens? with images", page.locator("#result_count").inner_text()), page.locator("#result_count").inner_text()
        with page.expect_navigation():      # All is the page as it opened
            page.click("#ci_castes button[data-caste='all']")
        assert "viewCaste" not in page.url, page.url
        with page.expect_navigation():
            page.click("#search_summary_text a:last-child")
        assert "description.do" in page.url and "rogeri" in page.inner_text("body"), page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_something_amiss_opens_the_form_as_a_report_and_the_button_as_before(desktop):
    """Brian Fisher, 2026-12-29 (D-743): "See something amiss? Let us know." opens the feedback form, not the mail
    program: as a report (no "was this useful", the words are required). The Feedback button of the same page still
    asks whether the page was useful."""
    page = _open_settled(desktop, SPECIMEN_VIEWS["overview"])
    try:
        link = page.locator("a.amiss-report")
        assert link.count() == 1 and link.inner_text().strip() == "See something amiss? Let us know."
        link.click()
        page.wait_for_selector("#fb_dialog[open]", timeout=10000)
        got = page.evaluate("""() => ({title: document.getElementById('fb_title').textContent,
            useful: getComputedStyle(document.getElementById('fb_useful')).display,
            err: document.getElementById('fb_err').checked, required: document.getElementById('fb_comment').required,
            code: document.getElementById('fb_pageCode').value, path: document.getElementById('fb_page').value,
            here: location.pathname})""")
        assert got["title"] == "What is amiss on this page?", got
        assert got["useful"] == "none" and got["err"] and got["required"], got
        assert got["code"] == SPECIMEN_CODE and got["path"] == got["here"], got
        page.locator("#fb_cancel").click()
        page.locator("#fb_open").click()
        page.wait_for_selector("#fb_dialog[open]", timeout=10000)
        again = page.evaluate("""() => ({title: document.getElementById('fb_title').textContent,
            useful: getComputedStyle(document.getElementById('fb_useful')).display,
            err: document.getElementById('fb_err').checked, required: document.getElementById('fb_comment').required})""")
        assert again == {"title": "Was this page useful?", "useful": "flex", "err": False, "required": False}, again
        # after an answer the form is kept, so the link works a second time on the same page (the review of #560)
        ok = page.evaluate("""() => { const f = document.getElementById('fb_form');
            return !!f && !!document.getElementById('fb_title') && !!document.getElementById('fb_done'); }""")
        assert ok, "the form or its thank-you part is missing"
    finally:
        page.close()


def test_a_place_page_opens_the_form_from_its_page_controls_and_cites_itself(desktop):
    """Brian Fisher, 2026-12-29: Feedback, See something amiss and Cite this page on every public data page. The button
    beside Cite this page opens the form, which knows the place; a page without citation fields cites its address."""
    page = _open_settled(desktop, "/country.do?name=Comoros")
    try:
        assert not page.locator("#fb_open").is_visible(), "a second Feedback button"
        page.locator("#page_tools .fb-open").click()
        page.wait_for_selector("#fb_dialog[open]", timeout=10000)
        assert page.locator("#fb_title").inner_text() == "Was this page useful?"
        assert page.input_value("#fb_pageCode").startswith("Comoros"), page.input_value("#fb_pageCode")
        page.locator("#fb_cancel").click()
        page.locator("a.amiss-report").click()
        page.wait_for_selector("#fb_dialog[open]", timeout=10000)
        assert page.locator("#fb_title").inner_text() == "What is amiss on this page?"
    finally:
        page.close()
    page = _open_settled(desktop, "/countries.do")
    try:
        page.locator("#cite").click()
        assert page.locator("#cite_web").inner_text().endswith("/countries.do"), page.locator("#cite_web").inner_text()
    finally:
        page.close()
