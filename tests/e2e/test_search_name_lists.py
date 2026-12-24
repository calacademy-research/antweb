"""Lists pasted from a spreadsheet into the Advanced Search (the ant team in Madagascar, 2026-12-09), as for
specimen codes (tests/e2e/test_search_code_lists.py):

- a list of collection codes, one per line: the collection code box is a box of several lines and each code is searched;
- a list of taxon names, one per line, genus and species in one cell ("Mystrium rogeri") or in two cells (a tab
  between them): the taxon name box is a box of several lines; each name finds that species exactly, and the list
  finds as many specimens as its names find one by one;
- the results say which names or codes of the list found nothing.

Read-only.
"""
import re
from html import unescape
from urllib.parse import quote_plus, unquote

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
SOURCE = SEARCH + "&country=Madagascar&genus=Mystrium"
SHOWING = re.compile(r"Showing\s+[\d,]+(?:&ndash;|–)[\d,]+\s+of\s+([\d,]+)")
NAMES = ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi"]


def _get(query):
    return new_session().get(BASE_URL + SEARCH + query, timeout=max(TIMEOUT, 120))


def _found(r):
    assert r.status_code == 200, r.status_code
    m = SHOWING.search(r.text)
    return int(m.group(1).replace(",", "")) if m else 0


def _by_name(text):
    return _get("&searchType=equals&name=" + quote_plus(text))


def test_name_and_code_boxes_keep_line_breaks():
    html = new_session().get(BASE_URL + "/advSearch.do", timeout=TIMEOUT).text
    for box in ("name", "collectionCode", "localityCode", "specimenCode"):
        assert re.search(r'<textarea[^>]*name="%s"' % box, html), "the %s box is not a box of several lines" % box


def test_the_form_says_that_a_list_can_be_pasted():
    """Brian Fisher 2026-12-10: the team did not know that several specimen codes can be pasted. Each box that takes
    a list says so in plain view (not only in a tooltip) and shows an example inside the empty box."""
    html = new_session().get(BASE_URL + "/advSearch.do", timeout=TIMEOUT).text
    hints = [unescape(re.sub(r"<[^>]+>", "", h)).strip() for h in re.findall(r'<div class="adv_list_hint"[^>]*>(.*?)</div>', html, re.S)]
    # five boxes since 2026-12-11: names, specimen codes, collection codes, places, locality codes
    assert len(hints) == 5 and all("one per line" in h for h in hints), hints
    assert any("names" in h and "Excel" in h for h in hints), hints
    # final review, 24 Dec 2026: with Contains a pasted list found its names only, and nothing in view said so
    assert any("also with Contains" in h and "that name only" in h for h in hints), hints
    for box in ("name", "collectionCode", "localityCode", "specimenCode"):
        assert re.search(r'<textarea[^>]*name="%s"[^>]*title="[^"]*one per line' % box, html), "%s: no tooltip" % box
    assert "adv_list_placeholders" in html and "CASENT0101670" in html and "Mystrium rogeri" in html, "no example in the empty boxes"


def test_a_list_of_names_finds_what_its_names_find_one_by_one():
    each = [_found(_by_name(n)) for n in NAMES]
    assert all(each), "a species of the list has no specimens: %s" % dict(zip(NAMES, each))
    for sep, cell in (("\n", " "), ("\r\n", "\t"), (", ", " ")):
        text = sep.join(n.replace(" ", cell) for n in NAMES)
        r = _by_name(text + sep + "Zzgenus zzspecies")   # a name that is not in AntWeb changes nothing
        assert _found(r) == sum(each), "%r, %r: the list finds %s, its names %s" % (sep, cell, _found(r), each)
    # the search is described in words on the Compare images page of the same search
    page = _get("&output=compareImages&searchType=equals&name=" + quote_plus(text + sep + "Zzgenus zzspecies")).text
    assert "4 names: " in unescape(re.sub(r"<[^>]+>", " ", page)), "the page does not say how many names were searched"


