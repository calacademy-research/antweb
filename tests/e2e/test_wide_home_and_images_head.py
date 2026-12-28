"""The home page over the full width (D-722) and the header of the Images pages (D-723), Brian Fisher, 27 Dec 2026.

Measured in a real browser with test_browser.py's fixtures. Home page: the dark layer and the band fill the window from
the header to the footer, the text keeps its column, the photo of the day is a file of this site; on a phone the photo
is a strip at the top. Images pages of a genus and of a place: tools, counts, what the counts are of, controls, from top
to bottom; no control is cut or leaves the page. Specimen page: every value stays in its column; on a phone the photos
stand two by two. Anonymous and read-only.
"""
import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

from test_browser import playwright, browser, desktop, phone, _goto, _open_settled  # noqa: E402,F401  (fixtures)

GENUS = "/images.do?subfamily=formicinae&genus=camponotus&rank=genus"
PLACE = "/taxonomicPage.do?countryName=Madagascar&rank=species&images=true&imgView=h"

HOME_JS = """() => {
    const box = s => { const r = document.querySelector(s).getBoundingClientRect(); return { left: r.left, right: r.right, top: r.top, bottom: r.bottom, width: r.width }; };
    const home = document.querySelector('.container.home'), photo = getComputedStyle(home, '::before');
    const url = (getComputedStyle(home).getPropertyValue('--home-photo').match(/url\\("?([^")]+)/) || [])[1];
    const header = Math.max(...[...document.querySelectorAll('#masthead, #navigation')].map(e => e.getBoundingClientRect().bottom));
    return { view: document.documentElement.clientWidth, scroll: document.documentElement.scrollWidth, header: header, url: url,
             layer: box('.home_gradient'), upper: box('#home_upper'), band: box('#home_band'), lower: box('#home_lower'), footer: box('#site_footer'),
             stats: box('#stats'), recent: box('#recent_activity'), search: box('.smart_box_home .smart_box_input'),
             photoHeight: parseFloat(photo.height), homeHeight: home.getBoundingClientRect().height };
}"""


@pytest.mark.parametrize("width", [1280, 2000])
def test_home_page_fills_the_window(desktop, width):
    page = _open_settled(desktop, "/")
    try:
        page.set_viewport_size({"width": width, "height": 1500})   # taller than the page: no white band above the footer
        page.wait_for_timeout(300)
        m = page.evaluate(HOME_JS)
        assert m["scroll"] <= m["view"], m
        for part in ("layer", "upper", "band"):
            assert abs(m[part]["left"]) <= 1 and abs(m[part]["width"] - m["view"]) <= 1, f"{part} is not as wide as the window: {m}"
        assert abs(m["layer"]["top"] - m["header"]) <= 1, f"the dark layer starts below the header's edge: {m}"
        assert abs(m["lower"]["bottom"] - m["footer"]["top"]) <= 1, f"a gap above the footer: {m}"
        column = m["recent"]["right"] - m["stats"]["left"]
        assert 940 <= column <= 1000, f"the text keeps a column of about 1,000 px, found {column}"
        assert abs(m["search"]["left"] - m["stats"]["left"]) <= 1, f"the search field starts with the left box: {m}"
        assert abs(m["recent"]["top"] - m["stats"]["top"]) <= 1, f"the boxes start at one height: {m}"
    finally:
        page.close()


def test_home_page_photo_is_a_file_of_this_site(desktop):
    page = _open_settled(desktop, "/")
    try:
        url = page.evaluate(HOME_JS)["url"]
        assert url and "/image/home/" in url, url
        size = page.evaluate("""u => new Promise(done => { const i = new Image(); i.onload = () => done(i.naturalWidth);
            i.onerror = () => done(0); i.src = u; })""", url)
        assert size >= 2200, f"the photo of the day did not load or is small ({size} px): {url}"
    finally:
        page.close()


def test_home_page_photo_is_a_strip_on_a_phone(phone):
    page = _open_settled(phone, "/")
    try:
        m = page.evaluate(HOME_JS)
        assert m["scroll"] <= m["view"], m
        assert 200 <= m["photoHeight"] <= 260 < m["homeHeight"], m
        assert abs(m["layer"]["top"] - m["header"]) <= 1, f"a white strip under the header: {m}"
    finally:
        page.close()


HEAD_JS = """() => {
    const head = document.querySelector('.images_head');
    const seen = e => e && e.getClientRects().length > 0 && e.getBoundingClientRect().height > 0;
    const row = s => { const e = head.querySelector(s); if (!seen(e)) return null; const r = e.getBoundingClientRect();
        return { top: Math.round(r.top), bottom: Math.round(r.bottom), left: Math.round(r.left), right: Math.round(r.right) }; };
    return { view: document.documentElement.clientWidth, scroll: document.documentElement.scrollWidth,
        right: Math.round(head.getBoundingClientRect().right),
        tools: row(':scope > #tools'), count: row('h2.display_count'), note: row('#sub_taxon, .image_source_note'),
        controls: [row('#status_toggle.view-switch'), row('#caste_toggle'), row('#status_toggle:not(.view-switch)'), row('#fourth_image')],
        emptyItems: [...head.querySelectorAll('#sub_taxon li')].filter(e => !e.textContent.trim()).length };
}"""


