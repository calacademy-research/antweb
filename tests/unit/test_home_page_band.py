#!/usr/bin/env python3
"""The home page's lower section is one band of three columns, and the mission is two sentences (23 Dec 2026).

Brian Fisher: "the boxy layout at the bottom could be improved, maybe we have too much text". The lower section was
525 px tall with 180 words and 18 links in four blocks styled four ways (two see-through boxes, two bare texts), over
the photograph on a phone and over plain black on a desktop, and a white band showed between it and the footer.

Now: one band (#home_band) with its own solid background at every width, three equal columns (Contribute, Community,
More), one column at 768 px and below, and no gap before the footer on the home page. The text is in the JSP
(web/index-body.jsp); none of it is stored in the database. This reads the sources; the page in a browser is tested
in tests/e2e/test_browser.py (test_home_page_band_*).
Run: python3 tests/unit/test_home_page_band.py
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def code(page):
    """A JSP without its comments."""
    return re.sub(r"<%--.*?--%>", "", page, flags=re.S)


def home():
    return code(read("web", "index-body.jsp"))


def band():
    page = home()
    assert page.count('<div id="home_band">') == 1, "the home page has no band (div#home_band), or more than one"
    return page[page.index('<div id="home_band">'):]


def text(html):
    html = re.sub(r"<%=.*?%>", "", html)   # the site address in a link
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", html)).strip()


def links(html):
    """(text, href) of every link, the JSP's site address written as a leading slash."""
    out = []
    for href, inner in re.findall(r'<a\s[^>]*?href="([^"]+)"[^>]*>(.*?)</a>', html, re.S):
        out.append((text(inner), re.sub(r"<%=\s*domainApp\s*%>", "", href)))
    return out


def rule(css, selector):
    """The declarations of the first rule whose selector is exactly this."""
    m = re.search(r"(?m)^\s*" + re.escape(selector) + r"\s*\{([^}]*)\}", css)
    assert m, f"no CSS rule {selector}"
    return re.sub(r"/\*.*?\*/", "", m.group(1), flags=re.S)


def media(css, query):
    """What is inside the @media block with this query."""
    start = css.index("@media " + query)
    i = css.index("{", start) + 1
    depth, j = 1, i
    while depth:
        depth += {"{": 1, "}": -1}.get(css[j], 0)
        j += 1
    return css[i:j - 1]


def test_01_three_headings_in_order():
    heads = re.findall(r"<(h\d)[^>]*>(.*?)</\1>", band(), re.S)
    assert [text(h) for _, h in heads] == ["Contribute", "Community", "More"], heads
    assert {tag for tag, _ in heads} == {"h2"}, heads
    for _, h in heads:
        assert "<a" not in h, f"a heading is a link: {h}"
        assert "!" not in h, f"an exclamation mark in a heading: {h}"
    assert band().count('<div class="home_band_col"') == 3, "three columns"


def test_02_the_old_blocks_are_gone():
    page = home()
    for old in ("Meet the rest of the team", "AntWeb Community", "busy taking photos", "10-day workshop",
                'id="contributors"', 'id="get_involved"', 'id="promo_container"', "home_museums",
                "lower_home_gradient", "See the World Ant Collections", "Read&nbsp;More", "mailto:"):
        assert old not in page, f"the home page still has {old!r}"
    assert len(re.findall(r"<h1[\s>]", page)) <= 1, "more than one h1 on the home page"


def test_03_the_words_of_the_band():
    cols = band().split('<div class="home_band_col"')[1:]
    cols[2] = cols[2][:cols[2].index('<logic:present name="mode">')]
    assert text(">".join(cols[0].split(">")[1:])) == (
        "Contribute Curators upload specimen records and images and maintain species lists for their region or "
        "project. How to participate"), text(cols[0])
    assert text(">".join(cols[1].split(">")[1:])) == (
        "Community The people and institutions behind AntWeb's records and images. "
        "Specimen contributors · Curators · Photographers · Staff").replace("·", "&middot;"), text(cols[1])
    assert text(">".join(cols[2].split(">")[1:])) == (
        "More World Ant Collections: photographs of six historical collections. "
        "Ant Course: a yearly field course on ant taxonomy."), text(cols[2])
    words = len(text(band()[:band().index('<logic:present name="mode">')]).split())
    assert words <= 60, f"{words} words in the band (it had 180)"


