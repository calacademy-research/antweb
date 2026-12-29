"""Faults found by the reviewers of the release of 28 Dec 2026 (#554), checked in the source: clipped captions, a narrow
explanation column, wrapped coverage bars, touching headings, and words that did not fit.
Run: python3 tests/unit/test_review_554.py"""
import re
from pathlib import Path

WEB = Path(__file__).resolve().parents[2] / "web"


def read(name):
    return (WEB / name).read_text(encoding="utf-8")


def test_a_tiles_two_caption_lines_fit_its_strip_on_a_phone():
    css = read("common/responsive.css")
    line = int(re.search(r"body \.tile_counts \{ white-space: normal; line-height: (\d+)px; \}", css).group(1))
    top = int(re.search(r"body \.data_left:has\(\.tile_counts\) \{ padding-top: (\d+)px; padding-bottom: 0; \}", css).group(1))
    assert 2 * line + top <= 30, "two lines do not fit the 30 px strip"


def test_the_names_of_a_places_numbers_leave_room_for_the_explanation():
    css = read("overview-body.jsp")
    rule = re.search(r"#place-stats \.ps_name \{([^}]*)\}", css).group(1)
    assert "nowrap" not in rule and "width: 215px" in rule, rule
    assert re.search(r"max-width: 600px\) \{ #place-stats \.ps_name \{ width: 95px; \}", css)


def test_imaging_tables_say_that_they_scroll_and_drop_the_bar_on_a_phone():
    page = read("util/imagingProgress-body.jsp")
    assert '<div id="imaging-progress" class="aw-say-scroll">' in page
    assert page.count('class="ip-share"') == 2 and "@media (max-width: 760px) { #imaging-progress .ip-share { display: none; } }" in page
    assert "count their morphospecies too, so the two can show different shares" in page, "the two shares called worldwide are not told apart"
    assert "For bioregions, countries and genera the number links" in page


def test_words_of_a_count_fit_what_is_counted():
    # the Statistics headline keeps "species + ssp. imaged" until it can give the three kinds apart (D-TAX-1; code review of #556)
    assert "species + ssp. imaged" in read("util/statsPage-body.jsp")
    place = read("overview-body.jsp")
    assert '"bioregion".equals(pw) ? " in AntWeb and the type localities in AntCat."' in place
    how = read("documentation/howAntWebCounts-body.jsp")
    assert "for valid species and subspecies only; the pages of places and museums" in how and "The one exception" not in how   # no exception is stated before it is decided (definitions, Not settled)


def test_citing_a_search():
    assert "For a search, name what you searched for" in read("documentation/howAntWebCounts-body.jsp")


if __name__ == "__main__":
    for name, f in sorted(globals().items()):
        if name.startswith("test_"):
            f()
            print("ok", name)
