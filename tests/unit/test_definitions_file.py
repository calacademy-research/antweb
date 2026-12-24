"""docs/definitions.md is the one list of AntWeb's settled definitions (Brian Fisher, 2026-12-23: "The definitions we
settled in October are fixed. New code follows them; it never makes its own.").

This test keeps the file's form, so a helper or a reviewer can rely on it:

  - the file exists and starts with the five rules of use;
  - every definition (a heading "### D-XXX-n Name") has the five fields Definition, Settled, Shown, Shared rule and
    Test, and its Settled line has a date;
  - every code reference `path:line` names a file that exists and a line inside it;
  - every test named (`junit:Class#method`, `e2e:file.py::function`, `unit:file.py::function`) exists;
  - the four image definitions (settled 20 October 2026, restated 23 December 2026) are there word for word;
  - the section Not settled by the notes ends the file, the older answers are in docs/decisions.md, and the docs
    index links the file.

Run: python3 tests/unit/test_definitions_file.py   (also in .github/workflows/tests.yaml)
"""
import glob
import os
import re

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
FILE = os.path.join(ROOT, "docs", "definitions.md")

FIELDS = ["Definition", "Settled", "Shown", "Shared rule", "Test"]

IMAGE_DEFINITIONS = [
    "Image files: every image file, of the ant and of labels.",
    "Images: images showing the ant, meaning head, profile, dorsal, ventral, field and any other view that isn't a label.",
    "Label images: images of specimen labels, always named as such and never counted under Images.",
    "Imaged specimen: a specimen with at least one image of the ant; label-only specimens don't count.",
]

SUBJECTS = ["Numbers in general", "Specimens", "Names", "Species and valid species", "Species with specimens", "Images",
            "Endemic", "Introduced", "Places", "Types and type status", "Lists and their columns"]


def text():
    assert os.path.exists(FILE), "docs/definitions.md is missing"
    return open(FILE, encoding="utf-8").read()


def definitions():
    """{heading: body} of every definition of the file."""
    parts = re.split(r"^### (D-[A-Z]+-\d+ .+)$", text(), flags=re.M)
    found = {}
    for i in range(1, len(parts), 2):
        body = re.split(r"^## ", parts[i + 1], flags=re.M)[0]
        found[parts[i].strip()] = body
    return found


def test_the_file_starts_with_the_five_rules_of_use():
    t = text()
    rules = t.split("## Rules of use", 1)[1].split("\n## ", 1)[0]
    assert t.index("## Rules of use") < t.index("## 1. "), "the rules of use come before the definitions"
    assert len(re.findall(r"^\d\. ", rules, flags=re.M)) == 5, "five rules of use"
    for words in ["never makes its own", "reads this file first", "names the definitions it uses", "blocker",
                  "ONE shared rule", "ONE test", "must match", "saying that it is a change", "quoting the settled one",
                  "giving the reason"]:
        assert words in rules, "the rules of use say: " + words


def test_every_subject_has_a_section():
    t = text()
    for subject in SUBJECTS:
        assert re.search(r"^## \d+\. " + re.escape(subject) + "$", t, flags=re.M), "no section: " + subject


def test_every_definition_has_the_five_fields():
    found = definitions()
    assert len(found) >= 40, "definitions found: %d" % len(found)
    numbers = [h.split(" ", 1)[0] for h in found]
    assert len(numbers) == len(set(numbers)), "a definition number is used twice"
    for heading, body in found.items():
        at = -1
        for field in FIELDS:
            here = body.find("- **" + field + ":**")
            assert here >= 0, "%s has no field %s" % (heading, field)
            assert here > at, "%s: the fields are in the order %s" % (heading, ", ".join(FIELDS))
            at = here
            rest = body[here + len("- **" + field + ":**"):].split("\n- **", 1)[0].strip()
            assert rest, "%s: the field %s is empty" % (heading, field)
        settled = body.split("- **Settled:**", 1)[1].split("\n- **", 1)[0]
        assert re.search(r"\b2026-\d\d-\d\d\b", settled), heading + ": Settled has no date"
        rule = body.split("- **Shared rule:**", 1)[1].split("\n- **", 1)[0]
        assert re.search(r"`[\w./-]+\.\w+:\d+`", rule) or "no shared rule yet" in rule, \
            heading + ": Shared rule names a place in the code (file:line), or says 'no shared rule yet' with the copies"
        test = body.split("- **Test:**", 1)[1]
        assert "`" in test or "no test yet" in test, heading + ": Test names a test, or says 'no test yet'"


