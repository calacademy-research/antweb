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


def test_the_api_page_examples_and_tables_say_what_the_api_does():
    """Production review of 24 Dec 2026: "&region=" was drawn as a registered sign and "&currentValidName=" as a
    currency sign; the "all valid" examples of /bioregionTaxa asked for every status, one linked genera and read
    species; the tables of the list routes did not name status and allNames; one paragraph filled a phone screen."""
    page = read("web/documentation/api/apiV3_1-body.jsp")
    assert not re.search(r"&(reg|curren|copy|not|para|sect|times)[A-Za-z]*=", page), "an ampersand the browser reads as a sign"

    def section(name):
        part = page[page.index('<a name="%s"></a>' % name):]
        return part[:part.index("<a name=", 10)] if "<a name=" in part[10:] else part
    for name in ("bioregionTaxa", "unimagedGeolocaleTaxa"):
        assert "<td><b>Status</b></td>" in section(name), name
    for name in ("taxa", "distinctTaxa", "geolocaleTaxa", "bioregionTaxa", "unimagedGeolocaleTaxa"):
        assert "<td><b>All Names</b></td>" in section(name), name
    examples = re.findall(r'All valid (species|genera) .*?href="([^"]*)">(.*?)</a>', section("bioregionTaxa"), re.S)
    assert len(examples) == 2, examples
    for what, href, shown in examples:
        rank = "taxarank=" + ("species" if what == "species" else "genus")
        for text_ in (href, shown):
            assert rank in text_ and "status=valid" in text_ and "limit=100" in text_, (what, text_)
    entry = page[page.index('<li id="v4-names">'):]
    entry = entry[:entry.index("</li>")]
    for label in ("Previous behavior:", "Status filters:", "Species richness:", "Totals:"):
        assert "<br><b>" + label in entry, label + " starts a line of its own"


def test_the_api_page_contents_list_and_parameter_names():
    """Production review of 24 Dec 2026: "Unimaged Geolocale Taxa" was missing from the list of contents, and on a phone
    the parameter names broke in the middle of a word ("Dist / inct")."""
    page = read("web/documentation/api/apiV3_1-body.jsp")
    contents = page[page.index("There are the different ways to access the api"):page.index('<a name="specimens"></a>')]
    for name in re.findall(r'<a name="(\w+)"></a>', page):
        assert 'href="#%s"' % name in contents, name + " is not in the list of contents"
    css = read("web/common/responsive.css")
    rule = re.search(r"#api_doc table\.arguments td:first-child\s*\{([^}]*)\}", css)
    assert rule and re.search(r"overflow-wrap:\s*normal", rule.group(1)), "a parameter name breaks between words only"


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


def test_the_api_page_examples_are_version_4_requests():
    """Brian Fisher, 2026-12-24 (decision D-606): the examples were /v3.1/ links, which answer HTTP 410 since
    12 November; administrators were told to add up=1, which version 4 refuses; the bounding box was explained as
    "x1,y1,x2,y2" and "(w, s, e, n)" while the API reads north,east,south,west."""
    page = read("web/documentation/api/apiV3_1-body.jsp")
    text_ = plain(page)
    assert 'String apiDomainApp = "https://www.antweb.org/v4";' in page, "the examples are version 4 addresses"
    assert 'apiDomainApp = "https://antweb.org/v3.1"' not in page and 'localhost/v3.1' not in page
    assert '<a href="<%= apiDomainApp %>' not in page, "an example is shown as an address, not as a link a browser opens without a key"
    assert page.count('<code class="example"><%= apiDomainApp %>/') >= 40
    assert "were written for version 3.1" not in text_
    assert text_.count("Every example on this page is a version 4 request and needs your key") == 1, "said once"
    for old in ("appendStr", "up=1", "Admin Note", "Admin only", "currently down by default"):
        assert old not in page, "version 4 has no up or log parameter (api_v4.NOT_FOR_V4): " + old
    assert "x1,y1,x2,y2" not in text_ and "(w, s, e, n)" not in text_
    assert text_.count("north,east,south,west") >= 2, "the bounding box as the API reads it (api.py: bbox)"
    assert "coords=37,%20-122" not in page and "coords=37.77,-122.47" in page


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
