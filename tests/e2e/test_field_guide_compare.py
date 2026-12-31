"""Field guides, the image comparison and the map comparison of a taxon's children (road map step 2;
docs/flows/places.md, "Field guides" and "Compare tool").

Open to every visitor since 2026-12-22 (a visitor without a login gets the first 200 taxa, util.VisitorLimits:
test_login_needed.py); until then they needed a login. Here, logged in as the staging test curator without upload
rights (ANTWEB_TEST_NOUPLOAD_USER / _PASSWORD; skipped without them), every taxon is shown: the field guide of a
small genus and of a place, the image comparison and the map comparison of the genus render. Each link is the one
the site shows (the genus page's tools, the place list's Field Guides menu).
Read-only.
"""
import html as _html
import re

import pytest

from public_pages import assert_ok, fetch, h1, links, params, small_genus, title
from staging_accounts import login, needs



@pytest.fixture(scope="module")
def curator():
    s, _, _ = login("noupload")
    return s


@pytest.fixture(scope="module")
def genus_page(curator):
    found = small_genus()
    if not found:
        pytest.skip("no genus found in the small subfamilies")
    subfamily, genus = found
    path = f"/description.do?genus={genus}&rank=genus"
    r = fetch(path, session=curator)
    assert_ok(r, path)
    return genus, r.text


def _tool_link(page, action):
    found = links(page, action)
    assert found, f"no {action}.do link on the genus page"
    return found[0]


@needs("noupload")
def test_field_guide_of_a_genus(curator, genus_page):
    """The page's button: the field guide of the search for the genus (D-715). The old address stays open for old links."""
    genus, page = genus_page
    guides = [p for p in links(page, "advancedSearch") if params(p).get("output") == "fieldGuide"]
    assert guides, "no Field guide link on the genus page"
    path = guides[0]
    assert params(path).get("genus", "").lower() == genus, path
    r = fetch(path, session=curator)
    assert_ok(r, path)
    assert '<h1 id="view_heading">Field guide</h1>' in r.text, h1(r.text)
    assert genus in r.text.lower(), f"{path}: the genus is not on its field guide"
    old = f"/fieldGuide.do?genus={genus}&rank=genus&project=allantwebants"
    r = fetch(old, session=curator)
    assert_ok(r, old)
    assert title(r).startswith("Field Guide ") and title(r) != "Field Guide - AntWeb", title(r)
    assert "<h2>Field Guide " in r.text or any(h.startswith("Field Guide") for h in h1(r.text)), h1(r.text)


@needs("noupload")
def test_field_guide_of_a_place(curator):
    """The Field Guides menu of a country's list: the genera of Comoros."""
    lst = fetch("/taxonomicPage.do?rank=genus&countryName=Comoros", session=curator)
    assert_ok(lst)
    guides = [p for p in links(lst.text, "fieldGuide") if params(p).get("rank") == "genus"]
    path = guides[0] if guides else "/fieldGuide.do?countryName=Comoros&rank=genus"
    r = fetch(path, session=curator)
    assert_ok(r, path)
    assert title(r).startswith("Field Guide ") and title(r) != "Field Guide - AntWeb", title(r)
    assert "Field Guide of Genera in Comoros" in r.text, h1(r.text)


@needs("noupload")
def test_image_comparison_of_a_genus(curator, genus_page):
    """D-739 (Brian Fisher, 29 Dec 2026): "Overview of all species" opens the Images tab of the genus, which has the
    choices Names, Caste, Shot and Fourth image; the old address (getComparison.do) is redirected there."""
    genus, page = genus_page
    m = re.search(r'<a id="taxon_overview_of_all" href="([^"]+)">Overview of all species</a>', page)
    assert m, "no button Overview of all species"
    path = "/" + _html.unescape(m.group(1)).lstrip("/")
    assert path.startswith("/images.do?"), path
    r = fetch(path, session=curator)
    assert_ok(r, path)
    assert 'id="status_toggle"' in r.text or 'id="fourth_image"' in r.text, f"{path}: not the Images tab"
    old = "/getComparison.do?" + path.split("?", 1)[1] + "&pr=d"
    r = fetch(old, session=curator)
    assert_ok(r, old)
    assert "/images.do?" in r.url and "pr=d" not in r.url, f"{old}: went to {r.url}"
    # (the Images tab has hidden fields named "chosen" too, so they do not tell the pages apart)
    assert 'id="overview_of_all_heading"' not in r.text, f"{old}: the old page is back"


