"""The All filters page (search/filters-body.jsp, filters.do, 2026-12-19): every field it sends must be a field the
search reads (a setter of AdvancedSearchForm or one of its parents, or a parameter SearchAction reads), so no filter
is silently ignored; it opens the result in the chosen view; the classic form stays one link away.
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SEARCH = os.path.join(ROOT, "src", "org", "calacademy", "antweb", "search")

# Parameters read outside the form bean (request.getParameter in SearchAction or the result pages).
READ_ELSEWHERE = {"output", "places", "searchMethod", "advanced"}


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def form_properties():
    props = set()
    for name in ("AdvancedSearchForm.java", "TaxaFromSearchForm.java", "SearchForm.java"):
        path = os.path.join(SEARCH, name)
        if os.path.exists(path):
            for m in re.finditer(r"public void set([A-Z]\w*)\(", open(path, encoding="utf-8").read()):
                props.add(m.group(1)[0].lower() + m.group(1)[1:])
    return props


def field_names(jsp):
    names = set(re.findall(r'\bname="([A-Za-z]\w*)"', jsp))
    names |= set(re.findall(r'\bproperty="([A-Za-z]\w*)"', jsp))
    return names


def test_every_field_is_read_by_the_search():
    jsp = read("web/search/filters-body.jsp")
    unknown = sorted(n for n in field_names(jsp) if n not in form_properties() | READ_ELSEWHERE)
    assert not unknown, "fields the search does not read: %s" % unknown


def test_the_page_has_the_groups_views_and_classic_link():
    jsp = read("web/search/filters-body.jsp")
    for group in ("Taxon", "Place", "Collecting", "Specimen"):
        assert '<legend>%s</legend>' % group in jsp, group
    for value in ("list", "viewImages", "mapSpecimen", "compareImages"):
        assert 'name="output" value="%s"' % value in jsp, value
    assert 'action="<%= domainApp %>/advancedSearch.do"' in jsp and 'method="GET"' in jsp
    assert "/advSearch.do" in jsp, "no link to the classic form"
    assert '<%@ include file="/search/smartBox.jsp" %>' not in jsp or "smartBoxClass" in jsp
    assert 'path="/filters"' in read("WEB-INF/struts-config.xml")
    # eye check 19 Dec: the text fields had no border (invisible), and the header box made two search boxes
    assert ".af_row input[type=text]{border:1px solid" in jsp.replace(" {", "{")
    assert 'request.setAttribute("awPageSearchBox", Boolean.TRUE)' in read("web/search/filters.jsp")



def test_species_list_and_places_one_per_line():
    """Brian 2026-12-20: "Comoros Mayotte" in Several places found nothing, and there was no way to ask for the species
    list. The box takes one place per line (or commas), names typed with spaces are split when each word is a place,
    and "Species list" opens the result by species."""
    jsp = read("web/search/filters-body.jsp")
    assert '<textarea id="af_places" name="places"' in jsp
    assert 'name="output" value="speciesList"' in jsp and 'resultRank' in jsp
    assert "splitPlaces" in jsp


def test_search_pages_show_no_current_view():
    """Brian 2026-12-20: "why is the All AntWeb view at the top of search?" The search does not use the view."""
    nav = read("web/common/siteNav.jsp")
    for page in ("filters.jsp", "compareImages.jsp"):
        assert 'uri.contains("%s")' % page in nav, page



def test_examples_show_how_to_enter_a_search():
    """Brian 2026-12-20: examples show quickly how data is to be entered. The page offers example searches that fill
    in the form (the user sees the fields used, then presses Search); the search box shows examples when empty."""
    jsp = read("web/search/filters-body.jsp")
    assert 'id="af_examples"' in jsp and jsp.count('class="af_example"') >= 4
    assert "Comoros" in jsp and "speciesList" in jsp
    # the type of a name that is a junior synonym today (Brian 2026-12-26, D-709)
    assert '"typeOf":"Iridomyrmex itoi"' in jsp and "junior synonym" in jsp
    js = read("web/search/smartBox.js")
    assert "EXAMPLES" in js and "Try" in js

def test_one_click_on_search_submits():
    """Eye check 2026-12-20: after the Comoros and Mayotte example, the first click on Search did nothing. The submit
    handler stops the submit to check the places, and when no line has a space the check ends inside the same click;
    Chrome ignores requestSubmit while the form is still in its submit event. The resubmit must wait a tick."""
    jsp = read("web/search/filters-body.jsp")
    # 2026-12-21: the place check (checkPlaces) runs between the split and the resubmit
    m = re.search(r"splitPlaces\(\)\.then\(checkPlaces\)\.then\(function \(problems\) \{(.*?)\}\);", jsp, re.S)
    assert m, "splitPlaces().then(...) not found"
    assert "setTimeout" in m.group(1), "the resubmit after the place check runs inside the first submit event"



def test_guidance_adm1_by_country_and_exact_match():
    """Brian 2026-12-20 04:49: adm1 should list only the chosen country's; "contains" fields need an exact choice too;
    say that places take commas or lines and that every text box takes several entries."""
    jsp = read("web/search/filters-body.jsp")
    assert "adm1ByCountry" in jsp and "GeolocaleMgr.getValidAdm1s()" in jsp
    for f in ("collectedBySearchType", "habitatSearchType", "methodSearchType", "ownedBySearchType"):
        assert '<select name="%s"' % f in jsp, f
    assert 'id="af_howto"' in jsp and "separated by commas" in jsp


if __name__ == "__main__":
    test_every_field_is_read_by_the_search()
    test_the_page_has_the_groups_views_and_classic_link()
    test_species_list_and_places_one_per_line()
    test_search_pages_show_no_current_view()
    test_examples_show_how_to_enter_a_search()
    test_guidance_adm1_by_country_and_exact_match()
    test_one_click_on_search_submits()
    print("All filters page: fields, groups, views and classic link OK.")
