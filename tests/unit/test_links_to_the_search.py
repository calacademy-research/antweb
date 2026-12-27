#!/usr/bin/env python3
"""Every link of ours to the search uses only settings the search knows.

Brian Fisher, 26 Dec 2026: "Image Search" on a genus Images page sent images=on; the search knows only imagesOnly, left
the other out without a word, and listed all 1,405 specimens of Eburopone instead of the 55 with images. The settings
known: the setters of the search's form, and the request parameters its classes and pages read by name.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SEARCH = "src/org/calacademy/antweb/search/"
# The form bean of advancedSearch.do and the two it extends.
FORMS = {SEARCH + n + ".java" for n in ("AdvancedSearchForm", "TaxaFromSearchForm", "SearchForm")}
# advanced=true: an old marker of the advanced search; nothing reads it, and it filters nothing.
MARKERS = {"advanced"}


def sources():
    for top in ("src", "web"):
        for d, dirs, names in os.walk(os.path.join(ROOT, top)):
            dirs[:] = [x for x in dirs if x not in ("editors", "ckeditor")]
            for n in names:
                if n.endswith((".jsp", ".jspf", ".java", ".js")) and ".min." not in n:
                    path = os.path.join(d, n)
                    with open(path, encoding="utf-8", errors="replace") as f:
                        yield os.path.relpath(path, ROOT).replace(os.sep, "/"), f.read()


def known(files):
    names = set(MARKERS)
    for rel, text in files:
        if rel in FORMS:
            names |= {m[3].lower() + m[4:] for m in re.findall(r"\bvoid (set[A-Z]\w*)\s*\(", text)}
        if rel.startswith((SEARCH, "web/search/")):   # "images" is a setting of the place lists, not of the search
            names |= set(re.findall(r'getParam(?:eter|eterValues|Value)\(\s*"(\w+)"', text))
    return names


def settings(text):
    """The settings of each link to advancedSearch.do or filters.do written in this text, comments left out."""
    text = re.sub(r"(?s)/\*.*?\*/|<%--.*?--%>", "", text)
    text = re.sub(r"(?m)^\s*//.*$", "", text)
    for m in re.finditer(r"(?:advancedSearch|filters)\.do\?", text):
        rest = text[m.start():m.start() + 2500]
        ends = [i for i in (rest.find(";\n"), rest.find(";\r"), rest.find(">\n"), rest.find("</a>")) if i > 0]
        yield re.findall(r'(?:[?&]|&amp;|\W")(\w+)=(?!=)', rest[:min(ends)] if ends else rest)


def unknown(files, names):
    return sorted({(rel, n) for rel, text in files for link in settings(text) for n in link if n not in names})


def test_every_setting_is_known():
    files = list(sources())
    names = known(files)
    assert {"imagesOnly", "genus", "genusSearchType", "resultRank", "output"} <= names, "the settings are not read"
    assert sum(1 for _, t in files for _ in settings(t)) >= 15, "the links are not read"
    bad = unknown(files, names)
    assert not bad, "links to the search with a setting that it does not know (it ignores it without a word): %s" % bad


def test_the_fault_of_image_search_is_found():
    link = 'String u = "/advancedSearch.do?searchMethod=advancedSearch"\n + "&genus=" + g + "&images=on&resultRank=specimen";\n'
    assert unknown([("x.jsp", link)], known(list(sources()))) == [("x.jsp", "images")], "images=on is not noticed"


if __name__ == "__main__":
    try:
        test_every_setting_is_known()
        test_the_fault_of_image_search_is_found()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
    print("Every link to the search uses settings the search knows.")
