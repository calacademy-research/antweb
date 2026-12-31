"""Inventories and searches name the same taxa (Brian Fisher, 30 Dec 2026, D-746, D-749; definition D-SYS-1), on the
running site. Names are compared, never counts: on 30 Dec 2026 Reunion's curated list had 59 taxa and the search for
Reunion 64, and nobody could say from the two numbers which names differed. Anonymous and read-only.

What must hold for a country:
  - every name of its Curated list is on its list of All names;
  - every name the specimen search shows for the country is on its list of All names;
  - a name on All names that the search does not show is one the list itself shows without a specimen from the country
    (a curator's entry, as Plagiolepis mu01 in Reunion), and the other way round;
  - every name of its Curated list is on the Curated list of its bioregion (lists add up upward, D-749)."""
import html as _html
import re

import pytest

from antweb import BASE_URL, TIMEOUT, new_session

COUNTRIES = ["Reunion", "Comoros", "Mayotte"]   # the three Brian compared by hand on 30 Dec 2026
BIOREGION = "Malagasy"
INDET = "(indet)"   # no species (D-NAM-4): a list and a search show it apart, each in its own form, so it is left out here

_ROW = re.compile(
    r'<a href="[^"]*description\.do\?(?P<taxon>[^"]*Name=[^"]*)">\s*(?P<name><i>.*?)</a>'
    # a row added from specimens ("Not on the list: from specimens collected here") writes its number without the span
    r"|<a href='[^']*browse\.do\?(?P<browse>[^']*)'>(?:<span class='numbers'>)?(?P<n>[\d,]+)(?:</span>)? Specimen", re.S)
_SEARCH_ROW = re.compile(r'<a href="[^"]*description\.do\?[^"]*">\s*(<i>.*?)</a>\s*</td>', re.S)


def _get(path):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 180))
    assert r.status_code == 200, (path, r.status_code)
    return r.text


def _name(markup):
    return " ".join(_html.unescape(re.sub(r"<[^>]+>", "", markup)).split())


def list_names(text):
    """{name: specimens from the place}, in the order of the page. The second Specimens link of a row (the one without
    global=true) counts the specimens collected in the place; a row without it has none."""
    names, current, taxon = {}, None, None
    for m in _ROW.finditer(text):
        if m.group("name"):
            current, taxon = _name(m.group("name")), _taxon(m.group("taxon"))
            if current.endswith(INDET):
                current = None
            else:
                names.setdefault(current, 0)
        elif current and "global=true" not in m.group("browse") and _taxon(m.group("browse")) == taxon:
            names[current] = int(m.group("n").replace(",", ""))   # only a link of the row's own taxon counts for it
    return names


def _taxon(query):
    """The genus, species and subspecies an address names: what ties a Specimens link to its row."""
    return tuple(sorted(re.findall(r"(?:^|&)(genus|species|subspecies)=([^&]*)", _html.unescape(query))))


def search_names(text):
    return {n for n in (_name(m) for m in _SEARCH_ROW.findall(text)) if not n.endswith(INDET)}


def _list(where, names=None):
    return list_names(_get("/taxonomicPage.do?rank=species&" + where + ("&statusSet=" + names if names else "")))


def _search(country):
    return search_names(_get("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country="
                             + country + "&redFlagOption=exclude&resultRank=species&output=list"))


@pytest.fixture(scope="module")
def bioregion_curated():
    names = _list("bioregionName=" + BIOREGION)
    assert names, "no names on the bioregion list"
    return names


@pytest.mark.parametrize("country", COUNTRIES)
def test_a_country_list_and_its_search_name_the_same_taxa(country, bioregion_curated):
    curated, every, searched = _list("countryName=" + country), _list("countryName=" + country, "all"), _search(country)
    assert curated and searched, (country, len(curated), len(searched))
    assert not sorted(set(curated) - set(every)), "on Curated, not on All names"
    assert not sorted(searched - set(every)), "in the specimen search, not on All names"
    not_searched = sorted(set(every) - searched)
    without_specimen = sorted(n for n, specimens in every.items() if specimens == 0)
    assert not_searched == without_specimen, (
        "names on the list that the search does not show", not_searched,
        "names the list shows without a specimen from " + country, without_specimen)
    assert not sorted(set(curated) - set(bioregion_curated)), "on " + country + "'s Curated list, not on " + BIOREGION + "'s"


def test_the_two_readers_keep_the_whole_name():
    """A morphospecies is written "<i>Plagiolepis</i> mu01": a reader that kept only the italic part gave five genera for
    Reunion instead of five taxa (30 Dec 2026)."""
    row = ('<a href="x/description.do?genus=plagiolepis&species=mu01&rank=species&countryName=Reunion"><i>Plagiolepis</i> mu01</a>'
           " <a href='x/browse.do?genus=plagiolepis&species=mu01&countryName=Reunion&global=true'><span class='numbers'>3</span> Specimens</a>"
           '<a href="x/description.do?genus=mystrium&species=mysticum&rank=species&countryName=Reunion"><i>Mystrium mysticum</i></a>'
           " <a href='x/browse.do?genus=mystrium&species=mysticum&countryName=Reunion&global=true'><span class='numbers'>7</span> Specimens</a>"
           " <a href='x/browse.do?genus=mystrium&species=mysticum&countryName=Reunion'><span class='numbers'>1,204</span> Specimens</a>")
    row += (" <a href='x/browse.do?countryName=Reunion'><span class='numbers'>9</span> Specimens</a>"   # a link of no row
            '<a href="x/description.do?genus=mystrium&species=(indet)&rank=species&countryName=Reunion"><i>Mystrium</i> (indet)</a>')
    row += ('<a href="x/description.do?genus=hypoponera&species=re_q01&rank=species&countryName=Reunion"><i>Hypoponera</i> re_q01</a>'
            ' <div class="list_extras specimens" title="Not on the list: from specimens collected here">'
            "<a href='x/browse.do?genus=hypoponera&species=re_q01&countryName=Reunion'>1 Specimen</a></div>")
    assert list_names(row) == {"Plagiolepis mu01": 0, "Mystrium mysticum": 1204, "Hypoponera re_q01": 1}
    assert search_names('<td><a href="x/description.do?rank=species&amp;genus=plagiolepis"><i>Plagiolepis</i> mu01</a></td>'
                        '<td><a href="x/description.do?genus=mystrium"><i>Mystrium</i> (indet)</a></td>') == {"Plagiolepis mu01"}
