"""What a user clicks, in a real browser (Playwright + headless Chromium; Brian Fisher, 2026-12-05: "a real-browser
test for anything a user clicks", after Joe Russack's review). Tests that read HTML with requests passed while real
browsers failed: AntWeb #116 (logging in from any species page failed with "Invalid query string (3)": the login
link's target= held "description.do", and the request filter refused "script" in it) and AntCat #1633 (the API key
button sent what browsers send, an Origin header, and was refused).

  a. Log in from a species page the way a person does: click the header Login link, fill the form, press Login,
     and land back on the species page logged in (staging only, the test uploader account; paced like every login).
  b. The API page's "Register for a free API key" link opens the registration page, which shows its form (or
     "Registration opens soon"), with no JavaScript error. Nothing is submitted (the form sends an email).
  c. "Cite this page" on a species page opens the citation (its middle is not covered by the header's search fields),
     and the citation gives the name's own address (PR #439).
  d. On the large image page the right and left arrow keys open the specimen's next and previous image, as its Next
     and Previous links do; typing in a search box does not (2026-12-21).

  e. A visitor who clicks Download (Brian Fisher, 23 Dec 2026: "Downloads need a login again ... A visitor who clicks
     Download gets the login page with one sentence saying why, then returns to the same page"): on a result view of
     a search and on a species page the click opens the log-in page with the sentence; after logging in the person is
     on the same view or page again, logged in, and no file was sent on the way.

Skipped without Playwright, and (a) and (e) without the test login or outside staging.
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


DOWNLOAD_SENTENCE = ("Please log in to download specimen records. It is free; the login keeps AntWeb's servers from being "
                     "overloaded by automated downloads.")
MAP_VIEW = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
            "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=mapSpecimen")


def _click_download_log_in_and_come_back(browser, start, button, back):  # noqa: F811
    """Opens start as a visitor, clicks the Download control, logs in on the page that follows; back: what the address
    must hold afterwards."""
    assert_staging()
    user, password = ACCOUNTS["uploader"]
    ctx, pg = _page(browser)
    downloads = []
    pg.on("download", lambda d: downloads.append(d.suggested_filename))
    try:
        pg.goto(BASE_URL + start)
        control = pg.locator(button)
        assert control.count() == 1, f"a visitor sees no Download ({button})"
        assert control.inner_text().strip() == "Download"
        assert "You need to log in first; it is free." in (control.get_attribute("title") or ""), control.get_attribute("title")
        with pg.expect_navigation():
            control.click()
        pg.wait_for_load_state("load")
        assert "/login.do" in pg.url and "why=download" in pg.url, pg.url
        said = pg.locator("p.login_needed")
        assert said.count() == 1 and said.inner_text().strip() == DOWNLOAD_SENTENCE, pg.inner_text("body")[:400]
        assert "Invalid query string" not in pg.content() and "Unallowed characters" not in pg.content()
        pg.fill('input[name="userName"]', user)
        pg.fill('input[name="password"]', password)
        antweb.login_slot()   # the site allows 10 logins a minute; the suite keeps under it
        with pg.expect_navigation():
            pg.click('input[type="submit"][value="Login"]')
        pg.wait_for_load_state("load")
        for part in back:
            assert part in pg.url, f"not back on the page ({part}): {pg.url}"
        assert "output=download" not in pg.url and "getSpecimenList" not in pg.url, f"landed on a download: {pg.url}"
        assert not downloads, f"a file was sent on the way: {downloads}"
        info = pg.request.get(BASE_URL + "/editSession.do").json()
        assert info.get("loggedIn"), info
        return ctx, pg
    except Exception:
        ctx.close()
        raise


@pytest.mark.skipif(IS_PRODUCTION or not IS_STAGING, reason="logs in: staging only")
@needs("uploader")
def test_download_on_a_result_view_leads_a_visitor_to_the_login_and_back(browser):  # noqa: F811
    ctx, pg = _click_download_log_in_and_come_back(browser, MAP_VIEW, "#tb_download", ("advancedSearch.do", "genus=Mystrium", "output=mapSpecimen"))
    try:
        assert pg.locator("#results_tool_bar").count() == 1, "not a result view"
        # logged in, the button gives the file and no longer names a login
        title = pg.locator("#tb_download").get_attribute("title") or ""
        assert "log in" not in title.lower(), title
        with pg.expect_download() as got:
            pg.locator("#tb_download").click()
        assert got.value.suggested_filename.startswith("antweb-search-specimens-"), got.value.suggested_filename
    finally:
        ctx.close()


@pytest.mark.skipif(IS_PRODUCTION or not IS_STAGING, reason="logs in: staging only")
@needs("uploader")
def test_download_on_a_species_page_leads_a_visitor_to_the_login_and_back(browser):  # noqa: F811
    ctx, pg = _click_download_log_in_and_come_back(browser, SPECIES, "#download_data_login", ("description.do", "clavipilis"))
    try:
        # logged in, the page has the box of the download
        assert pg.locator("#download_data_login").count() == 0
        assert pg.locator("#download_data").count() == 1 and pg.locator("#download_data_overlay").count() == 1
        pg.locator("#download_data").click()
        assert pg.locator("#download_data_overlay").is_visible()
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


CITED = "/description.do?genus=formica&species=atra&rank=species"


def test_cite_this_page_opens_the_citation(browser):  # noqa: F811
    """c. "Cite this page" on a species page opens the citation panel on desktop (PR #439, Vera de Kok, 2026-12-07:
    the header's search fields hung below the grey bar, over #cite, and took its clicks). The citation's address is
    the name's own page, not the address visited (a stray parameter used to be copied into citations), and the
    classification links have no double slash after the host."""
    ctx, pg = _page(browser)
    try:
        pg.goto(BASE_URL + CITED + "&Schilling")
        cite = pg.locator("#cite")
        assert cite.count() == 1, "the species page has its Cite this page link"
        box = cite.bounding_box()
        x, y = box["x"] + box["width"] / 2, box["y"] + box["height"] / 2
        hit = pg.evaluate("([x, y]) => { const e = document.elementFromPoint(x, y); "
                          "return e ? (e.closest('#cite') ? 'cite' : (e.id || e.className || e.tagName)) : '' }", [x, y])
        assert hit == "cite", f"the middle of Cite this page is covered by {hit!r}"
        pg.mouse.click(x, y)
        pg.locator("#citation_overlay").wait_for(state="visible", timeout=5000)   # clicking opens the citation
        for_web = pg.input_value("#for_web")
        assert "Schilling" not in for_web, f"the citation copies the visited address: {for_web}"
        assert "genus=formica" in for_web and "species=atra" in for_web, for_web
        assert "//description.do" not in for_web, for_web
        hrefs = pg.eval_on_selector_all("#classification a[href]", "els => els.map(e => e.getAttribute('href'))")
        doubled = [h for h in hrefs if "//" in h.split("://", 1)[-1]]
        assert not doubled, f"classification links with a double slash: {doubled}"
        assert not pg.errors, pg.errors
    finally:
        ctx.close()


def test_arrow_keys_step_through_a_specimens_images(browser):  # noqa: F811
    """d. bigPicture.do: the right arrow key opens the image of the Next link, the left arrow key comes back; an
    arrow key pressed in the header's search box moves the cursor and leaves the page alone."""
    import re
    import requests
    from antweb import TIMEOUT, new_session
    from public_pages import imaged_specimen
    code = imaged_specimen()
    try:
        tab = new_session().get(f"{BASE_URL}/specimenImages.do?code={code}", timeout=TIMEOUT).text
    except requests.RequestException as e:
        pytest.skip(f"specimenImages.do?code={code}: {e}")
    shots = []
    for shot, number in re.findall(r"bigPicture\.do\?name=[^&'\"]+&(?:amp;)?shot=(\w+)&(?:amp;)?number=(\d+)", tab):
        if (shot, number) not in shots:
            shots.append((shot, number))
    if len(shots) < 2:
        pytest.skip(f"{code} has fewer than two images")
    first, second = shots[0], shots[1]

    def shown(url):
        q = dict(p.split("=", 1) for p in urlsplit(url).query.split("&") if "=" in p)
        return q.get("shot"), q.get("number")

    ctx, pg = _page(browser)
    try:
        pg.goto(f"{BASE_URL}/bigPicture.do?name={code}&shot={first[0]}&number={first[1]}")
        assert pg.locator("#image_next").count() == 1, "the first image has a Next link"
        assert pg.locator("#image_prev").count() == 0, "the first image has no Previous link"
        box = pg.locator("input[type=text]:visible").first
        if box.count():
            box.click()
            pg.keyboard.press("ArrowRight")
            pg.wait_for_timeout(500)
            assert shown(pg.url) == first, "an arrow key in a text box changed the image"
            pg.locator("h1").first.click()
        with pg.expect_navigation():
            pg.keyboard.press("ArrowRight")
        assert shown(pg.url) == second, pg.url
        with pg.expect_navigation():
            pg.keyboard.press("ArrowLeft")
        assert shown(pg.url) == first, pg.url
        assert not pg.errors, pg.errors
    finally:
        ctx.close()
