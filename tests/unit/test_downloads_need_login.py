"""Every download of specimen records needs a login (Brian Fisher, 23 Dec 2026: "Downloads need a login again. My
'only if it is costly' of 21 Dec was about server load, not about giving away data. Every download of specimen
records, from search results and from taxon pages, requires a login: 5,000 limit for logged-in users, none for
administrators. A visitor who clicks Download gets the login page with one sentence saying why, then returns to the
same page. Field guides, maps and Compare images stay open to visitors.").

The downloads of specimen records: the Download of a search's result views (advancedSearch.do?...&output=download,
search.SearchAction), the Download of a taxon page (getSpecimenList.do, util.SpecimenListAction) and the old
getSearchList.do (search.SearchListAction, no page links to it). The rule is in one place (util.DownloadLimits.capFor:
a visitor refused, a user 5,000, an administrator all); the log-in page, its sentence and the page to return to are
in util.DownloadLogin. A login without an account ("Browse" on the log-in page) is a visitor. The species list's
"Download this table" (species with counts, no specimen records) and the place page's species list stay as they were.
Reads the sources; the Java rules are in DownloadLoginTest and TaxonDownloadTest; on a server:
tests/e2e/test_downloads_need_login.py.

Run: python3 tests/unit/test_downloads_need_login.py
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = "src/org/calacademy/antweb/"
SENTENCE = ("Please log in to download specimen records. It is free; the login keeps AntWeb's servers from being "
            "overloaded by automated downloads.")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def code_only(java):
    java = re.sub(r"/\*.*?\*/", " ", java, flags=re.S)
    return re.sub(r"(?m)//.*$", " ", java)


def test_the_rule_is_in_one_place():
    limits = code_only(read(SRC + "util/DownloadLimits.java"))
    assert "MAX_RECORDS = 5000" in limits and "REFUSED = -1" in limits
    assert "public static int capFor(boolean hasAccount, boolean isAdmin)" in limits
    assert "public static boolean needsLogin(int cap)" in limits
    # no second rule that gives a visitor a file
    assert "downloadCap" not in code_only(read(SRC + "util/VisitorLimits.java")), "VisitorLimits still has a cap for a visitor's download"
    for rel in ("util/SpecimenListAction.java", "search/SearchAction.java", "search/SearchListAction.java"):
        action = code_only(read(SRC + rel))
        if "SearchAction" not in rel:   # (SearchAction has the limit of a search that is not paged, 50,000)
            assert "5000" not in action, rel + " has a cap of its own"
        assert "MAX_RECORDS" not in action or "DownloadLimits.MAX_RECORDS" in action, rel
        assert "VisitorLimits.downloadCap(" not in action, rel
        assert "DownloadLogin.cap(" in action, rel + " does not take the cap of this login from the one rule"
    login = code_only(read(SRC + "util/DownloadLogin.java"))
    assert "DownloadLimits.capFor(hasAccount(login)" in login
    assert '"' + SENTENCE + '"' in re.sub(r'"\s*\+\s*"', "", login), "the sentence of the log-in page changed"


def test_a_login_without_an_account_is_a_visitor():
    """"Browse" on the log-in page puts a login named Anonymous, without an id, in the session."""
    login = code_only(read(SRC + "util/DownloadLogin.java"))
    has = login[login.index("public static boolean hasAccount(Login login)"):]
    has = has[:has.index("\n    }")]
    assert "login == null" in has and "getId() <= 0" in has and "Anonymous" in has


def test_the_taxon_download_asks_for_a_login_before_anything_is_read():
    action = code_only(read(SRC + "util/SpecimenListAction.java"))
    check = action.index("DownloadLogin.forTaxon(request)")
    assert action.index("Check.valid(request, mapping)") < check, "the request is no longer checked"
    for later in ("OverviewMgr.getAndSetOverview(", "DBUtil.getConnection(", "new TaxonDb(", "writeFile(", "createDirectory("):
        assert check < action.index(later), "a visitor's request reaches " + later
    assert "DownloadLimits.isDownloadRank(rank)" in action and "DownloadLimits.RANK_REFUSED" in action
    assert "Specimen.getDataHeader()" in action, "the first line of the file changed"
    assert "DownloadLimits.taxonFileName(" in action and "randomToken()" in action
    # written under another name and moved into place when complete
    write = action.index("writeFile(")
    assert "DownloadLimits.tempFileName(" in action[:write]
    assert "Files.move(" in action[write:] and "ATOMIC_MOVE" in action[write:]


def test_nothing_is_left_of_the_files_of_visitors():
    """22 Dec 2026, for one day: a visitor's file was named by what it held and served again all day."""
    action = code_only(read(SRC + "util/SpecimenListAction.java"))
    limits = code_only(read(SRC + "util/DownloadLimits.java"))
    for gone in ("visitorFileName", "visitorFileReusable", "visitorFilesFull", "countVisitorFiles", "VISITOR_FILES_FULL",
                 "DownloadLimiter"):
        assert gone not in action and gone not in limits, gone
    assert not os.path.exists(os.path.join(ROOT, SRC, "util/DownloadLimiter.java"))
    assert '"visitor"' not in limits, "a file name for a visitor without a login"


