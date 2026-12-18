"""deploy.sh removes old Docker build cache and unused images after a deploy (2026-12-18).

On 2026-12-18 antweb-prod's disk was at 86%: nothing ever removed Docker's build cache (1,281 entries, 14.5 GB) or
the images no container used (78 of 82, 18.7 GB); every deploy added more. After a successful restart deploy.sh now
removes build cache and unused images older than 7 days (the last week's stay for a quick rebuild). A failure there
never fails the deploy. Static checks of .github/scripts/deploy.sh.
Run: python3 tests/unit/test_deploy_prune.py
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def main():
    src = open(os.path.join(ROOT, ".github", "scripts", "deploy.sh"), encoding="utf-8").read()
    restart = src.index("compose restart antweb")
    for cmd in ("docker builder prune -af --filter until=168h", "docker image prune -af --filter until=168h"):
        assert cmd in src, cmd + " missing"
        i = src.index(cmd)
        assert i > restart, cmd + " must come after the restart"
        line = src[i:src.index("\n", i)]
        assert "|| true" in line, cmd + " must never fail the deploy: " + line
    assert not re.search(r"docker (system|volume) prune", src), "volumes hold the databases: never prune them"
    print("ok")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
