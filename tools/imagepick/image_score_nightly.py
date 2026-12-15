#!/usr/bin/env python3
"""Nightly image scores (Brian Fisher, 2026-12-14: "for every image that is uploaded we score it; and over time we may
find a way to improve the scoring, little by little"). Plan: Claude Doc "Image scoring plan (9.6.0)".

Each night at 22:00 Pacific (cron file image-score.cron, installed by hand) this script:
  1. creates the table image_score if it is not there (one row per image: its measures, never anything else);
  2. reads the oldest images not yet scored (head, profile and dorsal; labels never), at most --limit (20,000);
  3. scores them in chunks of --chunk images in a throwaway container (python, Pillow and numpy; image tag
     antweb-imagescore, built from tools/imagepick/Dockerfile when missing) that sees the image folder read-only and
     reads the high JPEG (the medium one is too small to judge sharpness: see VERSION);
  4. writes each chunk's rows at once, so a run that is stopped keeps what it scored;
  5. stops at 00:45 (before the 01:00 database dump); started by hand it runs at most 4 hours and never between 04:30
     and 09:30 (the daily update and its morning);
  6. logs one line: logger -t image-score.
An image whose file is missing gets a row with file_exists 0 (it is not tried every night again); a broken file a row
with its error.

Nothing reads image_score yet: the suggestion of a specimen (search/Suggestion.java) does not change until the scores
are compared with Brian's picks (tools/imagepick/analyze.py) and he has seen the numbers.

  python3 image_score_nightly.py                  # the nightly run (production or staging: the project is found)
  python3 image_score_nightly.py --limit 1000     # a trial
  python3 image_score_nightly.py --check-sizes 1000   # medium against high on 1,000 images: prints how alike they rank

The database login is read from <project>/etc/db.properties and goes to docker through the environment (as in
tools/place). Stop: remove /etc/cron.d/antweb-image-score. Undo: drop table image_score. Tests:
tests/unit/test_image_score_nightly.py.
"""
import argparse
import csv
import datetime
import os
import subprocess
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), "place"))

# 2: the high JPEG. The medium one (version 1.0) ranked sharpness differently: on 500 head images of production
# (2026-12-15) rank correlation medium/high was 0.59 for lap_var and 0.79 for tenengrad (0.998 contrast, 0.997
# background), and the sharpest head of a species was the same specimen at both sizes in 63 of 115 species. Rows of an
# older version are scored again, oldest first, after the images never scored.
VERSION = "2"
IMAGE_TAG = "antweb-imagescore:1"
CONTAINER = "antweb_mysql_1"
IMAGES = "/mnt/antweb/images"

CREATE = """create table if not exists image_score (
  image_id int not null primary key,
  image_of_id varchar(128) not null,
  shot_type varchar(8) not null,
  shot_number int not null,
  file_exists tinyint not null,
  bytes int null,
  width int null,
  height int null,
  lap_var double null,
  tenengrad double null,
  contrast double null,
  bg_frac double null,
  error varchar(200) null,
  scorer_version varchar(20) not null,
  scored_at datetime not null,
  key image_score_code (image_of_id)
) default charset = utf8mb4"""

COLUMNS = ["image_id", "image_of_id", "shot_type", "shot_number", "file_exists", "bytes", "width", "height", "lap_var",
           "tenengrad", "contrast", "bg_frac", "error", "scorer_version", "scored_at"]


def candidates_sql(limit):
    """The oldest images not yet scored, then those scored by an older version: head, profile and dorsal views only
    (labels are never scored)."""
    return ("select i.id, hex(i.image_of_id), i.shot_type, i.shot_number from image i"
            " left join image_score s on s.image_id = i.id"
            " where (s.image_id is null or s.scorer_version <> " + quote(VERSION) + ")"
            " and i.shot_type in ('h', 'p', 'd') and i.image_of_id is not null"
            " order by s.image_id is not null, i.id limit " + str(int(limit)))


def quote(v):
    return "'" + str(v).replace("\\", "\\\\").replace("'", "\\'") + "'"


def num(v):
    return "null" if v in ("", None) else str(v)


