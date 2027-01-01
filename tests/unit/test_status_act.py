"""The published treatment that supports an old name's current status (D-766, 30 Dec 2026): the lookup runs while the page still has its database
connection. On the specimen page it first stood after the connection was closed: StatusAct.of then answers "" (never an
error page), so the line would have been missing without a word."""
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SRC = ("src", "org", "calacademy", "antweb")


def read(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as f:
        return f.read()


def test_the_lookup_runs_before_the_connection_is_closed():
    for name in ("SpecimenAction.java", "BigMapAction.java"):
        code = read(*SRC, name)
        assert code.count("StatusAct.of(connection") == 1, name
        at = code.index("StatusAct.of(connection")
        opened = code.rindex("connection = DBUtil.getConnection(", 0, at)
        assert "DBUtil.close(connection" not in code[opened:at], name + ": the connection is closed before the lookup"
        assert "DBUtil.close(connection" in code[at:], name


def test_every_page_with_the_type_badge_has_the_line_under_it():
    for page in ("specimen-body.jsp", "specimenImages-body.jsp", "dynamicMap-body.jsp"):
        body = read("web", page)
        assert 0 < body.index("SpecimenShow.typeBadgeFor(") < body.index("StatusAct.typeLineHtml("), page
    assert "taxon.getStatusActHtml()" in read("web", "common", "nameNote.jsp")


if __name__ == "__main__":
    test_the_lookup_runs_before_the_connection_is_closed()
    test_every_page_with_the_type_badge_has_the_line_under_it()
    print("status act wiring OK")


def test_a_type_of_a_valid_name_gets_no_line():
    """D-NAM-12: "nothing when that name is valid". The pages ask with the id of a name that is not valid only."""
    for name in ("SpecimenAction.java", "BigMapAction.java"):
        assert "StatusAct.of(connection, specimen.getOldTypeNameAntcatId())" in read(*SRC, name), name
    specimen = read(*SRC, "Specimen.java")
    at = specimen.index("public int getOldTypeNameAntcatId()")
    assert "Status.VALID.equals(named.getStatus()) ? 0 :" in specimen[at:at + 300]