def test_04_the_links_and_where_they_go():
    b = band()
    b = b[:b.index('<logic:present name="mode">')]
    assert links(b) == [
        ("How to participate", "/documentation.do"),
        ("Specimen contributors", "/groups.do?orderBy=specimens"),
        ("Curators", "/curators.do?sortBy=specimenUploadCount"),
        ("Photographers", "/artists.do"),
        ("Staff", "/staff.do"),
        ("World Ant Collections", "/worldants.do"),
        ("Ant Course", "https://www.antcourse.org/"),
    ], links(b)
    assert 'class="home_button" href="<%= domainApp %>/documentation.do"' in b, "How to participate is the button"
    assert "target=" not in b, "the old Ant Course link opened in the same window"
    assert "&rarr;" not in b and "&#187;" not in b, "no arrows"
    # Museums is in the menu and the footer; the six collections are listed on worldants.do
    world = read("web", "worldants.jsp")
    for city in ("basel", "berlin", "copenhagen", "geneva", "genoa", "oxford"):
        assert f"/{city}.do" in world, f"worldants.do does not link to {city}.do"
    assert "/museums.do" in read("web", "layouts", "layout.jsp"), "Museums is not in the footer"


def test_05_the_mission_is_three_sentences():
    page = home()
    mission = page[page.index('<div id="mission">'):page.index('<div id="recent_activity">')]
    assert text(mission) == ("AntWeb is the world's largest online database of ant images and specimen records, run "
                             "from the California Academy of Sciences. Our mission is to publish high quality images "
                             "of all the world's ant species. Names follow AntCat. About AntWeb"), text(mission)
    assert links(mission) == [("AntCat", "https://www.antcat.org"), ("About AntWeb", "/about.do")], links(mission)
    css = read("web", "common", "antweb.css")
    m = rule(css, "#mission")
    assert "font-size:16px" in m and "font-weight:normal" in m, m
    assert "font-weight:bold" not in m and "font-size:18px" not in m, m


def test_06_the_band_has_its_own_solid_background():
    css = read("web", "common", "antweb.css")
    b = rule(css, "#home_band")
    m = re.search(r"background-color:\s*(#[0-9a-fA-F]{6})\s*;", b)
    assert m, f"the band has no solid background colour: {b}"
    assert m.group(1).lower() != "#ffffff"
    assert css.count(m.group(1)) >= 2, "the band's colour is one AntWeb already uses"
    assert "rgba" not in b and "transparent" not in b and "url(" not in b, b
    assert "grid-template-columns:repeat(3, minmax(0, 1fr))" in b, "three equal columns"
    assert "font-size:16px" in b and "font-weight:normal" in b, b
    h = rule(css, "#home_band h2")
    assert "font-size:16px" in h and "font-weight:bold" in h, h
    for gone in ("#contributors", "#get_involved", "#promo_container", ".home_museums", ".lower_home_gradient"):
        assert gone + " " not in css and gone + "," not in css, f"antweb.css still styles {gone}"


def test_07_one_column_at_768_px_and_links_tall_enough_to_tap():
    phone = media(read("web", "common", "responsive.css"), "(max-width: 768px)")
    b = rule(phone, "#home_band")
    assert "grid-template-columns: 1fr" in b, b
    a = rule(phone, "#home_band a,\n    #home_band a.home_button")   # the button too: as tall, its words centred
    assert "min-height: 44px" in a and "display: inline-flex" in a, a
    for gone in ("#contributors", "#get_involved", "#promo_container"):
        assert gone not in read("web", "common", "responsive.css"), f"responsive.css still styles {gone}"


def test_09_on_a_phone_no_dot_starts_a_line_and_more_has_even_lines():
    """Production review of 9.5.0, 23 Dec 2026, at 390 px: "· Staff" wrapped alone onto its own line, and the lines
    under More were unevenly spaced (a link 44 px tall inside a sentence made its line taller than the next)."""
    phone = media(read("web", "common", "responsive.css"), "(max-width: 768px)")
    row = rule(phone, "#home_band .home_band_links")
    assert "display: flex" in row and "flex-wrap: wrap" in row and "column-gap" in row, row
    assert "display: none" in rule(phone, "#home_band .home_band_sep"), "a separator can start a line on a phone"
    more = rule(phone, "#home_more a")
    assert "display: inline" in more and "inline-flex" not in more and "min-height: 0" in more, more
    assert "padding: 14px 0" in more, "the links of More are no longer 44 px tall to tap: " + more
    assert phone.index("#home_more a") > phone.index("#home_band a.home_button"), "the rule of More comes before the one it changes"


def test_08_no_white_band_above_the_footer_on_the_home_page():
    # The footer's 32 px of top padding is see-through: white under a white page, a white band under the home
    # page's dark one. The home page's footer has none; every other page keeps it.
    layout = read("web", "layouts", "layout.jsp")
    assert '<footer id="site_footer"<%= awHomePage ? " class=\\"home\\"" : "" %>>' in layout, "the footer does not say it is the home page's"
    css = read("web", "common", "antweb.css")
    assert "padding-top:32px" in rule(css, "#site_footer"), "other pages keep the space above the footer"
    assert "padding-top:0" in rule(css, "#site_footer.home")


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_")]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except Exception as e:  # noqa: BLE001
            failed += 1
            print("FAIL", t.__name__, "-", type(e).__name__, str(e)[:300])
    print(f"{len(TESTS) - failed} of {len(TESTS)} passed")
    sys.exit(1 if failed else 0)
