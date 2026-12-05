"""What a user clicks, in a real browser (Playwright + headless Chromium; Brian Fisher, 2026-12-05: "a real-browser
test for anything a user clicks", after Joe Russack's review). Tests that read HTML with requests passed while real
browsers failed: AntWeb #116 (logging in from any species page failed with "Invalid query string (3)": the login
link's target= held "description.do", and the request filter refused "script" in it) and AntCat #1633 (the API key
button sent what browsers send, an Origin header, and was refused).

  a. Log in from a species page the way a person does: click the header Login link, fill the form, press Login,
     and land back on the species page logged in (staging only, the test uploader account; paced like every login).
  b. The API page's "Register for a free API key" link opens the registration page, which shows its form (or
     "Registration opens soon"), with no JavaScript error. Nothing is submitted (the form sends an email).

Skipped without Playwright, without the test login (a), and in the read-only production run (conftest.py skips every
browser test there: a browser can submit what the request guard cannot see).
"""
from urllib.parse import urlsplit

import pytest

sync_api = pytest.importorskip("playwright.sync_api", reason="Playwright not installed")

import antweb  # noqa: E402
from antweb import BASE_URL, IS_PRODUCTION  # noqa: E402
from staging_accounts import ACCOUNTS, IS_STAGING, assert_staging, needs  # noqa: E402
from test_browser import playwright, browser, _context  # noqa: E402,F401  (fixtures)

SPECIES = "/description.do?genus=nesomyrmex&species=clavipilis&rank=species"


def _page(browser):  # noqa: F811
    ctx = _context(browser, viewport={"width": 1280, "height": 900})
    pg = ctx.new_page()
    pg.errors = []
    pg.on("pageerror", lambda e: pg.errors.append(str(e)))
    return ctx, pg


@pytest.mark.skipif(IS_PRODUCTION or not IS_STAGING, reason="logs in: staging only")
@needs("uploader")
def test_login_from_a_species_page(browser):  # noqa: F811
    assert_staging()
    user, password = ACCOUNTS["uploader"]
    ctx, pg = _page(browser)
    try:
        pg.goto(BASE_URL + SPECIES)
        link = pg.locator(".curator_login a", has_text="Login")
        assert link.count() == 1, "the header has one Login link for an anonymous visitor"
        link.click()
        pg.wait_for_load_state("load")
        assert "/login.do" in pg.url, pg.url
        assert "Invalid query string" not in pg.content(), "the login page itself refused the link (#116)"
        pg.fill('input[name="userName"]', user)
        pg.fill('input[name="password"]', password)
        antweb.login_slot()   # the site allows 10 logins a minute; the suite keeps under it
        with pg.expect_navigation():
            pg.click('input[type="submit"][value="Login"]')
        body = pg.content()
        assert "Invalid query string" not in body, "logging in from a species page failed (#116)"
        assert "description.do" in pg.url and "clavipilis" in pg.url, f"not back on the species page: {pg.url}"
        info = pg.request.get(BASE_URL + "/editSession.do").json()
        assert info.get("loggedIn"), info
        assert pg.locator("a", has_text="Logout").count() >= 1, "the header shows Logout once logged in"
        assert not pg.errors, pg.errors
    finally:
        ctx.close()


def test_api_key_link_opens_the_registration_form(browser):  # noqa: F811
    ctx, pg = _page(browser)
    try:
        pg.goto(BASE_URL + "/api.do")
        link = pg.locator("#api-key-register a")
        assert link.count() == 1, "the API page links the registration"
        href = link.get_attribute("href") or ""
        assert urlsplit(href).path.endswith("/apiKey.do"), href
        # the link is absolute (the secure address); follow it on the server under test
        pg.goto(BASE_URL + urlsplit(href).path)
        body = pg.inner_text("body")
        if "Registration opens soon." not in body:
            for field in ("name", "email", "institution", "project", "agree"):
                assert pg.locator(f'form [name="{field}"]').count() == 1, f"the form has its {field} field"
            submit = pg.locator('form [type="submit"]')
            assert submit.count() >= 1 and submit.first.is_enabled(), "the form can be sent"
        assert not pg.errors, pg.errors
    finally:
        ctx.close()
