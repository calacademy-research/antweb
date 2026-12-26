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


NAMES = ("name_on_antweb\toriginal_antcat_id\tdestination_antcat_id\tdestination_name_today\tcategory\tstatus\tscope\treason_and_evidence\tspecimens\n"
         "Parasyscia nitidulus\t507505\t507505\tParasyscia nitidula, valid\tspelling\tapproved\tMay be reused for future uploads: follow the AntCat ID\tgender\t77\n"
         "Lepisiota laevis\t512810\t439000\tLepisiota capensis laevis, valid subspecies (deleted ID > continuing ID)\tdeleted AntCat record\tapproved\tPermanent ID mapping: 512810 > 439000\tdeleted\t12\n"
         "Manica mutica\t439768\t439765\tManica invidia, valid\thomonym, replacement name\tapproved\tExisting specimens only (codes in the specimen file); not a rule for future uploads\treplaced\t2\n"
         "Camponotus abdominalis\t431893\t432628\tCamponotus floridanus, valid\thistorical concept, later divided\tHOLD: Brian decides\tExisting specimens only\t-\t1\n")
CODES = ("specimen_code\tname_on_antweb\tdestination_antcat_id\tdestination_name_today\tstatus\n"
         "FMNH1\tManica mutica\t439765\tManica invidia, valid\tapproved\nFMNH2\tManica mutica\t439765\tManica invidia, valid\tapproved\n"
         "FMNH3\tCamponotus abdominalis\t432628\tCamponotus floridanus, valid\tHOLD\n")


def _approved(tmp_path, names, codes):
    (tmp_path / "n.tsv").write_text(names, encoding="utf-8")
    (tmp_path / "c.tsv").write_text(codes, encoding="utf-8")
    return subprocess.run([sys.executable, TOOL, "--approved", str(tmp_path / "n.tsv"), str(tmp_path / "c.tsv")], capture_output=True, text=True)


def test_an_approved_list_gives_rules_for_spellings_and_decisions_for_specimens(tmp_path):
    out = _approved(tmp_path, NAMES, CODES)
    assert out.returncode == 0, out.stderr
    rules, decisions = out.stdout.split("insert ignore into specimen_name_decision")
    assert "(507505, 'parasyscia nitidulus', 'parasyscia nitidula', 'other', NULL, 'valid', '2026-12-24', now(), 'yes'" in rules
    assert "(439000, 'lepisiota laevis', 'lepisiota capensis laevis'" in rules
    assert "manica" not in rules and "('fmnh1', 'manica mutica', 439765," in decisions and "'fmnh2'" in decisions
    assert "abdominalis" not in out.stdout and "fmnh3" not in out.stdout      # on hold


def test_a_historical_concept_keeps_its_evidence_and_is_never_a_rule(tmp_path):
    names = NAMES.replace("historical concept, later divided\tHOLD: Brian decides", "historical taxonomic concept\tapproved")
    head, rows = CODES.split("\n", 1)
    codes = (head + "\toriginal_determination\toriginal_determiner\tbasis\tevidence_strength\tspecimen_reexamined\n"
             + "".join(r + "\t" * 5 + "\n" for r in rows.splitlines()[:2])
             + "FMNH3\tCamponotus abdominalis\t432628\tCamponotus floridanus, valid\tapproved\tCamponotus abdominalis\tnone recorded\tConcept and distribution\tmoderate\tNo\n")
    out = _approved(tmp_path, names, codes)
    assert out.returncode == 0, out.stderr
    rules, decisions = out.stdout.split("insert ignore into specimen_name_decision")
    assert "abdominalis" not in rules
    assert ("'historical taxonomic concept; original determination Camponotus abdominalis (determiner: none recorded); Concept and distribution;"
            " evidence moderate; specimen reexamined: no'") in decisions
    out = _approved(tmp_path, names.replace("Existing specimens only\t-", "May be reused for future uploads\t-"), codes)
    assert out.returncode != 0 and out.stdout == ""


@pytest.mark.parametrize("names, codes", [
    (NAMES.replace("Existing specimens only (codes in the specimen file); not a rule for future uploads", "May be reused for future uploads"), CODES),
    (NAMES.replace("\tapproved\tMay", "\topen\tMay"), CODES),
    (NAMES, CODES.replace("FMNH2\tManica mutica\t439765\tManica invidia, valid\tapproved\n", "")),
])
def test_an_approved_list_that_does_not_fit_prints_no_sql(tmp_path, names, codes):
    out = _approved(tmp_path, names, codes)
    assert out.returncode != 0 and out.stdout == ""
