"""The monthly database dump is made by the host's daily dump (2026-12-18).

The monthly dump ran from cron inside the AntWeb container (bin/db-monthly-dump.sh, 23:00 on the 1st). From
November 2026 it failed every time, unseen: over the network the MySQL user may not read the function initCap
("insufficient privileges to SHOW CREATE FUNCTION"), and nothing logged or checked the result. The last monthly dump
was 2026-10-01. Now bin/db-daily-dump.sh (host cron 01:00, which reads the database inside the MySQL container and
works) copies its good dump to monthly/ when the newest monthly dump is over 27 days old, keeps them a year, and
writes logs/web/db-monthly-status.txt ("ok <time> <newest file>" or "failed <time> <reason>") every night, which the
hourly MountCheck reads. The container no longer runs a monthly dump.
Run: python3 tests/unit/test_monthly_dump.py
"""
import os
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")

COMPLETE = """#!/bin/sh
echo "-- MySQL dump (first line, removed by the script)"
head -c 3000 /dev/urandom | base64
echo "-- Dump completed on 2026-12-18"
exit 0
"""


def run(monthly_files_age_days, make_monthly_dir=True):
    d = tempfile.mkdtemp()
    try:
        for sub in ("bin", "etc", os.path.join("logs", "web"), "fakebin", "tmp", os.path.join("backup", "daily")):
            os.makedirs(os.path.join(d, sub))
        monthly = os.path.join(d, "backup", "monthly")
        if make_monthly_dir:
            os.makedirs(monthly)
        shutil.copy(os.path.join(ROOT, "bin", "db-daily-dump.sh"), os.path.join(d, "bin"))
        with open(os.path.join(d, "etc", "db.properties"), "w") as f:
            f.write("user=antweb\npassword=test\n")
        with open(os.path.join(d, "fakebin", "docker"), "w") as f:
            f.write(COMPLETE)
        os.chmod(os.path.join(d, "fakebin", "docker"), 0o755)
        for name, age in monthly_files_age_days:
            p = os.path.join(monthly, name)
            with open(p, "w") as f:
                f.write("old monthly")
            t = time.time() - age * 86400
            os.utime(p, (t, t))
        env = dict(os.environ, PATH=os.path.join(d, "fakebin") + os.pathsep + os.environ["PATH"],
                   ANTWEB_DUMP_ROOT=os.path.join(d, "backup"), ANTWEB_DUMP_TMP=os.path.join(d, "tmp"))
        subprocess.run(["bash", os.path.join(d, "bin", "db-daily-dump.sh")], env=env, capture_output=True, timeout=120)
        sp = os.path.join(d, "logs", "web", "db-monthly-status.txt")
        status = open(sp).read().strip() if os.path.exists(sp) else None
        files = sorted(os.listdir(monthly)) if os.path.isdir(monthly) else None
        return status, files
    finally:
        shutil.rmtree(d)


def main():
    if os.path.exists("/mnt/backup/db/daily"):
        print("skipped: a server")
        return
    today = time.strftime("%Y-%m-%d")

    status, files = run([("2026-10-01.sql.gz", 78)])
    assert files == ["2026-10-01.sql.gz", today + ".sql.gz"], files
    assert status and status.startswith("ok ") and status.endswith(today + ".sql.gz"), status

    status, files = run([("2026-12-01.sql.gz", 5)])
    assert files == ["2026-12-01.sql.gz"], files            # recent enough: no copy
    assert status.startswith("ok ") and status.endswith("2026-12-01.sql.gz"), status

    status, files = run([("2025-11-01.sql.gz", 400), ("2026-12-01.sql.gz", 5)])
    assert files == ["2026-12-01.sql.gz"], files            # kept a year
    status, files = run([])
    assert files == [today + ".sql.gz"], files               # none yet: one is made

    status, files = run([], make_monthly_dir=False)
    assert status and status.startswith("failed "), status

    crontab = open(os.path.join(ROOT, "docker", "antweb", "crontab.txt")).read()
    assert not any(l.strip() and not l.lstrip().startswith("#") and "db-monthly-dump" in l
                   for l in crontab.splitlines()), "the container must no longer run the monthly dump"
    print("monthly dump OK")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