@pytest.mark.parametrize("width", ["phone", "desktop"])
@pytest.mark.parametrize("path", [GENUS, PLACE], ids=["genus", "place"])
def test_images_header_reads_from_top_to_bottom(request, width, path):
    page = _open_settled(request.getfixturevalue(width), path)
    try:
        m = page.evaluate(HEAD_JS)
        assert m["scroll"] <= m["view"], m
        assert all(m["controls"]), f"a control is missing: {m}"
        rows = [r for r in (m["tools"], m["count"], m["note"]) if r]
        assert m["count"] and m["note"] and (path == PLACE or m["tools"]), m
        for upper, lower in zip(rows, rows[1:]):
            assert lower["top"] >= upper["bottom"], f"out of order or overlapping: {m}"
        assert min(c["top"] for c in m["controls"]) >= rows[-1]["bottom"], f"the controls come after the counts: {m}"
        assert all(c["right"] <= m["right"] + 1 for c in m["controls"]), f"a control leaves the header: {m}"
        tops = [c["top"] for c in m["controls"]]
        assert tops == sorted(tops), f"Names, Caste, Shot, Fourth image: {m}"
        if width == "desktop":
            # one row in the fonts of a Mac or Windows computer (staging in Chrome, 27 Dec 2026: 873 of 976 px); the wider
            # font of the test computer may put the last control, Fourth image, on a second row, never another one
            assert len(set(tops[:3])) == 1, f"one row on a computer: {m}"
        assert m["emptyItems"] == 0, m
    finally:
        page.close()


SPECIMEN_JS = """() => {
    const long = 'Montane rainforest with a closed canopy on a steep slope above the river, many fallen logs and deep leaf litter; under bark of a rotten log';
    const rows = [...document.querySelectorAll('#overview_data.plain ul')].filter(u => u.children.length === 2 && u.getClientRects().length);
    if (rows.length < 5) return { rows: rows.length };
    rows[3].children[1].textContent = long;      // the worst case: a long habitat or note
    const shots = [...document.querySelectorAll('#specimen_shots a')].map(e => e.getBoundingClientRect());
    return { rows: rows.length, view: document.documentElement.clientWidth, scroll: document.documentElement.scrollWidth,
        lefts: [...new Set(rows.map(u => Math.round(u.children[1].getBoundingClientRect().left - u.getBoundingClientRect().left)))],
        under: rows.filter(u => u.children[1].getBoundingClientRect().top > u.children[0].getBoundingClientRect().top + 4).map(u => u.textContent.trim().slice(0, 40)),
        shots: shots.length, twoInARow: shots.length > 1 && Math.abs(shots[0].top - shots[1].top) < 2 };
}"""


@pytest.mark.parametrize("width", ["phone", "desktop"])
def test_specimen_values_stay_in_their_column(request, width):
    page = _open_settled(request.getfixturevalue(width), "/specimen.do?name=casent0103190")
    try:
        m = page.evaluate(SPECIMEN_JS)
        if m["rows"] < 5:
            pytest.skip("this specimen has too few fields here")
        assert not m["under"], f"a value fell under its label: {m}"
        assert len(m["lefts"]) == 1 and m["lefts"][0] >= 120, f"values do not start at one place: {m}"
        assert m["scroll"] <= m["view"], m
        if m["shots"] > 1:
            assert m["twoInARow"], f"the photos do not stand side by side: {m}"
    finally:
        page.close()


def test_every_home_page_photo_is_there_with_its_specimen(desktop):
    """The photo changes every day: each day of the turn has its file, and the line names the specimen of the photo."""
    seen = set()
    for day in range(1, 13):
        page = desktop.new_page()
        try:
            page.clock.set_fixed_time(f"2027-01-{day:02d}T12:00:00")
            _goto(page, "/")
            page.wait_for_function("document.querySelector('#the_specimen').textContent.trim() !== ''")
            m = page.evaluate(HOME_JS)
            code = page.locator("#the_specimen").inner_text().strip().lower()
            assert m["url"].endswith(f"/image/home/{code}.jpg"), (m["url"], code)
            assert page.request.get(m["url"]).status == 200, m["url"]
            seen.add(code)
        finally:
            page.close()
    assert len(seen) == 12, seen


@pytest.mark.parametrize("path", ["/taxonomicPage.do?countryName=Madagascar&rank=species", "/taxonomicPage.do?countryName=Madagascar&rank=genus"],
                         ids=["species", "genera"])
def test_phone_list_shows_the_counts_and_says_it_swipes(phone, path):
    """A taxon list on a phone: the author stands under the name, the first count column is in view, and a line says
    that the table scrolls sideways (the reviewers of 27 Dec 2026)."""
    page = _open_settled(phone, path)
    try:
        m = page.evaluate("""() => {
            const row = document.querySelector('#page_data .specimen_layout'), box = document.querySelector('.aw-list-scroll').getBoundingClientRect();
            const author = [...document.querySelectorAll('#page_data .phone_author')][0], column = row.querySelector('.list_extras.author_date');
            const count = row.querySelector('.list_extras.specimens').getBoundingClientRect(), hint = document.querySelector('.aw-scroll-hint');
            return { author: !!author && author.getClientRects().length > 0, column: column.getClientRects().length, countRight: Math.round(count.right),
                     boxRight: Math.round(box.right), hint: hint ? hint.textContent : null, hidden: hint ? hint.hidden : null }; }""")
        assert m["author"] and m["column"] == 0, m
        assert m["countRight"] <= m["boxRight"], f"the first count is cut: {m}"
        assert m["hint"] and "swipe" in m["hint"] and not m["hidden"], m
    finally:
        page.close()
