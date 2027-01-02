"""The switch Names on the Species list, the Map and the Specimens of a search, on the running site (Brian Fisher,
1 Jan 2027, on the species list of Comoros and Mayotte: "I though we had a cool way to switch all these views from
valide, curated to all specimens? I think it would be useful here"). The number of a choice is the number of rows the
list shows with it; the specimens and the map follow. Anonymous and read-only."""
import html as _html
import re

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=Formicidae&country=Comoros"
LIST = SEARCH + "&resultRank=species&output=list"


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _switch(text):
    box = re.search(r'<div class="names_switch" id="ci_names".*?</span></div>', text, re.S)
    assert box, "no switch Names"
    assert '<span class="ci_label">Names</span>' in box.group(0), "these views count species with or without images"
    links = re.findall(r'<a data-names="(\w+)"[^>]*href="([^"]+)"([^>]*)>.*?<b class="ci_n">([\d,]+)</b>', box.group(0), re.S)
    numbers = {k: int(n.replace(",", "")) for k, _h, _a, n in links}
    assert list(numbers) == ["valid", "curated", "all"], numbers
    hrefs = {k: _html.unescape(h)[_html.unescape(h).index("/advancedSearch.do"):] for k, h, _a, _n in links}
    return numbers, [k for k, _h, a, _n in links if "aria-current" in a], hrefs


def _rows(text):
    """The species the list shows and its specimens, from its count line."""
    line = re.search(r'<p id="result_count" class="result_count" data-taxa="(\d+)" data-specimens="(\d+)"', text)
    assert line, "no count line"
    return int(line.group(1)), int(line.group(2))


def test_the_species_list_shows_the_names_of_each_choice():
    everything = _get(LIST)
    numbers, shown, hrefs = _switch(everything)
    assert shown == ["all"], "a search opens with all specimen names"
    assert numbers["valid"] <= numbers["curated"] <= numbers["all"] and numbers["valid"] < numbers["all"], numbers
    all_rows, all_specimens = _rows(everything)
    assert all_rows == numbers["all"], (all_rows, numbers)
    seen = {"all": all_specimens}
    for choice in ("valid", "curated"):
        assert "namesView=" + choice in hrefs[choice]
        page = _get(hrefs[choice])
        again, now, _h = _switch(page)
        assert now == [choice] and again == numbers, (choice, now, again, "the numbers are of the whole search whatever the choice")
        rows, specimens = _rows(page)
        assert rows == numbers[choice], (choice, rows, numbers)
        seen[choice] = specimens
    assert seen["valid"] <= seen["curated"] <= seen["all"] and seen["valid"] < seen["all"], seen
    assert "namesView" not in hrefs["all"], "all specimen names is the address without the choice"


def test_the_specimens_and_the_map_follow_the_choice():
    numbers, _shown, _hrefs = _switch(_get(LIST))
    listed = _get(LIST + "&namesView=valid")
    _rows_valid, specimens_valid = _rows(listed)
    # the specimen list of the same choice: its total is the specimens of the species list
    specimens = _get(SEARCH + "&resultRank=specimen&output=list&namesView=valid")
    again, now, _h = _switch(specimens)
    assert now == ["valid"] and again == numbers, (now, again, numbers)
    total = int(re.search(r'<p id="result_count"[^>]*data-total="(\d+)"', specimens).group(1))
    assert total == specimens_valid, (total, specimens_valid)
    everything = int(re.search(r'<p id="result_count"[^>]*data-total="(\d+)"', _get(SEARCH + "&resultRank=specimen&output=list")).group(1))
    assert total < everything, (total, everything)
    # the map of the same choice shows the switch with that choice
    mapped = _get(SEARCH + "&resultRank=specimen&output=mapSpecimen&namesView=valid")
    m_numbers, m_now, _h = _switch(mapped)
    assert m_now == ["valid"] and m_numbers == numbers, (m_now, m_numbers, numbers)


def test_the_tools_of_the_list_keep_the_choice():
    page = _get(LIST + "&namesView=curated")
    download = _html.unescape(re.search(r'<a id="tb_download_table"[^>]*href="([^"]+)"', page).group(1))
    assert "namesView=curated" in download, download
