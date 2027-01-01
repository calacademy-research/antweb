"""A name that replaced a homonym says where its earlier history is (Brian Fisher, 30 Dec 2026, D-756), on the running
site. A user's report: Anoplolepis gracilipes shows no "Status as species" references between 1893 and 1995; in those
years the species was called Anoplolepis longipes (Jerdon, 1851), a homonym that Bolton replaced in 1995, and AntCat
keeps those references on the homonym's record (431004). Anonymous and read-only. Needs one import of AntCat's names
by this code (the table replaced_homonym is filled by the daily update)."""
import html as _html
import re

from public_pages import assert_ok, fetch

CURRENT = "/description.do?genus=anoplolepis&species=gracilipes&rank=species"
HOMONYM = "/description.do?genus=anoplolepis&species=longipes&rank=species"
ANTCAT = "https://www.antcat.org/catalog/431004"


def _text(markup):
    return " ".join(_html.unescape(re.sub(r"<[^>]+>", " ", markup)).split())


def test_the_current_name_says_where_the_history_under_the_replaced_name_is():
    r = fetch(CURRENT)
    assert_ok(r, CURRENT)
    box = re.search(r'<div id="replaced_homonyms">(.*?)</div>', r.text, re.S)
    assert box, "the page of Anoplolepis gracilipes has no line on its replaced name"
    assert ANTCAT in box.group(1)
    words = _text(box.group(1))
    assert "For the history of this species under the replaced name Anoplolepis longipes (Jerdon, 1851), see AntCat" in words, words
    # visible without opening the full history: the line is not inside the part that opens on request
    more = re.search(r'<details id="taxonomic_history_more".*?</details>', r.text, re.S)
    assert not more or "replaced_homonyms" not in more.group(0)


def test_a_species_that_replaced_no_homonym_has_no_line():
    path = "/description.do?genus=mystrium&species=mysticum&rank=species"
    r = fetch(path)
    assert_ok(r, path)
    assert 'id="replaced_homonyms"' not in r.text


def test_a_homonym_without_a_page_names_the_name_that_replaced_it():
    r = fetch(HOMONYM)
    box = re.search(r'<span id="not_found_homonym">(.*)</span>', r.text, re.S)
    assert box, "Anoplolepis longipes: no answer naming the name that replaced it: " + _text(r.text)[:300]
    words = _text(box.group(1))
    assert "Anoplolepis longipes (Jerdon, 1851) is a homonym, replaced by Anoplolepis gracilipes" in words, words
    assert ANTCAT in box.group(1)
    assert "species=gracilipes" in _html.unescape(box.group(1))
    assert "AntWeb has no taxon named" not in r.text
