#!/usr/bin/env python3
"""Build the page inventory: every page address of the site, by family, with the shared tools it has.

    python3 tools/catalog/page_inventory.py            # rewrite docs/page-inventory.md
    python3 tools/catalog/page_inventory.py --check    # fail if an address has no family or the page is out of date

The family of an address is written by hand in docs/catalog/page-families.csv. The pages (JSPs) of an address come from
docs/catalog/actions.csv, which build_catalog.py --check keeps complete. The tools are read from the code: a page has a
tool when it, or a page it includes, includes the tool's file. Cite this page, the Feedback button of the page controls
and the line "See something amiss" follow the lists of PageTools.java and web/common/siteNav.jsp. A static reading: it says that the code of a page holds the tool, not that every visitor sees
it on every example (a tool can depend on the rank, the login or the number of rows).

Python 3.9+, standard library only. Test: tests/unit/test_page_inventory.py.
"""
import csv
import posixpath
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_catalog as bc  # noqa: E402

REPO = bc.REPO
WEB = bc.WEB
FAMILIES_CSV = bc.OUT / "page-families.csv"
PAGE = REPO / "docs" / "page-inventory.md"

FAMILIES = [
    ("taxon", "Taxon pages", "Overview, list, Images and Map of a subfamily, genus or species"),
    ("old taxon tool", "Old taxon tools", "older views of the images and maps of a taxon"),
    ("place", "Places, museums and projects", "overview, lists and images of a place, museum, project or bioregion, and the lists of them"),
    ("specimen", "Specimen pages", "one specimen, its images, one image"),
    ("record", "Localities and collections", "one locality or one collection"),
    ("search", "Search", "the search forms and every view of the results"),
    ("people", "People and groups", "artists, curators, upload groups"),
    ("text", "Text and numbers", "home, About, Statistics, documentation"),
    ("account", "Account", "login, password, API key"),
    ("curator", "Curator tools", "pages for curators"),
    ("admin", "Administrator tools", "pages for administrators"),
    ("no page", "No page of its own", "downloads, saves and answers for programs"),
]

# families without the columns of the shared tools
PLAIN = {"account", "curator", "admin", "no page"}

# tool -> (heading, the shared files that carry it)
TOOLS = {
    "tool buttons": ("Tool buttons", {"/common/pageToolLinks.jsp"}),
    "names": ("Names", {"/common/statusesDisplay.jsp", "/search/namesSwitch.jsp"}),
    "fourth image": ("Fourth image", {"/common/fourthImageSwitch.jsp"}),
    "shot and caste": ("Shot, Caste", {"/common/imageViewsDisplay.jsp"}),
    "edit page": ("Edit page", {"/common/editToggle.jsp"}),
    "cite": ("Cite this page", set()),
    "feedback": ("Feedback", {"/common/feedbackButton.jsp"}),
    "amiss": ("See something amiss", set()),
    "curator parts": ("Parts for curators", set()),
}

INCLUDE = re.compile(r'<%@\s*include\s+file="([^"]+)"|<jsp:include\s+page="([^"?]+)[^"]*"'
                     r'|<tiles:put\s+name="body-content"\s+value="([^"]+\.jsp)"')
AMISS = re.compile(r">\s*See something amiss")
CURATOR = re.compile(r"\bLoginMgr\.is(?:Admin|Curator)\(|\baccessLogin\.is(?:Admin|Curator)\(")


def strip_comments(text):
    return re.sub(r"<%--.*?--%>|<!--.*?-->", "", text, flags=re.S)


def included(text, page):
    """The pages that the text of a page includes, comments left out; relative names from the page's folder."""
    out = []
    for m in INCLUDE.finditer(strip_comments(text)):
        name = next(g for g in m.groups() if g)
        out.append(posixpath.normpath(posixpath.join(posixpath.dirname(page), name)))
    return out


