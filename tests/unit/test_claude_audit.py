#!/usr/bin/env python3
"""The audit rotation (.github/scripts/claude_audit.py): every audited file is in exactly one chunk, no chunk is
empty or over the cap, the API area is found, and the scheduled slot and the stop date work.
The spend guard (2026-10-29): the cost of an answer from its usage block (at the Batch API price since 2026-10-30), the ledger sum since the start, and the
decision to pause the audit at the reserve or after the credit expires (.github/audit-budget.ini).
New credit (Brian Fisher, 2026-12-21): the budget file's values ($1,661.13 read in the Console at 18:14 UTC, reserve
$100, expiry 2027-06-20), the audit runs today, pauses at the reserve and from the expiry day on; the boost (two
areas per scheduled run until 2027-01-04, to use the credit that expires on 5 January first)."""
import datetime
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
os.environ.setdefault("REPO_ROOT", str(ROOT))
sys.path.insert(0, str(ROOT / ".github" / "scripts"))
import claude_audit as a  # noqa: E402

a.ROOT = ROOT
chunks = a.chunks()
names = [n for n, _ in chunks]
files = [f for _, fs in chunks for f in fs]
assert len(files) == len(set(files)), "a file is in two chunks"
assert all(fs for _, fs in chunks), "an empty chunk"
for n, fs in chunks:
    size = sum(len((ROOT / f).read_text(encoding="utf-8", errors="replace")) for f in fs)
    assert size <= a.CHUNK_CAP, (n, size)
assert any(n.startswith("api-") for n in names), "the API area found no files"
assert any(n.startswith("upload-") for n in names) and any(n.startswith("security-") for n in names)

os.environ["SLOT_HOURS"] = "0,1,2,4,5,6,8,9,10,17,18,22"
real_date = datetime.date


class FakeDate(datetime.date):
    today_value = real_date(2026, 10, 24)

    @classmethod
    def today(cls):
        return cls.today_value


a.datetime.date = FakeDate
try:
    first = a.pick(chunks, "", "10 1 * * *")[0]
    second = a.pick(chunks, "", "10 2 * * *")[0]
    assert first != second, "two slots of one day audit the same area"
    assert first == names[(1 * a.SLOTS + 1) % len(chunks)]   # 10-24, second slot of the day (hour 1)
    assert a.SLOTS == 12
    # New credit (2026-12-21): scheduled audits run again, until the day before the budget file's expiry day.
    assert a.LAST_DAY == a.load_budget()["expires"] - datetime.timedelta(days=1) == real_date(2027, 6, 19)
    FakeDate.today_value = real_date(2026, 12, 22)
    assert a.pick(chunks, "", "10 1 * * *")[0] in names, "scheduled audits run on the new credit"
    FakeDate.today_value = real_date(2027, 6, 19)
    assert a.pick(chunks, "", "10 1 * * *")[0] in names
    FakeDate.today_value = real_date(2027, 6, 20)
    assert a.pick(chunks, "", "10 1 * * *") == (None, None), "scheduled audits must stop after 2027-06-19"
    assert a.pick(chunks, names[0], "")[0] == names[0], "a named area runs on any day"

    # Boost (Brian Fisher, 2026-12-21: use the credit that expires on 5 January first): until boost_until each
    # scheduled run audits boost_areas areas, the next ones in rotation order, and the rotation advances by as many.
    until, n = real_date(2027, 1, 4), len(chunks)
    hours = os.environ["SLOT_HOURS"].split(",")
    FakeDate.today_value = real_date(2026, 12, 22)
    day, seen = [], []
    for hour in hours:
        got = [name for name, _ in a.pick_many(chunks, "", f"10 {hour} * * *", until, 2)]
        assert len(got) == 2 and got[0] != got[1], got
        day += got
    r = (real_date(2026, 12, 22) - a.FIRST_DAY).days * a.SLOTS
    assert day == [names[(2 * r + i) % n] for i in range(24)], "consecutive runs audit consecutive areas: none is skipped"
    FakeDate.today_value = real_date(2026, 12, 23)
    assert a.pick_many(chunks, "", "10 0 * * *", until, 2)[0][0] == names[(2 * r + 24) % n], "the next day goes on from there"
    FakeDate.today_value = until
    assert len(a.pick_many(chunks, "", "10 22 * * *", until, 2)) == 2, "the last day of the boost"
    # after the window, and without the settings: one area, the same one as pick() gives
    FakeDate.today_value = real_date(2027, 1, 5)
    assert a.pick_many(chunks, "", "10 1 * * *", until, 2) == [a.pick(chunks, "", "10 1 * * *")]
    FakeDate.today_value = real_date(2026, 12, 22)
    assert a.pick_many(chunks, "", "10 1 * * *") == [a.pick(chunks, "", "10 1 * * *")]
    assert a.pick_many(chunks, "", "10 1 * * *", None, 2) == [a.pick(chunks, "", "10 1 * * *")]
    assert a.pick_many(chunks, "", "10 1 * * *", until, 1) == [a.pick(chunks, "", "10 1 * * *")]
    # a run by hand is never boosted: the named area, or the next one in the rotation
    assert a.pick_many(chunks, names[3], "", until, 2) == [(names[3], chunks[3][1])]
    assert len(a.pick_many(chunks, "", "", until, 2)) == 1
    # never the same area twice in a run, even with a rotation shorter than the boost
    assert [name for name, _ in a.pick_many(chunks[:1], "", "10 1 * * *", until, 2)] == [names[0]]
    FakeDate.today_value = real_date(2027, 6, 20)
    assert a.pick_many(chunks, "", "10 1 * * *", until, 2) == [], "no scheduled audit after the last day"