def insert_statements(rows, version, batch=500):
    """Insert statements for scored rows (dicts: id, code, shot, number and score_images.FIELDS). A row scored again
    (by a newer version) replaces the old one."""
    out = []
    for i in range(0, len(rows), batch):
        values = []
        for r in rows[i:i + batch]:
            err = (r.get("error") or "")[:200]
            values.append("(" + ", ".join([
                str(int(r["id"])), quote(r["code"]), quote(r["shot"]), str(int(r["number"])), str(int(r["exists"] or 0)),
                num(r["bytes"]), num(r["width"]), num(r["height"]), num(r["lap_var"]), num(r["tenengrad"]),
                num(r["contrast"]), num(r["bg_frac"]), quote(err) if err else "null", quote(version), "now()"]) + ")")
        out.append("insert into image_score (" + ", ".join(COLUMNS) + ") values " + ", ".join(values)
                   + " on duplicate key update " + ", ".join(c + " = values(" + c + ")" for c in COLUMNS[1:]))
    return out


def stop_time(now):
    """When a run started at now must stop: 00:45 for the nightly run (before the 01:00 dump); a run started by hand
    in the day at most 4 hours, never into 04:30-09:30 (the daily update and its morning). None: do not start."""
    day = now.date()
    t = now.time()
    if datetime.time(4, 30) <= t < datetime.time(9, 30):
        return None
    if t >= datetime.time(21, 0):
        return datetime.datetime.combine(day + datetime.timedelta(days=1), datetime.time(0, 45))
    if t < datetime.time(0, 45):
        return datetime.datetime.combine(day, datetime.time(0, 45))
    end = now + datetime.timedelta(hours=4)
    if t < datetime.time(4, 30):
        return min(end, datetime.datetime.combine(day, datetime.time(4, 30)))
    return min(end, datetime.datetime.combine(day + datetime.timedelta(days=1), datetime.time(0, 45)))


def log(line):
    print(line, flush=True)
    try:
        subprocess.run(["logger", "-t", "image-score", line], check=False)
    except OSError:
        pass


def ensure_image():
    if subprocess.run(["docker", "image", "inspect", IMAGE_TAG], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0:
        return
    subprocess.run(["docker", "build", "-q", "-t", IMAGE_TAG, "-f", os.path.join(HERE, "Dockerfile"), HERE], check=True,
                   stdout=subprocess.DEVNULL)


def score_chunk(chunk, size, workers, images):
    """Scores the images of chunk ([id, code, shot, number]) in the throwaway container; returns score rows."""
    with tempfile.TemporaryDirectory() as tmp:
        with open(os.path.join(tmp, "list.tsv"), "w", newline="", encoding="utf-8") as f:
            w = csv.writer(f, delimiter="\t")
            for r in chunk:
                w.writerow(r)
        os.chmod(tmp, 0o777)
        cmd = ["nice", "-n", "15", "docker", "run", "--rm", "--network", "none", "--cpus", str(workers),
               "--memory", "1g", "-v", images + ":/images:ro", "-v", HERE + ":/tool:ro", "-v", tmp + ":/work",
               IMAGE_TAG, "python3", "/tool/score_list.py", "/work/list.tsv", "/images", size, "/work/out.tsv", str(workers)]
        subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL)
        with open(os.path.join(tmp, "out.tsv"), newline="", encoding="utf-8") as f:
            return list(csv.DictReader(f, delimiter="\t"))


