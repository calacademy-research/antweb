"""Managing the Feedback answers (Brian Fisher, 23 Dec 2026: "how will I know if there is a new feedback: a red dot
or something on the curator page ... a click mark if I dealt with them ... we need a system to manage them").

Each answer has a status (New, In progress, Done, No action) with a note; feedback.do lists what is open first and
changes one answer at a time by POST; administrators see the number of New answers as a red badge beside the
Feedback link of the Curate page and beside Curate in the site's header; the Monday digest lists what is still
open; feedback.do?format=tsv gives the open answers as lines. This file reads the sources (the wiring); the rules
are in test/.../util/FeedbackStatusTest.java and, against MySQL, FeedbackStatusDbTest.java."""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def _read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", newline="") as f:
        return f.read()


def _code(text):
    return re.sub(r"<%--.*?--%>|<!--.*?-->", "", text, flags=re.S)


def _java():
    return _read("src", "org", "calacademy", "antweb", "util", "Feedback.java")


def _action():
    return _read("src", "org", "calacademy", "antweb", "util", "FeedbackAction.java")


def _body():
    return _code(_read("web", "util", "feedback-body.jsp"))


def _method(java, signature):
    part = java[java.index(signature):]
    return part[:part.index("\n    }\n")]


# ---------- the red badge ----------

def test_the_curate_page_shows_the_badge_inside_the_feedback_item_for_administrators():
    links = _code(_read("web", "curate", "curatorLinks.jsp"))
    assert links.index("if (accessLogin.isAdmin())") < links.index("Feedback.adminBadge("), "badge outside the admin check"
    item = re.search(r"<li>(<a href=\"<%= domainApp %>/feedback\.do\">Feedback</a>.*?)</li>", links, flags=re.S)
    assert item, "no Feedback item"
    assert re.search(r"Feedback</a>\s*<%= (org\.calacademy\.antweb\.util\.)?Feedback\.adminBadge\(accessLogin\.isAdmin\(\)\) %>", item.group(1)), item.group(1)
    assert links.count("/feedback.do") == 1, "the badge must not be a second link"
    assert links.count("Feedback.adminBadge(") == 1


def test_the_site_header_shows_the_badge_beside_curate_for_administrators_only():
    for name, login in (("loginPanel.jsp", "tAccessLogin"), ("adminHeader.jsp", "accessLogin")):
        page = _code(_read("web", "common", name))
        call = "org.calacademy.antweb.util.Feedback.adminBadge(" + login + ".isAdmin())"
        assert page.count("Feedback.adminBadge(") == 1, name
        assert re.search(r"/curate\.do\">Curate</a>\s*<%= " + re.escape(call) + r" %>", page), name + ": no badge beside Curate"
        # the header asks nothing else of the feedback: no count, no connection of its own
        for word in ("Feedback.newCount", "Feedback.countNew", "getConnection", "prepareStatement"):
            assert word not in page, name + " uses " + word


def test_the_badge_asks_nothing_for_people_who_are_not_administrators():
    badge = _method(_java(), "public static String adminBadge(boolean isAdmin)")
    assert re.search(r"if \(!isAdmin\) return \"\";", badge), badge
    assert badge.index("if (!isAdmin)") < badge.index("newCount("), "the count is read before the check"


def test_the_count_is_one_cheap_query_kept_in_memory():
    java = _java()
    assert re.search(r'"select count\(\*\) from " \+ TABLE \+ " where status = \'new\'"', java), "the count query"
    assert "NEW_COUNT_MS = 60 * 60_000L" in java
    cached = _method(java, "public static int newCount(long now, CountSource source)")
    assert "s_newCountAt" in cached and "NEW_COUNT_MS" in cached
    # dropped when an answer is saved and when a status changes
    assert "forgetNewCount();" in _method(java, "public static int save(Connection c, Entry e, int loginId, int groupId)")
    assert "forgetNewCount();" in _method(java, "public static String setStatus(Connection c, int id, String status, String note, int loginId, boolean isAdmin")
    # the header's count never creates or alters the table
    source = _method(java, "static int countNewFromDb()")
    assert "ensureSchema" not in source and "alter table" not in source.lower()


# ---------- the list ----------

def test_the_default_tab_is_open_and_the_tabs_are_links():
    action = _action()
    assert 'Feedback.tabOf(request.getParameter("tab"))' in action
    assert 'return tab != null && TABS.contains(tab) ? tab : "open";' in _java()
    body = _body()
    for tab in ("open", "done", "noaction", "all"):
        assert '"' + tab + '"' in body, tab
    assert 'id="feedback-tabs"' in body
    assert '{"open", "Open"}' in body and 'id="fb-open-count"' in body, "Open (N)"
    assert "Mark all" not in body and "name=\"ids\"" not in body, "no bulk change is wanted"