@needs("noupload")
def test_map_comparison_of_a_genus(curator, genus_page):
    genus, page = genus_page
    path = _tool_link(page, "mapComparison")
    assert path.startswith("/mapComparison.do?"), path
    r = fetch(path, session=curator)
    assert_ok(r, path)
    assert title(r).startswith("Maps by species of genus ") and title(r).endswith(" - AntWeb"), title(r)
    assert "<h2>Maps by species of genus " in r.text, f"{path}: the heading is not the button's name"


# The field guide of a search (2026-12-21): the tool bar's Field guide is a link that runs the search by species from
# its own address; before, it posted the rows of the page shown and read the session's last result ("Request Error").
SEARCH_FIELD_GUIDE = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
                      "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=fieldGuide")


@needs("noupload")
def test_field_guide_of_a_search_from_its_address():
    s, _, _ = login("noupload")   # a new session: nothing of an earlier search in it
    r = fetch(SEARCH_FIELD_GUIDE, session=s)
    assert_ok(r, SEARCH_FIELD_GUIDE)
    assert "Request Error" not in r.text
    assert '<h1 id="view_heading">Field guide</h1>' in r.text, "the page is not titled Field guide"
    assert 'id="results_tool_bar"' in r.text and 'id="search_summary"' in r.text
    assert r.text.count("<h3>Species:") >= 3, "fewer than three Mystrium species of Madagascar in the field guide"


# The options of the field guide of a search (2026-12-22, Brian Fisher): Names (Valid, All names), Only species with
# images, Caste (Worker, Queen, Male); parameters of the address, for visitors and logged-in users alike.
def _entries(text):
    """(name shown, number of photographs, the picture's specimens, the note of another caste) of each entry."""
    out = []
    for block in text.split('<div class="fg_taxon"')[1:]:
        head = block[:block.index(">")]
        name = re.search(r"<h3>[^<]*<a [^>]*>([^<]*)</a>", block)
        photos = re.search(r'data-photos="(\d+)"', head)
        out.append((name.group(1) if name else "", int(photos.group(1)) if photos else -1,
                    re.findall(r"bigPicture\.do\?name=([^&\"']+)", block), 'class="fg_other_caste"' in block))
    return out


def _names_switch(text):
    """{choice: (number, shown, address)} of the switch Names on the count line (search/namesSwitch.jsp, D-715)."""
    row = text[text.index('class="result_count_row"'):text.index('id="fg_options"')]
    return {k: (int(n.replace(",", "")), "aria-current" in rest, _html.unescape(href)[_html.unescape(href).index("/advancedSearch.do"):])
            for k, href, rest, n in re.findall(r'<a data-names="(\w+)" rel="nofollow" href="([^"]*)"([^>]*)>[^<]*<b class="ci_n">([\d,]+)</b>', row)}


def _count_line(text):
    return re.sub(r"<[^>]+>|&nbsp;", " ", re.search(r'<p id="fg_counts"[^>]*>(.*?)</p>', text, re.S).group(1)).strip()


