"""Real-browser checks of the fixes of 22 Dec 2026 (visitor reviews of 21 and 22 Dec), with test_browser.py's fixtures.

  a. A specimen's page links back to the search it was opened from (common/backToSearch.js): shown when the visitor
     came from a result of the search, kept over the specimen's own pages (Images, back to the Overview), not shown
     to a visitor who came from anywhere else. The page decides in the browser from document.referrer, so only a
     browser can check it; the rule itself is unit tested (tests/unit/test_back_to_search.py).

Anonymous and read-only: pages are opened and links clicked, nothing is submitted.
"""
import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

from antweb import BASE_URL  # noqa: E402
from test_browser import playwright, browser, desktop, _goto, _unexpected, SETTLE_MS  # noqa: E402,F401  (fixtures)

SPECIMEN = "casent0103190"   # test_browser.py's specimen page
SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&genus=nesomyrmex&species=clavipilis"
BACK = "#back_to_search"
BACK_LINK = "#back_to_search_link"


def _open(ctx, path, referer=None):
    """A new tab on a page, as a visitor who followed a link on the page `referer` of this site."""
    page = ctx.new_page()
    page.errors = []
    page.on("pageerror", lambda err: page.errors.append(str(err)))
    if referer:
        page.goto(BASE_URL + path, wait_until="domcontentloaded", referer=BASE_URL + referer)
    else:
        _goto(page, path)
    page.wait_for_timeout(SETTLE_MS)
    return page


@pytest.mark.parametrize("extra, words", [
    ("&resultRank=specimen", "Back to the specimens of the search"),
    ("&output=viewImages", "Back to View images"),
    ("&output=mapSpecimen", "Back to the map"),
    ("&resultRank=species", "Back to the species list"),
])
def test_specimen_page_links_back_to_the_search(desktop, extra, words):  # noqa: F811
    search = SEARCH + extra
    page = _open(desktop, "/specimen.do?name=" + SPECIMEN, referer=search)
    try:
        assert page.evaluate("document.referrer").endswith(search), "the test did not arrive from the search"
        assert page.locator(BACK).is_visible(), "no link back to the search on a specimen opened from it"
        link = page.locator(BACK_LINK)
        assert words in link.inner_text(), link.inner_text()
        assert link.get_attribute("href") == BASE_URL + search
        # 14 px, in the colour of the page's other links (a reviewer on staging, 23 Dec 2026: it was #448ccb
        # beside links in #556b83)
        style = page.evaluate("""() => { const css = e => getComputedStyle(e);
            const back = document.getElementById('back_to_search_link'), tab = document.querySelector('#specimen_tabs a');
            return { size: css(back).fontSize, colour: css(back).color, other: tab ? css(tab).color : '' }; }""")
        assert style["size"] == "14px", style
        assert style["colour"] == "rgb(85, 107, 131)", style
        # kept on the specimen's own pages: the Images tab, and the Overview again
        page.locator("#specimen_tabs a", has_text="Images").click()
        page.wait_for_load_state("domcontentloaded")
        page.wait_for_timeout(SETTLE_MS)
        assert "specimenImages.do" in page.url, page.url
        assert page.locator(BACK).is_visible(), "the link back to the search is lost on the Images tab"
        assert page.locator(BACK_LINK).get_attribute("href") == BASE_URL + search
        page.locator("#specimen_tabs a", has_text="Overview").click()
        page.wait_for_load_state("domcontentloaded")
        page.wait_for_timeout(SETTLE_MS)
        assert page.locator(BACK).is_visible(), "the link back to the search is lost after the Images tab"
        # and it goes there
        page.locator(BACK_LINK).click()
        page.wait_for_load_state("domcontentloaded")
        assert "/advancedSearch.do?" in page.url and page.url.endswith(extra), page.url
        assert _unexpected(page.errors) == [], page.errors
    finally:
        page.close()


def test_specimen_page_has_no_back_link_without_a_search(desktop):  # noqa: F811
    for referer in (None, "/description.do?genus=camponotus&rank=genus", "/advSearch.do"):
        page = _open(desktop, "/specimen.do?name=" + SPECIMEN, referer=referer)
        try:
            assert page.locator(BACK).count() == 1, "the page has no line for the link"
            assert not page.locator(BACK).is_visible(), "a link back to the search for a visitor from %s" % referer
            assert _unexpected(page.errors) == [], page.errors
        finally:
            page.close()


def test_back_link_is_dropped_after_leaving_the_specimen(desktop):  # noqa: F811
    """From the search to a specimen, then to its genus page and back by a link: no longer from the search."""
    page = _open(desktop, "/specimen.do?name=" + SPECIMEN, referer=SEARCH)
    try:
        assert page.locator(BACK).is_visible()
        page.goto(BASE_URL + "/specimen.do?name=" + SPECIMEN, wait_until="domcontentloaded",
                  referer=BASE_URL + "/description.do?genus=camponotus&rank=genus")
        page.wait_for_timeout(SETTLE_MS)
        assert not page.locator(BACK).is_visible(), "the link back to the search stayed after another page"
        page.goto(BASE_URL + "/specimenImages.do?name=" + SPECIMEN, wait_until="domcontentloaded",
                  referer=BASE_URL + "/specimen.do?name=" + SPECIMEN)
        page.wait_for_timeout(SETTLE_MS)
        assert not page.locator(BACK).is_visible(), "what the tab remembered was not dropped"
    finally:
        page.close()
