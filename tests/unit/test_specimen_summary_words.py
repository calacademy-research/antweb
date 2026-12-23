"""The words of a species' specimen data summary (visitor reviews, 22 Dec 2026): "found once in ...", no empty
"Type specimens:" line. They are written by Taxon.getSpecimenDataSummary (the species page, taxonPage-body.jsp, and
each entry of a field guide, search/fieldGuide-body.jsp, which only prints it). The Java rules are in
SpecimenSummaryWordsTest; this checks that the end-to-end reader of the summaries (tests/e2e/test_numbers_species.py,
docs/numbers.md rows 50 to 52) reads the new words and the old.

Run: python3 tests/unit/test_specimen_summary_words.py
"""
import os
import re
import types

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace") as f:
        return f.read()


def _reader():
    src = read("tests", "e2e", "test_numbers_species.py")
    start, end = src.index("KINDS = ("), src.index("def recount(")
    ns = types.SimpleNamespace(n=lambda s: int(str(s).replace(",", "")),
                               text_of=lambda h: re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", h)))
    scope = {"re": re, "ns": ns, "unescape": __import__("html").unescape, "unicodedata": __import__("unicodedata")}
    exec(compile(src[start:end], "test_numbers_species.py", "exec"), scope)
    return scope["summaries"]


def test_the_reader_reads_the_new_words():
    html = ("<p><b>Found most commonly in these habitats: </b>found 1,012 times in rainforest, found 3 times in Forest, primary, "
            "found once in littoral forest, ..."
            "<p><b>Found most commonly in these microhabitats: </b>14 times ex rotten log, 1 time sifted litter."
            "<p><b>Collected most commonly using these methods: </b>3 times MW 25 sample transect, 1 time hand collecting. "
            "<p><b>Elevations: </b>10 - 800 meters</div>")
    got = _reader()(html)
    assert got["habitat"] == ([1012, 3, 1], ["rainforest", "Forest, primary", "littoral forest"], True), got["habitat"]
    assert got["microhabitat"] == ([14, 1], ["ex rotten log", "sifted litter"], False), got["microhabitat"]
    assert got["method"] == ([3, 1], ["MW 25 sample transect", "hand collecting"], False), got["method"]


def test_the_reader_still_reads_the_old_words():
    # production keeps the old words until the change is live there
    html = ("<p><b>Found most commonly in these habitats: </b>12 times found in rainforest, 1 times found in littoral forest."
            "<p><b>Collected most commonly using these methods: </b>3 times MW, 1 times hand. </div>")
    got = _reader()(html)
    assert got["habitat"] == ([12, 1], ["rainforest", "littoral forest"], False), got["habitat"]
    assert got["method"] == ([3, 1], ["MW", "hand"], False), got["method"]


def test_the_words_are_written_in_one_place():
    java = read("src", "org", "calacademy", "antweb", "Taxon.java")
    assert '" times found in "' not in java and "foundTimes(count)" in java
    for page in ("web/search/fieldGuide-body.jsp", "web/taxonPage-body.jsp"):
        assert "getSpecimenDataSummary(10)" in read(*page.split("/")), page
        assert "times found" not in read(*page.split("/")), page


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
