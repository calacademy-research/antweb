"""Field guides, the image comparison and the map comparison of a taxon's children (road map step 2;
docs/flows/places.md, "Field guides" and "Compare tool").

Open to every visitor since 2026-12-22 (a visitor without a login gets the first 200 taxa, util.VisitorLimits:
test_login_needed.py); until then they needed a login. Here, logged in as the staging test curator without upload
rights (ANTWEB_TEST_NOUPLOAD_USER / _PASSWORD; skipped without them), every taxon is shown: the field guide of a
small genus and of a place, the image comparison and the map comparison of the genus render. Each link is the one
the site shows (the genus page's tools, the place list's Field Guides menu).
Read-only.
"""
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
    genus, page = genus_page
    path = _tool_link(page, "fieldGuide")
    assert path.startswith("/fieldGuide.do?"), path
    assert params(path).get("genus", "").lower() == genus and params(path).get("rank") == "genus", path
    r = fetch(path, session=curator)
    assert_ok(r, path)
    assert title(r).startswith("Field Guide ") and title(r) != "Field Guide - AntWeb", title(r)
    assert "<h2>Field Guide " in r.text or any(h.startswith("Field Guide") for h in h1(r.text)), h1(r.text)
    assert genus.lower() in r.text.lower(), f"{path}: the genus is not on its field guide"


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
    genus, page = genus_page
    path = _tool_link(page, "getComparison")
    assert path.startswith("/getComparison.do?"), path
    r = fetch(path, session=curator)
    assert_ok(r, path)
    # 2026-12-21: the page is the overview its link names; the old Compare Selected tool is removed
    assert title(r).startswith("Overview of all species of ") and title(r).endswith(" - AntWeb"), title(r)
    assert 'id="overview_of_all_heading">Overview of all species of ' in r.text, f"{path}: no 'Overview of all species of' heading"
    assert "Compare Selected" not in r.text and 'name="chosen"' not in r.text, f"{path}: the old Compare Selected tool is back"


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


def test_field_guide_options_row():
    r = fetch(SEARCH_FIELD_GUIDE)   # a visitor
    assert_ok(r, SEARCH_FIELD_GUIDE)
    row = r.text[r.text.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    for word in ("Names", ">Valid<", ">All names<", ">Only species with images<", "Caste", ">Worker<", ">Queen<", ">Male<"):
        assert word in row, f"the row of options lacks {word}"
    # the defaults are marked: Valid (since 22 Dec 2026; before, All names), Worker; the links carry the choice and keep the search
    assert re.search(r'id="fg_names_valid"[^>]*aria-current="true"', row), "Valid is not marked as the default"
    assert not re.search(r'id="fg_names_all"[^>]*aria-current="true"', row)
    # the count line says what the guide shows (22 Dec 2026): Valid is the default, "10 valid species of 27 names" or,
    # when every name is one, "27 valid species"
    counts = re.search(r'<p id="fg_counts"[^>]*>([^<]*)', r.text)
    assert counts and re.match(r"[\d,]+ valid species( of [\d,]+ species)?\s", counts.group(1) + " "), "no count line under the tool bar"
    assert r.text.index('id="results_tool_bar"') < r.text.index('id="fg_counts"')
    assert r.text.index('id="fg_counts"') < r.text.index('id="fg_options"')
    assert re.search(r'id="fg_caste_worker"[^>]*aria-current="true"', row), "Worker is not marked as the default"
    assert not re.search(r'id="fg_imaged"[^>]*aria-current="true"', row)
    every = re.search(r'id="fg_names_all"[^>]*href="([^"]*)"', row).group(1)
    assert "fgNames=all" in every and "output=fieldGuide" in every and "genus=Mystrium" in every
    assert "fgNames" not in re.search(r'id="fg_names_valid"[^>]*href="([^"]*)"', row).group(1), "the default is written in the address"
    # the tool bar's other views do not carry the field guide's choices
    path = SEARCH_FIELD_GUIDE + "&fgNames=all&fgImaged=1&fgCaste=queen"
    r = fetch(path)
    assert_ok(r, path)
    bar = r.text[r.text.index('id="results_tool_bar"'):]
    bar = bar[:bar.index("</nav>")]
    assert "fgNames" not in bar and "fgImaged" not in bar and "fgCaste" not in bar
    # All names, Only species with images: "27 species · 13 with images"
    counts = re.search(r'<p id="fg_counts"[^>]*>([^<]*)', r.text)
    assert counts and re.match(r"[\d,]+ species · [\d,]+ with images", counts.group(1).strip()), counts and counts.group(1)
    row = r.text[r.text.index('id="fg_options"'):]
    row = row[:row.index("</div>")]
    for id_ in ("fg_names_all", "fg_imaged", "fg_caste_queen"):
        assert re.search(r'id="%s"[^>]*aria-current="true"' % id_, row), f"{id_} is not marked"
    # each switch keeps the other choices
    male = re.search(r'id="fg_caste_male"[^>]*href="([^"]*)"', row).group(1)
    assert "fgCaste=male" in male and "fgNames=all" in male and "fgImaged=1" in male


def test_field_guide_valid_names_only():
    everything = _entries(fetch(SEARCH_FIELD_GUIDE + "&fgNames=all").text)
    r = fetch(SEARCH_FIELD_GUIDE)   # Valid is the default (22 Dec 2026)
    assert_ok(r, SEARCH_FIELD_GUIDE)
    valid = _entries(r.text)
    assert [n for n, _, _, _ in _entries(fetch(SEARCH_FIELD_GUIDE + "&fgNames=valid").text)] == [n for n, _, _, _ in valid], "an old link with fgNames=valid shows another guide"
    if len(valid) < len(everything):
        # on the count line, as plain text, not in a yellow bar (22 Dec 2026)
        line = re.search(r'<p id="fg_counts"[^>]*>(.*?)</p>', r.text, re.S)
        assert line and re.match(r"[\d,]+ valid species of [\d,]+ species\s", line.group(1)), line and line.group(1)
        assert '<span id="fg_hint" style="font-weight:normal;">Choose All names to see the others.</span>' in line.group(1), "no hint on the names left out"
        assert 'id="field_guide_note"' not in r.text, "a yellow bar repeats the count line"
    all_line = re.search(r'<p id="fg_counts"[^>]*>([^<]*)</p>', fetch(SEARCH_FIELD_GUIDE + "&fgNames=all").text)
    assert all_line and re.fullmatch(r"[\d,]+ species", all_line.group(1).strip()), all_line and all_line.group(1)
    assert 3 <= len(valid) <= len(everything), (len(valid), len(everything))
    for name, _, _, _ in valid:
        assert "(indet)" not in name, f"Valid shows {name}"
        assert not re.search(r"\d", name), f"Valid shows a morphospecies code: {name}"
    assert set(n for n, _, _, _ in valid) <= set(n for n, _, _, _ in everything)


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