finally:
    a.datetime.date = real_date

# --- Spend guard -------------------------------------------------------------------------------------------
cr = a.cr
UTC = datetime.timezone.utc


def close(x, y):
    return abs(x - y) < 1e-9


# Cost: prices in one place (claude_review.py), every usage field counted.
assert (cr.PRICE_IN, cr.PRICE_OUT) == (4.00, 20.00) and cr.MODEL == "claude-opus-5-5"
assert close(cr.cost({"input_tokens": 1_000_000}), 4.00)
assert close(cr.cost({"output_tokens": 1_000_000}), 20.00)
assert close(cr.cost({"input_tokens": 100_000, "output_tokens": 20_000}), 0.40 + 0.40)
assert close(cr.cost({"cache_read_input_tokens": 1_000_000}), cr.PRICE_CACHE_READ)
assert close(cr.cost({"cache_creation_input_tokens": 1_000_000}), cr.PRICE_CACHE_WRITE_5M)
assert close(cr.cost({"cache_creation_input_tokens": 300, "cache_creation":
                      {"ephemeral_5m_input_tokens": 100, "ephemeral_1h_input_tokens": 200}}),
             (100 * cr.PRICE_CACHE_WRITE_5M + 200 * cr.PRICE_CACHE_WRITE_1H) / 1e6)
assert cr.cost({}) == 0 and cr.cost(None) == 0 and cr.cost({"input_tokens": None}) == 0
# Since 2026-10-30 both audits and reviews use the Message Batches API: every price at half (one factor, one table).
assert cr.BATCH_FACTOR == 0.5
assert close(cr.cost({"input_tokens": 100_000, "output_tokens": 20_000}, batch=True), 0.40)
assert close(cr.cost({"cache_creation_input_tokens": 1_000_000}, batch=True), cr.PRICE_CACHE_WRITE_5M / 2)

# The config in the repository parses and has the approved values (Brian Fisher, 2026-12-21: Console, Billing, read
# at 18:14 UTC: $161.13 expiring 2027-01-05 and $1,500.00 expiring 2027-06-20).
b = a.load_budget()
assert b["start"] == datetime.datetime(2026, 12, 21, 18, 14, tzinfo=UTC), b["start"]
assert (b["start_balance"], b["reserve"]) == (1661.13, 100.00)
assert b["expires"] == real_date(2027, 6, 20)
assert b["review_estimate"] == 0.60
assert (b["boost_until"], b["boost_areas"]) == (real_date(2027, 1, 4), 2)

# The boost settings are optional: absent or empty means no boost; a wrong value stops the audit (budget unreadable).
import tempfile  # noqa: E402

BASE = "[budget]\nstart = 2026-12-21T18:14:00Z\nstart_balance = 10\nreserve = 1\nexpires = 2027-06-20\nreview_estimate = 0.6\n"


def budget_from(extra):
    with tempfile.TemporaryDirectory() as d:
        path = Path(d) / "b.ini"
        path.write_text(BASE + extra, encoding="utf-8")
        return a.load_budget(path)


assert (budget_from("")["boost_until"], budget_from("")["boost_areas"]) == (None, 1)
assert (budget_from("boost_until =\nboost_areas =\n")["boost_until"], budget_from("boost_until =\n")["boost_areas"]) == (None, 1)
got = budget_from("boost_until = 2027-01-04  # the day before the credit expires\nboost_areas = 3\n")
assert (got["boost_until"], got["boost_areas"]) == (real_date(2027, 1, 4), 3)
assert budget_from("boost_until = 2027-01-04\n")["boost_areas"] == 1, "a date alone boosts nothing"
assert budget_from("boost_areas = 50\n")["boost_areas"] == a.BOOST_MAX == 4, "a typing mistake cannot multiply the spend"
assert budget_from("boost_areas = 0\n")["boost_areas"] == 1
for bad in ("boost_until = January\n", "boost_areas = two\n"):
    try:
        budget_from(bad)
        raise AssertionError(f"{bad!r} must not parse")
    except ValueError:
        pass