def test_the_search_download_asks_for_a_login_and_the_table_stays_open():
    action = code_only(read(SRC + "search/SearchAction.java"))
    block = action[action.index("if (Output.DOWNLOAD.equals(output)) {"):]
    block = block[:block.index("if (Output.COMPARE_IMAGES.equals(output)")]
    # the specimen records: a login first; the table of a species list (names and counts) as before
    records = block.index("if (!ResultRank.isTaxonRank(resultRank)) {")
    check = block.index("DownloadLogin.forSearch(request)")
    assert records < check < block.index("doDownloadSpecimens("), "the file is made before the login is asked for"
    assert "s_fullSearchLimiter" not in block, "no visitor reaches the download: nothing to let in a few at a time"
    dl = action[action.index("private ActionForward doDownloadSpecimens("):]
    dl = dl[:dl.index("\n    }\n")]
    assert "DownloadLogin.cap(" in dl, "the specimen download lost its cap (5,000; administrators all)"
    # belt and braces: the method itself gives a visitor no file
    assert "DownloadLimits.needsLogin(cap)" in dl and dl.index("DownloadLimits.needsLogin(cap)") < dl.index("startFile(")
    assert "TaxonTable.tsv(" in action, "the species list lost its table"


def test_the_old_search_list_asks_for_a_login_too():
    action = code_only(read(SRC + "search/SearchListAction.java"))
    assert action.index("DownloadLogin.forSearchList(request)") < action.index("getConnection()")


def test_the_redirect_goes_to_the_log_in_page_with_the_reason_and_the_page_to_return_to():
    login = code_only(read(SRC + "util/DownloadLogin.java"))
    assert 'WHY_PARAM = "why"' in login and 'WHY = "download"' in login
    assert "new ActionForward(loginPath(" in login and ", true)" in login, "not a redirect"
    # the page to return to: a same-site relative path only (the rule of Check.loginForFeature)
    assert login.count("Check.relativeTarget(") >= 2 and "Check.sameSitePath(" in login
    for method in ("forSearch", "forTaxon", "forSearchList"):
        body = login[login.index("public static ActionForward " + method + "(HttpServletRequest request)"):]
        body = body[:body.index("\n    }")]
        assert "hasAccount(LoginMgr.getAccessLogin(request))" in body, method + " does not ask who is logged in"
        assert "return null" in body
    assert "getSession(" not in login, "the page to return to is taken from the session"


