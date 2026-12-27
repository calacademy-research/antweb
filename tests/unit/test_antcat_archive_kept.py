"""The archived AntCat files (web/upload/<yyyyMMdd-HH:mm:ss>-worldants.txt, one for every AntCat file AntWeb loaded)
are kept for good: they are the record of taxonomic changes (Brian Fisher, 2026-12-24: "Approved to protect archived
AntCat files from routine cleanup."; docs/antcat-archive-retention.md). No routine cleanup may delete one. This test
fails if bin/clearDisk.py (run every night at 21:00 by bin/admin.sh) ever covers web/upload, or deletes a file named
*-worldants.txt from a folder it does clean.

Run: python3 tests/unit/test_antcat_archive_kept.py   (also in .github/workflows/tests.yaml)
"""
import datetime as DT
import importlib.util
import os
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "..")
SCRIPT = os.path.join(ROOT, "bin", "clearDisk.py")


def load():
    spec = importlib.util.spec_from_file_location("clearDisk", SCRIPT)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def touch(path, age_days=0):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write("x")
    if age_days:
        t = time.time() - age_days * 86400
        os.utime(path, (t, t))


def main():
    cd = load()

    # 1. the rule has a name, and knows the archive's file names
    assert cd.isAntcatArchive("20261224-05:00:01-worldants.txt")
    assert cd.isAntcatArchive("20251101-05:00:02-worldants.txt")
    assert not cd.isAntcatArchive("catalina.2026-12-01.log")
    assert not cd.isAntcatArchive("20261224-050001-12-specimens-0123456789abcdef0123456789abcdef.txt")

    # 2. no folder the script cleans is the upload folder, or lies in or above it
    upload = os.path.normpath("/usr/local/antweb/web/upload")
    mount = os.path.normpath("/mnt/antweb/web/upload")
    for d in list(cd.inDirs) + list(cd.DOWNLOAD_DIRS):
        n = os.path.normpath(d)
        for keep in (upload, mount):
            assert n != keep and not keep.startswith(n + os.sep) and not n.startswith(keep + os.sep), d + " covers " + keep
    src = open(SCRIPT).read()
    assert "web/upload" not in src.replace("docs/antcat-archive-retention.md", ""), "clearDisk.py names web/upload"

    # 3. even inside a folder it does clean, a file named like an archived AntCat file is never deleted
    with tempfile.TemporaryDirectory() as tmp:
        logs = os.path.join(tmp, "logs")
        old = str(DT.date.today() - DT.timedelta(days=9))
        archived_in_logs = os.path.join(logs, old + "-worldants.txt")       # a name the log rule would delete
        plain_old_log = os.path.join(logs, "catalina." + old + ".log")
        touch(archived_in_logs)
        touch(plain_old_log)
        cd.findFiles(logs)
        assert os.path.exists(archived_in_logs), "an archived AntCat file was deleted by the log clean-up"
        assert not os.path.exists(plain_old_log), "the log clean-up no longer deletes old logs"

        data = os.path.join(tmp, "specimenData")
        archived_in_data = os.path.join(data, "20261101-05:00:01-worldants.txt")
        plain_old_file = os.path.join(data, "old-page.txt")
        touch(archived_in_data, age_days=5)
        touch(plain_old_file, age_days=5)
        cd.cleanDownloadFiles(dirs=[data])
        assert os.path.exists(archived_in_data), "an archived AntCat file was deleted by the download clean-up"
        assert not os.path.exists(plain_old_file), "the download clean-up no longer deletes old files"
        assert not cd.deletesDownloadFile("specimenData", "20261101-05:00:01-worldants.txt", True)

    # 4. the policy is written down, and the script points to it
    doc = os.path.join(ROOT, "docs", "antcat-archive-retention.md")
    assert os.path.isfile(doc), "docs/antcat-archive-retention.md is missing"
    text = open(doc).read()
    for must in ("-worldants.txt", "kept", "clearDisk.py", "/mnt/antweb/web/upload", "worldants_upload"):
        assert must in text, "the retention note does not mention " + must
    assert "docs/antcat-archive-retention.md" in src

    print("OK: archived AntCat files are outside every clean-up (4 checks)")


if __name__ == "__main__":
    main()
