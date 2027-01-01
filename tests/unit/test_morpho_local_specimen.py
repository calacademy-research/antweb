"""A morphospecies needs a specimen from the place (D-767, Brian Fisher, 1 Jan 2027). What the database test
(MorphoLocalSpecimenDbTest) cannot see: the table the Curated view reads exists before any page asks for it, the step
runs at the end of the daily rebuild of the place lists, and the island and region places are left alone."""
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SRC = ("src", "org", "calacademy", "antweb")


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_recognition_table_is_created_at_start_up():
    """ListView.vettedCondition reads morphospecies_recognized on every Curated view and curated count: without the
    table those pages fail. It is created when the site starts, never inside the daily update's transaction."""
    code = read(*SRC, "util", "LoginMgr.java")
    start = code.index("void startPasswordConversion()")
    end = code.index("BackgroundJobDb.startup(conn)", start)
    assert "org.calacademy.antweb.home.MorphoLocalSpecimen.ensureSchema(conn);" in code[start:end]
    assert "MorphoLocalSpecimen.recognizedCondition(alias)" in read(*SRC, "ListView.java")
    assert "CREATE TABLE IF NOT EXISTS morphospecies_recognized" in read("db", "upgrade", "9.6.0", "2027-01-01-morphospecies-recognized.sql")


def test_the_step_runs_after_the_lists_are_rebuilt():
    """The genus row is judged by the list as it stands: after the rows from specimens and the kept entries are back."""
    code = read(*SRC, "home", "GeolocaleTaxonDb.java")
    start = code.index("public String generateGeolocaleTaxaFromSpecimens()")
    body = code[start:code.index("return \"deleteTotal:", start)]
    step = body.index("MorphoLocalSpecimen.remove(getConnection())")
    assert body.count("MorphoLocalSpecimen.remove(") == 1
    for earlier in ("insertGeolocaleTaxaFromSpecimens()", "restoreKeptCuratorEntries()", "restoreSupportedPassedUpRows("):
        assert body.index(earlier) < step, earlier


def test_island_and_region_places_are_left_alone_and_only_curator_rows_go():
    code = read(*SRC, "home", "MorphoLocalSpecimen.java")
    assert 'PLACES_LEFT_ALONE = Set.of("Borneo", "Micronesia", "Barrow Island", "Macaronesia")' in code
    assert "like 'proxy%'" not in code   # never a row AntCat or a specimen made
    assert "t.status = 'morphotaxon'" in code


if __name__ == "__main__":
    test_the_recognition_table_is_created_at_start_up()
    test_the_step_runs_after_the_lists_are_rebuilt()
    test_island_and_region_places_are_left_alone_and_only_curator_rows_go()
    print("morpho local specimen wiring OK")
