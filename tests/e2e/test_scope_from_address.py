"""A page shows the place and the image filters its own address names, whatever the visit saw before (2026-12-21).

Until then the place (project, country, region, bioregion, museum) and the caste were kept in the HTTP session and
read back when the page was drawn, and the shot view was a cookie. A second browser tab, or simply the last place
visited, changed what a page showed: a Madagascar species list headed "Project: All AntWeb" with links to another
list, a specimen of the Comoros under "Georegion: ... Madagascar", "X is not recorded from Madagascar" on a species
page opened without a place, an Images tab that came back with Caste: Male nobody chose.

Each test loads a page twice: in a visit that has seen nothing, and in a visit that first went somewhere else (the
Comoros country page, a genus there, a male images page). The two answers must agree in title, headings and the
links the page builds, and name the address's place or none.

Anonymous, read-only (GET only). Sources: tests/unit/test_scope_from_address.py; logic: PageScopeTest.
"""
import re
from urllib.parse import urlparse

import pytest

from antweb import BASE_URL, new_session
from public_pages import (assert_ok, fetch, h1, imaged_specimen, links, params, species_example, text, title)

# Where the "other tab" has been: a country, a genus seen in that country, its images filtered to males.
ELSEWHERE = (
    "/country.do?name=Comoros",
    "/browse.do?genus=pheidole&rank=genus&countryName=Comoros",
    "/images.do?genus=pheidole&rank=genus&countryName=Comoros&caste=male",
)
MADAGASCAR_SPECIES = "/taxonomicPage.do?rank=species&countryName=Madagascar&orderBy=images"
AFRICA_GENERA = "/taxonomicPage.do?rank=genus&regionName=Africa&orderBy=images"
CAMPONOTUS_ALL = "/browse.do?subfamily=formicinae&genus=camponotus&rank=genus&project=allantwebants"
PLACE_PARAMS = ("project", "projectName", "countryName", "adm1Name", "regionName", "subregionName", "bioregionName",
                "museumCode", "geolocaleId")
# The links a page builds from its place.
ACTIONS = ("taxonomicPage", "browse", "description", "images", "bigMap", "fieldGuide", "advancedSearch",
           "speciesListTool", "speciesListDownload", "getComparison", "mapComparison")


def fresh():
    """A visit that has seen only the home page (so that it has its session cookie, as the other visit has)."""
    s = new_session()
    fetch("/", session=s)
    return s


def been_elsewhere():
    s = new_session()
    for path in ELSEWHERE:
        fetch(path, session=s)
    return s


def _clean(path):
    return re.sub(r";jsessionid=[^?#&]*", "", path)


def page_links(page):
    return {action: sorted(_clean(p) for p in links(page, action)) for action in ACTIONS}


def current_view(page):
    """The text of the header's place line ("Current View: ..." or "Georegion: ..."), or ""."""
    m = re.search(r'<div id="current_view">(.*?)</div>', page, re.S)
    return text(m.group(1)) if m else ""


def both(path):
    """The page in a fresh visit and in a visit that was elsewhere; both must be normal pages."""
    a = fetch(path, session=fresh())
    assert_ok(a, path)
    b = fetch(path, session=been_elsewhere())
    assert_ok(b, path + " (after another place)")
    return a, b


def assert_same(path, a, b):
    assert title(b) == title(a), f"{path}: title {title(b)!r} after another place, {title(a)!r} in a fresh visit"
    assert h1(b.text) == h1(a.text), f"{path}: headings {h1(b.text)} after another place, {h1(a.text)} fresh"
    assert current_view(b.text) == current_view(a.text), (
        f"{path}: place line {current_view(b.text)!r} after another place, {current_view(a.text)!r} fresh")
    la, lb = page_links(a.text), page_links(b.text)
    for action in ACTIONS:
        assert lb[action] == la[action], (
            f"{path}: {action}.do links differ after another place: "
            f"{sorted(set(lb[action]) ^ set(la[action]))[:6]}")


def place_of(link):
    return {k: v for k, v in params(link).items() if k in PLACE_PARAMS}


