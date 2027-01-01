"""The not-found page (reviewers, 2026-12-21). A missing specimen code gave a page titled "message..." that read
"Specimen:casent9995966 is not in the AntWeb database for overview:Africa. Go to All Antweb."; a missing name gave
"zzzzqq does not exist in the database". Now: a normal page titled "Not found - AntWeb" that says what was not found
in plain words (util.NotFound), never names the session's place, keeps what was typed in the search box and links to
the search page and Browse taxa. The specimen is looked up by its code alone.

Run: python3 tests/unit/test_not_found_page.py
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read()


def code_only(java):
    """The Java source without its comments (the old wording may be told in a comment)."""
    java = re.sub(r"/\*.*?\*/", " ", java, flags=re.S)
    return re.sub(r"(?m)//.*$", " ", java)


def test_specimen_page_names_no_place_and_uses_the_plain_sentence():
    java = code_only(read("src/org/calacademy/antweb/SpecimenAction.java"))
    assert "for overview:" not in java, "the not-found message still names the session's place"
    assert "is not in the AntWeb database" not in java
    assert "NotFound.specimen(" in java and "NotFound.forward(" in java


def test_specimen_is_looked_up_by_its_code_alone():
    java = code_only(read("src/org/calacademy/antweb/SpecimenAction.java"))
    assert "isSpecimen(connection, overview)" not in java, "the lookup is given the session's place"
    assert "isSpecimen(connection)" in java


def test_missing_name_uses_the_plain_sentence():
    java = code_only(read("src/org/calacademy/antweb/BrowseAction.java"))
    assert "does not exist in the database" not in java
    assert "NotFound.nothing(" in java


def test_a_taxon_not_found_is_one_sentence_on_every_path():
    """2026-12-22: the page said it twice ("Taxon not found: AntWeb has no taxon named Zzzus qqqus. Nothing in AntWeb
    matches Zzzus qqqus. If it is a name no longer in use, AntCat may list it: ..."). One sentence (NotFound.taxon:
    "AntWeb has no taxon named X." and AntCat's search), with the close names after it (NotFound.withSuggestions),
    from the taxon pages, the field guide and the search box."""
    nf = code_only(read("src/org/calacademy/antweb/util/NotFound.java"))
    assert '"Taxon not found: ' not in nf, "the sentence still starts with a second wording"
    assert nf.count("AntWeb has no taxon named") == 1 and nf.count("no longer in use") == 1
    assert "static String withSuggestions(" in nf and "DidYouMean.html(" in nf
    browse = code_only(read("src/org/calacademy/antweb/BrowseAction.java"))
    assert "NotFound.name(" not in browse, "the taxon page adds a second sentence to the first"
    assert browse.count("NotFound.withSuggestions(NotFound.taxon(typedTaxon, connection), typedTaxon)") == 3, "a not-found path of the taxon pages has its own text"
    guide = code_only(read("src/org/calacademy/antweb/search/FieldGuideAction.java"))
    assert "NotFound.withSuggestions(NotFound.taxon(typedTaxon), typedTaxon)" in guide
    smart = code_only(read("src/org/calacademy/antweb/search/SmartSearch.java"))
    assert "NotFound.withSuggestions(" in smart and "NotFound.name(q)" in smart and "DidYouMean.html(" not in smart
    # the tests of the live site know the one wording
    for path in ("tests/e2e/test_smart_box.py", "tests/e2e/test_browser.py", "tests/e2e/test_taxon_pages.py", "tests/e2e/test_specimen_pages.py"):
        text = read(path)
        assert "Taxon not found: AntWeb" not in text, path
        assert "Nothing in AntWeb matches Z" not in text and "Nothing in AntWeb matches z" not in text, path
    assert "AntWeb has no taxon named" in read("tests/e2e/linkcheck.py"), "the link check does not know the not-found sentence"


def test_message_page_shows_the_not_found_page_and_other_messages_as_before():
    body = read("web/common/message-body.jsp")
    assert 'request.getAttribute("awNotFound")' in body and 'class="wide_left aw-not-found"' in body
    assert "<b><%= message %></b>" in body, "the other message pages changed"
    page = read("web/common/message.jsp")
    # the other message pages: titled "AntWeb" with the mark aw-message-page in the body (was "message...")
    assert 'header = "AntWeb"' in page and 'request.setAttribute("awMessagePage", Boolean.TRUE)' in page, "the other message pages lost their title"
    assert 'id="aw-message-page"' in body


def test_search_box_keeps_what_was_typed():
    box = read("web/search/smartBox.jsp")
    assert 'request.getAttribute("awSearchText")' in box
    assert re.search(r'value="<%=\s*org\.calacademy\.antweb\.util\.Html\.escAttr\(', box), "the typed text is not written escaped"


def test_the_tests_know_the_new_page():
    antweb = read("tests/e2e/antweb.py")
    assert 'title.startswith("Not found")' in antweb, "classify() does not know the not-found page"
    assert "MESSAGE_PAGE_MARK in body" in antweb, "classify() does not know the mark of the other message pages"
    assert "No specimen with the code" in read("tests/e2e/linkcheck.py")


if __name__ == "__main__":
    test_specimen_page_names_no_place_and_uses_the_plain_sentence()
    test_specimen_is_looked_up_by_its_code_alone()
    test_missing_name_uses_the_plain_sentence()
    test_a_taxon_not_found_is_one_sentence_on_every_path()
    test_message_page_shows_the_not_found_page_and_other_messages_as_before()
    test_search_box_keeps_what_was_typed()
    test_the_tests_know_the_new_page()
    print("Not-found page: plain words, no place, typed text kept, links.")