def main(argv=None):
    import coordinate_country as cc
    from place_daily import write_sql
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--limit", type=int, default=20000)
    ap.add_argument("--chunk", type=int, default=1000)
    ap.add_argument("--workers", type=int, default=2)
    ap.add_argument("--size", default="high", choices=("med", "high"))
    ap.add_argument("--images", default=IMAGES)
    ap.add_argument("--project", default=None)
    ap.add_argument("--check-sizes", type=int, default=0, help="score N images at both sizes and print how alike they rank")
    a = ap.parse_args(argv)
    project = a.project or cc.default_project()
    started = datetime.datetime.now()
    stop = stop_time(started)
    if stop is None:
        log("image-score: not started (04:30-09:30 is the daily update's time)")
        return 0
    if not os.path.isdir(a.images):
        log("image-score: FAILED no image folder " + a.images)
        return 1
    ensure_image()
    write_sql(project, CONTAINER, [CREATE])
    if a.check_sizes:
        return check_sizes(project, cc, a)
    todo = [[r[0], cc.unhex(r[1]), r[2], r[3]] for r in cc.run_sql(project, candidates_sql(a.limit), CONTAINER)]
    done = missing = errors = 0
    for i in range(0, len(todo), a.chunk):
        if datetime.datetime.now() >= stop:
            break
        rows = score_chunk(todo[i:i + a.chunk], a.size, a.workers, a.images)
        write_sql(project, CONTAINER, insert_statements(rows, VERSION))
        done += len(rows)
        missing += sum(1 for r in rows if str(r["exists"]) == "0")
        errors += sum(1 for r in rows if r.get("error"))
    left = cc.run_sql(project, "select count(*) from image i left join image_score s on s.image_id = i.id"
                      " where (s.image_id is null or s.scorer_version <> " + quote(VERSION) + ") and i.shot_type in ('h', 'p', 'd')", CONTAINER)
    log("image-score: %d images scored (%d files missing, %d errors) in %d min; %s images left to score"
        % (done, missing, errors, (time.time() - started.timestamp()) // 60, left[0][0] if left else "?"))
    return 0


def spearman(x, y):
    def ranks(v):
        order = sorted(range(len(v)), key=lambda i: v[i])
        r = [0.0] * len(v)
        for k, i in enumerate(order):
            r[i] = float(k)
        return r
    rx, ry = ranks(x), ranks(y)
    n = len(x)
    if n < 3:
        return float("nan")
    mx, my = sum(rx) / n, sum(ry) / n
    cov = sum((a - mx) * (b - my) for a, b in zip(rx, ry))
    vx = sum((a - mx) ** 2 for a in rx) ** 0.5
    vy = sum((b - my) ** 2 for b in ry) ** 0.5
    return cov / (vx * vy) if vx and vy else float("nan")


def check_sizes(project, cc, a):
    """Medium against high on the first N head images of species with several imaged specimens: rank correlation of
    each measure, and how often the sharpest head of a species is the same specimen at both sizes."""
    rows = cc.run_sql(project, "select i.id, hex(i.image_of_id), i.shot_type, i.shot_number, hex(sp.taxon_name)"
                      " from image i join specimen sp on sp.code = i.image_of_id"
                      " where i.shot_type = 'h' and i.shot_number = 1 and sp.taxon_name in (select taxon_name from"
                      " (select sp2.taxon_name from specimen sp2 join image i2 on i2.image_of_id = sp2.code and i2.shot_type = 'h'"
                      " group by sp2.taxon_name having count(*) between 3 and 30 order by rand(7) limit 300) t)"
                      " order by i.id limit " + str(a.check_sizes), CONTAINER)
    todo = [[r[0], cc.unhex(r[1]), r[2], r[3]] for r in rows]
    taxon = {r[0]: cc.unhex(r[4]) for r in rows}
    med = {r["id"]: r for r in score_chunk(todo, "med", a.workers, a.images)}
    high = {r["id"]: r for r in score_chunk(todo, "high", a.workers, a.images)}
    ids = [i for i in med if i in high and med[i]["lap_var"] and high[i]["lap_var"]]
    for m in ("lap_var", "tenengrad", "contrast", "bg_frac"):
        print("%-10s rank correlation medium/high: %.3f" % (m, spearman([float(med[i][m]) for i in ids], [float(high[i][m]) for i in ids])))
    same = total = 0
    groups = {}
    for i in ids:
        groups.setdefault(taxon[i], []).append(i)
    for t, g in groups.items():
        if len(g) < 2:
            continue
        total += 1
        same += max(g, key=lambda i: float(med[i]["lap_var"])) == max(g, key=lambda i: float(high[i]["lap_var"]))
    print("sharpest head the same specimen at both sizes: %d of %d species (%d images compared)" % (same, total, len(ids)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