@pytest.mark.parametrize("path,param,place", [
    (MADAGASCAR_SPECIES, "countryName", "Madagascar"),
    (AFRICA_GENERA, "regionName", "Africa"),
])
def test_sorted_list_keeps_the_place_of_its_address(path, param, place):
    """A place's list, sorted by a column, after a visit to another place: the title and heading name the place of
    the address, every sort and view link carries it, and the specimen search is the place's."""
    a, b = both(path)
    assert_same(path, a, b)
    assert title(b).startswith(place + " Ants ("), f"{path}: title {title(b)!r}"
    assert any(place in h for h in h1(b.text)), f"{path}: headings {h1(b.text)}"
    assert "All Antweb" not in " ".join(h1(b.text)) and "All AntWeb" not in " ".join(h1(b.text)), h1(b.text)
    # The column sorts (another orderBy than the address's) and the view buttons (statusSet=). The Change View menu
    # and the region trail in the header link the same address in other places on purpose: they keep orderBy=images.
    own = [p for p in links(b.text, "taxonomicPage")
           if params(p).get("orderBy") not in (None, "images") or "statusSet" in params(p)]
    assert own, f"{path}: no sort or view links found"
    for link in own:
        assert place_of(link) == {param: place}, f"{path}: the link {link} does not name {place}"
    for link in links(b.text, "advancedSearch"):
        assert "allantwebants" not in link and "Comoros" not in link, f"{path}: specimen search {link}"


def test_browse_in_all_antweb_does_not_take_the_last_country():
    """browse.do with project=allantwebants after a visit to the Comoros: no "Georegion: ... Comoros" line, and every
    tool link of the page names the project, none the country."""
    a, b = both(CAMPONOTUS_ALL)
    assert_same(CAMPONOTUS_ALL, a, b)
    assert "Comoros" not in title(b), title(b)
    assert "Comoros" not in current_view(b.text), current_view(b.text)
    assert not current_view(b.text).startswith("Georegion"), current_view(b.text)
    for action in ("bigMap", "fieldGuide", "getComparison", "mapComparison"):
        for link in links(b.text, action):
            assert "countryName" not in params(link), f"{CAMPONOTUS_ALL}: {action}.do link names a country: {link}"


def test_specimen_page_has_no_place_from_the_visit():
    """A specimen page names the specimen, not the place the visit saw last; its map links carry no place."""
    path = f"/specimen.do?code={imaged_specimen()}"
    a, b = both(path)
    assert_same(path, a, b)
    assert not current_view(b.text).startswith("Georegion"), current_view(b.text)
    assert "Comoros" not in current_view(b.text), current_view(b.text)
    for link in links(b.text, "bigMap"):
        assert not place_of(link) or place_of(link) == {"project": "allantwebants"}, f"{path}: map link {link}"


def test_specimen_images_page_has_no_place_from_the_visit():
    path = f"/specimenImages.do?name={imaged_specimen()}"
    a, b = both(path)
    assert_same(path, a, b)
    for link in links(b.text, "bigMap"):
        assert "countryName" not in params(link), f"{path}: map link {link}"


def test_species_page_without_a_place_has_no_not_recorded_note():
    """"X is not recorded from <place>" appears only when the address names that place."""
    genus, species = species_example()
    path = f"/description.do?genus={genus}&species={species}&rank=species"
    a, b = both(path)
    assert_same(path, a, b)
    assert "is not recorded from" not in b.text, f"{path}: a not-recorded note without a place in the address"


def test_big_map_of_a_specimen_is_headed_with_the_specimen():
    """bigMap.do?specimen= after a taxon map of another name: the page names the specimen, also with a country in
    the address (old Enlarge Map links carried the visit's place)."""
    code = imaged_specimen()
    s = been_elsewhere()
    fetch("/bigMap.do?taxonName=myrmicinaepheidole megacephala&countryName=Comoros", session=s)
    for path in (f"/bigMap.do?specimen={code}", f"/bigMap.do?specimen={code}&countryName=Comoros"):
        r = fetch(path, session=s)
        if "Simultaneous map limit" in r.text or "No map found" in r.text:
            pytest.skip(f"{path}: no map now")
        assert_ok(r, path)
        heads = " ".join(h1(r.text)).lower()
        assert code in heads, f"{path}: headings {h1(r.text)}"
        assert "megacephala" not in title(r).lower(), f"{path}: title {title(r)!r}"
        assert "megacephala" not in heads, f"{path}: headings {h1(r.text)}"
        assert not re.search(r"<h2>\s*Country:", r.text), f"{path}: headed as a country map"


