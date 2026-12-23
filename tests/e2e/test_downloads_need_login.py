"""Every download of specimen records needs a login (Brian Fisher, 23 Dec 2026: "Downloads need a login again. My
'only if it is costly' of 21 Dec was about server load, not about giving away data. Every download of specimen
records, from search results and from taxon pages, requires a login: 5,000 limit for logged-in users, none for
administrators. A visitor who clicks Download gets the login page with one sentence saying why, then returns to the
same page. Field guides, maps and Compare images stay open to visitors.").

- A visitor's request for a download address (advancedSearch.do?...&output=download, getSpecimenList.do,
  getSearchList.do) is answered with a redirect to the log-in page: never a file, never rows, never an error page.
  The log-in page says the sentence and holds the page to return to: the result view or taxon page the visitor was
  on (a direct request: the list of the same search, or the page of the taxon), never the download address.
- The Download controls stay visible to a visitor, with a title that says a login is needed.
- Logged in (staging, the test accounts): the log-in returns to that page; the file holds at most 5,000 records; an
  administrator's file holds them all.
- Open to visitors as before: the views of a search (list, species list and its table, View images, Map, Compare
  images, Field guide); the field guides, overview and maps of a taxon are in test_login_needed.py.

Read-only. Logs in (not in [parallel] of areas.toml). In a browser: test_browser_clicks.py. Rules:
test/.../util/DownloadLoginTest.java, tests/unit/test_downloads_need_login.py.
"""
import html
import re
from urllib.parse import parse_qs, urlsplit

import pytest

from antweb import BASE_URL, TIMEOUT, classify, new_session, post_login
from staging_accounts import ACCOUNTS, assert_staging, login, needs

SLOW = max(TIMEOUT, 120)
SENTENCE = ("Please log in to download specimen records. It is free; the login keeps AntWeb's servers from being "
            "overloaded by automated downloads.")
NEEDS_LOGIN = "You need to log in first; it is free."
SEARCH = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
          "&genus=Mystrium&genusSearchType=equals&country=Madagascar")
BIG_SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Madagascar"
TAXON_FILE = "/getSpecimenList.do?countryName=Comoros&taxonName=formicinaecamponotus"
SPECIES_PAGE = "/description.do?genus=nesomyrmex&species=clavipilis&rank=species"
TARGET = re.compile(r'<input type="hidden" name="target" value="([^"]*)"')
SHOWING = re.compile(r"Showing\s+[\d,]+(?:&ndash;|–)[\d,]+\s+of\s+([\d,]+)")


def _deployed():
    r = new_session().get(BASE_URL + "/getSearchList.do", timeout=TIMEOUT, allow_redirects=False)
    if r.status_code not in (301, 302, 303) or "why=download" not in r.headers.get("Location", ""):
        pytest.skip("downloads need a login: not deployed on this server")


def _refused(url, referer=None):
    """A visitor's request for a download address: the redirect, then the log-in page. Returns the page to return to."""
    s = new_session()
    headers = {"Referer": referer} if referer else {}
    first = s.get(BASE_URL + url, headers=headers, timeout=SLOW, allow_redirects=False)
    assert first.status_code in (301, 302, 303), f"{url}: HTTP {first.status_code}, not a redirect"
    location = first.headers.get("Location", "")
    assert urlsplit(location).path.endswith("/login.do"), f"{url}: redirected to {location}"
    assert parse_qs(urlsplit(location).query).get("why") == ["download"], location
    assert "attachment" not in first.headers.get("Content-Disposition", ""), f"{url}: a file for a visitor"
    assert "SpecimenCode\t" not in first.text and ".txt" not in first.text, f"{url}: data for a visitor"
    page = s.get(BASE_URL + url, headers=headers, timeout=SLOW, allow_redirects=True)
    assert page.status_code == 200, f"{url}: HTTP {page.status_code}"
    assert classify(page).category == "login", f"{url}: {classify(page)}"
    text = html.unescape(page.text)
    assert SENTENCE in text, f"{url}: the log-in page does not say why"
    assert text.count(SENTENCE) == 1
    assert 'name="userName"' in page.text and 'value="Create Account"' in page.text
    assert "SpecimenCode\t" not in page.text and "Download the tab-delimited file" not in page.text
    for trace in ("Stack trace", "\tat org.", "java.lang."):
        assert trace not in page.text, f"{url}: {trace} on the log-in page"
    m = TARGET.search(page.text)
    target = html.unescape(m.group(1)) if m else None
    if target is not None and "login.do" in target:
        target = None   # nothing to return to: the form names itself, and the log-in then leads to the home page
    if target is not None:
        assert "output=download" not in target and "getSpecimenList" not in target and "getSearchList" not in target, \
            f"{url}: after the login the visitor would land on a download ({target})"
        assert target.startswith("/") and not target.startswith("//") or urlsplit(target).hostname == urlsplit(BASE_URL).hostname, target
    return target


