#!/usr/bin/env python3
"""What the first full end-to-end run of the one top part found on staging (22 Dec 2026), fixed here.

E1 a result view's page is sent without a garbled character: a JSP of the result views without a page encoding
   holds only ASCII in the text it sends (Compare images sent "specimens Â· 27 species" inside its script);
E2 View images' "Show only rows with something missing" stands in Tips, closed at first: when that choice is on
   (m=1 after "#"), Tips opens, so "Show every row" is in view;
E3 on a phone the species list's controls keep one layout whatever the hint says, so the table does not move with
   the first tick (it moved 21 px at 400 px: the shorter hint of a ticked list took one line less).
The chooser that came in place of the columns is in CompareImagesQueriesTest. This reads the sources.
"""
import glob
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def blank(match):
    return re.sub(r"[^\n]", "", match.group(0))


def sent_text(page):
    """The text a JSP sends: without its JSP comments, scriptlets and expressions (line numbers kept)."""
    page = re.sub(r"<%--.*?--%>", blank, page, flags=re.S)
    return re.sub(r"<%.*?%>", blank, page, flags=re.S)


RESULT_VIEW_PAGES = sorted(glob.glob(os.path.join(ROOT, "web", "search", "*.jsp"))) + [
    os.path.join(ROOT, "web", "dynamicMap-body.jsp"),
    os.path.join(ROOT, "web", "maps", "googleMapInclude.jsp"),
    os.path.join(ROOT, "web", "common", "feedbackButton.jsp"),
]


def test_e1_the_result_views_send_no_character_their_page_cannot_encode():
    assert len(RESULT_VIEW_PAGES) > 20
    wrong = []
    for path in RESULT_VIEW_PAGES:
        page = read(path)
        if re.search(r"pageEncoding\s*=", page):
            continue   # the page says how its source is written
        for number, line in enumerate(sent_text(page).split("\n"), 1):
            if re.search(r"[^\x00-\x7f]", line):
                wrong.append("%s:%d %s" % (os.path.relpath(path, ROOT), number, line.strip()[:80]))
    assert not wrong, "sent garbled (write the character as an entity or a \\u escape): " + "; ".join(wrong)


def test_e2_tips_opens_when_only_rows_with_something_missing_are_shown():
    page = read("web", "search", "compareImages-body.jsp")
    tips = page[page.index('<details id="ci_tips"'):page.index("</details>")]
    assert "open" not in tips[:tips.index(">")], "Tips is open at first"
    show = page[page.index("var showMissing = function (shownRows) {"):]
    show = show[:show.index("tg.addEventListener('click'")]
    assert "'Show every row'" in show
    # the way back ("Show every row") stands in Tips: with the choice on, Tips is open
    assert re.search(r"if \(onlyMissing\) \{[^}]*getElementById\('ci_tips'\)[^}]*\.open = true", show), \
        "with only the rows missing something shown, the link back is hidden in the closed Tips"

def test_e3_the_species_list_controls_keep_one_layout_on_a_phone():
    page = read("web", "search", "advancedSearchResultsByTaxon-body.jsp")
    phone = re.search(r"@media \(max-width: 760px\) \{((?:[^{}]*\{[^{}]*\})+)\s*\}", page[page.index("#tt_select {"):])
    assert phone, "no rules for a phone after the controls row's own"
    rules = dict((sel.strip(), body) for sel, body in re.findall(r"([^{}]+)\{([^{}]*)\}", phone.group(1)))
    hint = rules.get("#tt_select #tt_hint", "")
    # the hint ("Tick species, then ..." or the shorter "1 ticked: ...") has a line of its own with room for two
    # lines of text, so how long it is decides nothing: Select all and Clear ticks stand on the line above it
    assert re.search(r"flex:\s*0 0 100%", hint), "the hint shares its line with Select all or Clear ticks, so its length moves the table"
    assert re.search(r"line-height:\s*1\.4", hint) and re.search(r"min-height:\s*2\.8em", hint), "no room kept for two lines of hint"
    assert re.search(r"order:\s*3", hint), "the hint does not come after Clear ticks"
    # Clear ticks keeps its room when hidden (visibility, not display), as on a wide screen
    assert 'id="tt_clear" style="visibility:hidden"' in page

if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError) as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
