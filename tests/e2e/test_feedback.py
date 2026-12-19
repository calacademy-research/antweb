"""The Feedback button of the tool pages (Brian Fisher, 2026-12-19): it is on search results and View images, and
feedback.do refuses an answer without a verdict (a POST that stores nothing; staging only). The list is for admins
(tests/e2e/expectations.json).
"""
import re

from antweb import BASE_URL, TIMEOUT, new_session

VIEW = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
        "&output=viewImages&searchType=equals&name=Mystrium+rogeri")
LIST = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
        "&genusSearchType=equals&genus=Mystrium")


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def test_the_tool_pages_have_a_feedback_button():
    for page in (VIEW, LIST):
        html = _get(page).text
        assert 'id="fb_open"' in html, "no Feedback button on " + page
        assert re.search(r'<form id="fb_form" method="post" action="[^"]*/feedback\.do"', html)


def test_an_answer_without_a_verdict_is_refused():
    r = new_session().post(BASE_URL + "/feedback.do", data={"verdict": "maybe", "comment": "test", "page": "/x.do"},
                           timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    assert r.json().get("error"), r.text[:200]
