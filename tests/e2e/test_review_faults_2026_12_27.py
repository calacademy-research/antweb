"""Small faults of the production review of 26 Dec 2026, on the running site. Anonymous and read-only."""
import re

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
HIDDEN = "<style>#compare_images { display:none; }</style>"


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def test_view_images_with_nothing_to_show_has_no_gallery():
    page = _get(SEARCH + "&genus=Zznosuchgenus&genusSearchType=equals&output=viewImages")
    assert "No specimens match this search." in page
    assert HIDDEN in page, "the empty gallery is shown under the count line"


def test_view_images_with_images_shows_its_gallery():
    page = _get(SEARCH + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=viewImages")
    assert '<div id="compare_images"' in page and HIDDEN not in page, "the gallery is hidden"


def test_the_specimen_list_names_the_icons_it_shows():
    """The key names an icon exactly when a row of the page carries it."""
    page = _get(SEARCH + "&genus=Mystrium&genusSearchType=equals&country=Madagascar&output=list")
    key = re.search(r'<p id="specimen_icon_key".*?</p>', page, flags=re.S)
    assert key, "no key"
    rows = page.replace(key.group(0), "")
    for icon in ("valid_name.png", "morphoTaxon.gif", "indetermined.png", "unrecognized.png"):
        assert ("/image/" + icon in key.group(0)) == ("/image/" + icon in rows), (icon, key.group(0))
