"""The switch Names on View images and Compare images (Brian Fisher, 27 Dec 2026, D-715), on the running site: the Images
page of Eburopone said 17 species imaged, the two tools opened from it 32. Anonymous and read-only."""
import html as _html
import re

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

PAGE = "/images.do?subfamily=dorylinae&genus=eburopone&rank=genus&project=allantwebants"


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _tool(text, tool):
    href = _html.unescape(re.search(r'<a id="' + tool + r'"[^>]*href="([^"]+)"', text).group(1))
    return href[href.index("/advancedSearch.do"):]


def _switch(text):
    """{choice: number}, the choice shown, {choice: address}."""
    box = re.search(r'<div class="names_switch" id="ci_names".*?</span></div>', text, re.S)
    assert box, "no switch Names"
    links = re.findall(r'<a data-names="(\w+)"[^>]*href="([^"]+)"([^>]*)>.*?<b class="ci_n">([\d,]+)</b>', box.group(0), re.S)
    numbers = {k: int(n.replace(",", "")) for k, _h, _a, n in links}
    assert list(numbers) == ["valid", "curated", "all"], numbers
    hrefs = {k: _html.unescape(h)[_html.unescape(h).index("/advancedSearch.do"):] for k, h, _a, _n in links}
    return numbers, [k for k, _h, a, _n in links if "aria-current" in a], hrefs


def _imaged(choice, page=PAGE):
    """The number in the header of the Images page: "17 Species imaged (out of 28 species, valid and curated)"."""
    text = re.sub(r"<[^>]+>", "", _get(page + "&statusSet=" + choice))
    return int(re.search(r"([\d,]+)\s+(?:Valid\s+)?species\s+imaged", text, re.I).group(1).replace(",", ""))


@pytest.mark.parametrize("tool", ["taxon_view_images", "taxon_compare_species"])
def test_the_tools_show_the_names_of_the_page_they_were_opened_from(tool):
    expected = {c: _imaged(c) for c in ("valid", "curated", "all")}
    for choice in ("curated", "valid", "all"):
        page = PAGE if choice == "curated" else PAGE + "&statusSet=" + choice   # curated is the page's default
        numbers, shown, _hrefs = _switch(_get(_tool(_get(page), tool)))
        assert shown == [choice], (choice, shown)
        assert numbers == expected, (choice, numbers, expected)


def test_valid_and_curated_leave_out_fossil_names_as_the_images_page_does():
    """Dolichoderus has valid species known only as fossils: the review of #550 found them counted under Valid."""
    page = PAGE.replace("dorylinae", "dolichoderinae").replace("eburopone", "dolichoderus")
    numbers, shown, _hrefs = _switch(_get(_tool(_get(page), "taxon_view_images")))
    assert shown == ["curated"]
    expected = {c: _imaged(c, page) for c in ("valid", "curated", "all")}   # all: "Dolichoderus (indet)" is no species
    assert numbers == expected, (numbers, expected)


def test_the_images_page_says_what_is_not_a_species_as_the_list_does():
    """Comoros, 27 Dec 2026: the list said "121 species · 8 names identified only to genus", its Images page 129 species."""
    where = "/taxonomicPage.do?rank=species&countryName=Comoros&statusSet=all"
    listed, images = _get(where), _get(where + "&images=true")
    species = int(re.search(r'id="all-names-species" data-n="(\d+)"', listed).group(1))
    assert int(re.search(r'class="display_count" data-imaged="\d+" data-total="(\d+)"', images).group(1)) == species
    other = re.search(r'id="all-names-genus-only" data-n="\d+">([^<]+)<', listed)
    if other:   # the names with an image only: on staging 7 of the 8 (those without are said by the line under the header)
        listed_too = re.search(r'<span id="imaged_also_listed">.*?([\d,]+) names? identified only to genus', images, re.S)
        assert listed_too and 0 < int(listed_too.group(1)) <= int(other.group(1).split()[0]), (listed_too and listed_too.group(0), other.group(1))


def test_a_choice_changes_the_view_and_all_names_is_one_click_away():
    text = _get(_tool(_get(PAGE), "taxon_view_images"))
    numbers, _shown, hrefs = _switch(text)
    line = re.search(r'"countLine":"([\d,]+) species with images', text)
    assert line and int(line.group(1).replace(",", "")) == numbers["curated"], line and line.group(0)
    every = _get(hrefs["all"])
    assert _switch(every)[1] == ["all"] and _switch(every)[0] == numbers
    line = re.search(r'"countLine":"([\d,]+) species with images', every)
    assert line and int(line.group(1).replace(",", "")) == numbers["all"]


def test_a_search_of_its_own_opens_with_all_specimen_names():
    text = _get("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
                "&genusSearchType=equals&genus=eburopone&output=viewImages")
    assert _switch(text)[1] == ["all"]


def test_the_overview_page_has_no_choice_of_names_to_hand_on():
    assert "namesView" not in _tool(_get(PAGE.replace("/images.do", "/description.do")), "taxon_view_images")


def test_a_place_list_hands_its_choice_on():
    page = _get("/taxonomicPage.do?rank=species&countryName=Comoros&statusSet=valid")
    assert "namesView=valid" in _tool(page, "place_view_images")
    _numbers, shown, _hrefs = _switch(_get(_tool(page, "place_view_images")))
    assert shown == ["valid"]
