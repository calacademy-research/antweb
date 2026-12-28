"""Type specimens: the categories in search, and "Type status requires review" (Brian Fisher, 24 Dec 2026).

A type status as written falls in a category by one rule (TypeStatus): A name-bearing types, B other type material,
C historical or uncertain designations. A and B count as type specimen records; C is kept, shown and searchable but
not counted, and is in sight: the search has a Type category, its rows say the category beside the text as written,
a specimen page has a badge of its own, and a species page has a line of its own, apart from the type mark, with a
link to exactly those records ("Then no name with historical type material loses every sign of it.").
Anonymous and read-only.
"""
import html as htmllib
import re

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&resultRank=specimen&output=list"
LABEL_ONLY = "Historical type label \u2014 not type material"
REVIEW = "Type status requires review"


def _get(session, path):
    r = session.get(BASE_URL + path, timeout=max(TIMEOUT, 180))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _type_lines(page):
    """The type status of each row of a type search, as text."""
    return [re.sub(r"\s+", " ", htmllib.unescape(re.sub(r"<[^>]*>", "", m))).strip()
            for m in re.findall(r'<span class="sd_type_status[^>]*>(.*?)</span>\s*<span class="sd_current_valid', page, flags=re.S)]


def test_the_new_search_page_offers_the_four_categories():
    page = _get(new_session(), "/filters.do")
    select = re.search(r'<select id="af_typecategory" name="typeCategory".*?</select>', page, flags=re.S)
    assert select, "no Type category on the search page"
    options = re.findall(r'<option value="([^"]*)">([^<]*)</option>', select.group(0))
    assert [v for v, _ in options] == ["", "A", "B", "C", "D"], options
    words = dict(options)
    assert words["A"].startswith("Name-bearing type") and words["B"].startswith("Other type material"), words
    assert words["C"].startswith(REVIEW), words["C"]
    assert htmllib.unescape(words["D"]) == LABEL_ONLY, words["D"]


def test_historical_labels_that_are_no_type_material_are_a_search_of_their_own():
    """Brian Fisher, 26 Dec 2026: "Not counted as types, not under 'requires review', searchable on its own." """
    page = _get(new_session(), SEARCH + "&typeCategory=D")
    assert LABEL_ONLY in htmllib.unescape(page), "the Searched line does not say the category"
    for line in _type_lines(page):
        assert re.match(r"Type status: Not type material ?Historical type label: ", line), line
    assert "has_type_status_icon" not in "".join(re.findall(r'<span class="sd_type_status[^>]*>.*?</span>', page, flags=re.S))


def test_a_search_of_group_c_lists_designations_that_require_review_and_says_so():
    s = new_session()
    page = _get(s, SEARCH + "&typeCategory=C")
    assert REVIEW + " (historical or uncertain designation)" in htmllib.unescape(page), "the Searched line does not say the category"
    lines = _type_lines(page)
    assert lines, "no rows: group C has records (type alone, cotype, possibly syntype, mixed values)"
    for line in lines:
        # as written with its category, the two rows of a historical type label, or a label without a type word (D-717)
        assert line.endswith("(" + REVIEW + ")") or re.match(r"Type status: Requires review( ?Historical type label: | \u2014 )", line), line
    # a designation that is not counted carries no type mark in its row
    for m in re.findall(r'<span class="sd_type_status[^>]*>(.*?)</span>\s*<span class="sd_current_valid', page, flags=re.S):
        assert "has_type_status_icon" not in m, m[:200]

    # a specimen of the list: its page has the review badge, not the type badge; its species page has the review line
    codes = list(dict.fromkeys(re.findall(r"specimen\.do\?code=([A-Za-z0-9._:/()#+-]+)", page)))
    assert codes, "no specimen links in the rows"
    seen_species_page = False
    for code in codes[:6]:
        spec = _get(s, "/specimen.do?code=" + code)
        assert 'id="type_review_badge"' in spec and 'id="type_badge"' not in spec, code
        badge = re.search(r'<p id="type_review_badge".*?</p>', spec, flags=re.S).group(0)
        assert ("<b>" + REVIEW + ":</b>" in badge or "<b>Type status:</b> Requires review" in badge) and "has_type_status_icon" not in badge, badge
        link = re.search(r'description\.do\?species=[^"\'&]+&(?:amp;)?genus=[^"\'&]+&(?:amp;)?rank=species', spec)
        if not link:
            continue   # identified to genus only
        species = _get(s, "/" + htmllib.unescape(link.group(0)))
        line = re.search(r'<p id="type_review".*?</p>', species, flags=re.S)
        if "(indet)" in species[:species.find("</h1>")] and not line:
            continue
        assert line, "no review line on the species page of " + code
        text = re.sub(r"<[^>]*>", "", line.group(0))
        assert re.match(REVIEW + r": [\d,]+ type specimen records? \(a historical or uncertain designation; not counted as a type\)", text), text
        href = htmllib.unescape(re.search(r'id="type_review_link"[^>]*href="([^"]*)"', line.group(0)).group(1))
        assert "typeCategory=C" in href and "redFlagOption=exclude" in href and "resultRank=specimen" in href, href
        assert "subfamily=" in href and "subspecies=none" in href, href   # the species itself, not its subspecies
        # the link lists exactly the records the line counts, and this specimen is among them
        n = int(re.search(r": ([\d,]+) type specimen record", text).group(1).replace(",", ""))
        listed = _get(s, href[href.index("/advancedSearch.do"):])
        rows = _type_lines(listed)
        assert len(rows) == min(n, 200), (n, len(rows), href)   # a page of the list has 200 rows
        assert code.lower() in listed.lower(), code
        seen_species_page = True
        break
    assert seen_species_page, "none of the first group C specimens is under a species name"


