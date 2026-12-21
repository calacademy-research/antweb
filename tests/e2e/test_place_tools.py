"""Place pages offer View images of their specimens, and Compare species when the place has few species (results
tools plan, Brian Fisher 18 Dec); a museum page shows no link (Advanced Search has no museum field).
"""
import re

from test_compare_images import _data, _get


def test_place_page_view_images():
    # Brian Fisher 18 Dec: place pages offer View images of their specimens (Compare species when few species)
    import html as _html
    page = _get("/country.do?name=Comoros").text
    m = re.search(r'<a id="place_view_images"[^>]*href="([^"]+)"', page)
    assert m, "no View images on the country page"
    href = _html.unescape(m.group(1))
    assert "country=Comoros" in href and "output=viewImages" in href, href
    data = _data(_get(href[href.index("/advancedSearch.do"):]).text)
    assert data["rows"] and data["total"] >= len(data["rows"]), sorted(data)
    museum = _get("/museum.do?museumCode=BMNH").text
    # since 2026-12-21 a museum page has the tool too, with the museum's code as the search's criterion (until then it
    # had none: the museum's name is no search field, and the link would have searched the whole world)
    m = re.search(r'<a id="place_view_images"[^>]*href="([^"]+)"', museum)
    assert m, "no View images on the museum page"
    href = _html.unescape(m.group(1))
    assert "museumCode=BMNH" in href and "museumCodeSearchType=equals" in href and "output=viewImages" in href, \
        "a museum page should not search the whole world: " + href