def test_a_visitors_search_download_is_the_log_in_page():
    _deployed()
    target = _refused(SEARCH + "&resultRank=specimen&output=download")
    # a direct request: the list of the same search
    assert target and target.startswith("/advancedSearch.do?"), target
    assert "genus=Mystrium" in target and "country=Madagascar" in target and "output=list" in target, target


def test_a_visitors_click_on_a_result_view_returns_to_that_view():
    """The click sends the view's address as its Referer: after the login the visitor is on that view again."""
    _deployed()
    for view in ("&output=mapSpecimen", "&output=viewImages", "&resultRank=species&output=list"):
        target = _refused(SEARCH + "&resultRank=specimen&output=download", referer=BASE_URL + SEARCH + view)
        assert target == SEARCH + view, f"{view}: {target}"


def test_a_page_of_another_site_is_never_the_page_to_return_to():
    _deployed()
    for url in (SEARCH + "&resultRank=specimen&output=download", TAXON_FILE, "/getSearchList.do"):
        target = _refused(url, referer="https://evil.example/advancedSearch.do?x=1")
        assert target is None or "evil.example" not in target, f"{url}: {target}"


@pytest.mark.parametrize("url", [
    TAXON_FILE,
    "/getSpecimenList.do?countryName=Madagascar&taxonName=formicidae",     # a family: no "genus or species only" for a visitor
    "/getSpecimenList.do?taxonName=myrmicinaenesomyrmex%20clavipilis",
    "/getSpecimenList.do",
])
def test_a_visitors_taxon_download_is_the_log_in_page(url):
    _deployed()
    target = _refused(url)
    if "taxonName=" in url:
        assert target and target.startswith("/description.do?") and "taxonName=" in target, target


def test_a_visitors_click_on_an_open_taxon_page_returns_to_that_page():
    """A taxon page loaded before the change asks the download address from its box: back to that page."""
    _deployed()
    assert _refused(TAXON_FILE, referer=BASE_URL + "/description.do?genus=camponotus&rank=genus&countryName=Comoros") \
        == "/description.do?genus=camponotus&rank=genus&countryName=Comoros"


def test_the_old_search_list_is_the_log_in_page():
    _deployed()
    _refused("/getSearchList.do")