def test_the_log_in_page_shows_the_sentence_and_keeps_it_through_a_wrong_password():
    body = read("web/login-body.jsp")
    assert 'DownloadLogin.sentenceFor(request.getParameter(DownloadLogin.WHY_PARAM))' in body
    assert "Html.esc(loginMessage)" in body, "the sentence is not escaped"
    assert re.search(r'<input type=\\"hidden\\" name=\\"" \+ DownloadLogin\.WHY_PARAM \+ "\\" value=\\"" \+ DownloadLogin\.WHY', body), \
        "a wrong password loses the sentence"
    # nothing of the address is shown: the page knows one reason and one sentence
    assert 'request.getParameter("why")' not in body and "getParameter(DownloadLogin.WHY_PARAM) %>" not in body


def test_the_download_of_a_search_stays_visible_and_says_a_login_is_needed():
    bar = read("web/search/compareImagesLink.jsp")
    assert ("int ciCap = org.calacademy.antweb.util.DownloadLogin.cap(org.calacademy.antweb.util.LoginMgr.getAccessLogin(request));"
            in bar), "the cap of the tool bar is not the one of this login"
    assert "boolean ciNeedsLogin = org.calacademy.antweb.util.DownloadLimits.needsLogin(ciCap);" in bar
    assert "ciNeedsLogin ? org.calacademy.antweb.util.DownloadLogin.SEARCH_TITLE : org.calacademy.antweb.search.ResultCounts.downloadTitle(ciTotal, ciCap)" in bar
    link = re.search(r'<a id="tb_download"[^\n]*', bar).group(0)
    assert "ciNeedsLogin" not in link and "resultRank=specimen&amp;output=download" in link, "the button is not there for a visitor"
    # "Download gives the first 5,000 of N" is for someone who gets a file
    assert "ciNeedsLogin ? null : org.calacademy.antweb.search.ResultCounts.firstOf(ciTotal, ciCap)" in bar
    login = code_only(read(SRC + "util/DownloadLogin.java"))
    assert 'NEEDS_LOGIN = "You need to log in first; it is free."' in login
    assert "SEARCH_TITLE" in login and "TAXON_TITLE" in login


def test_the_download_of_a_taxon_page_stays_visible_and_leads_a_visitor_to_the_log_in_page():
    tools = read("web/common/pageToolLinks.jsp")
    assert 'if (Utility.notBlank(taxon.getGenus())) { %>' in tools, "Download is offered for a taxon with a genus only"
    assert "org.calacademy.antweb.util.DownloadLogin.cap(ptDownloadLogin)" in tools
    assert "org.calacademy.antweb.util.DownloadLimits.needsLogin(ptDownloadCap)" in tools
    visitor = re.search(r'<a id="download_data_login"[^\n]*', tools)
    assert visitor, "a visitor sees no Download"
    visitor = visitor.group(0)
    assert ">Download</a>" in visitor and 'rel="nofollow"' in visitor
    assert 'href="<%= org.calacademy.antweb.util.Html.escAttr(ptLoginHref) %>"' in visitor
    assert 'title="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.DownloadLogin.TAXON_TITLE) %>"' in visitor
    assert "getSpecimenList.do" not in visitor and "loadTabData" not in visitor, "a visitor's click still asks for the file"
    # back to this page after the login, as the header's Login link (common/loginPanel.jsp)
    assert "org.calacademy.antweb.util.DownloadLogin.loginHref(util.getDomainApp(), HttpUtil.getTarget(request))" in tools
    # a logged-in user: the box, as before
    assert re.search(r'<span id="download_data" title="<%= [^%]*Html\.escAttr\(', tools)
    assert "getSpecimenList.do?" in tools and "loadTabData(" in tools


def test_the_box_of_the_taxon_download_is_for_logged_in_users():
    box = read("web/common/data_download_overlay.jsp")
    assert "MUST_LOGIN_MESSAGE %>" not in box
    assert box.count('<div id="download_data_overlay"') == 1, "two boxes with one id"
    assert 'id="tab_data"' in box and "click the link, or right-click it and save the file.</p>" in box
    assert "org.calacademy.antweb.util.DownloadLogin.cap(ddoLogin)" in box
    guard = box.index("if (!org.calacademy.antweb.util.DownloadLimits.needsLogin(ddoCap)) {")
    assert guard < box.index('<div id="download_data_overlay"'), "a visitor's page still holds the box"
    assert "VisitorLimits.downloadNote(" in box and 'id="download_cap_note"' in box
    tools = read("web/common/pageToolLinks.jsp")
    for src in (box, tools):
        assert "getTaxonSet().getSpecimenCount()" in src
        assert "Db(" not in src.split("VisitorLimits.downloadNote(")[1][:400]


