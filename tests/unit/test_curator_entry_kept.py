"""A curator's entry for a province goes up (D-758). A curator's entry is NOT kept beside a specimen: once a specimen
stands for a name, the name goes with the specimen (Brian Fisher, 1 Jan 2027, D-766, which takes back D-759). The
behaviour is tested on a database by UpwardListsDbTest; here: nothing keeps or puts back a curator's entry any more."""
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SRC = ("src", "org", "calacademy", "antweb")


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_nothing_keeps_or_puts_back_a_curators_entry():
    code = read(*SRC, "home", "GeolocaleTaxonDb.java")
    for gone in ("CuratorEntryKept.keep(", "CuratorEntryKept.forget(", "restoreKeptCuratorEntries", "CuratorEntryKept.missing("):
        assert gone not in code, gone
    kept = read(*SRC, "home", "CuratorEntryKept.java")
    assert "geolocale_taxon_kept" in kept          # named in the comment, for whoever finds the table
    for gone in ("insert into", "create table", "select ", "Connection"):
        assert gone not in kept, gone
    assert "CuratorEntryKept.ensureSchema" not in read(*SRC, "util", "LoginMgr.java")


def test_the_pass_up_runs_before_the_rows_from_specimens():
    code = read(*SRC, "home", "GeolocaleTaxonDb.java")
    body = code[code.index("public String generateGeolocaleTaxaFromSpecimens()"):]
    order = [body.index(x) for x in ("deleteGeolocaleTaxaFromSpecimens();", "passUpCuratorEntriesOfStates();",
                                     "insertGeolocaleTaxaFromSpecimens();")]
    assert order == sorted(order)


if __name__ == "__main__":
    test_nothing_keeps_or_puts_back_a_curators_entry()
    test_the_pass_up_runs_before_the_rows_from_specimens()
    print("curator entry kept OK")