def closure(page):
    """{page: its text without comments} for a page and every page it includes."""
    seen, todo = {}, [page]
    while todo:
        p = todo.pop()
        f = WEB / p.lstrip("/")
        if p in seen or not p.endswith(".jsp") or not f.exists():
            continue
        text = f.read_text(encoding="utf-8", errors="replace")
        seen[p] = strip_comments(text)
        todo += included(text, p)
    return seen


def java_set(name):
    """The pages of one of the lists of PageTools.java."""
    java = (REPO / "src/org/calacademy/antweb/util/PageTools.java").read_text(encoding="utf-8")
    start = java.index(f"Set<String> {name} = ")
    return set(re.findall(r'"(/[^"]+\.jsp)"', java[start:java.index(";", start)]))


def cite_rules():
    """(pages without the place menu in siteNav.jsp, those among them that have Cite this page: PageTools)."""
    text = strip_comments((WEB / "common" / "siteNav.jsp").read_text(encoding="utf-8"))
    start = text.index("// in page list")
    without = re.findall(r'^\s*(?:\|\|)?\s*\(uri\.contains\("([^"]+)"\)\)', text[start:text.index("not in page list")], flags=re.M)
    only = java_set("CITE") | java_set("SEARCH_VIEWS")
    assert len(without) > 20 and only, "siteNav.jsp changed: read its list of pages without the place menu again"
    return without, only


def tools_of_page(page, rules):
    """The tools of one page."""
    files = closure(page)
    tools = {t for t, (_, shared) in TOOLS.items() if shared & set(files)}
    if any(AMISS.search(t) for t in files.values()):
        tools.add("amiss")
    if any("fb_no_pill" in t for p, t in files.items() if p != "/common/feedbackButton.jsp"):
        tools.discard("feedback")   # the form is there for the link "See something amiss", its button is hidden
    if page in java_set("FORM_BELOW") | java_set("BUTTON_ONLY"):
        tools.add("feedback")       # in the page controls (common/feedbackTool.jsp)
    mixed = java_set("SEARCH_VIEWS") | {"/dynamicMap.jsp", "/bigPicture.jsp"}   # PageTools.mixed: shown when the page drew no form
    if page in mixed:
        tools.add("feedback")
    if page in java_set("FORM_BELOW") | mixed:
        tools.add("amiss")          # under the body (common/pageAmiss.jsp)
    if any(CURATOR.search(t) for p, t in files.items() if not p.startswith("/common/") or p in ("/common/overviewHeading.jsp", "/common/taxonSetHeaderNotes.jsp")):
        tools.add("curator parts")
    without, only = rules
    # drawn by the public layout: a page can name the layout's definitions and not use them (util/list.jsp)
    public = ("/common/antweb-defs.jsp" in files or "/common/antwebSecure-defs.jsp" in files) and "<tiles:insert" in files.get(page, "")
    if public and (not any(w in page for w in without) or page in only):
        tools.add("cite")
    if "/common/citeInclude.jsp" in files:
        tools.add("cite")
    return tools


def catalog():
    return [r for r in bc.read_existing(bc.OUT / "actions.csv").values() if r["kind"] == "action" and r["status"] != "removed"]


def family_rows():
    with open(FAMILIES_CSV, encoding="utf-8", newline="") as f:
        return [(r["address"], r["family"]) for r in csv.DictReader(f)]


def family_problems(addresses=None, rows=None):
    addresses = [a["path"] for a in bc.struts_actions()] if addresses is None else addresses
    rows = family_rows() if rows is None else rows
    known = {f[0] for f in FAMILIES}
    out, seen = [], set()
    for a, family in rows:
        if a in seen:
            out.append(f"{a} is listed twice in page-families.csv")
        seen.add(a)
        if a not in addresses:
            out.append(f"{a} is not an address of the site any more: take it out of page-families.csv")
        if family not in known:
            out.append(f"{a}: unknown family {family!r}")
    out += [f"{a} has no family: add it to docs/catalog/page-families.csv" for a in addresses if a not in seen]
    return out


