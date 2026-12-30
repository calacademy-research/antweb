"""The page inventory (docs/page-inventory.md, tools/catalog/page_inventory.py): every page address of the site
belongs to one recognized family, and the page lists which shared tools each address has, read from the code. A new
page, or a page that gains or loses a shared tool, fails here until the inventory says so.

Fix: add the address to docs/catalog/page-families.csv, run python3 tools/catalog/page_inventory.py, commit both.
Run: python3 tests/unit/test_page_inventory.py   (also in .github/workflows/tests.yaml)
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "catalog"))
import page_inventory as pi  # noqa: E402


def tools_of(address, page=None):
    """The tools of an address, or of one of its pages."""
    row = next(r for r in pi.build() if r["key"] == address)
    return row["by_page"][page] if page else row["tools"]


def test_every_address_has_one_family():
    problems = pi.family_problems()
    assert not problems, "\n".join(problems)


def test_a_missing_an_unknown_and_a_double_address_are_named():
    rows = [("/a", "taxon"), ("/a", "taxon"), ("/gone", "taxon"), ("/b", "no such family")]
    text = "\n".join(pi.family_problems(addresses=["/a", "/b", "/c"], rows=rows))
    for words in ("/a is listed twice", "/gone is not an address", "/b: unknown family", "/c has no family"):
        assert words in text, (words, text)


def test_the_page_is_up_to_date():
    now = (ROOT / "docs" / "page-inventory.md").read_text(encoding="utf-8")
    assert now == pi.markdown(pi.build()), "docs/page-inventory.md is not what the code says: run tools/catalog/page_inventory.py"


def test_tools_seen_on_production_are_found_in_the_code():
    """From the look at 46 pages of 29 December 2026."""
    assert {"tool buttons", "edit page", "feedback", "amiss", "cite"} <= tools_of("/description")
    assert {"names", "fourth image", "shot and caste"} <= tools_of("/images")
    assert {"edit page", "cite"} <= tools_of("/specimen")
    assert "edit page" in tools_of("/country")
    assert {"cite", "amiss"} <= tools_of("/locality")


def test_pages_without_cite_this_page():
    for address in ("/tools", "/advSearch", "/filters", "/login", "/"):
        assert "cite" not in tools_of(address), address


def test_what_the_live_look_did_not_find_is_not_claimed():
    """The same look: a tool that is only named in a script, hidden, or on another page of the address is not a tool."""
    assert "amiss" not in tools_of("/advSearch") and "amiss" not in tools_of("/feedback")
    assert "edit page" not in tools_of("/browse", "/showBrowse.jsp") and "edit page" in tools_of("/browse", "/specimen.jsp")
    assert "cite" in tools_of("/country", "/country.jsp")


def test_every_data_page_has_feedback_amiss_and_cite():
    """Brian Fisher, 2026-12-29: on every public data page. Two results are not pages of data, or not yet drawn by the layout."""
    exempt = {"/search": "a redirect", "/advSearch": "a form", "/filters": "a form", "/notFound": "no result", "/geolocale": "a redirect",
              "/place": "a redirect", "/worldants": "text", "/basel": "text", "/berlin": "text", "/copenhagen": "text", "/geneva": "text",
              "/genoa": "text", "/oxford": "text"}
    missing = []
    for row in pi.build():
        if row["family"] in ("taxon", "place", "specimen", "record", "search") and row["key"] not in exempt:
            for page, tools in row["by_page"].items():
                if page not in ("/reports/countryAdm1Data.jsp",):   # the rows alone, without the page around them
                    missing += [f"{row['key']} {page}: {t}" for t in ("feedback", "amiss", "cite") if t not in tools]
    assert not missing, "\n".join(missing)


def test_a_comment_that_names_an_include_is_no_tool():
    text = '<%-- <%@ include file="/common/editToggle.jsp" %> --%><!-- <%@ include file="/common/pageToolLinks.jsp" %> -->'
    assert pi.included(text, "/x.jsp") == [], pi.included(text, "/x.jsp")
    assert pi.included('<jsp:include page="about_nav.jsp" />', "/team/x.jsp") == ["/team/about_nav.jsp"]


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:  # noqa: BLE001
                failed += 1
                print("FAIL", name, type(e).__name__, e)
    sys.exit(1 if failed else 0)