def test_field_guide_options_row():
    r = fetch(SEARCH_FIELD_GUIDE)   # a visitor
    assert_ok(r, SEARCH_FIELD_GUIDE)
    row = r.text[r.text.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    for word in (">Only taxa with images<", "Caste", ">Worker<", ">Queen<", ">Male<"):
        assert word in row, f"the row of options lacks {word}"
    # the count line says what the guide shows: every species of the search (27 Dec 2026, D-715; valid names only before)
    line = _count_line(r.text)
    assert re.fullmatch(r"[\d,]+ tax(?:a|on)( \([^)]*\))?", line), line
    assert r.text.index('id="results_tool_bar"') < r.text.index('id="fg_counts"') < r.text.index('id="fg_options"')
    assert re.search(r'id="fg_caste_worker"[^>]*aria-current="true"', row), "Worker is not marked as the default"
    assert not re.search(r'id="fg_imaged"[^>]*aria-current="true"', row)
    switch = _names_switch(r.text)
    assert list(switch) == ["valid", "curated", "all"] and [k for k in switch if switch[k][1]] == ["all"], switch
    assert switch["all"][0] == int(line.split()[0].replace(",", "")), (line, switch)
    assert "output=fieldGuide" in switch["valid"][2] and "genus=Mystrium" in switch["valid"][2]
    # the tool bar's other views do not carry the field guide's own choices; the choice of names goes along
    path = SEARCH_FIELD_GUIDE + "&namesView=valid&fgImaged=1&fgCaste=queen"
    r = fetch(path)
    assert_ok(r, path)
    bar = r.text[r.text.index('id="results_tool_bar"'):]
    bar = bar[:bar.index("</nav>")]
    assert "fgImaged" not in bar and "fgCaste" not in bar and "namesView=valid" in bar
    assert re.match(r"[\d,]+ valid species( of [\d,]+ taxa \([^)]*\))? · [\d,]+ with images", _count_line(r.text)), _count_line(r.text)
    row = r.text[r.text.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    for id_ in ("fg_imaged", "fg_caste_queen"):
        assert re.search(r'id="%s"[^>]*aria-current="true"' % id_, row), f"{id_} is not marked"
    # each switch keeps the other choices
    male = re.search(r'id="fg_caste_male"[^>]*href="([^"]*)"', row).group(1)
    assert "fgCaste=male" in male and "namesView=valid" in male and "fgImaged=1" in male


def test_field_guide_names():
    """Each choice shows as many entries as its number; an old link's fgNames=valid shows the valid names."""
    r = fetch(SEARCH_FIELD_GUIDE)
    switch, shown = _names_switch(r.text), {}
    for choice in ("valid", "curated", "all"):
        text = fetch(switch[choice][2]).text
        shown[choice] = [n for n, _, _, _ in _entries(text)]
        assert [k for k, v in _names_switch(text).items() if v[1]] == [choice]
        # a species and its subspecies are one entry: the number of names can be a little larger
        assert 0 < len(shown[choice]) <= switch[choice][0], (choice, len(shown[choice]), switch[choice])
    assert len(shown["valid"]) == switch["valid"][0] and len(shown["curated"]) == switch["curated"][0]
    assert set(shown["valid"]) <= set(shown["curated"]) <= set(shown["all"]) and len(shown["valid"]) < len(shown["all"])
    assert [n for n, _, _, _ in _entries(fetch(SEARCH_FIELD_GUIDE + "&fgNames=valid").text)] == shown["valid"], "an old link with fgNames=valid shows another guide"
    for name in shown["valid"]:
        assert not re.search(r"\d", name), f"Valid shows a morphospecies code: {name}"
    assert not any("(indet)" in name for name in shown["all"])


def test_the_field_guide_of_a_genus_page_shows_the_names_of_that_page():
    """Brian Fisher, 27 Dec 2026: "click field guide: you only get one species" (Eburopone: one valid species, 95 names)."""
    page = fetch("/browse.do?genus=eburopone&rank=genus&project=allantwebants").text
    link = _html.unescape(re.search(r'<a id="taxon_field_guide" href="([^"]*)"', page).group(1))
    link = link[link.index("/advancedSearch.do"):]
    assert "namesView=curated" in link and "redFlagOption=exclude" in link and "output=fieldGuide" in link, link
    text = fetch(link).text
    switch = _names_switch(text)
    assert [k for k, v in switch.items() if v[1]] == ["curated"]
    assert len(_entries(text)) == switch["curated"][0] > switch["valid"][0]


def test_field_guide_only_species_with_images():
    path = SEARCH_FIELD_GUIDE + "&fgImaged=1"
    r = fetch(path)
    assert_ok(r, path)
    imaged = _entries(r.text)
    assert imaged, "no Mystrium species of Madagascar with images"
    without = [name for name, photos, _, _ in imaged if photos < 1]
    assert not without, f"entries without a photograph: {without}"
    assert len(imaged) <= len(_entries(fetch(SEARCH_FIELD_GUIDE).text))


def test_field_guide_caste_queen():
    workers = {name: codes for name, _, codes, _ in _entries(fetch(SEARCH_FIELD_GUIDE).text)}
    path = SEARCH_FIELD_GUIDE + "&fgCaste=queen"
    r = fetch(path)
    assert_ok(r, path)
    queens = _entries(r.text)
    assert len(queens) == len(workers), "the caste changed which species are shown"
    changed = [name for name, _, codes, _ in queens if codes and codes != workers.get(name)]
    noted = [name for name, _, _, note in queens if note]
    assert changed or noted, "Caste: Queen changed no picture and named no other caste"
    if noted:
        assert re.search(r"No image of a queen: an? [a-z /]+ is shown\.", r.text)