# Ledger: lines before the start, comments and broken lines are ignored; a line written by ledger_line is read back.
t0 = b["start"]
stamp = lambda t: t.strftime("%Y-%m-%dT%H:%M:%SZ")  # noqa: E731
line = a.ledger_line(t0 + datetime.timedelta(hours=3), "123", "audit", 1.23456, "upload-1\tbad\nnote")
assert line.count("\t") == 4 and line.endswith("\n") and "\t1.2346\t" in line
ledger = ("# utc_time\trun_id\tkind\tcost_usd\tnote\n"
          "2026-11-07T22:14:35Z\t0\taudit\t0.3372\tthe old credit\n"
          f"{stamp(t0 - datetime.timedelta(minutes=50))}\t1\taudit\t2.50\tbefore the start\n"
          f"{stamp(t0)}\t2\taudit\t1.00\tat the start\n"
          "garbage line\n"
          f"{stamp(t0 + datetime.timedelta(hours=6))}\t3\taudit\tnot-a-number\tx\n"
          "\n" + line)
spent, n = a.ledger_spent(ledger, t0)
assert n == 2 and close(spent, 1.0 + 1.2346), (spent, n)
assert a.ledger_spent("", t0) == (0.0, 0)

# Decision, with the repository's values: run above the reserve; pause at or below it; pause from the expiry day on;
# reviews count.
now = datetime.datetime(2026, 12, 22, 12, 0, tzinfo=UTC)
go, left, msg = a.budget_decision(b, 0.0, 0, datetime.datetime(2026, 12, 21, 18, 30, tzinfo=UTC))
assert go and close(left, 1661.13), "the audit runs today"
go, left, msg = a.budget_decision(b, 20.0, 3, now)
assert go and close(left, 1661.13 - 20.0 - 3 * 0.60), (go, left, msg)
assert msg == "Estimated credit left before this run: $1639.33 (audits pause at $100.00)", msg
go, left, msg = a.budget_decision(b, 1561.13, 0, now)
assert not go and close(left, 100.0) and msg == "Audit paused: estimated credit left $100.00, reserve $100.00", msg
go, left, msg = a.budget_decision(b, 1556.0, 0, now)
assert go, "$105.13 left is above the reserve"
go, left, msg = a.budget_decision(b, 1556.0, 9, now)
assert not go and msg.startswith("Audit paused: estimated credit left $"), "reviews must count against the credit"
go, left, msg = a.budget_decision(b, 0.0, 0, datetime.datetime(2027, 6, 20, 0, 5, tzinfo=UTC))
assert not go and "expired on 2027-06-20" in msg, msg
go, left, msg = a.budget_decision(b, 0.0, 0, datetime.datetime(2027, 6, 19, 23, 55, tzinfo=UTC))
assert go, msg

# budget_check: a missing ledger pauses (spend unknown); an empty one runs; the review count is added; what the
# areas already taken in the same run may cost (the boost) counts too.
a.count_review_runs = lambda repo, token, start: 4
with tempfile.TemporaryDirectory() as d:
    os.environ["LEDGER"] = os.path.join(d, "missing.tsv")
    go, lines = a.budget_check(now)
    assert not go and "ledger" in lines[0], lines
    path = os.path.join(d, "ledger.tsv")
    with open(path, "w") as f:
        f.write(ledger)
    os.environ["LEDGER"] = path
    go, lines = a.budget_check(now)
    assert go and "4 Claude review runs at $0.60 each" in lines[1] and "2 ledger lines" in lines[1], lines
    assert "balance $1661.13" in lines[1] and "$1656.50" in lines[0], lines   # 1661.13 - 2.2346 - 4 x 0.60
    with open(path, "a") as f:
        f.write(a.ledger_line(now, "9", "audit", 1556.0, "big"))   # $100.50 left: just above the reserve
    go, lines = a.budget_check(now)
    assert go and "$100.50" in lines[0], lines
    go, lines = a.budget_check(now, 0.59)                          # a second area of the same run would reach it
    assert not go and lines[0] == "- Audit paused: estimated credit left $99.91, reserve $100.00", lines
    with open(path, "a") as f:
        f.write(a.ledger_line(now, "10", "audit", 1.0, "one more"))
    go, lines = a.budget_check(now)
    assert not go and lines[0].startswith("- Audit paused: estimated credit left $99.50"), lines
    a.count_review_runs = lambda repo, token, start: None
    with open(path, "w") as f:
        f.write("")
    go, lines = a.budget_check(now)
    assert go and "could not be counted" in lines[1], lines
    del os.environ["LEDGER"]

print(f"spend guard OK: start {b['start']:%Y-%m-%d %H:%M} UTC, ${b['start_balance']:.2f}, reserve ${b['reserve']:.2f}")
print(f"audit rotation OK: {len(chunks)} chunks, {len(files)} files")
