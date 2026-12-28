#!/usr/bin/env python3
"""The taxon policy (Brian Fisher, 28 Dec 2026, D-732): "taxa" is the word for species, subspecies and morphospecies counted
one by one; the words are in one class (TaxonWords); the page "How AntWeb counts" says what each inventory includes and
what is left out, has a version and a date, and keeps its first address. Text checks; the numbers: TaxonWordsTest, ResultCountsTest,
IndetCountsTest, PlaceNameGroupsTest, StatusChoiceTest, PlaceChartsTest and the e2e tests.

Run: python3 tests/unit/test_taxon_words.py
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(path):
    return open(os.path.join(ROOT, path), encoding="utf-8").read()


def page():
    text = re.sub(r"<%--.*?--%>", "", read("web/documentation/howAntWebCounts-body.jsp"), flags=re.S)
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", text))


def test_the_page_says_what_he_asked_for():
    text = page()
    for needed in ("a taxonomic unit, whether named or not", "Each is counted once and the three are given separately",
                   "The number of subspecies is not the size of this overlap", "some species are represented only by their subspecies",
                   "provisional taxonomic hypothesis", "different morphospecies may prove to be the same species", "one morphospecies may contain several species",
                   "His figures are not an error rate for AntWeb", "it can underestimate the diversity of poorly studied faunas",
                   "report how you treated morphospecies", "Synonyms.", "Fossils", "Red-flagged specimens", "known there only from the literature",
                   "Specimens not identified to species.", "Genera of a place.", "Those a curator has added to a list", "Image coverage, worldwide:",
                   "Image coverage, specimens from a place or a collection:"):
        assert needed in text, needed


def test_the_example_adds_up():
    text = page()
    m = re.search(r"had ([\d,]+) taxa: ([\d,]+) species, (\d+) subspecies and ([\d,]+) morphospecies\. Of the (\d+) subspecies, (\d+) had their species"
                  r" in the list too\. The other (\d+) belong to (\d+) species .*? held ([\d,]+) described species, not ([\d,]+) and not ([\d,]+)", text)
    assert m, "the worked example is gone"
    taxa, sp, ssp, morpho, ssp2, nested, other, parents, described, a, b = (int(x.replace(",", "")) for x in m.groups())
    assert taxa == sp + ssp + morpho and ssp == ssp2 == nested + other and described == sp + parents and a == sp and b == sp + ssp


def test_no_error_rate_and_no_rule_for_cf_and_nr():
    text = page()
    assert "22%" not in text, "Krell's median must not read as AntWeb's error"
    assert "_cf (close to the named species or the same) and _nr (close to the named species but not the same)" in text and "under discussion" in text


def test_version_date_and_both_addresses():
    body = read("web/documentation/howAntWebCounts-body.jsp")
    assert "TaxonWords.METHOD_VERSION" in body and "TaxonWords.METHOD_DATE" in body
    config = read("WEB-INF/struts-config.xml")
    for path in ("howAntWebCounts", "mapCounts"):
        assert '<action path="/%s" forward="/documentation/howAntWebCounts.jsp"/>' % path in config, path
    for anchor in ("map", "localities", "collections", "taxa", "morphospecies", "inventories", "left-out", "richness", "images", "cite"):
        assert 'id="%s"' % anchor in body, anchor


def test_the_old_sentence_is_gone():
    assert "Counts represent names recorded in AntWeb" not in read("web/overview-body.jsp")


def test_the_citation_names_the_inventory_and_the_antcat_day():
    cite = read("web/common/citeInclude.jsp")
    assert "CitationView.inventory(request)" in cite and "CitationView.antcatDay(application)" in cite
    assert "Html.esc(ctView)" in cite and "Html.esc(ctAntcat)" in cite and "getAntwebVersion()" in cite and 'class="today"' in cite


if __name__ == "__main__":
    for name, test in sorted(globals().items()):
        if name.startswith("test_"):
            test()
            print("ok", name)
