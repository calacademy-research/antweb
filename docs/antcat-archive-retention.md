# The archive of AntCat files: kept for good

**Decision (Brian Fisher, 2026-12-24):** "Approved to protect archived AntCat files from routine cleanup. Please
document the retention policy, current storage requirements and any gaps in the archive." And: "These files are
becoming an important resource for reconstructing the history of taxonomic changes, independently of the immediate
spelling problem."

## What the files are

Every time AntWeb loads the AntCat name file (the nightly import at 05:00, or a load started by an administrator),
it keeps a dated copy of the file exactly as it was loaded: `<yyyyMMdd-HH:mm:ss>-worldants.txt`. Each copy is the
whole AntCat list of that day: one row per name with its AntCat taxon ID, classification, status, current valid name
and taxonomic history. Comparing two copies by taxon ID shows every name AntCat changed between them: respellings,
new combinations, changes of status.

- Written by: `src/org/calacademy/antweb/curate/speciesList/SpeciesListUploader.java` (`record`), only for a file
  that passed the completeness check.
- Listed in: table `worldants_upload` (file name, size, number of names before the load, result).
- Stored in: `web/upload/` of the application, which is a link to `/mnt/antweb/web/upload` on the storage mount
  (`docker/antweb/Dockerfile`). A deploy or a rebuilt container does not touch it.

## The policy

1. The files are kept indefinitely. They are not logs and not temporary files.
2. No routine clean-up may delete, move, compress in place or shorten them. `bin/clearDisk.py` (every night at 21:00,
   from `bin/admin.sh`) cleans only Tomcat's logs, last year's `web/log/bak` folder and the generated download files;
   it has no list that covers this folder, and it refuses any file named `*-worldants.txt` wherever it meets one.
   `tests/unit/test_antcat_archive_kept.py` fails if that ever changes.
3. Anyone adding a clean-up, a storage lifecycle rule or a migration of the storage mount checks this note first.
   Removing or thinning the archive is a decision for Brian (class 3), never a side effect.
4. A night whose AntCat file is incomplete keeps no copy and records no change (the import refuses the file).

## How to check for gaps

The dates in the file names should run without a break from the first copy to today. On the server:

```
ls /mnt/antweb/web/upload | grep -- '-worldants.txt$' | cut -c1-8 | sort -u | wc -l
ls /mnt/antweb/web/upload | grep -- '-worldants.txt$' | sort | sed -n '1p;$p'
du -ch /mnt/antweb/web/upload/*-worldants.txt | tail -1
```

A missing day is a day on which no AntCat file was loaded, or a copy that was removed. A change AntCat made on such a
day is still found by comparing the copies on both sides of the gap; only its date is less exact.

## Storage (to be filled from the read-only dry run of 2026-12-24)

| | |
|---|---|
| Copies on disk | to be filled |
| Oldest, newest | to be filled |
| Size in all | to be filled |
| Size of one copy | about 140 MB (the AntCat export of 15 August 2026) |
| Growth | one copy a night: about 4 GB a month, 50 GB a year, at today's size |
| Gaps (days with no copy) | to be filled |

If the storage ever has to shrink, the copies compress well (text with long repeated history fields); compressing is
a decision to take then, with a test that every tool reading the archive still reads it.

## Older sources, outside this archive

The AntCat export of 15 August 2026 kept by Brian; AntCat's own list of 427 respellings of 17 December 2026 (by taxon
ID); the database dumps under `/mnt/backup/db` (older `taxon` tables with AntCat IDs: daily for a week, monthly for
a year).