def test_a_name_of_the_list_is_that_species_without_its_subspecies():
    """A species name in a list finds that species only; a subspecies is found when its own name is in the list
    (Brian Fisher 2026-12-16; before, 12-09, a species brought its subspecies). Pheidole megacephala has subspecies
    with specimens: the list finds fewer specimens than genus Pheidole with species megacephala, and no subspecies
    column on Compare images."""
    r = _by_name("Pheidole megacephala\nZzgenus zzspecies")
    with_subspecies = _found(_get("&genusSearchType=equals&genus=Pheidole&speciesSearchType=equals&species=megacephala"))
    assert 0 < _found(r) < with_subspecies, (_found(r), with_subspecies)
    assert _found(r) == _found(_by_name("Pheidole megacephala")), "a list and one name alone disagree"
    page = _get("&output=compareImages&searchType=equals&name=" + quote_plus("Pheidole megacephala\nMystrium rogeri")).text
    assert "megacephala atrox" not in page.lower(), "Compare images has a subspecies column that was not asked for"
    # the subspecies comes when it is asked for
    both = _by_name("Pheidole megacephala\nPheidole megacephala atrox")
    assert _found(both) > _found(r)
    assert _note(both) is None, _note(both)


def test_a_pasted_list_is_a_list_of_names_with_contains_too():
    """The form's default for the taxon name is Contains: a pasted list finds the same specimens as with Equals and
    names what found nothing; one name with its author is that species (review of #457)."""
    text = "\n".join(NAMES + ["Zzgenus zzspecies"])
    equals = _by_name(text)
    contains = _get("&searchType=contains&name=" + quote_plus(text))
    assert _found(contains) == _found(equals) > 0
    assert _note(contains) == "1 of 4 names found no specimens in this search: Zzgenus zzspecies", _note(contains)
    one = _found(_by_name("Mystrium rogeri"))
    assert _found(_by_name("Mystrium rogeri Forel, 1899")) == one > 0
    assert _found(_get("&searchType=contains&name=" + quote_plus("Mystrium rogeri Forel, 1899"))) >= one
    assert _note(_by_name("Zzgenus zzspecies Author, 1900")) == "1 of 1 names found no specimens in this search: Zzgenus zzspecies Author", \
        _note(_by_name("Zzgenus zzspecies Author, 1900"))


def test_a_genus_in_a_pasted_list_still_finds_the_genus_with_contains():
    """Review of #458: "Mystrium rogeri" and "Stigmatomma" pasted with Contains: the genus line finds the genus."""
    genus = _found(_get("&searchType=contains&name=Stigmatomma"))
    both = _found(_get("&searchType=contains&name=" + quote_plus("Mystrium rogeri\nStigmatomma")))
    assert genus > 0 and both == genus + _found(_by_name("Mystrium rogeri\nZzgenus zzspecies")), (genus, both)


def test_a_name_list_and_a_code_list_each_get_their_line():
    r = _get("&searchType=equals&name=" + quote_plus("\n".join(NAMES + ["Zzgenus zzspecies"]))
             + "&collectionCodeSearchType=equals&collectionCode=" + quote_plus("zzcoll001\nzzcoll002"))
    notes = [unescape(re.sub(r"\s+", " ", n)).strip() for n in re.findall(r'<p[^>]*class="search_list_not_found"[^>]*>(.*?)</p>', r.text, re.S)]
    assert len(notes) == 2 and notes[0].startswith("4 of 4 names") and notes[1].startswith("2 of 2 collection codes"), notes
    ids = re.findall(r'<p id="([^"]+)" class="search_list_not_found"', r.text)
    assert len(ids) == len(set(ids)), "two lines share an id: %s" % ids


def _note(r):
    m = re.search(r'<p id="search_list_not_found"[^>]*>(.*?)</p>', r.text, re.S)
    return unescape(re.sub(r"\s+", " ", m.group(1))).strip() if m else None


