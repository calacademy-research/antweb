"""What users and administrators read says the same as the API does since 2026-12-23 (Brian Fisher: "A request
without a key gets a clear answer instead of data: this needs a free key, here is where to register, it takes a
minute"): the API page (api.do), the guide for programs (llms.txt), the registration page (apiKey.do), the admin page
of the keys (apiKeys.do), the docs and the release notes no longer promise data without a key, and name the
registration page and the X-API-Key header. Run: python3 tests/unit/test_api_key_required_docs.py
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
REGISTER = "https://www.antweb.org/apiKey.do"


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8", newline="") as f:
        return f.read()


def plain(html):
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", html))


def test_the_api_page_says_a_key_is_needed():
    page = read("web/documentation/api/apiV3_1-body.jsp")
    text_ = plain(page)
    assert "Limited access without a key" not in text_ and "Without a key (per IP address)" not in text_
    assert "1,250" not in text_, "the no-key limits are no longer offered"
    assert "Every data request needs a free API key" in text_, "api.do says a key is needed"
    assert "HTTP 401 (Unauthorized)" in text_ and "X-API-Key" in text_ and "/apiKey.do" in page
    assert "it takes a minute" in text_
    # the limits table: the levels with a key only
    table = page[page.index('id="v4-limits"'):]
    table = table[:table.index("</table>")]
    assert "<th>With a free registered key</th>" in table and table.count("<th>") == 2, table


def test_the_api_page_tells_one_story():
    """Production review of 24 Dec 2026: the page said version 3.1 "has ended" at the top and "When version 4 opens"
    further down, was titled "Version 3.1", and still gave rules for requests without a key."""
    text_ = plain(read("web/documentation/api/apiV3_1-body.jsp"))
    assert "Version 3.1 has ended" in text_ and "When version 4 opens" not in text_, "version 4 opened on 12 Nov 2026"
    assert "AntWeb API Version 3.1" not in text_, "the heading names the version that has ended"
    for old in ("requires an API key", "seconds with a key", "With a key, total=true", "moves to registered API keys"):
        assert old not in text_, "every request has a key now, so this rule is out of date: " + old
    assert "A count that takes longer than 20 seconds is not reported" in text_


def test_the_guide_for_programs_says_a_key_is_needed():
    text_ = read("web/llms.txt")
    assert "Without a key (per IP address)" not in text_ and "1,250" not in text_
    assert "Every data request needs a free API key" in text_ and REGISTER in text_ and "`X-API-Key`" in text_
    assert "HTTP 401" in text_ and "api_key_required" in text_


def test_the_registration_page_does_not_speak_of_requests_without_a_key():
    text_ = plain(read("web/apiKey-body.jsp"))
    assert "higher limits than requests without a key" not in text_
    assert "needs a free API key" in text_


def test_the_admin_page_explains_the_row_without_a_key():
    src = read("src/org/calacademy/antweb/curate/ApiKeysAction.java")
    assert "without a key, \" + ApiKeys.NO_KEY_PER_MINUTE" not in src, "no default limits without a key are offered"
    assert "HTTP 401" in src and "get no data" in src


def test_the_docs_and_the_release_notes():
    flow = read("docs/flows/api.md")
    assert "### A key is needed (2026-12-23)" in flow and "v4KeyRequired=false" in flow and "api_key_required" in flow
    assert "OPEN_WITHOUT_KEY" in flow and "tests/unit/test_api_key_required.py" in flow
    api_md = read("docs/API.md")
    assert "needs no login" not in api_md and "version 4" in api_md and REGISTER in api_md and "401" in api_md
    assert "v4KeyRequired" in read("docs/runbook.md")
    notes = read("release-notes/unreleased.md")
    assert "the AntWeb API needs a free key" in notes and REGISTER in notes and "X-API-Key" in notes
    assert "\u2014" not in notes
    downloads = read("docs/guides/downloads.md")
    assert "a data request without a key" in downloads and "401" in downloads


if __name__ == "__main__":
    import sys
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:  # noqa: BLE001
                failed += 1
                print("FAIL", name, repr(e)[:200])
    sys.exit(1 if failed else 0)
