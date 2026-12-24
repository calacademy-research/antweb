"""Layout faults a review of the live site found on 24 Dec 2026: content or a control hidden, cut, overlapping or
broken in the middle of a word, on a phone (390 px) and on a computer. Measured in a real browser, with
test_browser.py's fixtures: boxes inside their column, one row where one row is meant, the map before the text.

  4.  Compare images: a tile's chips (picked or suggested, in this search, the type) stay inside their own column;
      the red type chip ran into the next column and looked like that species' type.
  5.  Home page on a phone: the strip of subfamilies shows three of them and no arrows: it says there are more.
  7.  Classic search form: the bar "Show results as" that stays at the bottom of the window is one row, on a phone
      (it was three rows, a fifth of the screen, over the fields) and on a computer (two rows).
  8.  Place pages and the specimen page on a phone: the map comes before the text, not after all of it.
  11. Compare images on a phone: the caste buttons stay on one row ("All" dropped alone to a second row).
  19. Place pages on a phone: a name or a number of the bar charts is not broken in the middle
      ("Amblyoponina / e", "102,25 / 8").
  21. Classic search form on a computer: the heading does not lie on the notice box under it.

Where the fault needs data the test site may not have (three chips on one tile, four castes with large counts, a
long subfamily name), the test writes that text into the page it has opened, with the page's own classes, and
measures the boxes. Anonymous and read-only: pages are opened, nothing is submitted.
"""
import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

from test_browser import playwright, browser, desktop, phone, _open_settled, COMPARE_IMAGES  # noqa: E402,F401  (fixtures)

CLASSIC_FORM = "/advSearch.do"
PLACE = "/country.do?name=Comoros"
MUSEUM = "/museum.do?code=CASC"       # a place page with bar charts
SPECIMEN = "/specimen.do?name=casent0103190"   # test_browser.py's specimen page


# 4. Compare images: chips inside their column ----------------------------------------------------------------

CHIPS_JS = """() => {
    const cols = [...document.querySelectorAll('#compare_images .ci_column')];
    if (cols.length < 2) return { columns: cols.length };
    const first = cols[0].querySelector('figcaption .ci_bit');
    if (!first) return { columns: cols.length, noCaption: true };
    // the worst case of the page's own script: three chips before the code
    first.querySelectorAll('.ci_picked, .ci_suggested, .ci_insearch, .ci_type').forEach(e => e.remove());
    [['ci_type', 'holotype'], ['ci_insearch', 'in this search'], ['ci_suggested', 'suggested']].forEach(c => {
        const s = document.createElement('span'); s.className = c[0]; s.textContent = c[1]; first.insertBefore(s, first.firstChild); });
    const edge = cols[0].getBoundingClientRect().right;
    return { columns: cols.length, column: Math.round(cols[0].getBoundingClientRect().width),
             over: [...first.querySelectorAll('span, a')].map(e => [e.className || 'code', Math.round(e.getBoundingClientRect().right - edge)])
                 .filter(x => x[1] > 1) };
}"""


@pytest.mark.parametrize("width", ["phone", "desktop"])
def test_compare_images_chips_stay_in_their_column(request, width):
    page = _open_settled(request.getfixturevalue(width), COMPARE_IMAGES)
    try:
        page.wait_for_selector("#compare_images .ci_column figcaption", timeout=30000)
        # the smallest image size: the narrowest column
        page.evaluate("""() => { const s = document.getElementById('ci_size'); s.value = s.min;
            s.dispatchEvent(new Event('input', { bubbles: true })); s.dispatchEvent(new Event('change', { bubbles: true })); }""")
        page.wait_for_timeout(500)
        found = page.evaluate(CHIPS_JS)
        assert found.get("columns", 0) >= 2 and not found.get("noCaption"), found
        assert not found["over"], f"chips reach past their column ({found['column']} px wide) by (px): {found['over']}"
    finally:
        page.close()


# 11. Compare images on a phone: the caste buttons on one row --------------------------------------------------

CASTES_JS = """() => {
    const group = document.getElementById('ci_castes');
    let buttons = [...group.querySelectorAll('button')];
    // four castes with the counts of a large genus
    const want = [['Worker', '1,234'], ['Queen', '210'], ['Male', '150'], ['All', '1,594']];
    while (buttons.length < want.length) { const b = buttons[0].cloneNode(true); b.setAttribute('aria-pressed', 'false');
        group.appendChild(b); buttons.push(b); }
    buttons.slice(0, 4).forEach((b, i) => { b.textContent = want[i][0] + ' ';
        const n = document.createElement('span'); n.className = 'ci_n'; n.textContent = want[i][1]; b.appendChild(n); });
    const boxes = buttons.slice(0, 4).map(b => b.getBoundingClientRect());
    return { tops: boxes.map(r => Math.round(r.top)), right: Math.round(Math.max(...boxes.map(r => r.right))),
             window: document.documentElement.clientWidth };
}"""


def test_compare_images_caste_buttons_on_one_row_on_a_phone(phone):  # noqa: F811
    page = _open_settled(phone, COMPARE_IMAGES)
    try:
        page.wait_for_selector("#ci_castes button", timeout=30000)
        found = page.evaluate(CASTES_JS)
        assert max(found["tops"]) - min(found["tops"]) <= 2, f"the caste buttons are on more than one row: tops {found['tops']}"
        assert found["right"] <= found["window"], f"a caste button is cut at the right: {found}"
    finally:
        page.close()


# 5. Home page on a phone: the strip says there are more subfamilies -------------------------------------------

