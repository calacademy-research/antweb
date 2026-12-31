"""Who gave an old name its present status (Brian Fisher, 30 Dec 2026, D-757), on the running site. A visitor could not
find who made Iridomyrmex bicknelli formosae a synonym of I. anceps: the paper stood only inside the collapsed history.
AntCat's phrase now stands in the note at the top of the page, and under the type status of a type specimen. Anonymous
and read-only. Needs one import of AntCat's names by this code (the table status_act is filled by the daily update)."""
import html as _html
import re

import pytest

from public_pages import assert_ok, fetch

# the five names of the visitor's question; the page of Heterick & Shattuck, 2011 that AntCat gives for each
NAMES = [("species=bicknelli&subspecies=formosae&rank=subspecies", "40"),
         ("species=bicknelli&subspecies=splendidus&rank=subspecies", "49"),
         ("species=bicknelli&subspecies=brunneus&rank=subspecies", "54"),
         ("species=bicknelli&subspecies=azureus&rank=subspecies", "48"),
         ("species=bicknelli&subspecies=luteus&rank=subspecies", "165")]


def _text(markup):
    return " ".join(_html.unescape(re.sub(r"<[^>]+>", " ", markup)).split())


def _note(page):
    m = re.search(r'<div id="name_note"[^>]*>(.*?)</div>', page, re.S)
    return m.group(1) if m else None


@pytest.mark.parametrize("name,page_number", NAMES)
def test_an_old_name_says_who_gave_it_its_status(name, page_number):
    path = "/description.do?genus=iridomyrmex&" + name
    r = fetch(path)
    assert_ok(r, path)
    note = _note(r.text)
    assert note, "no note at the top of " + path
    act = re.search(r'<span id="name_note_act">(.*?)</span>', note, re.S)
    assert act, "the note does not say who: " + _text(note)
    assert re.search(r"Heterick & Shattuck, 2011 ?: " + page_number + r"\b", _text(act.group(1))), _text(act.group(1))
    assert re.search(r'href="https?://(www\.)?antcat\.org/references/\d+', act.group(1)), "no link to the reference"


@pytest.mark.parametrize("view", ["description.do", "browse.do", "images.do"])
def test_the_line_is_on_the_three_views_of_the_name(view):
    path = "/" + view + "?genus=iridomyrmex&species=bicknelli&subspecies=formosae&rank=subspecies"
    r = fetch(path)
    assert_ok(r, path)
    words = _text(_note(r.text) or "")
    assert "Synonym of Iridomyrmex anceps" in words and "Heterick & Shattuck, 2011" in words, words
    assert "is a synonym of" not in words, "the status is said twice: " + words
    assert re.search(r'href="[^"]*description\.do\?taxonName=[^"]*iridomyrmex(%20|\+| )anceps"', _note(r.text)), "no link to the current name"


def test_a_valid_species_has_no_such_line():
    path = "/description.do?genus=iridomyrmex&species=anceps&rank=species"
    r = fetch(path)
    assert_ok(r, path)
    assert _note(r.text) is None and "name_note_act" not in r.text


def test_a_type_specimen_says_it_under_its_type_status():
    r = fetch("/specimen.do?code=focol0176")
    assert_ok(r, "/specimen.do?code=focol0176")
    line = re.search(r'<p id="type_status_act"[^>]*>(.*?)</p>', r.text, re.S)
    assert line, "nothing under the type status of FOCOL0176"
    assert "Synonym of Iridomyrmex anceps" in _text(line.group(1)), _text(line.group(1))
    assert r.text.index('id="type_badge"') < line.start()