def test_what_stays_open_to_visitors_is_not_touched():
    """Field guides, maps, Compare images, View images and the species list."""
    for rel in ("search/FieldGuideAction.java", "BrowseAction.java"):
        action = code_only(read(SRC + rel))
        assert "DownloadLogin" not in action and "loginForFeature" not in action, rel
    search = code_only(read(SRC + "search/SearchAction.java"))
    # (twice: where the download is chosen, and in the method that writes the file)
    assert search.count("DownloadLogin.forSearch(request)") == 2 and search.count("DownloadLogin.for") == 2, \
        "more than the download of a search asks for a login"
    bar = read("web/search/compareImagesLink.jsp")
    for button in ("tb_list", "tb_species", "tb_view_images", "tb_map", "tb_compare_images", "tb_field_guide"):
        line = re.search(r'<a id="' + button + r'"[^\n]*', bar).group(0)
        assert "ciNeedsLogin" not in line and "login.do" not in line, button
    table = read("web/search/advancedSearchResultsByTaxon-body.jsp")
    assert 'id="tb_download_table"' in table and "login" not in re.search(r'<a id="tb_download_table"[^\n]*', table).group(0).lower()


def test_the_tests_and_documents_follow():
    exp = read("tests/e2e/expectations.json")
    assert '"/getSpecimenList": "login"' in exp, "an anonymous getSpecimenList.do is expected to give something else than the log-in page"
    assert '"/getSearchList": "login"' in exp
    areas = read("tests/e2e/areas.toml")
    assert "test_downloads_need_login.py" in areas
    e2e = read("tests/e2e/test_downloads_need_login.py")
    assert SENTENCE in re.sub(r'"\s*\n\s*"', "", e2e)
    guide = read("docs/guides/downloads.md")
    row = [l for l in guide.splitlines() if "`getSpecimenList.do`" in l and l.startswith("|")][0]
    assert "Login needed" in row and "No login" not in row
    assert SENTENCE in guide
    assert "visitorFileName" not in guide and "MAX_VISITOR_FILES_A_DAY" not in guide
    catalog = [l for l in read("docs/catalog/actions.md").splitlines() if l.startswith("| `/getSpecimenList.do`")][0]
    assert "open to visitors" not in catalog and "| login |" in catalog
    flows = read("docs/flows/search.md")
    row = [l for l in flows.splitlines() if l.startswith("| `...&output=download`")][0]
    assert "log-in page" in row and "no login" not in row.lower()
    work = read(".github/workflows/tests.yaml")
    assert "python3 tests/unit/test_downloads_need_login.py" in work and "test_taxon_download_open.py" not in work
    assert "DownloadLoginTest" in work
    # no page or note still says that a visitor gets a file
    for rel in ("web/search/compareImagesLink.jsp", "web/common/pageToolLinks.jsp", "web/common/data_download_overlay.jsp",
                "src/org/calacademy/antweb/util/VisitorLimits.java", "src/org/calacademy/antweb/util/SpecimenListAction.java"):
        text = read(rel)
        for old in ("Open to visitors", "open to visitors", "no login needed", "Open to every visitor"):
            if rel.endswith("VisitorLimits.java") and old in ("Open to visitors", "open to visitors"):
                continue   # the tools that are open to visitors are named there
            assert old not in text or "download" not in text[max(0, text.index(old) - 200):text.index(old) + 200].lower(), \
                rel + " still says the download is " + old.lower()


# --- a generated file is fetched only by the login that made it, or by an administrator (Brian Fisher, 23 Dec 2026,
# 08:24: "a generated download file can only be fetched by the logged-in user who made it, or by an administrator.
# When it goes live, also delete the leftover generated files that visitors made on 22 and 23 December.") ---------

