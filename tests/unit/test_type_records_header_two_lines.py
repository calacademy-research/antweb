"""The header "Type specimen records" of a search's species list stands on two lines, so the column is no wider than
its numbers need (Brian Fisher, 1 Jan 2027: "we need to shorten the column width: maybe two rows of texts for the
header"). The words stay as they are (D-TYP-3, 24 Dec 2026: "type specimen records" where a number could be read as
individuals)."""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def test_the_header_keeps_its_words_and_may_wrap():
    with open(os.path.join(ROOT, "web", "search", "advancedSearchResultsByTaxon-body.jsp"), encoding="utf-8") as f:
        page = f.read()
    head = re.search(r'<th class="([^"]*)"[^>]*>Type specimen records</th>', page)
    assert head, "the header lost its words"
    assert "tt_two" in head.group(1).split()
    rule = re.search(r"table\.tt th\.tt_two \{([^}]*)\}", page)
    assert rule and "white-space: normal" in rule.group(1) and "width: 7.5em" in rule.group(1)
    # the other headers stay on one line
    assert re.search(r"table\.tt th \{[^}]*white-space: nowrap", page)


if __name__ == "__main__":
    test_the_header_keeps_its_words_and_may_wrap()
    print("type records header OK")
