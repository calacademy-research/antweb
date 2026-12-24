"""Real-browser checks of the worst faults of the final review of the search tools (24 Dec 2026), with
test_browser.py's fixtures. Anonymous and read-only: pages are opened, nothing is submitted.

  F. Compare images with 8 species at 1440 px: the specimen codes ran under the next column (a tile's labels and its
     code had no place to wrap) and the last column was cut (a column was not made narrower than 180 px, so eight did
     not fit the window).
  D. On a phone the Specimens list was cut after "Collector" and the lists by species lost Types and the place
     columns off the right edge, with nothing to say so: the table scrolls in its own box, with a hint.
"""
import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

from test_browser import playwright, browser, desktop, phone, _goto, SETTLE_MS  # noqa: E402,F401  (fixtures)

MYSTRIUM = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&genusSearchType=equals&genus=mystrium&country=Madagascar"


def _compare(ctx, width):
    page = ctx.new_page()
    page.set_viewport_size({"width": width, "height": 900})
    _goto(page, MYSTRIUM + "&output=compareImages")
    page.wait_for_timeout(SETTLE_MS)
    return page


def test_f_compare_images_keeps_each_code_in_its_column_and_every_column_in_view(desktop):  # noqa: F811
    page = _compare(desktop, 1440)
    try:
        n = page.locator("#compare_images .ci_column").count()
        if n < 2:
            pytest.skip("this search is not a comparison of several species here (the chooser, or one species)")
        # the width at which n columns of 150 to 180 px fill the window: eight at 1440 px on the live site
        width = int((165 * n + 9 * (n - 1) + 10) / 0.99)
        page.close()
        page = _compare(desktop, width)
        assert page.locator("#compare_images .ci_column").count() == n
        over = page.evaluate("""() => { const out = [];
            document.querySelectorAll('#compare_images .ci_column').forEach((col, i) => {
              const right = col.getBoundingClientRect().right;
              col.querySelectorAll('figcaption a, figcaption span').forEach(e => {
                const r = e.getBoundingClientRect();
                if (r.width && r.right > right + 1) out.push([i, e.textContent, Math.round(r.right - right)]); }); });
            return out.slice(0, 5); }""")
        assert not over, f"in a column of Compare images at {width} px a label or a code runs past the column: {over}"
        box = page.evaluate("""() => { const b = document.getElementById('compare_images'); return [b.scrollWidth, b.clientWidth]; }""")
        assert box[0] <= box[1] + 1, f"{n} columns at {width} px: the last column is cut (the table is {box[0]} px wide in {box[1]} px)"
    finally:
        page.close()


# --- D: the lists on a phone -------------------------------------------------------------------------------------------

LISTS = [("&resultRank=specimen", ".aw-list-scroll"), ("&resultRank=species", ".tt_wrap")]


@pytest.mark.parametrize("view, box", LISTS)
def test_d_a_list_wider_than_a_phone_says_that_it_scrolls_sideways(phone, view, box):  # noqa: F811
    """The Specimens list was cut after "Collector" and the Species list lost Types and the place columns off the right
    edge: both scroll sideways in their own box, and only a faint shadow said so. A line above the list says it."""
    page = phone.new_page()
    try:
        _goto(page, MYSTRIUM.replace("&country=Madagascar", "") + view)
        page.wait_for_timeout(SETTLE_MS)
        state = page.evaluate("""(sel) => { const b = document.querySelector('.aw-say-scroll .aw-table-scroll, .aw-say-scroll .aw-list-scroll') ;
            const hint = document.querySelector('.aw-scroll-hint');
            return { found: !!b, wider: b ? b.scrollWidth > b.clientWidth + 1 : false,
                     hint: hint && hint.offsetParent !== null ? hint.textContent.trim() : null,
                     page: document.documentElement.scrollWidth - window.innerWidth }; }""", box)
        assert state["found"], f"no scroll box around the list ({box})"
        assert state["page"] <= 1, f"the page itself scrolls sideways by {state['page']} px"
        if state["wider"]:
            assert state["hint"] and "sideways" in state["hint"], f"a list wider than the phone does not say that it scrolls: {state}"
        else:
            assert state["hint"] is None, f"a hint to scroll a list that fits: {state}"
    finally:
        page.close()


def test_d_a_list_that_fits_a_computer_has_no_hint(desktop):  # noqa: F811
    page = desktop.new_page()
    try:
        _goto(page, MYSTRIUM + "&resultRank=species")
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator(".aw-scroll-hint:visible").count() == 0
    finally:
        page.close()
