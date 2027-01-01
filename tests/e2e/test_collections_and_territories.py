"""Two decisions of Brian Fisher, 31 Dec 2026, on the running site. Anonymous and read-only.

D-760: the Museums page says "Research Collections" throughout ("Project Collections" is not used: Projects are a
separate thing in AntWeb), and its introduction is "AntWeb includes specimens from institutional, personal and
research collections. Specimens are associated with a collection through the 'Owned by' field in their specimen
records."

D-761: a bioregion lists every valid country and territory, whether or not the place's own page is live; a place
without a published page is named without a link; the heading is "Countries and territories". Found on Malagasy: the
chart had Chagos Islands, the line of countries did not."""
import html as _html
import re

from public_pages import assert_ok, fetch

MUSEUMS = "/museums.do"
MALAGASY = "/bioregion.do?name=Malagasy"


def _text(markup):
    return " ".join(_html.unescape(re.sub(r"<[^>]+>", " ", markup)).split())


def test_the_museums_page_says_research_collections():
    r = fetch(MUSEUMS)
    assert_ok(r, MUSEUMS)
    words = _text(r.text)
    assert "AntWeb includes specimens from institutional, personal and research collections." in words, words[:400]
    assert "Research Collections" in words
    assert "Project Collections" not in words
    assert "refers to any institution or organization" not in words


def _places_line(page):
    m = re.search(r"<b>Countries and territories:</b>(.*?)(?:<br|</p|</div)", page, re.S)
    return m.group(1) if m else None


def test_a_bioregion_lists_every_valid_country_and_territory():
    r = fetch(MALAGASY)
    assert_ok(r, MALAGASY)
    assert "<b>Countries:</b>" not in r.text
    line = _places_line(r.text)
    assert line, "no line of countries and territories on the Malagasy page"
    names = [n.strip() for n in _text(line).split(",")]
    for name in ("Madagascar", "Comoros", "Mayotte", "Chagos Islands"):
        assert name in names, (name, names)
    linked = [_html.unescape(n) for n in re.findall(r"<a [^>]*>([^<]+)</a>", line)]
    assert "Madagascar" in linked, linked


def test_no_place_is_both_plain_and_linked():
    """Which place has no page changes when a curator publishes one, so the running site cannot pin a name here; the
    rule itself (plain text without a page, a link with one) is pinned by junit:BioregionPlacesTest."""
    r = fetch(MALAGASY)
    assert_ok(r, MALAGASY)
    line = _places_line(r.text) or ""
    plain = [_html.unescape(n) for n in re.findall(r'<span class="place-without-page">([^<]+)</span>', line)]
    linked = [_html.unescape(n) for n in re.findall(r"<a [^>]*>([^<]+)</a>", line)]
    assert not set(plain) & set(linked), (plain, linked)
    assert "Chagos Islands" in plain or "Chagos Islands" in linked, (plain, linked)
    assert len(plain) + len(linked) >= 4, (plain, linked)      # Madagascar, Comoros, Mayotte, Chagos Islands at least
