"""The tables the import of AntCat's names fills are created when the site starts, not by the import (review of #567,
30 Dec 2026). The import runs in one open transaction (UtilDataAction, setAutoCommit(false)), and in MySQL a CREATE TABLE
commits whatever is open: created half way, a later failure could no longer undo the names loaded so far."""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SRC = ("src", "org", "calacademy", "antweb")

# class -> the column of AntCat's export it reads
TABLES = {"ReplacedHomonyms": "homonym replaced by", "StatusAct": "status act html"}


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_tables_are_created_at_start_up():
    code = read(*SRC, "util", "LoginMgr.java")
    start = code.index("void startPasswordConversion()")
    end = code.index("BackgroundJobDb.startup(conn)", start)
    for name in TABLES:
        assert "org.calacademy.antweb.upload." + name + ".ensureSchema(conn);" in code[start:end], name


def test_the_export_column_is_no_column_of_table_taxon():
    """getGoodHeader turns a header into a taxon column when that list has it (as written, without spaces, or with
    underscores); the import would then never see the cell among the descriptions."""
    code = read(*SRC, "upload", "AntwebUpload.java")
    block = re.sub(r"//[^\n]*", "", re.search(r"taxonHeaders = \{(.*?)\};", code, re.S).group(1))
    taxon_columns = re.findall(r'"([^"]+)"', block)
    assert "current_valid_name" in taxon_columns   # the list was read
    for name, column in TABLES.items():
        assert 'COLUMN = "' + column + '"' in read(*SRC, "upload", name + ".java"), name
        for form in (column, column.replace(" ", ""), column.replace(" ", "_")):
            assert form not in taxon_columns, form


if __name__ == "__main__":
    test_the_tables_are_created_at_start_up()
    test_the_export_column_is_no_column_of_table_taxon()
    print("import tables at start-up OK")