def test_groups_a_and_b_say_their_category_and_keep_the_type_mark():
    s = new_session()
    for letter, words in (("A", "name-bearing type"), ("B", "other type material")):
        page = _get(s, SEARCH + "&typeCategory=" + letter)
        assert "Type category: " + words in htmllib.unescape(page), letter
        lines = _type_lines(page)
        assert lines, "no rows for category " + letter
        for line in lines:
            assert line.endswith("(" + words + ")"), line
            assert REVIEW not in line, line


FLAGGED = "Type records flagged for review"


def test_a_species_with_red_flagged_type_records_says_so_in_a_line_of_its_own():
    """Brian Fisher, 24 Dec 2026 07:21: "show a separate line, 'Type records flagged for review', linked to those
    records. Not counted, no type mark." The line counts the red-flagged type specimen records of the name and its
    link lists exactly them."""
    s = new_session()
    page = _get(s, SEARCH + "&types=on&redFlagOption=only")
    codes = list(dict.fromkeys(re.findall(r"specimen\.do\?code=([A-Za-z0-9._:/()#+-]+)", page)))
    assert codes, "no red-flagged type specimen records found (the server has some: syntypes of Bothriomyrmex flavus)"
    seen = False
    for code in codes[:8]:
        spec = _get(s, "/specimen.do?code=" + code)
        link = re.search(r'description\.do\?species=[^"\'&]+&(?:amp;)?genus=[^"\'&]+&(?:amp;)?rank=species', spec)
        if not link:
            continue   # identified to genus only, or a subspecies
        species = _get(s, "/" + htmllib.unescape(link.group(0)))
        if "(indet)" in species[:species.find("</h1>")]:
            continue
        line = re.search(r'<p id="type_flagged".*?</p>', species, flags=re.S)
        assert line, "no flagged line on the species page of " + code
        assert "has_type_status_icon" not in line.group(0), "the flagged line carries no type mark"
        text = re.sub(r"<[^>]*>", "", line.group(0))
        assert re.match(FLAGGED + r": [\d,]+ type specimen records? \(red-flagged; not counted as a type\)", text), text
        href = htmllib.unescape(re.search(r'id="type_flagged_link"[^>]*href="([^"]*)"', line.group(0)).group(1))
        assert "types=on" in href and "redFlagOption=only" in href and "resultRank=specimen" in href, href
        n = int(re.search(r": ([\d,]+) type specimen record", text).group(1).replace(",", ""))
        listed = _get(s, href[href.index("/advancedSearch.do"):])
        rows = list(dict.fromkeys(re.findall(r"specimen\.do\?code=([A-Za-z0-9._:/()#+-]+)", listed)))
        assert len(rows) == min(n, 200), (n, len(rows), href)   # a page of the list has 200 rows
        assert code.lower() in listed.lower(), code
        # a red-flagged type record carries no type mark in its row
        marks = re.findall(r'<span class="sd_type_status[^>]*>(.*?)</span>\s*<span class="sd_current_valid', listed, flags=re.S)
        assert marks and not any("has_type_status_icon" in m for m in marks), marks[:3]
        seen = True
        break
    assert seen, "none of the first red-flagged type records is under a species name"
