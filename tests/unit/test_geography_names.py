"""tools/place/geography_names.py: the shared list of geography names is an export of AntWeb's place table."""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools", "place"))
import geography_names as gn  # noqa: E402

# (georank, parent, name, is_valid, valid_name, is_live, iso code), as the place table holds them
ROWS = [
    ("country", "Eastern Africa", "Democratic Republic of the Congo", 1, "none", 1, "CD"),
    ("country", "", "DRC", 0, "Democratic Republic of the Congo", 0, ""),
    ("country", "", "Belgian Congo", 0, "Zaire", 0, ""),                      # an old name of an old name (listed first)
    ("country", "", "Zaire", 0, "Democratic Republic of the Congo", 0, "null"),
    ("country", "Indian Ocean", "Madagascar", 1, "", 1, "MG"),
    ("country", "", "Old Land", 0, "", 0, ""),                                  # retired, names nothing: left out
    ("adm1", "Madagascar", "Diana", 1, None, 1, ""),
    ("adm1", "Madagascar", "Antsiranana", 1, "none", 0, ""),                     # a former province: valid, not live
    ("adm1", "Madagascar", "Diego-Suarez", 0, "Diana", 0, ""),
    ("adm1", "Madagascar", "DIANA", 0, "Diana", 0, ""),
    ("adm1", "Madagascar", "Diana", 0, "Diana", 0, ""),                          # a row naming itself adds no variant
    ("adm1", "Zaire", "Kinshasa", 1, "", 1, ""),                                # filed under an old country name
    ("adm1", "DRC", "Kinshasa City", 0, "Kinshasa", 0, ""),
    ("adm1", "Madagascar", "Gone", 0, "", 0, ""),                               # retired
    ("adm1", "Madagascar", "Nowhere", 0, "No Such Place", 0, ""),               # names a place AntWeb has not: left out
    ("adm2", "Madagascar", "Ambanja", 1, "", 1, ""),
]


def test_one_row_per_valid_country_and_adm1_with_its_variants():
    table = gn.names_table(ROWS)
    assert table == [
        ["country", "", "Democratic Republic of the Congo", "CD", "1", "Belgian Congo | DRC | Zaire"],
        ["country", "", "Madagascar", "MG", "1", ""],
        ["adm1", "Democratic Republic of the Congo", "Kinshasa", "", "1", "Kinshasa City"],
        ["adm1", "Madagascar", "Antsiranana", "", "0", ""],
        ["adm1", "Madagascar", "Diana", "", "1", "DIANA | Diego-Suarez"],
    ], table


def test_the_file_has_the_header_of_the_first_file_and_tabs_only_between_cells():
    text = gn.text_of(gn.names_table(ROWS) + [["adm1", "X", "A\tB", "", "1", "C\nD"]])
    lines = text.splitlines()
    assert lines[0] == "level\tcountry\tvalue\tiso_code\tlive\tvariants"     # as the file of 2026-11-25
    assert all(len(line.split("\t")) == 6 for line in lines), lines
    assert lines[-1] == "adm1\tX\tA B\t\t1\tC D"


def test_another_name_of_an_adm2_is_a_variant_of_its_adm1():
    """2026-12-06: Durham -> Durham, County -> England: both are read in the Adm1 column, so both are variants of
    England (GeographyNamesTest.testAnotherNameOfAFinerUnitIsListedUnderTheAdm1 is the Java twin)."""
    rows = [("country", "Northern Europe", "United Kingdom", 1, "", 1, "GB"),
            ("adm1", "United Kingdom", "England", 1, "", 1, ""),
            ("adm1", "United Kingdom", "Durham, County", 0, "England", 0, ""),
            ("adm1", "United Kingdom", "Durham", 0, "Durham, County", 0, ""),
            ("adm1", "United Kingdom", "Co. Durham", 0, "Durham", 0, ""),
            ("adm1", "United Kingdom", "Loop A", 0, "Loop B", 0, ""),
            ("adm1", "United Kingdom", "Loop B", 0, "Loop A", 0, "")]
    table = gn.names_table(rows)
    england = [r for r in table if r[0] == "adm1"]
    assert len(england) == 1 and england[0][2] == "England", england
    assert england[0][5] == "Co. Durham | Durham | Durham, County", england[0][5]


def test_the_page_asks_for_the_label_at_run_time():
    """Staging, 2026-12-05: the page still showed the label's first wording after the text was changed in
    GeographyNames. A JSP that reads a `static final String` gets the text compiled into it, and Tomcat compiles a
    JSP again only when the JSP file itself changes. The page calls a method instead."""
    import os
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
    jsp = open(os.path.join(root, "web", "reports", "bioregionCountryList-body.jsp"), encoding="utf-8").read()
    java = open(os.path.join(root, "src", "org", "calacademy", "antweb", "util", "GeographyNames.java"), encoding="utf-8").read()
    assert "GeographyNames.FINER_LABEL" not in jsp
    assert "GeographyNames.finerLabel()" in jsp
    assert "public static String finerLabel()" in java


if __name__ == "__main__":
    n = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            n += 1
    print(n, "tests passed")
