"""D-760 and D-761 (Brian Fisher, 31 Dec 2026) in the code: the Museums wording; a bioregion's places are every valid
country and territory, live page or not, and one without a page gets no link."""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_museums_wording():
    page = read("web", "overviews-body.jsp")
    assert "AntWeb includes specimens from institutional, personal and research collections." in page
    assert "Project Collections" not in page
    assert "Research Collections</b>" in page and "Research Collections may eventually" in page


def test_the_places_of_a_bioregion_do_not_depend_on_a_live_page():
    code = read("src", "org", "calacademy", "antweb", "home", "BioregionDb.java")
    body = code[code.index("public void fillCountries(Bioregion bioregion)"):]
    body = body[:body.index("bioregion.setCountriesWithoutPage(withoutPage);")]
    where = body[body.index("from geolocale"):body.index("order by name")]
    assert "is_valid = 1" in where and "is_live" not in where      # membership: valid, live page or not
    assert "DBUtil.sqlLiteral(bioregion.getName())" in where       # the name is not joined into the query as it is
    assert 'rset.getInt("is_live") != 1' in body                   # the same rows say which place has no page
    assert code.count("fillCountries(bioregion);") == 1 and "getCountryNames(" not in code


def test_every_valid_place_is_a_link_under_the_heading():
    """D-765 (Brian Fisher, 1 Jan 2027) takes back the plain text of D-761: the page of a place that is not live opens
    and gives its data, so every valid place of a bioregion is a link."""
    code = read("src", "org", "calacademy", "antweb", "geolocale", "Bioregion.java")
    assert 'COUNTRIES_HEADING = "Countries and territories"' in code
    body = code[code.index("public String getChildrenListDisplay("):]
    body = body[:body.index("return display")]
    assert "/country.do?name=" in body and "place-without-page" not in body and "getCountriesWithoutPage()" not in body
    assert "Countries:</b>" not in code

if __name__ == "__main__":
    test_the_museums_wording()
    test_the_places_of_a_bioregion_do_not_depend_on_a_live_page()
    test_every_valid_place_is_a_link_under_the_heading()
    print("collections and territories OK")