def test_a_taxon_page_shows_a_visitor_the_download_with_the_way_to_log_in():
    _deployed()
    r = new_session().get(BASE_URL + SPECIES_PAGE, timeout=SLOW)
    assert r.status_code == 200
    m = re.search(r'<a id="download_data_login"([^>]*)>\s*Download\s*</a>', r.text)
    assert m, "a visitor sees no Download on a species page"
    attrs = html.unescape(m.group(1))
    href = re.search(r'href="([^"]*)"', attrs).group(1)
    assert urlsplit(href).path.endswith("/login.do"), href
    query = parse_qs(urlsplit(href).query)
    assert query.get("why") == ["download"], href
    back = query.get("target", [""])[0]
    assert "description.do" in back and "clavipilis" in back, f"the log-in would not return to this page: {back}"
    assert NEEDS_LOGIN in attrs, f"the title does not say that a login is needed: {attrs}"
    # no box that asks for the file, and no promise of one
    assert 'id="download_data_overlay"' not in r.text and 'id="tab_data"' not in r.text
    assert "getSpecimenList.do" not in r.text
    assert "You must log in to access this functionality" not in r.text
    # the link opens the log-in page with the sentence and returns to the species page
    page = new_session().get(BASE_URL + urlsplit(href).path + "?" + urlsplit(href).query, timeout=SLOW)
    assert classify(page).category == "login" and SENTENCE in html.unescape(page.text), classify(page)
    target = html.unescape(TARGET.search(page.text).group(1))
    assert "description.do" in target and "clavipilis" in target, target


def test_a_result_view_shows_a_visitor_the_download_and_says_a_login_is_needed():
    _deployed()
    for view in ("&resultRank=specimen", "&resultRank=species&output=list", "&output=viewImages"):
        r = new_session().get(BASE_URL + SEARCH + view, timeout=SLOW)
        if "Too many searches of this kind are running" in r.text:
            pytest.skip("a few searches at a time for visitors")
        m = re.search(r'<a id="tb_download"([^>]*)>Download</a>', r.text)
        assert m, f"{view}: a visitor sees no Download"
        attrs = html.unescape(m.group(1))
        assert "output=download" in attrs and "resultRank=specimen" in attrs, attrs
        assert 'title="The specimen records of this search as a tab-delimited file. ' + NEEDS_LOGIN + '"' in attrs, attrs
    # a search with more than 5,000 specimens: "Download gives the first 5,000 of N" is not said to a visitor
    r = new_session().get(BASE_URL + BIG_SEARCH + "&resultRank=specimen", timeout=SLOW)
    assert 'id="tb_download"' in r.text and 'id="tb_download_cap"' not in r.text


@pytest.mark.parametrize("view, mark", [
    ("&resultRank=specimen", 'id="results_tool_bar"'),
    ("&resultRank=species&output=list", 'id="tb_download_table"'),
    ("&output=viewImages", 'id="results_tool_bar"'),
    ("&output=mapSpecimen", 'id="results_tool_bar"'),
    ("&output=compareImages", 'id="results_tool_bar"'),
    ("&output=fieldGuide", '<h1 id="view_heading">Field guide</h1>'),
])
def test_the_views_of_a_search_stay_open_to_a_visitor(view, mark):
    r = new_session().get(BASE_URL + SEARCH + view, timeout=SLOW, allow_redirects=True)
    if "Too many searches of this kind are running" in r.text:
        pytest.skip("a few searches at a time for visitors")
    assert r.status_code == 200, f"{view}: HTTP {r.status_code}"
    assert classify(r).category == "ok", f"{view}: {classify(r)}"
    assert 'name="userName"' not in r.text and SENTENCE not in html.unescape(r.text), f"{view}: the log-in page"
    assert mark in r.text, f"{view}: not the view"


def test_the_table_of_a_species_list_stays_open_to_a_visitor():
    """"Download this table": one row per species with counts, no specimen records."""
    r = new_session().get(BASE_URL + SEARCH + "&resultRank=species&output=download", timeout=SLOW, allow_redirects=False)
    if "Too many searches of this kind are running" in r.text:
        pytest.skip("a few searches at a time for visitors")
    assert r.status_code == 200 and "attachment" in r.headers.get("Content-Disposition", ""), (r.status_code, r.headers)
    table = r.text.splitlines()
    assert table[0].split("\t")[:4] == ["Species", "Specimens", "Imaged", "Types"], table[0]
    assert "SpecimenCode" not in table[0]


