"""Small faults of the production review of 26 Dec 2026 (project note, "Releases and their review result").

Run: python3 tests/unit/test_review_faults_2026_12_27.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(*rel):
    with open(os.path.join(ROOT, *rel), encoding="utf-8") as f:
        return f.read()


def test_an_empty_view_images_ends_after_its_count_line():
    """"No specimens match this search." was followed by the headings Head, Profile, Dorsal, Label | Map and a grey bar
    "No specimen found.": the gallery of a view with nothing to show is hidden, whatever the reason."""
    page = read("web", "search", "compareImages-body.jsp")
    gallery = page.index('<div id="compare_images"')
    hidden = "<% if (ciEmpty) { %><style>#compare_images { display:none; }</style><% } %>"
    assert page[:gallery].rstrip().endswith(hidden), page[gallery - 200:gallery]


def test_the_specimen_list_has_a_key_for_its_icons():
    """The red round icon of a specimen identified only to genus or higher read as a red flag: the icons of the rows
    shown are named in one line under the count line, only those that are on the page."""
    page = read("web", "search", "advancedSearchResults-body.jsp")
    assert 'id="specimen_icon_key"' in page
    assert re.search(r"#specimen_icon_key \{ position:relative; z-index:1; float:left;", page), "the key takes a line of its own and pushes the list down"
    key = page[page.index('id="specimen_icon_key"'):]
    assert page.index('id="search_count_row" class="result_count_row"') < page.index('id="specimen_icon_key"') < page.index("/specimenReport.jsp"), "the key is not between the count line and the list"
    key = key[:key.index("</p>")]
    for status, icon, words in (("VALID", "valid_name.png", "valid name"), ("MORPHOTAXON", "morphoTaxon.gif", "morphospecies"),
                                ("INDETERMINED", "indetermined.png", "not identified to species"),
                                ("UNIDENTIFIABLE", "unidentifiable.jpg", "unidentifiable name"),
                                ("UNRECOGNIZED", "unrecognized.png", "name AntCat does not have")):
        assert "Status." + status in key and icon in key and words in key, (status, key)
        assert icon in read("web", "common", "statusDisplayCore.jsp"), "the key shows an icon that no row has: " + icon


def test_the_fourth_image_switch_stands_in_one_row_on_a_phone():
    """View images on a phone: Label, Map of specimen and Map of species stood one under the other in a column of 85 px.
    The switch takes the first row of the headings, at the right of "Specimen"."""
    page = read("web", "search", "compareImages-body.jsp")
    rules = [m for m in re.findall(r"@media \(max-width: 700px\) \{[^\n]*", page) if ".ci_shead" in m]
    assert rules, "no rule for the headings on a phone"
    assert ".ci_shead > div:first-child, #compare_images .ci_shead > div:last-child { grid-row:1; }" in rules[0], rules[0]
    last = re.search(r"\.ci_shead > div:last-child \{ (grid-column:1[^}]*)\}", rules[0])
    # beside the word "Specimen", never over it: on the narrowest phones the switch wraps
    assert last and "justify-self:end;" in last.group(1) and "max-width:calc(100% - 84px);" in last.group(1), rules[0]


if __name__ == "__main__":
    for name, test in sorted(globals().items()):
        if name.startswith("test_") and callable(test):
            test()
            print("ok  ", name)