def test_the_two_folders_are_behind_a_filter_that_asks_who_fetches():
    web = read("WEB-INF/web.xml")
    assert "<filter-class>org.calacademy.antweb.util.DownloadFileFilter</filter-class>" in web
    mapping = web[web.index("<filter-name>DownloadFileFilter</filter-name>", web.index("<filter-mapping>", web.index("DownloadFileFilter</filter-class>"))):]
    mapping = mapping[:mapping.index("</filter-mapping>")]
    assert "<url-pattern>/web/data/specimenData/*</url-pattern>" in mapping and "<url-pattern>/web/data/search/*</url-pattern>" in mapping
    for dispatcher in ("REQUEST", "FORWARD", "INCLUDE"):
        assert "<dispatcher>" + dispatcher + "</dispatcher>" in mapping, dispatcher
    # Caddy sends *.txt on to Tomcat, where the filter is: nothing serves these folders before it
    for caddy in ("docker/caddy/Caddyfile", "docker/caddy/Caddyfile.common"):
        text = read(caddy)
        assert "file_server" not in text and "/web/data" not in text, caddy + " serves or names web/data itself"
    f = code_only(read(SRC + "util/DownloadFileFilter.java"))
    who = f.index("DownloadLogin.hasAccount(login)")
    redirect = f.index("response.sendRedirect(")
    refused = f.index("HttpServletResponse.SC_FORBIDDEN")
    passed = f.index("chain.doFilter(")
    assert who < redirect < refused < passed, "the file is served before the login and the maker are checked"
    assert f.count("chain.doFilter(") == 1, "a second way through the filter"
    assert "DownloadLogin.fileLoginPath(request)" in f, "a visitor does not get the log-in page of a download"
    assert "DownloadFiles.mayFetch(dir, name, login.getId()" in f
    assert '"private, no-store"' in f, "a served file may be kept by a cache between the server and the user"
    files = code_only(read(SRC + "util/DownloadFiles.java"))
    may = files[files.index("public static boolean mayFetch("):]
    may = may[:may.index("\n    }")]
    assert "isAdmin" in may and "makerId > 0" in may and "makerId == loginId" in may


def test_the_actions_still_name_their_files_by_login_and_a_random_part():
    taxon = code_only(read(SRC + "util/SpecimenListAction.java"))
    assert "DownloadLimits.taxonFileName(" in taxon and "accessLogin.getId()" in taxon and "randomToken()" in taxon
    search = code_only(read(SRC + "search/SearchListAction.java"))
    assert 'accessLogin.getId() + "-" + randomPart() + "search.txt"' in search
    # one cleanup for both folders, in place of each action's own
    for action in (taxon, search):
        assert "DownloadFiles.cleanUp(" in action
        assert "removeOldFiles(dir" not in action and "removeOldFiles(new" not in action, "a second cleanup with a rule of its own"


def test_the_cleanup_runs_at_start_up_and_with_the_nightly_cleanup_by_the_same_rule():
    listener = code_only(read(SRC + "util/AppContextListener.java"))
    assert "DownloadFiles.cleanUp(" in listener, "no cleanup when the application starts"
    files = read(SRC + "util/DownloadFiles.java")
    script = read("bin/clearDisk.py")
    # the same patterns in the application and in the 21:00 script
    for name in ("USER_FILE", "SEARCH_FILE", "VISITOR_FILE", "TEMP_FILE"):
        java = re.search(name + r' = "((?:[^"\\]|\\.)*)";', files).group(1).replace("\\\\", "\\")
        py = re.search(name + r" = r'([^']*)'", script).group(1)
        assert java == py, name + ": " + java + " / " + py
    assert "'/usr/local/antweb/web/data/specimenData'" in script and "'/usr/local/antweb/web/data/search'" in script
    assert "cleanDownloadFiles()" in script[script.index("def main():"):]


