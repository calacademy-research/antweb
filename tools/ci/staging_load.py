"""Staging's load and memory during a full e2e run (Brian Fisher, 2026-12-19: morning runs were 1.5 to 3 times slower;
was staging short of memory or was the image storage slow?). The workflow's tunnel step starts
tests/e2e/staging_load_remote.sh on staging over the same SSH login; it writes one line a minute,
"HH:MM load1 available_MB swap_used_MB", to /tmp/staging-load.txt on the runner. conftest.py adds summary() to the
run's timing notes. Read only on staging; when the login cannot run commands, the file stays empty and nothing shows.
Test: tests/unit/test_staging_load.py.
"""
import re

SAMPLE = re.compile(r"^(\d\d:\d\d) ([0-9.]+) (\d+) (\d+)\s*$")
PATH = "/tmp/staging-load.txt"


def summary(text):
    """One line from the samples, or None when there are none."""
    rows = [m.groups() for m in (SAMPLE.match(line) for line in (text or "").splitlines()) if m]
    if not rows:
        return None
    loads = sorted(float(r[1]) for r in rows)
    median = loads[len(loads) // 2]
    avail = min(int(r[2]) for r in rows)
    swap = max(int(r[3]) for r in rows)
    return (f"staging during the run, {len(rows)} samples: load max {loads[-1]:.2f} (median {median:.2f}); "
            f"memory available min {avail} MB; swap used max {swap} MB")


def from_file(path=PATH):
    try:
        with open(path, encoding="utf-8") as f:
            return summary(f.read())
    except OSError:
        return None