@needs("uploader")
def test_after_the_login_the_user_is_on_the_page_again_and_gets_the_file():
    _deployed()
    assert_staging()
    user, password = ACCOUNTS["uploader"]
    s = new_session()
    view = SEARCH + "&output=mapSpecimen"
    page = s.get(BASE_URL + SEARCH + "&resultRank=specimen&output=download", headers={"Referer": BASE_URL + view},
                 timeout=SLOW, allow_redirects=True)
    assert SENTENCE in html.unescape(page.text)
    target = html.unescape(TARGET.search(page.text).group(1))
    assert target == view, target
    r = post_login(s, user, password, extra={"target": target, "why": "download"}, allow_redirects=False)
    assert r.status_code in (301, 302, 303), r.status_code
    location = r.headers.get("Location", "")
    assert location.endswith(view) and "output=download" not in location, f"after the login: {location}"
    assert s.get(BASE_URL + "/editSession.do", timeout=TIMEOUT).json().get("loggedIn")
    # logged in: the same address is the file
    r = s.get(BASE_URL + SEARCH + "&resultRank=specimen&output=download", timeout=SLOW, allow_redirects=False)
    assert r.status_code == 200 and "attachment" in r.headers.get("Content-Disposition", ""), (r.status_code, r.headers)
    lines = r.text.splitlines()
    assert lines[0].startswith("SpecimenCode\tSubfamily\tGenus\tSpecies"), lines[0][:80]
    assert 0 < len([l for l in lines[1:] if l.strip()]) <= 5000 + 200


def _total(session, search):
    m = SHOWING.search(session.get(BASE_URL + search + "&resultRank=specimen", timeout=SLOW).text)
    return int(m.group(1).replace(",", "")) if m else 0


@needs("uploader")
def test_a_logged_in_users_file_holds_at_most_5000_records():
    _deployed()
    s, _token, _id = login("uploader")
    total = _total(s, BIG_SEARCH)
    if total <= 6000:
        pytest.skip("this server has too few specimens from Madagascar to see the cap")
    r = s.get(BASE_URL + BIG_SEARCH + "&resultRank=specimen&output=download", timeout=max(TIMEOUT, 600))
    assert "attachment" in r.headers.get("Content-Disposition", ""), r.headers
    lines = [l for l in r.text.splitlines()[1:] if l.strip()]
    # (a note with a line break makes a short extra line, so a file of 5,000 records has a few lines more)
    assert 5000 <= len(lines) < 6000, f"{len(lines)} lines for a search of {total} specimens"
    # the views say what the file holds
    page = s.get(BASE_URL + BIG_SEARCH + "&resultRank=specimen", timeout=SLOW).text
    assert re.search(r'<p id="tb_download_cap"[^>]*>Download gives the first 5,000 of [\d,]+ specimen records\.', page)
    assert NEEDS_LOGIN not in html.unescape(page)
    # and the taxon page offers the box, not the way to the log-in page
    species = s.get(BASE_URL + SPECIES_PAGE, timeout=SLOW).text
    assert 'id="download_data"' in species and 'id="download_data_login"' not in species
    assert species.count('id="download_data_overlay"') == 1 and "getSpecimenList.do?" in species


@needs("admin")
def test_an_administrators_file_is_not_capped():
    _deployed()
    s, _token, _id = login("admin")
    for genus in ("Pheidole", "Camponotus", "Tetramorium", "Monomorium", "Strumigenys"):
        search = BIG_SEARCH + "&genusSearchType=equals&genus=" + genus
        total = _total(s, search)
        if 5200 < total <= 30000:
            break
    else:
        pytest.skip("no genus of Madagascar with 5,200 to 30,000 specimens on this server")
    r = s.get(BASE_URL + search + "&resultRank=specimen&output=download", timeout=max(TIMEOUT, 900))
    assert "attachment" in r.headers.get("Content-Disposition", ""), r.headers
    lines = [l for l in r.text.splitlines()[1:] if l.strip()]
    assert len(lines) >= total, f"{len(lines)} lines for {total} specimens of {genus}: an administrator's file was cut"
    page = s.get(BASE_URL + search + "&resultRank=specimen", timeout=SLOW).text
    assert 'id="tb_download_cap"' not in page


