"""A curator's entry on a place's list is kept beside a specimen (D-759), and a curator's entry for a province goes up
(D-758). The behaviour is tested on a database by UpwardListsDbTest; here: the table is created when the site starts
(a CREATE inside the daily update would commit its open transaction), and the places that replace a source keep it."""
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SRC = ("src", "org", "calacademy", "antweb")


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_table_is_created_at_start_up_and_nowhere_in_the_daily_update():
    code = read(*SRC, "util", "LoginMgr.java")
    start = code.index("void startPasswordConversion()")
    end = code.index("BackgroundJobDb.startup(conn)", start)
    assert "org.calacademy.antweb.home.CuratorEntryKept.ensureSchema(conn);" in code[start:end]
    assert "ensureSchema" not in read(*SRC, "home", "GeolocaleTaxonDb.java")
    assert os.path.exists(os.path.join(ROOT, "db", "upgrade", "9.6.0", "2026-12-31-geolocale-taxon-kept.sql"))


def test_every_place_that_replaces_a_source_keeps_the_curators_entry():
    code = read(*SRC, "home", "GeolocaleTaxonDb.java")
    insert_item = code[code.index("private int insertItem("):code.index("public int setTaxonSet(")]
    set_taxon_set = code[code.index("public int setTaxonSet("):code.index("private int updateItem(")]
    for name, part, write in (("insertItem", insert_item, "update(geolocale, taxonName, source)"),
                              ("setTaxonSet", set_taxon_set, "c = updateItem(")):
        assert part.index("CuratorEntryKept.keep(") < part.index(write), name
    assert "CuratorEntryKept.forget(" in code[code.index("public int delete(String speciesListName"):]


def test_the_restore_and_the_pass_up_run_before_the_rows_from_specimens():
    code = read(*SRC, "home", "GeolocaleTaxonDb.java")
    body = code[code.index("public String generateGeolocaleTaxaFromSpecimens()"):]
    order = [body.index(x) for x in ("deleteGeolocaleTaxaFromSpecimens();", "restoreKeptCuratorEntries();",
                                     "passUpCuratorEntriesOfStates();", "insertGeolocaleTaxaFromSpecimens();")]
    assert order == sorted(order)


if __name__ == "__main__":
    test_the_table_is_created_at_start_up_and_nowhere_in_the_daily_update()
    test_every_place_that_replaces_a_source_keeps_the_curators_entry()
    test_the_restore_and_the_pass_up_run_before_the_rows_from_specimens()
    print("curator entry kept OK")
