#!/usr/bin/env bash
# Usage: sh db-daily-dump.sh [dbname]
#
# Backup all databases
#
# Assumes that /data/antweb/backup/db/daily is world writable

[ -n "$BASH_VERSION" ] || exec bash "$0" "$@"   # also when started as "sh script": pipefail needs bash
set -o pipefail   # a mysqldump that fails part way fails the whole pipeline (not only gzip's status)

date=$(date +"%Y-%m-%d")

# One line for the app's hourly mount check (MountCheck, 2026-10-24): "ok <time> <bytes> <file>" or
# "failed <time> <reason>", in the web log folder (host logs/web = the container's web/log; not served).
# The app cannot read /mnt/backup itself (the rclone mount is root-only), so it reads this line instead,
# and a line older than 26 hours means the dump did not run.
statusfile="$(cd "$(dirname "$0")/.." && pwd)/logs/web/db-dump-status.txt"
# The folder belongs to the container's tomcat user: written through a new file of a unique name (mktemp creates it,
# never opening a file or link someone put there) and renamed over the status file (a link there is replaced, not
# followed), so this root script never writes through a link planted in that folder (2026-11-02).
status() { status_to "$statusfile" "$@"; }
status_to() {
  local file="$1"
  [ -d "$(dirname "$file")" ] || return 0
  local tmp
  tmp=$(mktemp "$(dirname "$file")/.db-dump-status.XXXXXX") || return 0
  echo "$2 $(date '+%Y-%m-%dT%H:%M:%S%z') $3" > "$tmp" && chmod 644 "$tmp" && mv -fT "$tmp" "$file" || rm -f "$tmp"
}

# The monthly dump (2026-12-18). It ran from cron in the AntWeb container (bin/db-monthly-dump.sh) and failed unseen
# from November 2026 on: over the network the MySQL user may not read the function initCap. Now this script, which
# reads the database inside the MySQL container, copies tonight's good dump to monthly/ when the newest monthly dump is
# over 27 days old, keeps a year of them, and writes db-monthly-status.txt every night ("ok <time> <newest file>" or
# "failed <time> <reason>"); the app's hourly MountCheck alerts when it is not ok or over 26 hours old.
# Test: tests/unit/test_monthly_dump.py.
monthlystatusfile="$(dirname "$statusfile")/db-monthly-status.txt"
monthly_copy() {
  local mdir="$rootbackupdir/monthly" newest
  if [ ! -d "$mdir" ]; then status_to "$monthlystatusfile" failed "$mdir is missing"; return 0; fi
  newest=$(find "$mdir" -maxdepth 1 -type f -name "*.sql.gz" -mtime -27 | sort | tail -n 1)
  if [ -z "$newest" ]; then
    if cp "$datedBackupFile" "$mdir/$date.sql.gz.tmp" && mv -f "$mdir/$date.sql.gz.tmp" "$mdir/$date.sql.gz"; then
      newest="$mdir/$date.sql.gz"
      echo "Monthly dump written: $newest"
    else
      rm -f "$mdir/$date.sql.gz.tmp"
      status_to "$monthlystatusfile" failed "could not copy $datedBackupFile to $mdir"
      return 0
    fi
  fi
  # keep monthly dumps for a year
  find "$mdir" -mindepth 1 -maxdepth 1 -mtime +365 -type f -name "*.sql.gz" -delete
  status_to "$monthlystatusfile" ok "$newest"
}

# The dump holds every login's email and password hash: readable by root only while it is written (2026-11-02:
# /tmp/<date>.sql.gz was world-readable, under a name anyone could guess).
umask 077

dbname="ant"
if [ $1 ]; then
  dbname="$1"
fi

dbuser="antweb"
# MySQL login from the server-only etc/db.properties (never in git).
dbconf=""
for f in /antweb/deploy/etc/db.properties "$(dirname "$0")/../etc/db.properties" /root/antweb/etc/db.properties; do
  [ -f "$f" ] && dbconf="$f" && break
done
[ -n "$dbconf" ] || { echo "db.properties not found" >&2; status failed "db.properties not found"; exit 1; }
MYSQL_PWD=$(sed -n 's/^password=//p' "$dbconf")
export MYSQL_PWD
rootbackupdir="${ANTWEB_DUMP_ROOT:-/mnt/backup/db}"   # the variable only for tests/unit/test_dump_status.py
backupdir="$rootbackupdir/daily"

curBak="$rootbackupdir"/"$dbname"-currentDump.sql.gz
tempfile=""
datedBackupFile=$backupdir/"$date".sql.gz

if [ -d $backupdir ]; then
  tempfile=$(mktemp "${ANTWEB_DUMP_TMP:-/tmp}/daily-dump.XXXXXX") || { status failed "no temporary file"; exit 1; }
  # --single-transaction: one consistent snapshot of all tables (the nightly or an upload may be writing).
  if ! docker exec -e MYSQL_PWD antweb_mysql_1 mysqldump -u $dbuser --routines --single-transaction --quick --skip-lock-tables --no-tablespaces --default-character-set=utf8mb4 --databases "$dbname" | tail -n +2 | gzip -c -9 > "$tempfile"; then
    echo "Error: mysqldump failed $(date). Exiting." >> "$backupdir"/error.log
    rm -f "$tempfile"
    status failed "mysqldump failed"
    exit 1
  fi

  # Check if the tempfile is missing, zero-length, or less than 1K
  if [ ! -f "$tempfile" ] || [ ! -s "$tempfile" ] || [ $(stat -c %s "$tempfile") -lt 1024 ]; then
    echo "Error: The backup file is either missing, zero-length, or less than 1K. Exiting." >> "$backupdir"/error.log
    rm -f "$tempfile"
    status failed "the dump is missing or under 1 KB"
    exit 1
  fi

  # A complete dump: a valid gzip whose last line is mysqldump's "-- Dump completed" (a cut-off one is not).
  if ! gzip -t "$tempfile" 2>/dev/null || ! gzip -dc "$tempfile" | tail -n 1 | grep -q '^-- Dump completed'; then
    echo "Error: The backup file is incomplete (no 'Dump completed' line). Exiting." >> "$backupdir"/error.log
    rm -f "$tempfile"
    status failed "the dump is incomplete (no Dump completed line)"
    exit 1
  fi
  
  if ! mv "$tempfile" "$datedBackupFile"; then
    status failed "could not write $datedBackupFile"
    exit 1
  fi
  echo "Copying $datedBackupFile to $curBak"
  if ! { cp "$datedBackupFile" "$curBak.tmp" && mv -f "$curBak.tmp" "$curBak"; }; then
    rm -f "$curBak.tmp"
    status failed "could not write $curBak"
    exit 1
  fi
  status ok "$(stat -c %s "$datedBackupFile") $datedBackupFile"

  # Remove backups after a week (only after a good dump: failed nights never delete the older dumps)
  find "$backupdir" -mindepth 1 -mtime +7 -type f -name "*.sql.gz" -delete
  monthly_copy
else
  status failed "$backupdir is missing (/mnt/backup not mounted?)"
  status_to "$monthlystatusfile" failed "no daily dump tonight ($backupdir is missing)"
fi