# --- a generated file is fetched only by the login that made it, or by an administrator (Brian Fisher, 23 Dec 2026) --

@needs("uploader")
@needs("noupload")
def test_a_generated_file_is_fetched_only_by_its_maker_or_an_administrator():
    """The Download of a taxon page writes a file and links it (web/data/specimenData/). Its address is refused to
    everyone but the login that made it and administrators (util.DownloadFileFilter): a visitor gets the log-in page
    of a download, another user a plain refusal."""
    _deployed()
    maker, _token, _id = login("uploader")
    r = maker.get(BASE_URL + TAXON_FILE, timeout=max(TIMEOUT, 300))
    link = re.search(r'href="([^"]+\.txt)"', r.text)
    assert link, r.text[:500]
    address = html.unescape(link.group(1))
    assert "/web/data/specimenData/" in address and re.search(r"-[0-9a-f]{32}\.txt$", address), address
    # the maker: the file, as the link of the page always gave it, and not to be kept by a cache on the way
    mine = maker.get(address, timeout=SLOW)
    assert mine.status_code == 200 and mine.text.startswith("SpecimenCode\t"), (mine.status_code, mine.text[:80])
    assert "no-store" in mine.headers.get("Cache-Control", ""), mine.headers
    # a visitor: the redirect to the log-in page with the sentence, no data
    visitor = new_session()
    first = visitor.get(address, timeout=SLOW, allow_redirects=False)
    assert first.status_code in (301, 302, 303), f"a visitor fetching a generated file: HTTP {first.status_code}"
    location = first.headers.get("Location", "")
    assert urlsplit(location).path.endswith("/login.do") and parse_qs(urlsplit(location).query).get("why") == ["download"], location
    assert "SpecimenCode" not in first.text
    page = visitor.get(address, timeout=SLOW, allow_redirects=True)
    assert classify(page).category == "login" and SENTENCE in html.unescape(page.text) and "SpecimenCode\t" not in page.text
    # the same for other spellings of the address
    path = urlsplit(address).path
    for spelled in (path.replace("/web/data/", "/web//data/"), path.replace("/specimenData/", "/specimenData/./"),
                    path.replace("/specimenData/", "/search/../specimenData/"), path + "?x=1"):
        other = new_session().get(BASE_URL + spelled, timeout=SLOW, allow_redirects=False)
        assert other.status_code != 200 and "SpecimenCode" not in other.text, f"{spelled}: HTTP {other.status_code}"
    # another logged-in user: refused in plain words
    someone, _token, _id = login("noupload")
    theirs = someone.get(address, timeout=SLOW, allow_redirects=False)
    assert theirs.status_code == 403, f"another user fetching the file: HTTP {theirs.status_code}"
    assert "SpecimenCode" not in theirs.text and "made by another login" in theirs.text, theirs.text[:200]
    # a visitor's file of 22 and 23 Dec: refused too (a cached page of a taxon, no login's file, would be served to any
    # logged-in user; never to a visitor)
    assert someone.get(BASE_URL + "/web/data/specimenData/20261222-visitor-countryName_Comoros-formicinaecamponotus.txt",
                       timeout=SLOW, allow_redirects=False).status_code == 403


@needs("uploader")
@needs("admin")
def test_an_administrator_fetches_a_file_another_login_made():
    _deployed()
    maker, _token, _id = login("uploader")
    r = maker.get(BASE_URL + TAXON_FILE, timeout=max(TIMEOUT, 300))
    address = html.unescape(re.search(r'href="([^"]+\.txt)"', r.text).group(1))
    admin, _token, _id = login("admin")
    got = admin.get(address, timeout=SLOW, allow_redirects=False)
    assert got.status_code == 200 and got.text.startswith("SpecimenCode\t"), (got.status_code, got.text[:80])


