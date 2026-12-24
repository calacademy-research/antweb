#!/usr/bin/env python3
"""Port of Entry in the search forms' Country list (Brian Fisher, 23 Dec 2026, 09:54: it stays in the list; "If it
finds nothing, tell me where interceptions are recorded and make the choice search there.").

No specimen has the country "Port of Entry": interceptions are recorded only as the species list of the project Port
of Entry (Project.PORT_OF_ENTRY, a species list only: definitions D-PL-6). A search with Country = Port of Entry that
finds no specimens says so in one sentence, with a link to that project's page:

  AntWeb has no specimen records with the country Port of Entry. Species intercepted at ports of entry are listed
  here: Port of Entry species list.

One place for the words (search.PortOfEntry), written by search/searchNoResults.jsp, which every result view of both
forms includes. Browser test: tests/e2e/test_browser.py::test_country_port_of_entry_says_where_interceptions_are_listed.

Run: python3 tests/unit/test_port_of_entry_search.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", newline="") as f:
        return f.read()


def test_port_of_entry_stays_in_the_country_list_of_both_forms():
    factory = read("src", "org", "calacademy", "antweb", "search", "SearchIncludeFactory.java")
    assert "<option value='\" + PortOfEntry.COUNTRY + \"'>" in factory, "Port of Entry is not in the Country list"
    assert 'request.getAttribute("countryGenInc")' in read("web", "search", "filters-body.jsp")
    assert 'request.getAttribute("countryGenInc")' in read("web", "search", "advancedSearch-body.jsp")


def test_the_sentence_and_its_link_are_in_one_place():
    java = read("src", "org", "calacademy", "antweb", "search", "PortOfEntry.java")
    assert 'COUNTRY = "Port of Entry"' in java
    assert ('"AntWeb has no specimen records with the country Port of Entry."\n'
            '        + " Species intercepted at ports of entry are listed here:"') in java.replace("\r\n", "\n"), "the sentence changed"
    assert 'LINK_WORDS = "Port of Entry species list"' in java
    assert '"/project.do?name=" + Project.PORT_OF_ENTRY' in java, "the link is not the project's page"
    assert 'id=\\"port_of_entry_note\\"' in java and 'id=\\"port_of_entry_link\\"' in java
    assert "equalsIgnoreCase" in java, "the country is compared as typed"
    for other in ("web", "src"):
        for folder, _, files in os.walk(os.path.join(ROOT, other)):
            for name in files:
                if name.endswith((".jsp", ".java")) and name != "PortOfEntry.java":
                    assert "no specimen records with the country Port of Entry" not in read(folder, name), name


def test_the_page_of_a_search_that_finds_nothing_writes_it():
    none = read("web", "search", "searchNoResults.jsp")
    at = none.index("PortOfEntry.html(request")
    assert none.rindex("if (snrNone && request.getAttribute(\"resultBusy\") == null)", 0, at) > 0, "written for a search that found specimens"
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'request.setAttribute("otherFamiliesSearch", searchParameters);' in action, "the page no longer gets the search's parameters"
    assert re.search(r'request\.getAttribute\("otherFamiliesSearch"\)', read("src", "org", "calacademy", "antweb", "search", "PortOfEntry.java"))


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
        print("ok", t.__name__)
    print("%d tests passed" % len(tests))