def test_every_code_reference_points_at_an_existing_file_and_line():
    refs = re.findall(r"`([\w./-]+\.(?:java|jsp|py|js|md|sql|xml|yaml)):(\d+)`", text())
    assert len(refs) >= 40, "code references found: %d" % len(refs)
    for path, line in refs:
        full = os.path.join(ROOT, path)
        assert os.path.isfile(full), "the file of a code reference does not exist: " + path
        with open(full, encoding="utf-8", errors="replace") as f:
            lines = sum(1 for _ in f)
        assert 1 <= int(line) <= lines, "%s has %d lines, the reference says line %s" % (path, lines, line)


def test_every_shared_rule_named_is_in_its_file():
    # `Class.member` (`path/Class.java:line`): the member is still in that file
    for cls, member, path in re.findall(r"`(\w+)\.(\w+)`\s*\(`([\w./-]+\.java):\d+`", text()):
        assert path.endswith("/" + cls + ".java"), "%s.%s is said to be in %s" % (cls, member, path)
        with open(os.path.join(ROOT, path), encoding="utf-8", errors="replace") as f:
            assert member in f.read(), "%s no longer has %s" % (path, member)


def test_every_test_named_exists():
    t = text()
    for cls, method in re.findall(r"`junit:(\w+)(?:#(\w+))?`", t):
        files = glob.glob(os.path.join(ROOT, "test", "**", cls + ".java"), recursive=True)
        assert files, "no JUnit test class " + cls
        if method:
            assert method in open(files[0], encoding="utf-8", errors="replace").read(), "%s has no %s" % (cls, method)
    for kind, name, function in re.findall(r"`(e2e|unit):([\w.]+\.py)(?:::(\w+))?`", t):
        path = os.path.join(ROOT, "tests", kind, name)
        assert os.path.isfile(path), "no test file tests/%s/%s" % (kind, name)
        if function:
            assert "def " + function in open(path, encoding="utf-8").read(), "tests/%s/%s has no %s" % (kind, name, function)


def test_the_four_image_definitions_are_there_word_for_word():
    t = text()
    for sentence in IMAGE_DEFINITIONS:
        assert "- **Definition:** " + sentence + "\n" in t, "not word for word: " + sentence
    images = t.split("## 6. Images", 1)[1].split("\n## 7. ", 1)[0]
    assert "20 October 2026" in images and "23 December 2026" in images


def test_not_settled_ends_the_file_and_the_older_answers_are_in_the_decisions_file():
    """Current rules only (Brian Fisher, 2026-12-23): the older answers (S-1 and on) are kept in docs/decisions.md."""
    t = text()
    assert "\n## Superseded\n" not in t, "the older answers belong in docs/decisions.md"
    assert "\n## Not settled by the notes\n" in t
    assert "\n## " not in t.split("\n## Not settled by the notes\n", 1)[1], "Not settled by the notes is the last section"
    assert "(decisions.md)" in t
    decisions = open(os.path.join(ROOT, "docs", "decisions.md"), encoding="utf-8").read()
    rows = [r for r in decisions.splitlines() if r.startswith("| S-")]
    assert rows, "docs/decisions.md lists the older answers"
    for row in rows:
        assert len(re.findall(r"2026-\d\d-\d\d", row)) >= 2, "an older answer gives both dates: " + row[:60]
    for ref in set(re.findall(r"decisions\.md\), (S-\d+)", t)):
        assert "| %s |" % ref in decisions, ref + " is named in definitions.md and missing from decisions.md"


def test_the_docs_index_links_the_file():
    index = open(os.path.join(ROOT, "docs", "README.md"), encoding="utf-8").read()
    assert "(definitions.md)" in index


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