def test_no_visitor_file_of_22_and_23_december_is_served():
    """The files a visitor's taxon download left (named <day>-visitor-<place>-<taxon>.txt, guessable): the log-in page,
    whether or not the cleanup has removed the file."""
    _deployed()
    for day in ("20261222", "20261223"):
        url = f"/web/data/specimenData/{day}-visitor-countryName_Comoros-formicinaecamponotus.txt"
        r = new_session().get(BASE_URL + url, timeout=SLOW, allow_redirects=False)
        assert r.status_code in (301, 302, 303) and "why=download" in r.headers.get("Location", ""), f"{url}: HTTP {r.status_code}"
        assert "SpecimenCode" not in r.text


# --- no "Browse", no Anonymous login (Brian Fisher, 23 Dec 2026) ------------------------------------------------------

LOGIN_ONLY = ["/getSpecimenList.do?countryName=Comoros&taxonName=formicinaecamponotus", "/getSearchList.do",
              "/speciesListDownload.do?countryName=Comoros", "/compareResults.do", "/mapResults.do", "/fieldGuideResults.do",
              "/prepareCompareResults.do?resultRank=specimen", "/prepareMapResults.do?resultRank=specimen", "/statistics.do"]
OPEN = ["/fieldGuide.do?genus=mystrium&rank=genus&countryName=Madagascar", "/getComparison.do?genus=mystrium&rank=genus&project=allantwebants",
        SEARCH + "&output=viewImages", SEARCH + "&output=compareImages", SEARCH + "&resultRank=species&output=list",
        SPECIES_PAGE]


def test_the_log_in_page_has_no_browse_and_says_an_account_is_free():
    _deployed()
    r = new_session().get(BASE_URL + "/login.do", timeout=SLOW)
    assert 'value="Browse"' not in r.text and "anonymously" not in r.text
    m = re.search(r'<p id="account_is_free">(.*?)</p>', r.text, re.S)
    assert m and re.sub(r"<[^>]+>", "", m.group(1)).strip() == \
        "An AntWeb account is free: enter a user name and a password above and press Create Account.", r.text[-1500:]
    assert 'id="create_account"' in r.text and 'value="Create Account"' in r.text


def test_the_old_browse_value_gives_the_log_in_page_and_no_login():
    """The button is gone; a request that still posts its value gets the log-in page, no error, and the session is a
    visitor's: what needs a login asks for it, what is open to visitors answers as for someone never logged in."""
    _deployed()
    import antweb
    s = new_session()
    antweb.login_slot()   # a post to login.do: counted by the site's limit of 10 a minute
    r = s.post(BASE_URL + "/login.do", data={"value": "Browse", "isSubmit": "true"}, timeout=SLOW, allow_redirects=True)
    assert r.status_code == 200 and classify(r).category == "login", classify(r)
    assert 'name="userName"' in r.text and "Exception" not in r.text
    assert not s.get(BASE_URL + "/editSession.do", timeout=TIMEOUT).json().get("loggedIn")
    header = s.get(BASE_URL + SPECIES_PAGE, timeout=SLOW).text
    assert "Anonymous" not in re.sub(r"<script.*?</script>", "", header, flags=re.S) and ">Logout<" not in header
    for url in LOGIN_ONLY:
        mine, fresh = s.get(BASE_URL + url, timeout=SLOW), new_session().get(BASE_URL + url, timeout=SLOW)
        assert classify(mine).category == classify(fresh).category, f"{url}: {classify(mine)} / a visitor: {classify(fresh)}"
        assert classify(mine).category == "login", f"{url}: {classify(mine)}"
        assert "attachment" not in mine.headers.get("Content-Disposition", "")
    for url in OPEN:
        mine, fresh = s.get(BASE_URL + url, timeout=SLOW), new_session().get(BASE_URL + url, timeout=SLOW)
        if "Too many searches of this kind are running" in mine.text + fresh.text or "limit exceeded" in mine.text + fresh.text:
            continue
        assert classify(mine).category == classify(fresh).category == "ok", f"{url}: {classify(mine)} / a visitor: {classify(fresh)}"