def test_the_results_say_which_names_and_codes_found_nothing():
    for rank in ("specimen", "species"):
        r = new_session().get(
            BASE_URL + SEARCH.replace("resultRank=specimen", "resultRank=" + rank) + "&searchType=equals&name="
            + quote_plus("\n".join(NAMES + ["Zzgenus zzspecies", "Zzgenus other"])), timeout=max(TIMEOUT, 120))
        assert r.status_code == 200
        assert _note(r) == "2 of 5 names found no specimens in this search: Zzgenus zzspecies, Zzgenus other", (rank, _note(r))
    # every name found: no note; and the note of an earlier search is not shown again
    assert _note(_by_name("\n".join(NAMES))) is None
    r = _get("&specimenCodeSearchType=equals&specimenCode=" + quote_plus("zzcode000001\nzzcode000002") + "&country=Madagascar")
    assert _note(r) == "2 of 2 specimen codes found no specimens in this search: zzcode000001, zzcode000002", _note(r)


def test_one_name_with_its_author_gets_its_note_on_results_by_species():
    """Review of #459: "Mystrium rogeri Forel" (no comma, no line break) is a name with its author; results by
    species look up its "found no specimens" line too (AdvancedSearchAction.listsNotFound)."""
    r = new_session().get(BASE_URL + SEARCH.replace("resultRank=specimen", "resultRank=species") + "&searchType=equals&name="
                          + quote_plus("Zzgenus zzspecies Author"), timeout=max(TIMEOUT, 120))
    assert r.status_code == 200
    assert _note(r) == "1 of 1 names found no specimens in this search: Zzgenus zzspecies Author", _note(r)


def test_a_long_list_of_names_is_quick():
    """The list is one indexed in-list on taxon (#458). Not covered: one-word entries with Contains (a genus alone),
    each a scan of specimen for part of a name, as before #458 (review of #459); a long list of those is slow."""
    import time
    text = "\n".join(NAMES + ["Zzgenus zzspecies%03d" % i for i in range(300)])
    started = time.monotonic()
    r = _by_name(text)
    seconds = time.monotonic() - started
    assert _found(r) == sum(_found(_by_name(n)) for n in NAMES)
    assert seconds < 30, "a list of %d names took %.1f s" % (len(NAMES) + 300, seconds)


def test_collection_codes_one_per_line():
    html = _get("&country=Madagascar&genus=Mystrium").text
    codes = []
    for c in re.findall(r'/collection\.do\?name=([^"\'&]+)', html):
        c = unquote(unescape(c))
        if c not in codes:
            codes.append(c)
    assert len(codes) >= 3, "the Mystrium search of Madagascar shows fewer than 3 collections"
    codes = codes[:3]
    each = [_found(_get("&collectionCodeSearchType=equals&collectionCode=" + quote_plus('"%s"' % c))) for c in codes]
    assert all(each), dict(zip(codes, each))
    for sep in ("\n", "\r\n", "\t"):
        r = _get("&collectionCodeSearchType=contains&collectionCode=" + quote_plus(sep.join(codes)))
        assert _found(r) == sum(each), "%r: the list finds %s, its codes %s" % (sep, _found(r), each)


def test_a_pasted_list_with_contains_says_that_its_names_are_whole_names():
    """Final review, 24 Dec 2026: the classic form with "Contains" and the pasted names Mystrium rogeri and Mystrium
    mysticum finds those two species only (the settled rule of 10 and 16 Dec 2026: a pasted list of names is searched
    as names). The Searched line says so; with Equals it reads as before."""
    base = BASE_URL + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&name=Mystrium%20rogeri%0AMystrium%20mysticum&resultRank=species&output=list"
    html = new_session().get(base + "&searchType=contains", timeout=TIMEOUT).text
    assert "2 names (whole names): Mystrium rogeri, Mystrium mysticum" in unescape(html), "the Searched line does not say how the names were matched"
    html = new_session().get(base + "&searchType=equals", timeout=TIMEOUT).text
    assert "2 names: Mystrium rogeri, Mystrium mysticum" in unescape(html) and "(whole names)" not in html
