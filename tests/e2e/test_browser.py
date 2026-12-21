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
     colour other than the body text) with at least 4.5:1 contrast, and the World Ant Collections box
     has its button and the six museum links.

Read-only: pages are opened and the search boxes typed into, nothing is submitted.
Skipped when Playwright is not installed (pip install -r requirements.txt;
python -m playwright install chromium).

Environment (set by the workflow's staging tunnel step):
  ANTWEB_BROWSER_HOST_RULES          Chromium --host-resolver-rules, e.g. "MAP staging.antweb.org 127.0.0.1"
  ANTWEB_BROWSER_IGNORE_HTTPS_ERRORS 1 = accept the staging origin certificate (Chromium does not read
                                     REQUESTS_CA_BUNDLE); never honoured for production.
"""
import os
import re
from dataclasses import dataclass, field
from urllib.parse import parse_qs, urlsplit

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
# must have at least 4.5:1 contrast against black (WCAG AA). The World Ant Collections box has a
# button-style link and links to the six museum pages. The slideshow (image links) is left out.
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
MUSEUMS = ("basel", "berlin", "copenhagen", "geneva", "genoa", "oxford")


@pytest.mark.parametrize("where", ["desktop", "phone"])
def test_home_page_links_look_like_links(request, where):
    ctx = request.getfixturevalue(where)
    page = _open_settled(ctx, "/")
    try:
        links = page.evaluate(HOME_LINKS_JS)
        assert len(links) >= 15, f"only {len(links)} text links found on the home page"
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
        button = page.locator("#home_lower a.home_button", has_text="See the World Ant Collections")
        assert button.is_visible(), f"{where}: no World Ant Collections button"
        assert button.get_attribute("href").endswith("/worldants.do")
        for m in MUSEUMS:
            link = page.locator(f"#promo_container a[href$='/{m}.do']")
            assert link.count() == 1 and link.first.is_visible(), f"{where}: no visible link to /{m}.do"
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


# h. sorting a search result keeps the search (2026-10-26) ------------------------------------

SORT_SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
               "&genus=Mystrium&resultRank=specimen")


def _showing(page) -> str:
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
        assert "Not enough search criteria" not in body and "Invalid searchType" not in body, page.url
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
        assert "Invalid searchType" not in body, page.url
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
        # the switches say how many images (views) or specimens (castes) each choice has; an empty one cannot be chosen
        labels = page.locator("#ci_views button").all_inner_texts()
        assert len(labels) == 4 and all(re.search(r"(Head|Profile|Dorsal|All three)\s+[\d,]+", t) for t in labels), labels
        page.click("#ci_views button[data-view='p']")
        profiles = page.locator("#compare_images .ci_tile img")
        assert profiles.count() > 0
        assert all("_p_" in src for src in profiles.evaluate_all("els => els.map(e => e.getAttribute('src') || e.dataset.src)"))
        assert "view=p" in page.evaluate("location.hash")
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
        page.wait_for_selector(".antweb_map_legend", timeout=20000)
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
        if got is None and "is not in the AntWeb database" in page.content():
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
    for path in (f"/specimen.do?name={code}", f"/specimenImages.do?name={code}", f"/bigMap.do?specimen={code}"):
        page = _open_settled(desktop, path)
        try:
            if page.locator("#specimen_tabs").count() == 0:
                pytest.skip(f"{code}: no such specimen on this server")
            if page.locator("#type_badge").count() == 0:
                assert "specimen.do" not in path or "Type status" not in page.content(), f"{path}: type status without the badge"
                pytest.skip(f"{code} has no type status on this server")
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
            const amiss = document.getElementById('amiss-email');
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
    for path, title in (("/collection.do?name=ANTC2113", "Collection ANTC2113 - AntWeb"), ("/locality.do?code=Ngerimel", "Locality ")):
        page = _open_settled(desktop, path)
        try:
            if page.locator("#overview_data").count() == 0:
                continue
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