IMAGES = "/images.do?subfamily=formicinae&genus=camponotus&rank=genus&project=allantwebants"


def caste_shown(page):
    m = re.search(r'<span id="which_caste">(.*?)</span>\s*</span>', page, re.S)
    return text(m.group(1)) if m else None


def view_shown(page):
    m = re.search(r'<span id="which_view">(.*?)</span>', page, re.S)
    return text(m.group(1)) if m else None


def href_of(page, element_id):
    m = re.search(r'<a[^>]*\bid="' + re.escape(element_id) + r'"[^>]*\bhref="([^"]*)"', page) or \
        re.search(r'<a[^>]*\bhref="([^"]*)"[^>]*\bid="' + re.escape(element_id) + r'"', page)
    assert m, f"no link with id {element_id}"
    return m.group(1).replace("&amp;", "&")


def test_images_page_without_filters_shows_all_castes_and_head():
    """The Images tab opened without caste= after a male images page: all castes, the Head view."""
    r = fetch(IMAGES, session=been_elsewhere())
    assert_ok(r, IMAGES)
    assert caste_shown(r.text) == "All", f"{IMAGES}: Caste: {caste_shown(r.text)!r}"
    assert "images)</font>" not in r.text, f"{IMAGES}: the heading names a caste nobody chose"
    assert view_shown(r.text) == "Head", f"{IMAGES}: View: {view_shown(r.text)!r}"
    assert "with no male image" not in r.text


def test_image_filters_are_in_the_address_and_keep_each_other():
    """Choosing a view is a link with imgView=; it keeps the caste of the address, and the caste links keep the view."""
    path = IMAGES + "&caste=queen&imgView=p"
    r = fetch(path, session=fresh())
    assert_ok(r, path)
    # the page writes the caste of the address as it is ("queen"); its style capitalises it (casteViewsDisplay.jsp)
    assert (caste_shown(r.text) or "").lower() == "queen", caste_shown(r.text)
    assert view_shown(r.text) == "Profile", view_shown(r.text)
    for shot in ("h", "p", "d", "a"):
        q = params(href_of(r.text, "img_view_" + shot))
        assert q.get("imgView") == shot, q
        assert q.get("caste") == "queen", f"View link {shot} lost the caste: {q}"
        assert q.get("project") == "allantwebants" and q.get("genus") == "camponotus", q
    caste_links = [p for p in links(r.text, "images") if params(p).get("caste") == "male"]
    assert caste_links, "no Caste: Male link"
    for link in caste_links:
        assert params(link).get("imgView") == "p", f"Caste link lost the view: {link}"


def test_last_shot_chosen_is_remembered_and_the_address_wins():
    """A visitor who chose All sees All on an images page whose address names no shot; imgView=h still shows Head."""
    s = fresh()
    s.cookies.set("thumbs", "a", domain=urlparse(BASE_URL).hostname)
    r = fetch(IMAGES, session=s)
    assert_ok(r, IMAGES)
    assert view_shown(r.text) == "All", view_shown(r.text)
    r = fetch(IMAGES + "&imgView=h", session=s)   # the menu's links store the choice: imageViewsDisplay.jsp, rememberThumbs
    assert view_shown(r.text) == "Head", view_shown(r.text)


def test_no_image_heading_names_the_caste():
    """With a caste chosen, the list of names with no image says which image is missing."""
    path = IMAGES + "&caste=male"
    r = fetch(path, session=fresh())
    assert_ok(r, path)
    if "with no" not in r.text:
        pytest.skip("every species of the genus has a male image")
    assert re.search(r"Species with no male image in AntWeb \([\d,]+\)", r.text), "the heading does not name the caste"
    assert "Species with no image in AntWeb (" not in r.text


def test_place_images_view_link_keeps_place_and_caste():
    """The Images view of a place's list: the View links are the page's own address with imgView=."""
    path = "/taxonomicPage.do?rank=genus&countryName=Comoros&images=true&caste=worker"
    r = fetch(path, session=fresh())
    assert_ok(r, path)
    q = params(href_of(r.text, "img_view_d"))
    assert q.get("imgView") == "d" and q.get("countryName") == "Comoros" and q.get("caste") == "worker", q
    assert q.get("images") == "true" and q.get("rank") == "genus", q
