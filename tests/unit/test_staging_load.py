"""The full e2e run records staging's load and memory each minute (Brian Fisher, 2026-12-19: morning runs were 1.5 to 3
times slower; was it staging or the image storage?). tests/e2e/staging_load.py sums the samples into one line.
Run: python3 tests/unit/test_staging_load.py
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tests", "e2e"))

import staging_load  # noqa: E402


def main():
    text = "07:30 0.40 1200 400\n07:31 3.95 640 512\nnot a sample\n07:32 1.10 900 450\n"
    line = staging_load.summary(text)
    assert line == "staging during the run, 3 samples: load max 3.95 (median 1.10); memory available min 640 MB; swap used max 512 MB", line
    assert staging_load.summary("") is None
    assert staging_load.summary("garbage\n") is None
    print("staging load summary OK")


if __name__ == "__main__":
    try:
        main()
    except (AssertionError, ImportError) as e:
        print("FAIL:", e)
        sys.exit(1)
