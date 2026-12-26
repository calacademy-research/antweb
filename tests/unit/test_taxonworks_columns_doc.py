"""docs/taxonworks-columns.md names every column of the TaxonWorks export once, in the part (read, not read) in which
upload/TaxonWorksColumns.java has it (docs/decisions.md D-684)."""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DOC = open(os.path.join(ROOT, "docs", "taxonworks-columns.md"), encoding="utf-8").read()
JAVA = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "upload", "TaxonWorksColumns.java"), encoding="utf-8").read()
FIXTURE = os.path.join(ROOT, "test", "org", "calacademy", "antweb", "upload", "fixtures", "taxonworks-export-2026-12.tsv")
PREFIX = {"CO": "TW:DataAttribute:CollectionObject:", "CE": "TW:DataAttribute:CollectingEvent:", "IN": "TW:Internal:"}


def doc_columns(heading):
    part = DOC.split("\n## " + heading, 1)[1].split("\n## ", 1)[0]
    return re.findall(r"^\| `([^`]+)`", part, re.M)


def java_columns(start, end):
    part = JAVA.split(start, 1)[1].split(end, 1)[0]
    part = part.replace("TaxonWorksTransformer.PREVIOUS_IDENTIFICATIONS_IN", '"previousIdentifications"')
    part = part.replace("TaxonWorksTransformer.NAME_AUTHORSHIP_IN", '"scientificNameAuthorship"')
    return set((PREFIX.get(p, "") + name) for p, name in re.findall(r'(?:\b(CO|CE|IN) \+ )?"([A-Za-z0-9_]+)"', part))


def test_the_document_has_the_columns_that_are_read():
    read = java_columns("List<String> READ = ", ";") | java_columns("List<String> READ_OPTIONAL = ", ";")
    doc = doc_columns("Columns that are read")
    assert len(doc) == len(set(doc)) == 51
    assert set(doc) == read


def test_the_document_has_every_column_of_the_export_once():
    with open(FIXTURE, encoding="utf-8") as f:
        export = f.readline().rstrip("\n").split("\t")
    doc = doc_columns("Columns that are read") + doc_columns("Columns that are not read")
    assert sorted(doc) == sorted(export)


def test_no_line_of_the_document_is_left_empty():
    rows = [l for l in DOC.splitlines() if l.startswith("| `")]
    assert len(rows) == 93
    for row in rows:
        assert all(cell.strip() for cell in row.strip("|").split("|")), row
