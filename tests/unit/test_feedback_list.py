"""The administrators' list of Feedback answers (feedback.do: web/util/feedback.jsp, web/util/feedback-body.jsp,
Feedback.java) and the form's page text. Brian Fisher, 22 Dec 2026: the list showed the bare login id ("23")
instead of the person, was a bare page without the site's layout, did not say which view of a search the answer
was about, and ran the lines of a comment together."""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def _read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8") as f:
        return f.read()


def _code(text):
    return re.sub(r"<%--.*?--%>|<!--.*?-->", "", text, flags=re.S)


def _body():
    return _code(_read("web", "util", "feedback-body.jsp"))


def test_the_last_column_is_from_and_names_the_person():
    body = _body()
    assert "<th>From</th>" in body, "no column From"
    assert "Signed in" not in body
    # the cell is built (and escaped) in Feedback.fromHtml; the bare login id is not printed
    assert re.search(r'<td class="fb-from"><%= Feedback\.fromHtml\(r, domainApp\) %></td>', body), "From cell"
    assert 'r.get("login_id")' not in body, "the list prints the login id itself"


def test_every_other_value_is_escaped():
    body = _body()
    for key in ("created", "comment", "page"):
        assert re.search(r'<%= Html\.esc\(r\.get\("' + key + r'"\)\) %>', body), key + " is not escaped"
    # 2026-12-29 (D-743): a report of something amiss is named "report"; the page of a record is a link to it
    assert '<%= Html.esc(FeedbackReports.verdictLabel(r.get("verdict"))) %>' in body, "verdict is not escaped"
    for expr in re.findall(r"<%=\s*(.*?)\s*%>", body, flags=re.S):
        if "r.get(" in expr or "(r," in expr:
            assert expr.startswith("Html.esc(") or expr.startswith("Html.escAttr(") or expr.startswith("Feedback.fromHtml("), "unescaped: " + expr
    java = _read("src", "org", "calacademy", "antweb", "util", "Feedback.java")
    html = java[java.index("public static String fromHtml("):]
    html = html[:html.index("\n    }\n")]
    assert "Html.esc(fromName(" in html and "Html.esc(email)" in html and "Html.escAttr(" in html, html


def test_the_names_come_with_the_answers_in_one_query():
    java = _read("src", "org", "calacademy", "antweb", "util", "Feedback.java")
    assert "left join login l on l.id = f.login_id" in java
    for method in ("list", "open"):   # until 2026-12-23: recent and lastWeek
        part = java[java.index("public static List<Map<String, String>> " + method + "("):]
        part = part[:part.index("\n    }\n")]
        assert "SELECT_WITH_LOGIN" in part, method + " does not join the login"
    # no query a row: neither the page nor the cell's code asks the database or the login tables
    body = _body()
    for word in ("LoginDb", "LoginMgr.getLogin(", "getConnection", "prepareStatement", "createStatement"):
        assert word not in body, "the page looks up " + word
    cell = java[java.index("public static String fromName("):java.index("// The weekly digest")]
    for word in ("Connection", "LoginDb", "LoginMgr", "prepareStatement"):
        assert word not in cell, "From asks " + word + " for each row"


def test_comments_keep_their_line_breaks():
    body = _body()
    rule = re.search(r"#feedback-page td\.fb-comment \{([^}]*)\}", body)
    assert rule and "white-space: pre-wrap" in rule.group(1), "no pre-wrap on the comment cell"
    assert re.search(r'<td class="fb-comment"><%= Html\.esc\(r\.get\("comment"\)\) %></td>', body)


def test_the_page_has_the_administrators_layout():
    page = _code(_read("web", "util", "feedback.jsp"))
    # 2026-12-29 (D-743): a curator opens the page for the reports of the own upload group; FeedbackAction decides
    # what is listed and turns everybody else away.
    assert '<%@include file="/curate/curatorCheck.jsp" %>' in page
    action = _read("src", "org", "calacademy", "antweb", "util", "FeedbackAction.java")
    assert "Feedback.listOfGroup(connection, tab, curatorGroup, SHOWN)" in action
    assert action.count("Check.admin(request, mapping)") == 3, "the list and the status change still ask for an administrator"
    assert '<%@include file="/common/antweb_admin-defs.jsp" %>' in page
    assert '<tiles:put name="body-content" value="/util/feedback-body.jsp" />' in page
    assert "<html" not in page and "<body" not in page
    body = _body()
    assert '<%@include file="/common/toolsHead.jsp" %>' in body
    assert '<div class="aw-tools" id="feedback-page">' in body
    assert "isStaticCallCheck(request, out)" in body
    assert "<html" not in body and "<body" not in body


def test_the_form_sends_the_view_but_not_the_query():
    form = _code(_read("web", "common", "feedbackButton.jsp"))
    assert '<input type="hidden" name="output" id="fb_output">' in form
    assert '<input type="hidden" name="resultRank" id="fb_rank">' in form
    assert "getElementById('fb_page').value = location.pathname;" in form, "the page sent is the path only"
    assert "fbQuery.get('output')" in form and "fbQuery.get('resultRank')" in form
    assert not re.search(r"\.value\s*=\s*location\.(search|href)", form), "the whole query is sent"
    action = _read("src", "org", "calacademy", "antweb", "util", "FeedbackAction.java")
    assert 'request.getParameter("output")' in action and 'request.getParameter("resultRank")' in action


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