def _clear_disk():
    import importlib.util
    spec = importlib.util.spec_from_file_location("clearDisk", os.path.join(ROOT, "bin", "clearDisk.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def test_what_the_nightly_cleanup_deletes():
    """The table of DownloadFilesTest.testWhatTheCleanupDeletes, for bin/clearDisk.py."""
    import tempfile
    import time
    cd = _clear_disk()
    hexa = "0123456789abcdef0123456789abcdef"
    user = "20261223-081500-22-Comoros-formicinaecamponotus-" + hexa + ".txt"
    visitor = "20261222-visitor-countryName_Madagascar-formicinaecamponotus.txt"
    search = "2026-12-23 08:15:02-22-" + hexa + "search.txt"
    t, s = "specimenData", "search"
    assert cd.deletesDownloadFile(t, user, True) and not cd.deletesDownloadFile(t, user, False)
    assert cd.deletesDownloadFile(s, search, True) and not cd.deletesDownloadFile(s, search, False)
    assert cd.deletesDownloadFile(s, "2026-10-20 08:15:02-7search.txt", True)
    assert cd.deletesDownloadFile(t, "tmp-" + hexa + "-" + user, True) and not cd.deletesDownloadFile(t, "tmp-" + hexa + "-" + user, False)
    for name in (visitor, "20261223-visitor-project_allantwebants-myrmicinaepheidole.txt", "20261223-visitor--x.txt", "tmp-" + hexa + "-" + visitor):
        assert cd.deletesDownloadFile(t, name, False) and cd.deletesDownloadFile(t, name, True), name
    # any other .txt of the taxon folder (a cached page): after a day, as the cleanup of the folder always did
    for cached in ("Comoros-formicinaecamponotus.txt", "allantwebants-myrmicinae.txt", "readme.txt", "visitor.txt"):
        assert cd.deletesDownloadFile(t, cached, True) and not cd.deletesDownloadFile(t, cached, False), cached
    assert cd.deletesDownloadFile(s, "oldsearch.txt", True) and not cd.deletesDownloadFile(s, "oldsearch.txt", False)
    for other in ("20261222-visitor-x.tmp", "20261223-081500-22-Comoros-x.csv", ".htaccess", "search.txt.bak"):
        assert not cd.deletesDownloadFile(t, other, True) and not cd.deletesDownloadFile(t, other, False), other
    assert not cd.deletesDownloadFile(s, "notes.txt", True) and not cd.deletesDownloadFile(s, visitor, True)
    assert not cd.deletesDownloadFile("fieldGuide", visitor, True) and not cd.deletesDownloadFile("", user, True)
    with tempfile.TemporaryDirectory() as root:
        taxon, found, other = (os.path.join(root, d) for d in ("specimenData", "search", "fieldGuide"))
        for d in (taxon, found, other, os.path.join(taxon, "sub")):
            os.makedirs(d)
        now = time.time()
        files = [(taxon, user, 1, True), (taxon, "20261221-081500-22-Comoros-x-" + hexa + ".txt", 30, False),
                 (taxon, visitor, 1, False), (taxon, "Comoros-formicinaecamponotus.txt", 300, False),
                 (taxon, "Madagascar-formicinaecamponotus.txt", 3, True), (taxon, "notes.csv", 300, True),
                 (os.path.join(taxon, "sub"), visitor, 300, True), (found, search, 2, True),
                 (found, "2026-12-20 08:15:02-22-" + hexa + "search.txt", 70, False), (found, "notes.txt", 300, True),
                 (other, visitor, 300, True)]
        for d, name, hours, _kept in files:
            with open(os.path.join(d, name), "w") as f:
                f.write("x")
            os.utime(os.path.join(d, name), (now - hours * 3600, now - hours * 3600))
        os.symlink(os.path.join(other, visitor), os.path.join(taxon, "20261222-visitor-link-x.txt"))
        assert cd.cleanDownloadFiles([taxon, found]) == 4
        for d, name, _hours, kept in files:
            assert os.path.exists(os.path.join(d, name)) == kept, name
        assert os.path.islink(os.path.join(taxon, "20261222-visitor-link-x.txt")), "a link was deleted"
        assert cd.cleanDownloadFiles([taxon, found, os.path.join(root, "none")]) == 0


def test_the_documents_say_who_fetches_a_file_and_what_is_cleaned():
    guide = read("docs/guides/downloads.md")
    assert "only by the login that made it, or by an administrator" in guide
    assert "DownloadFileFilter" in guide and "DownloadFiles.cleanUp" in guide and "clearDisk.py" in guide
    assert "served from the web directory by their address" not in guide, "the guide still says the files are open by address"
    work = read(".github/workflows/tests.yaml")
    assert "DownloadFilesTest" in work
    e2e = read("tests/e2e/test_downloads_need_login.py")
    assert "def test_a_generated_file_is_fetched_only_by_its_maker_or_an_administrator(" in e2e


# --- no "Browse", no Anonymous login (Brian Fisher, 23 Dec 2026, 08:40: "'Browse': yes, remove the button and the
# Anonymous login in the downloads pull request. End any open Anonymous sessions when it goes live. The login page
# says in one sentence that an account is free, with the link to register.") ------------------------------------

def test_the_log_in_page_has_no_browse_and_says_an_account_is_free():
    page = read("web/login-body.jsp")
    assert 'value="Browse"' not in page and "anonymously" not in page
    m = re.search(r'<p id="account_is_free">(.*?)</p>', page, re.S)
    assert m, "the log-in page does not say that an account is free"
    assert re.sub(r"<[^>]+>", "", m.group(1)).strip() == \
        "An AntWeb account is free: enter a user name and a password above and press Create Account."
    # the way to register is on this page: the Create Account button of the form (LoginAction.createAccount)
    assert '<a href="#create_account">Create Account</a>' in m.group(1)
    assert re.search(r'<input[^>]*id="create_account"[^>]*value="Create Account"', page)


def test_nothing_makes_or_accepts_a_login_without_an_account():
    mgr = code_only(read(SRC + "util/LoginMgr.java"))
    assert "getAnonLogin" not in mgr and "isAnonLogin" not in mgr and '"Anonymous"' not in mgr
    for rel in ("LoginAction.java", "util/LoginMgr.java"):
        assert "getAnonLogin" not in read(SRC + rel)
    action = code_only(read(SRC + "LoginAction.java"))
    # the old button's value: the log-in page, before anything else is done with the request
    browse = action.index('if ("Browse".equals(value)) return mapping.findForward("failure");')
    assert browse < action.index("Turnstile.check(") and browse < action.index("LoginMgr.logIn(")
    # every check reads the session's login through one place, which gives none for a login without an id
    get = mgr[mgr.index("public static Login getAccessLogin(HttpServletRequest request)"):]
    get = get[:get.index("\n    }")]
    assert "sessionLogin(" in get and 'session.removeAttribute("accessLogin")' in get
    assert "public static boolean hasAccount(Login login)" in mgr and "public static Login sessionLogin(Login stored)" in mgr
    set_ = mgr[mgr.index("public static void setAccessLogin(HttpServletRequest request, Login login)"):]
    set_ = set_[:set_.index("\n    }")]
    assert "sessionLogin(login)" in set_, "a login without an account can still be put in a session"
    # no reader of the session's login beside it
    for root, _dirs, names in os.walk(os.path.join(ROOT, "src")):
        for name in names:
            if not name.endswith(".java"):
                continue
            rel = os.path.relpath(os.path.join(root, name), ROOT)
            text = code_only(read(rel))
            if 'getAttribute("accessLogin")' in text:
                assert rel.endswith(("util/LoginMgr.java", "home/LoginDb.java")), rel + " reads the session's login itself"
    e2e = read("tests/e2e/test_downloads_need_login.py")
    assert "def test_the_old_browse_value_gives_the_log_in_page_and_no_login(" in e2e


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
