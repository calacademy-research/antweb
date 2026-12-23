"""Wording and links that Brian Fisher settled (audit of 2026-12-23, rows 9, 10, 11, 18, 19), from the sources.

- "Advanced search" outside the search pages opens the new search page (filters.do), as the header does; the classic
  form (advSearch.do) is reached through "Use the classic form" on the new page (19 Dec).
- The tool is named "Compare images" on every page, never "Compare species" (21 and 22 Dec).
- The run at 05:00 is the "daily update", never "nightly", in every word a person reads (7 Nov; docs/definitions.md
  D-OTH-3). Names of code, settings, log files and addresses keep the word.
- The first result view is "Specimens" on the search page too, as in the tool bar (19 Dec: one name for each tool).
- favs.do is "Favorite images" (8 Dec), in its title and heading as in the footer.

Browser checks: tests/e2e/test_browser.py (test_advanced_search_links_*, test_place_page_names_the_tool_compare_images).
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

# names of code, settings, log files, page anchors and docs: not words of a sentence
NIGHTLY_NAMES = ("nightlyRestart", "taxonworksNightly", "taxonWorksNightly", "technical-nightly", "nightly.md",
                 "data-nightly", "action = 'nightly'")

# Java whose strings are sentences of a page (help texts, reasons, descriptions of the curators' reports)
PAGE_TEXT_JAVA = [
    "util/Queries.java", "util/CountCheckAction.java", "util/CountCheck.java", "util/CountInvariants.java",
    "util/NumberChecks.java", "util/ChangedPlaces.java", "util/ReportHelp.java", "util/LogMgrAction.java",
    "curate/GenusConceptRulesAction.java", "curate/NameUpdatesAction.java",
]


def read(rel):
    return open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace").read()


def jsps():
    for path in sorted(glob.glob(os.path.join(ROOT, "web", "**", "*.jsp"), recursive=True)):
        rel = os.path.relpath(path, ROOT).replace(os.sep, "/")
        if "/ckeditor/" not in rel:
            yield rel, read(rel)


def shown(text):
    """A JSP without its comments (JSP, HTML, Java) and without the names that may keep the word."""
    text = re.sub(r"<%--.*?--%>", "", text, flags=re.S)
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"(?<![:\"'])//[^\n]*", "", text)
    for name in NIGHTLY_NAMES:
        text = text.replace(name, "")
    return text


def test_advanced_search_links_open_the_new_search_page():
    assert '/filters.do">Advanced search</a>' in read("web/common/academyHeader.jsp"), "the header's link moved"
    assert '/filters.do">Advanced search</a>' in read("web/layouts/layout.jsp"), "the footer opens another page"
    struts = read("WEB-INF/struts-config.xml")
    m = re.search(r'<action path="/search"\s+type="org\.calacademy\.antweb\.util\.RedirectAction"\s+parameter="([^"]+)"', struts)
    assert m and m.group(1) == "/filters.do", "/search.do goes to " + (m.group(1) if m else "?")
    allowed = ("web/search/filters-body.jsp",                      # "Use the classic form"
               "web/advanced_search.jsp")                           # unused old address of the classic form
    bad = [rel for rel, text in jsps()
           if rel not in allowed and re.search(r"""href=["'][^"']*advSearch\.do""", shown(text))]
    assert not bad, "a link to the classic form outside the new search page: " + ", ".join(bad)
    filters = read("web/search/filters-body.jsp")
    assert '/advSearch.do" id="af_classic">Use the classic form</a>' in filters, "the classic form is not reachable"
    assert '<action path="/advSearch"' in struts, "the classic form is gone"


def test_no_page_names_the_tool_compare_species():
    bad = [rel for rel, text in jsps() if re.search(r"compare species", shown(text), flags=re.I)]
    assert not bad, '"Compare species" on: ' + ", ".join(bad)
    assert re.search(r'<a id="place_compare_species".*">Compare images</a>', read("web/common/overviewHeading.jsp"))


def test_no_jsp_says_nightly():
    bad = []
    for rel, text in jsps():
        for line in shown(text).split("\n"):
            if "nightly" in line.lower():
                bad.append(rel + ": " + line.strip()[:120])
    assert not bad, "pages say nightly:\n" + "\n".join(bad)
    technical = read("web/curate/technical-body.jsp")
    assert "<h2>Run the daily update now</h2>" in technical, "the technical page's section has no name"
    assert 'id="technical-nightly"' in technical, "the section's anchor changed (links point to it)"


def test_no_page_sentence_written_in_java_says_nightly():
    bad = []
    # util/UtilDataAction.java and util/Scheduler.java are daily-update code (tools/release/gate.py, NIGHTLY_PATHS): their
    # three sentences change in a pull request of their own, which waits one staging daily update.
    for rel in PAGE_TEXT_JAVA:
        src = read("src/org/calacademy/antweb/" + rel)
        for n, line in enumerate(src.split("\n"), 1):
            code = line.split("//")[0] if line.lstrip().startswith(("//", "*", "/*")) else line
            for literal in re.findall(r'"((?:[^"\\]|\\.)*)"', code):
                for name in NIGHTLY_NAMES:
                    literal = literal.replace(name, "")
                if "nightly" not in literal.lower():
                    continue
                if rel in ("util/UtilDataAction.java", "util/Scheduler.java") and not re.search(
                        r"The nightly run is working|Waiting for the nightly|scheduled \(nightly\)", literal):
                    continue   # log lines, job names and settings there keep the word (read by programs)
                bad.append("%s:%d %s" % (rel, n, literal[:100]))
    assert not bad, "sentences of a page say nightly:\n" + "\n".join(bad)


def test_search_page_names_the_first_view_specimens():
    filters = read("web/search/filters-body.jsp")
    assert '<label><input type="radio" name="output" value="list" checked> Specimens</label>' in filters
    assert "> List of specimens<" not in filters


def test_favorite_images_page_is_named_as_in_the_footer():
    assert 'String titleString =  "Favorite images - AntWeb";' in read("web/imageLikes.jsp")
    body = shown(read("web/imageLikes-body.jsp"))
    assert "<h1>Favorite images</h1>" in body
    assert "Curator's Favorite" not in read("web/imageLikes.jsp") + body


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok   " + name)
            except AssertionError as e:
                failed += 1
                print("FAIL " + name + ": " + str(e)[:1500])
    sys.exit(1 if failed else 0)