def build():
    rules, rows = cite_rules(), catalog()
    pages = {r["key"]: r["jsps"].split() for r in rows}
    family = dict(family_rows())

    def by_page(key, depth=0):
        out = {}
        for p in pages.get(key, []):
            p = p.split("?")[0]
            if p.endswith(".do") and depth < 3 and len(pages[key]) == 1:
                out.update(by_page(p[:-3], depth + 1))   # another name for that address
            elif p.endswith(".jsp"):
                out[p] = tools_of_page(p, rules)
        return out

    out = []
    for r in rows:
        each = by_page(r["key"])
        out.append({"key": r["key"], "family": family.get(r["key"], ""), "access": r["access"], "by_page": each,
                    "tools": set().union(*each.values())})
    return out


def mark(tools, tool):
    if tool not in tools:
        return ""
    if tool == "curator parts":
        return "page has the switch" if "edit page" in tools else "no switch"
    return "yes"


def lines(row, shown):
    """The table lines of an address: one, or one for each group of its pages that have the same tools."""
    groups = {}
    for page, tools in row["by_page"].items():
        groups.setdefault(tuple(mark(tools, t) for t in shown), []).append(page.lstrip("/"))
    groups = groups or {tuple("" for _ in shown): []}
    for marks, names in groups.items():
        page = ", ".join(f"`{n}`" for n in names) if len(groups) > 1 else ""
        yield "| " + " | ".join([f"`{bc.action_url(row['key'])}`", page, row["access"], *marks]) + " |"


def markdown(rows):
    out = ["# Page inventory", "",
           "Every page address of AntWeb, by family, with the shared tools it has. Asked for by Brian Fisher on 29 December 2026, so that a",
           "change to a shared tool reaches every family and no family is found later by chance.", "",
           "**The rule.** A pull request that changes a shared tool, the Edit page switch or a count line names every family below that shows it.", "",
           "**This page is generated**: `python3 tools/catalog/page_inventory.py`. The families are written by hand in",
           "[catalog/page-families.csv](catalog/page-families.csv); the tools are read from the code. \"yes\" means that the page holds the tool, not",
           "that every visitor sees it on every example: a tool can depend on the rank, the login or the number of rows. An address whose pages",
           "differ (a place and the list of places, a search and its views) has a line for each. \"Parts for curators\": the page holds parts, or",
           "sentences, for curators or administrators only; \"no switch\" means that it has no Edit page button, \"page has the switch\" does not say",
           "that each of those parts obeys it. What each address does and who may use it: [catalog/actions.md](catalog/actions.md).", ""]
    for name, title, what in FAMILIES:
        mine = sorted((r for r in rows if r["family"] == name), key=lambda r: r["key"].lower())
        shown = [t for t in TOOLS if any(t in r["tools"] for r in mine)] if name not in PLAIN else []
        head = ["Address", "Page", "Access"] + [TOOLS[t][0] for t in shown]
        out += [f"## {title}", "", what[0].upper() + what[1:] + ".", "", "| " + " | ".join(head) + " |", "|" + "---|" * len(head)]
        for r in mine:
            out += lines(r, shown)
        out.append("")
        absent = [TOOLS[t][0] for t in TOOLS if t not in shown and t != "curator parts"]
        if absent and name not in PLAIN:
            out += ["No page of this family has: " + "; ".join(absent) + ".", ""]
    return "\n".join(out).rstrip() + "\n"


def main():
    problems = family_problems()
    text = markdown(build())
    if "--check" in sys.argv:
        if not PAGE.exists() or PAGE.read_text(encoding="utf-8") != text:
            problems.append("docs/page-inventory.md is out of date: run python3 tools/catalog/page_inventory.py and commit it")
    elif not problems:
        PAGE.write_text(text, encoding="utf-8")
    for p in problems:
        print("::error::" + p)
    print(f"page inventory: {len(family_rows())} addresses, {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