def test_home_strip_says_there_is_more_on_a_phone(phone):  # noqa: F811
    page = _open_settled(phone, "/")
    try:
        found = page.evaluate("""() => { const strip = document.getElementById('slideshow');
            if (!strip) return null;
            const box = strip.querySelector('.scrollable');
            const arrows = [...strip.querySelectorAll('a.browse')].filter(a => a.getBoundingClientRect().width > 0).length;
            return { more: box.scrollWidth > box.clientWidth + 1, arrows: arrows,
                     hint: getComputedStyle(strip, '::after').content }; }""")
        assert found, "no strip of subfamilies on the home page"
        if not found["more"]:
            pytest.skip("the strip fits the window: nothing more to show")
        assert found["arrows"] or found["hint"] not in ("none", "normal", '""'), \
            f"the strip has more subfamilies than fit, and neither arrows nor a line that says so: {found}"
    finally:
        page.close()


# 7 and 21. Classic search form -------------------------------------------------------------------------------

BAR_JS = """() => { const bar = document.getElementById('adv_submit_bar'), go = document.getElementById('adv_search_button');
    const r = bar.getBoundingClientRect(), g = go.getBoundingClientRect();
    const choices = [...bar.querySelectorAll('label.adv_out')];
    return { height: Math.round(r.height), bottom: Math.round(r.bottom), window: [innerWidth, innerHeight],
             search: [Math.round(g.left), Math.round(g.right), Math.round(g.top), Math.round(g.bottom)],
             choices: choices.length, reach: bar.scrollWidth <= bar.clientWidth + 1 || getComputedStyle(bar).overflowX === 'auto' }; }"""


@pytest.mark.parametrize("width, most", [("phone", 64), ("desktop", 60)])
def test_classic_form_bar_is_one_row(request, width, most):
    page = _open_settled(request.getfixturevalue(width), CLASSIC_FORM)
    try:
        found = page.evaluate(BAR_JS)
        assert found["choices"] >= 4, found
        assert found["height"] <= most, f"the bar 'Show results as' is {found['height']} px high (one row is at most {most}): {found}"
        left, right, top, bottom = found["search"]
        assert left >= 0 and right <= found["window"][0] and bottom <= found["window"][1] and bottom - top >= 30, \
            f"the Search button is not whole in the window: {found}"
        assert found["reach"], f"a choice of the bar is cut and cannot be scrolled to: {found}"
    finally:
        page.close()


def test_classic_form_heading_clear_of_the_notice(desktop):  # noqa: F811
    page = _open_settled(desktop, CLASSIC_FORM)
    try:
        found = page.evaluate("""() => { const note = document.getElementById('adv_try_new');
            const h = [...document.querySelectorAll('h1')].find(e => e.compareDocumentPosition(note) & Node.DOCUMENT_POSITION_FOLLOWING);
            const range = document.createRange(); range.selectNodeContents(h);
            return { heading: Math.round(range.getBoundingClientRect().bottom), notice: Math.round(note.getBoundingClientRect().top) }; }""")
        assert found["heading"] <= found["notice"] + 1, f"the heading lies on the notice box under it: {found}"
    finally:
        page.close()


# 8. The map before the text on a phone; beside it on a computer -----------------------------------------------

MAP_JS = """() => { const map = document.querySelector('#page_data .small_map'), text = document.getElementById('overview_data');
    if (!map || !text) return null;
    const m = map.getBoundingClientRect(), t = text.getBoundingClientRect();
    return { map: [Math.round(m.top + scrollY), Math.round(m.left)], text: [Math.round(t.top + scrollY), Math.round(t.right)] }; }"""


@pytest.mark.parametrize("path", [PLACE, SPECIMEN])
def test_map_comes_before_the_text_on_a_phone(phone, path):  # noqa: F811
    page = _open_settled(phone, path)
    try:
        found = page.evaluate(MAP_JS)
        if not found:
            pytest.skip("no map on this page")
        assert found["map"][0] < found["text"][0], f"{path}: the map comes after the text on a phone: {found}"
    finally:
        page.close()


@pytest.mark.parametrize("path", [PLACE, SPECIMEN])
def test_map_stays_beside_the_text_on_a_computer(desktop, path):  # noqa: F811
    page = _open_settled(desktop, path)
    try:
        found = page.evaluate(MAP_JS)
        if not found:
            pytest.skip("no map on this page")
        assert found["map"][1] >= found["text"][1] - 1, f"{path}: the map is no longer at the right of the text: {found}"
    finally:
        page.close()


# 19. Place pages on a phone: names and numbers of the bar charts whole ----------------------------------------

BARS_JS = """() => { const out = [];
    const lines = e => { const s = getComputedStyle(e); const lh = parseFloat(s.lineHeight) || parseFloat(s.fontSize) * 1.3;
        return Math.round(e.getBoundingClientRect().height / lh); };
    const label = document.querySelector('#page_data .pc_label'), num = document.querySelector('#page_data .pc_num');
    if (!label || !num) return null;
    const was = [label.textContent, num.textContent];
    label.textContent = 'Pseudomyrmecinae'; num.textContent = '102,258';
    out.push(['Pseudomyrmecinae', lines(label), label.scrollWidth - label.clientWidth], ['102,258', lines(num), num.scrollWidth - num.clientWidth]);
    label.textContent = was[0]; num.textContent = was[1];
    return out; }"""


def test_bar_chart_names_and_numbers_are_whole_on_a_phone(phone):  # noqa: F811
    page = _open_settled(phone, MUSEUM)
    try:
        found = page.evaluate(BARS_JS)
        if not found:
            pytest.skip("no bar chart on this page")
        for text, lines, cut in found:
            assert lines <= 1, f"'{text}' is broken over {lines} lines in a bar chart"
            assert cut <= 1, f"'{text}' is cut by {cut} px in a bar chart"
    finally:
        page.close()
