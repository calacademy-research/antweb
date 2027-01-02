"""The switch Names on View images and Compare images (Brian Fisher, 27 Dec 2026, D-715), on the running site: the Images
page of Eburopone said 17 species imaged, the two tools opened from it 32. Anonymous and read-only."""
import html as _html
import re
import time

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
    """The number in the header of the Images page: "17 of 28 taxa have images (61%), valid and curated"."""
    text = re.sub(r"<[^>]+>", "", _get(page + "&statusSet=" + choice))
    return int(re.search(r"([\d,]+) of [\d,]+ (?:tax(?:a|on)|valid species and subspecies) ha(?:ve|s) images", text).group(1).replace(",", ""))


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
    if 'id="unidentified-link"' in listed:   # D-728: the specimens identified only to genus, linked under the list's header
        assert re.search(r"identified (only to|to genus or higher)", re.search(r'<span id="imaged_also_listed">(.*?)</span>', images, re.S).group(1))


def test_a_choice_changes_the_view_and_all_names_is_one_click_away():
    text = _get(_tool(_get(PAGE), "taxon_view_images"))
    numbers, _shown, hrefs = _switch(text)
    line = re.search(r'"countLine":"([\d,]+) tax(?:a|on) with images', text)
    assert line and int(line.group(1).replace(",", "")) == numbers["curated"], line and line.group(0)
    every = _get(hrefs["all"])
    assert _switch(every)[1] == ["all"] and _switch(every)[0] == numbers
    line = re.search(r'"countLine":"([\d,]+) tax(?:a|on) with images', every)
    assert line and int(line.group(1).replace(",", "")) == numbers["all"]


def test_a_search_of_its_own_opens_with_all_specimen_names():
    text = _get("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
                "&genusSearchType=equals&genus=eburopone&output=viewImages")
    assert _switch(text)[1] == ["all"]


def test_the_overview_page_has_no_choice_of_names_to_hand_on():
    assert "namesView" not in _tool(_get(PAGE.replace("/images.do", "/description.do")), "taxon_view_images")


@pytest.mark.parametrize("place", ("Reunion", "Comoros", "Mayotte"))
def test_view_images_of_a_list_keeps_the_taxa_of_the_list(place):
    """Brian Fisher, 30 Dec 2026, D-747: View images of a list keeps the taxa of the list. (Plagiolepis mu01, named
    then for Reunion, left that list with D-767: no specimen from Reunion.) Shown and said to be without images add up
    to the list."""
    page = _get("/taxonomicPage.do?rank=species&countryName=" + place)
    href = _tool(page, "place_view_images")
    assert "inventory=geolocale" in href and "namesView=curated" in href, href
    text = _get(href)
    line = _html.unescape(re.search(r'<p id="listed_line"[^>]*>(.*?)</p>', text, re.S).group(1))
    listed = int(re.search(r"Curated \S ([\d,]+) tax(?:a|on) \([^)]*species\)\.", line).group(1).replace(",", ""))
    in_header = re.search(r"([\d,]+) tax(?:a|on)\b", re.sub(r"<[^>]+>", "", page[page.index('id="totals_and_tools'):]))
    assert listed == int(in_header.group(1).replace(",", "")), (line, in_header.group(0))
    without = re.search(r"([\d,]+) (?:has|have) no images in AntWeb", line)
    numbers, shown, _hrefs = _switch(text)
    assert shown == ["curated"]
    assert numbers["curated"] + (int(without.group(1).replace(",", "")) if without else 0) == listed, (numbers, line)


def test_reunion_no_longer_lists_plagiolepis_mu01():
    """The test case of D-SYS-1, turned round by D-767 (Brian Fisher, 1 Jan 2027: "a morphospecies requires a
    speicmen"): no AntWeb specimen from Reunion has the name, so it is off Reunion's curated list and off the views
    opened from that list. (Until then: "I expect to retain all 59 taxa, including Plagiolepis mu01", D-747.)"""
    text = _get(_tool(_get("/taxonomicPage.do?rank=species&countryName=Reunion"), "place_view_images"))
    line = _html.unescape(re.search(r'<p id="listed_line"[^>]*>(.*?)</p>', text, re.S).group(1))
    assert "Species list of" in line and "mu01" not in line, line   # the line names the taxa WITHOUT images
    assert "plagiolepis mu01" not in text.lower()


def test_a_place_list_hands_its_choice_on():
    page = _get("/taxonomicPage.do?rank=species&countryName=Comoros&statusSet=valid")
    assert "namesView=valid" in _tool(page, "place_view_images")
    _numbers, shown, _hrefs = _switch(_get(_tool(page, "place_view_images")))
    assert shown == ["valid"]


