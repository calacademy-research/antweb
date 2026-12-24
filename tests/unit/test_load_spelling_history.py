"""tools/names/load_spelling_history.py: the archived changes of name as SQL that only adds rows (D-613)."""
import importlib.util
import os
import subprocess
import sys

import pytest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TOOL = os.path.join(ROOT, "tools", "names", "load_spelling_history.py")
spec = importlib.util.spec_from_file_location("load_spelling_history", TOOL)
tool = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tool)

HISTORY = ("antcat_id\told_spelling\tnew_spelling\tfirst_seen\tkind\told_status\tnew_status\n"
           "440651\tmonomorium mictilis\tmonomorium mictile\t2026-11-23\trespelling\tvalid\tvalid\n"
           "449137\tstrumigenys traegaordhi\tstrumigenys tragaordhi\t2026-11-23\tother change (a different epithet under the same ID): held\tvalid\tvalid\n"
           "5\tformica o'neill\tformica oneill\t2025-01-02\trespelling with a status change (valid to synonym): held\tvalid\tsynonym\n")
DECISIONS = "antcat_id\told_spelling\tdecision\tdecided_by\tdecided_on\tnote\n449137\tstrumigenys traegaordhi\tyes\tBrian Fisher\t2026-12-24\t\n"


def _run(tmp_path, history, decisions=None):
    files = []
    for name, text in (("h.tsv", history), ("d.tsv", decisions)):
        if text is not None:
            (tmp_path / name).write_text(text, encoding="utf-8")
            files.append(str(tmp_path / name))
    return subprocess.run([sys.executable, TOOL, *files], capture_output=True, text=True)


def test_rows_kinds_decisions_and_quotes(tmp_path):
    out = _run(tmp_path, HISTORY, DECISIONS)
    assert out.returncode == 0, out.stderr
    assert "(440651, 'monomorium mictilis', 'monomorium mictile', 'respelling', 'valid', 'valid', '2026-11-23', now(), NULL, NULL, NULL, NULL)" in out.stdout
    assert "'other', 'valid', 'valid', '2026-11-23', now(), 'yes', 'Brian Fisher', '2026-12-24', NULL)" in out.stdout
    assert "'formica o''neill', 'formica oneill', 'respelling_status'" in out.stdout


def test_it_only_adds_rows(tmp_path):
    text = _run(tmp_path, HISTORY).stdout.lower()
    assert text.startswith("start transaction;") and text.rstrip().endswith("commit;")
    assert "insert ignore into antcat_spelling_history" in text
    for word in ("update ", "delete ", "drop ", "replace ", "specimen", "taxon"):
        assert word not in text, word


@pytest.mark.parametrize("history, decisions", [
    (HISTORY.replace("2026-11-23", "23 Nov"), None),
    (HISTORY.replace("\trespelling\t", "\tsomething else\t"), None),
    (HISTORY, DECISIONS.replace("449137", "1")),
    (HISTORY, DECISIONS.replace("\tyes\t", "\tmaybe\t")),
])
def test_anything_unexpected_prints_no_sql(tmp_path, history, decisions):
    out = _run(tmp_path, history, decisions)
    assert out.returncode != 0 and out.stdout == ""


def test_the_columns_are_those_of_the_table():
    ddl = open(os.path.join(ROOT, "db", "upgrade", "9.6.0", "2026-12-24-antcat-spelling-history.sql"), encoding="utf-8").read()
    java = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "upload", "SpellingHistoryDb.java"), encoding="utf-8").read()
    head = tool.sql(["()"]).split("(", 1)[1].split(")", 1)[0]
    for column in [c.strip() for c in head.split(",")]:
        assert f"  {column} " in ddl and f'" {column} ' in java, column
