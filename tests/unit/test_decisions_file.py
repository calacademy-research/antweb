"""docs/decisions.md, the record of Brian Fisher's decisions (2026-12-23): every decision has a permanent number,
a date, an area and a status; an old decision is never deleted, it is marked as replaced; the index at the top has
one line for each decision. This test checks the file's form:

  - decision numbers are unique and consecutive from D-001;
  - every entry has a date, one of the twelve areas, a Decision, a Reason, a Status and an Applied line;
  - a status is "current", "for later" or "replaced by D-nnn", and D-nnn exists and is another decision;
  - the index and the entries name the same decisions, with the same date, area and status;
  - the repository's README and the docs index link the file, and the file links definitions.md;
  - the public file holds no server address, email address or password.
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
AREAS = ["counts", "images", "names", "places", "search", "lists", "downloads and access", "API", "uploads",
         "design", "releases", "how we work"]
HEAD = re.compile(r"^### (D-\d{3,}) · (\d{4}-\d\d-\d\d)[^·]* · (.+)$")
INDEX = re.compile(r"^- (D-\d{3,}) · (\d{4}-\d\d-\d\d) · (current|for later|replaced by D-\d{3,}) · \S")
STATUS = re.compile(r"^(current|for later|replaced by (D-\d{3,}))\b")


def text():
    return open(os.path.join(ROOT, "docs", "decisions.md"), encoding="utf-8").read()


def entries():
    body = text().split("\n## The decisions, in date order\n", 1)[1].split("\n## ", 1)[0]
    out = []
    for block in re.split(r"\n(?=### D-\d)", body):
        block = block.strip()
        if not block:
            continue
        m = HEAD.match(block.splitlines()[0])
        assert m, "not a decision heading: " + block.splitlines()[0][:80]
        fields = dict(re.findall(r"^- \*\*([^:*]+):\*\* (.*)$", block, re.M))
        out.append((m.group(1), m.group(2), m.group(3), fields))
    return out


def index():
    part = text().split("\n## Index by area\n", 1)[1].split("\n## The decisions, in date order\n", 1)[0]
    out = {}
    area = None
    for line in part.splitlines():
        if line.startswith("### "):
            area = re.sub(r" \(\d+\)$", "", line[4:])
        elif line.startswith("- D-"):
            m = INDEX.match(line)
            assert m, "not an index line: " + line[:80]
            assert m.group(1) not in out, m.group(1) + " is in the index twice"
            out[m.group(1)] = (m.group(2), area, m.group(3))
    return out


def test_numbers_are_unique_and_consecutive():
    ids = [e[0] for e in entries()]
    assert len(ids) > 500, len(ids)
    assert ids == ["D-%03d" % n for n in range(1, len(ids) + 1)], "numbers are consecutive from D-001 and never reused"


def test_every_entry_has_its_date_area_and_fields():
    for number, date, area, fields in entries():
        assert area in AREAS, "%s: %r is not one of the areas" % (number, area)
        for name in ("Decision", "Reason", "Status", "Applied"):
            assert fields.get(name, "").strip(), "%s has no %s" % (number, name)


def test_a_replaced_decision_names_an_existing_later_decision():
    all_entries = entries()
    dates = dict((e[0], e[1]) for e in all_entries)
    for number, date, area, fields in all_entries:
        m = STATUS.match(fields["Status"])
        assert m, "%s: status is current, for later or replaced by D-nnn: %s" % (number, fields["Status"][:60])
        if m.group(2):
            assert m.group(2) in dates, "%s is replaced by %s, which does not exist" % (number, m.group(2))
            assert m.group(2) != number
            assert dates[m.group(2)] >= date, "%s is replaced by an older decision" % number


def test_the_index_and_the_entries_match():
    idx = index()
    all_entries = entries()
    assert set(idx) == set(e[0] for e in all_entries), "the index and the entries name the same decisions"
    for number, date, area, fields in all_entries:
        status = STATUS.match(fields["Status"]).group(1)
        assert idx[number] == (date, area, status), "%s: index %r, entry %r" % (number, idx[number], (date, area, status))
    part = text().split("\n## Index by area\n", 1)[1].split("\n## The decisions, in date order\n", 1)[0]
    assert [re.sub(r" \(\d+\)$", "", l[4:]) for l in part.splitlines() if l.startswith("### ")] == AREAS
    # current ones first, then for later, then replaced
    rank = {"current": 0, "for later": 1}
    seen = None
    for line in part.splitlines():
        if line.startswith("### "):
            seen = 0
        elif line.startswith("- D-"):
            r = rank.get(INDEX.match(line).group(3), 2)
            assert r >= seen, "current decisions come first in each area: " + line[:60]
            seen = r


def test_the_files_are_linked_and_say_which_number_is_which():
    t = text()
    assert "(definitions.md)" in t and "D-NUM-5" in t and "never reused" in t
    readme = open(os.path.join(ROOT, "README.md"), encoding="utf-8").read()
    top = readme[:readme.index("Configuration")]
    assert "Decisions and definitions" in top and "docs/decisions.md" in top and "docs/definitions.md" in top
    docs_index = open(os.path.join(ROOT, "docs", "README.md"), encoding="utf-8").read()
    assert "(decisions.md)" in docs_index
    definitions = open(os.path.join(ROOT, "docs", "definitions.md"), encoding="utf-8").read()
    assert "(decisions.md)" in definitions
    for number in set(re.findall(r"\bD-\d{3}\b", definitions)):
        assert "### %s · " % number in t, number + " is named in definitions.md and is not a decision"


def test_the_public_file_holds_no_address_or_password():
    for name in ("decisions.md", "definitions.md"):
        t = open(os.path.join(ROOT, "docs", name), encoding="utf-8").read()
        assert not re.search(r"\b\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}\b", t), name + " holds a server address"
        assert not re.search(r"[\w.+-]+@[\w-]+\.[a-z]{2,}", t), name + " holds an email address"
        assert not re.search(r"password|passwd|\bssh\b", t, re.I), name + " names a password or ssh"


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