def test_a_status_changes_by_post_with_the_form_token_for_administrators_only():
    body = _body()
    form = re.search(r"<form method=\"post\" action=\"<%= domainApp %>/feedback\.do\" class=\"fb-status-form\">(.*?)</form>", body, flags=re.S)
    assert form, "no status form"
    inner = form.group(1)
    assert inner.lstrip().startswith("<%= Csrf.field(request) %>") or inner.lstrip().startswith("<%= org.calacademy.antweb.util.Csrf.field(request) %>"), inner[:80]
    for field in ('name="op" value="status"', 'name="id"', 'name="tab"', 'name="note"', 'maxlength="<%= Feedback.NOTE_MAX %>"', 'name="status"'):
        assert field in inner, field
    assert not re.search(r"href=\"[^\"]*(op=status|status=)", body), "a status must never change by a link"
    action = _action()
    post = action[action.index('"status".equals(request.getParameter("op"))'):]
    post = post[:post.index("Feedback.Entry entry")]
    # in this order: POST only (the branch is inside the POST half), administrator, then the change
    assert action.index("if (!HttpUtil.isPost(request)) {") < action.index('"status".equals(request.getParameter("op"))')
    assert post.index("Check.admin(request, mapping)") < post.index("Feedback.setStatus("), "the admin check comes first"
    assert "true)" in post and "/feedback.do?tab=" in post, "POST, redirect, GET"
    # the token is checked for every POST of a signed-in person before any action runs
    srf = _read("src", "org", "calacademy", "antweb", "util", "SessionRequestFilter.java")
    assert "Csrf.check(request)" in srf
    assert '"/feedback.do"' not in _read("src", "org", "calacademy", "antweb", "util", "Csrf.java"), "feedback.do must not be exempt"


def test_everything_typed_is_escaped():
    body = _body()
    for expr in re.findall(r"<%=\s*(.*?)\s*%>", body, flags=re.S):
        ok = (expr.startswith(("Html.esc(", "Html.escAttr(", "Feedback.fromHtml(", "String.format(\"%,d\"", "Csrf.field(request)"))
              or expr in ("domainApp", "Feedback.NOTE_MAX", "rowId", "counts.getOrDefault(\"open\", 0)"))
        assert ok, "not escaped: " + expr
    for name in ("note", "statusLine", "tab", "flash"):
        assert not re.search(r"<%=\s*" + name + r"\s*%>", body), name + " is printed as typed"
    assert 'value="<%= Html.escAttr(note) %>"' in body


def test_the_page_asks_the_database_nothing_and_the_action_once_for_the_list():
    body = _body()
    for word in ("LoginDb", "LoginMgr.getLogin(", "getConnection", "prepareStatement", "createStatement", "Feedback.list(", "Feedback.counts(", "newCount("):
        assert word not in body, "the page uses " + word
    java = _java()
    assert "left join login s on s.id = f.status_by" in java, "who set the status comes with the rows"
    for sig in ("public static List<Map<String, String>> list(Connection c, String tab, int limit)",
                "public static List<Map<String, String>> open(Connection c, int limit)"):
        assert "SELECT_WITH_LOGIN" in _method(java, sig), sig


def test_the_page_says_what_new_means():
    body = _body()
    assert "New means no administrator has set a status yet" in body
    assert "setting a status, with a note saying what was done, is how an answer is closed" in body


# ---------- the export and the digest ----------

def test_the_tsv_is_for_administrators_and_is_text_alone():
    action = _action()
    get = action[action.index("if (!HttpUtil.isPost(request)) {"):action.index('"status".equals(request.getParameter("op"))')]
    assert get.index("Check.admin(request, mapping)") < get.index('"tsv".equals(request.getParameter("format"))'), "tsv before the admin check"
    assert 'response.setContentType("text/plain;charset=UTF-8");' in get
    assert "Feedback.tsv(Feedback.list(connection, \"open\"" in get
    assert "return null;" in get


def test_the_digest_lists_what_is_open_and_no_email_goes_out_per_answer_about_the_site():
    java = _java()
    run = _method(java, "public static String runDigest(Connection c, java.time.LocalDate today)")
    assert "open(c," in run and "lastWeek" not in java
    assert "AntwebProps.getDomainApp()" in run
    assert java.count("Emailer.") == 1, "one email only: the Monday digest"
    assert "Emailer." not in _action()


def test_the_upgrade_file_adds_the_columns():
    sql = _read("db", "upgrade", "9.6.0", "2026-12-23-feedback-status.sql")
    for col in ("status varchar(10) NOT NULL DEFAULT 'new'", "status_note varchar(500) NOT NULL DEFAULT ''",
                "status_by int NOT NULL DEFAULT 0", "status_at datetime NULL"):
        assert col in sql, col
    java = _java()
    for col in ("status varchar(10) not null default 'new'", "status_note varchar(\" + NOTE_MAX + \") not null default ''",
                "status_by int not null default 0", "status_at datetime null"):
        assert col in java, col
    assert "information_schema.columns" in java, "columns are added only when missing"


def test_this_file_and_the_java_tests_run_in_ci():
    ci = _read(".github", "workflows", "tests.yaml")
    assert "python3 tests/unit/test_feedback_management.py" in ci
    assert "TestRunner test.org.calacademy.antweb.util.FeedbackStatusTest" in ci
    assert "/t/org/calacademy/antweb/util/FeedbackStatusDbTest.java" in ci and re.search(r"util\.FeedbackStatusDbTest:\d+", ci)
    areas = _read("tests", "e2e", "areas.toml")
    assert '"test_feedback_management.py"' in areas


if __name__ == "__main__":
    import sys
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:   # noqa: BLE001
                failed += 1
                print("FAIL", name, "->", type(e).__name__, str(e)[:300])
    sys.exit(1 if failed else 0)
