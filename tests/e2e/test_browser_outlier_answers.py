"""Possible distribution outliers, what a person clicks, in a real browser (Playwright + headless Chromium). WRITES:
staging only, the test group only, like tests/e2e/test_possible_outliers_answers.py, whose row (fixture `place`) and
clean-up these tests share.

  a. A curator of the test group logs in through the login form (paced like every login: antweb.login_slot), opens
     the list of the species, types a note in the row and presses "Not sure": the page says it was saved, the row is
     still open and its form holds the note. The answer is reopened afterwards.
  b. An administrator presses Save on the form "Show records farther than ... km" with the limit unchanged: the page
     says the limit was saved and shows the same limit.
  c. An administrator presses Reopen on a line of "Answered places": the place is open again and leaves that list.
No JavaScript error on the page in any. Skipped without Playwright, without the test logins and outside staging.
"""
import re
from urllib.parse import quote

import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

import antweb  # noqa: E402
from antweb import BASE_URL  # noqa: E402
from staging_accounts import ACCOUNTS, IS_STAGING, assert_staging, needs  # noqa: E402
from test_browser import playwright, browser, _context  # noqa: E402,F401  (fixtures)
from test_possible_outliers_answers import PATH, place  # noqa: E402,F401  (fixture)

pytestmark = pytest.mark.skipif(not IS_STAGING, reason="answers an outlier row and saves the limit (writes): staging only")

NOTE = "e2e browser test: not sure yet"


def _logged_in_page(browser, kind):  # noqa: F811
    """A page of a new browser context, logged in through the login form as the test account."""
    assert_staging()
    user, password = ACCOUNTS[kind]
    ctx = _context(browser, viewport={"width": 1280, "height": 900})
    pg = ctx.new_page()
    pg.errors = []
    pg.on("pageerror", lambda e: pg.errors.append(str(e)))
    pg.goto(BASE_URL + "/login.do")
    pg.fill('input[name="userName"]', user)
    pg.fill('input[name="password"]', password)
    antweb.login_slot()   # the site allows 10 logins a minute; the suite keeps under it
    with pg.expect_navigation():
        pg.click('input[type="submit"][value="Login"]')
    info = pg.request.get(BASE_URL + "/editSession.do").json()
    assert info.get("loggedIn"), f"the {kind} test login failed in the browser"
    return ctx, pg


@needs("uploader")
def test_curator_clicks_not_sure_with_a_note(browser, place):  # noqa: F811
    ctx, pg = _logged_in_page(browser, "uploader")
    try:
        pg.goto(BASE_URL + PATH + "?show=all&taxonName=" + quote(place.taxon))
        row = pg.locator(f'tr.outlier-row[data-place="{place.key}"]')
        assert row.count() == 1, "the species' row at the place is listed"
        assert row.get_attribute("data-state") == "open"
        row.locator('input[name="note"]').fill(NOTE)
        with pg.expect_navigation():
            row.locator('button[name="answer"][value="unsure"]').click()
        flash = pg.locator("#possible-outliers-flash")
        assert flash.count() == 1 and "not sure. The record stays on the list." in flash.inner_text(), pg.inner_text("body")[:400]
        pg.goto(BASE_URL + PATH + "?show=all&taxonName=" + quote(place.taxon))
        row = pg.locator(f'tr.outlier-row[data-place="{place.key}"]')
        assert row.get_attribute("data-state") == "open", "a row answered not sure stays open"
        assert "Not sure" in row.inner_text() and NOTE in row.inner_text()
        assert row.locator('input[name="note"]').input_value() == NOTE, "the form keeps the note"
        assert row.locator('button[name="answer"]').count() == 3, "the three answers are still offered"
        assert not pg.errors, pg.errors
    finally:
        ctx.close()
        place.reopen()


@needs("admin")
def test_admin_reopens_from_the_answered_places(browser, place):  # noqa: F811
    """The curator answers "Correct record" (no flags); the administrator opens the plain page, finds the place under
    "Answered places" and presses Reopen there: the page says it was reopened and the line is gone."""
    r = place.up.post(BASE_URL + PATH, data={"taxonName": place.taxon, "place": place.key, "answer": "correct",
                                              "_csrf": place.up_token}, timeout=120)
    assert r.status_code == 200 and ": correct record." in r.text
    ctx, pg = _logged_in_page(browser, "admin")
    try:
        pg.goto(BASE_URL + PATH)
        line = pg.locator(f'tr.outlier-answered-row[data-place="{place.key}"][data-taxon="{place.taxon}"]')
        assert line.count() == 1, "the answered place is under Answered places"
        assert "Correct record" in line.inner_text()
        with pg.expect_navigation():
            line.locator('button[name="answer"][value="reopen"]').click()
        flash = pg.locator("#possible-outliers-flash")
        assert flash.count() == 1 and "Reopened for" in flash.inner_text(), pg.inner_text("body")[:400]
        assert pg.locator(f'tr.outlier-answered-row[data-place="{place.key}"][data-taxon="{place.taxon}"]').count() == 0
        assert not pg.errors, pg.errors
    finally:
        ctx.close()
        place.reopen()


@needs("admin")
def test_admin_saves_the_limit_form(browser):  # noqa: F811
    ctx, pg = _logged_in_page(browser, "admin")
    try:
        pg.goto(BASE_URL + PATH)
        if pg.locator("#possible-outliers-not-counted").count():
            pytest.skip("the distribution outliers are not counted on this server yet")
        said = re.search(r"Records farther than ([\d,]+) km", pg.locator("#possible-outliers-limit").inner_text())
        assert said, "the page says its limit"
        box = pg.locator("#possible-outliers-limit-km")
        assert box.count() == 1 and box.input_value() == said.group(1).replace(",", ""), "the form holds the limit said"
        with pg.expect_navigation():
            pg.click("#possible-outliers-limit-save")
        flash = pg.locator("#possible-outliers-flash")
        assert flash.count() == 1 and f"Saved: records farther than {said.group(1)} km" in flash.inner_text(), pg.inner_text("body")[:400]
        assert f"Records farther than {said.group(1)} km" in pg.locator("#possible-outliers-limit").inner_text(), "the same limit"
        assert not pg.errors, pg.errors
    finally:
        ctx.close()