@pytest.mark.parametrize("choice, label, mu01", (("", "Curated", False), ("&statusSet=valid", "Valid", False)))
def test_the_field_guide_of_a_list_has_its_names(choice, label, mu01):
    """D-747: the Field guide of Reunion's list keeps the setting Names. Plagiolepis mu01 was on the curated list until
    D-767 (1 Jan 2027: a morphospecies needs a specimen from the place); it is in neither guide now."""
    page = _get("/taxonomicPage.do?rank=species&countryName=Reunion" + choice)
    hrefs = [_html.unescape(h) for h in re.findall(r'href="([^"]*fieldGuide\.do\?[^"]*rank=species[^"]*)"', page)]
    assert len(hrefs) == 1 and re.findall(r"&statusSet=\w+", hrefs[0]) == ([choice] if choice else []), hrefs
    text = _get("/" + hrefs[0].split("/", 3)[-1] if hrefs[0].startswith("http") else hrefs[0])
    assert '<p id="fg_names" style="margin:4px 0;">Names: %s</p>' % label in text
    assert ("plagiolepis mu01" in text.lower()) == mu01
    if not choice:   # an entry for each taxon of the list's header (under the 200 a visitor gets); a species and its
        # subspecies may share one (D-TAX-1)
        in_header = re.search(r"([\d,]+) tax(?:a|on)\b", re.sub(r"<[^>]+>", "", page[page.index('id="totals_and_tools'):]))
        listed, entries = int(in_header.group(1).replace(",", "")), text.count('class="fg_taxon"')
        subspecies = len(set(re.findall(r"genus=(\w+)&(?:amp;)?species=(\w+)&(?:amp;)?subspecies=(\w+)", page)))
        assert listed - subspecies <= entries <= listed, (entries, in_header.group(0), subspecies)


@pytest.mark.parametrize("params", ("project=introducedants", "museumCode=BPPC"))   # madants is an old name, of no project
def test_the_field_guide_of_a_project_and_a_museum_says_its_names(params):
    assert re.search(r'<p id="fg_names"[^>]*>Names: \w', _get("/fieldGuide.do?" + params + "&rank=subfamily"))


def test_view_images_from_the_overview_of_a_place_keeps_the_taxa_of_its_list():
    """The Overview hands on the setting its list opens with (D-747): the same taxa as from the list."""
    lines = [re.search(r'<p id="listed_line"[^>]*>(.*?)</p>', _get(_tool(_get(path), "place_view_images")), re.S).group(1)
             for path in ("/country.do?name=Reunion", "/taxonomicPage.do?rank=species&countryName=Reunion")]
    assert lines[0] == lines[1] and "Curated" in lines[0], lines


def test_a_search_that_leaves_the_list_says_so():
    """D-SYS-1: a genus more, or a view without the list yet, is a specimen search and is called one."""
    href = _tool(_get("/taxonomicPage.do?rank=species&countryName=Reunion"), "place_view_images")
    left = r'<p id="list_left"[^>]*>This is a specimen search, not the list of names of '
    assert 'id="list_left"' not in _get(href)
    for other in (href + "&genusSearchType=equals&genus=plagiolepis", href.replace("output=viewImages", "output=list")):
        assert re.search(left, _get(other)), other


@pytest.mark.parametrize("params", ("museumCode=CASC", "bioregionName=Malagasy", "countryName=Madagascar"))
def test_view_images_of_a_large_list_answers_in_time(params, record_property):
    """Its queries hold every name of the list (D-747). Cloudflare gives up after 100 seconds."""
    page = _get("/taxonomicPage.do?rank=genus&" + params)
    href = _tool(page, "place_view_images")
    assert "inventory=" in href, href
    begin = time.time()
    text = _get(href)
    seconds = time.time() - begin
    record_property("seconds", round(seconds, 1))
    print("View images of the list, %s: %.1f s" % (params, seconds))
    assert 'id="listed_line"' in text
    assert seconds < 30, (params, round(seconds, 1))


def test_edit_search_says_that_the_list_is_left():
    """D-SYS-1: a change from an inventory to a specimen search is explicitly identified."""
    text = _get(_tool(_get("/taxonomicPage.do?rank=species&countryName=Reunion"), "place_view_images"))
    edit = _html.unescape(re.search(r'<a id="edit_search" href="([^"]+)"', text).group(1))
    form = _get(edit[edit.index("/filters.do"):])
    note = re.sub(r"<[^>]+>", "", re.search(r'<p id="af_list_note"[^>]*>(.*?)</p>', form, re.S).group(1))
    assert "list of names of R" in _html.unescape(note) and "specimen search" in note, note
    assert 'id="af_list_note"' not in _get("/filters.do")   # the form by itself says nothing of a list
