#!/usr/bin/env python3
"""Image quality measures for choosing a specimen to show for a species (Brian Fisher, 2026-12-13: "in 90% of the
cases, the script will pick a good enough image on the fly and always adjust based on what was uploaded").

Read-only. For every specimen code in the candidate file (one row per specimen; columns code, taxon_name, caste,
is_type, artist, picked, as written by candidates.sql), reads the head, profile and dorsal images (shot number 1, the
"high" JPEG AntWeb serves) from the image folder and writes one row per image with measures that can be compared
across specimens:

  bytes        file size of the high JPEG
  width/height pixel size of the high JPEG
  lap_var      sharpness: variance of the Laplacian of the grey image scaled to 1024 px on its long side
  tenengrad    sharpness: mean squared Sobel gradient at the same scale
  contrast     standard deviation of grey values (washed-out or dark images score low)
  bg_frac      share of pixels close to the image's border colour (large = the ant is small in the frame)
  software, make, model  EXIF fields when present (stacking software, camera)

Nothing is written anywhere but the output file. Typical run on the staging server, in a throwaway container that
mounts the image folder read-only (see README.md):

  python3 score_images.py --candidates candidates.tsv --images /images --out scores.tsv --workers 4
"""
import argparse
import csv
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import ExifTags, Image

SHOTS = ("h", "p", "d")
LONG_SIDE = 1024
EXIF_NAMES = {v: k for k, v in ExifTags.TAGS.items()}
FIELDS = ["code", "shot", "exists", "bytes", "width", "height", "lap_var", "tenengrad", "contrast", "bg_frac",
          "software", "make", "model", "error"]


def image_path(root, code, shot):
    return image_file(root, code, shot, 1, "high")


def image_file(root, code, shot, number, size):
    """The JPEG AntWeb serves for this image: size "high" (full size) or "med" (what pages show)."""
    return os.path.join(root, code, f"{code}_{shot}_{number}_{size}.jpg")


def grey_scaled(img):
    g = img.convert("L")
    w, h = g.size
    s = LONG_SIDE / max(w, h)
    if s < 1:
        g = g.resize((max(1, round(w * s)), max(1, round(h * s))), Image.BILINEAR)
    return np.asarray(g, dtype=np.float32)


def laplacian_var(a):
    lap = -4 * a[1:-1, 1:-1] + a[:-2, 1:-1] + a[2:, 1:-1] + a[1:-1, :-2] + a[1:-1, 2:]
    return float(lap.var())


def tenengrad(a):
    gx = (a[:-2, 2:] + 2 * a[1:-1, 2:] + a[2:, 2:]) - (a[:-2, :-2] + 2 * a[1:-1, :-2] + a[2:, :-2])
    gy = (a[2:, :-2] + 2 * a[2:, 1:-1] + a[2:, 2:]) - (a[:-2, :-2] + 2 * a[:-2, 1:-1] + a[:-2, 2:])
    return float(np.mean(gx * gx + gy * gy))


def background_fraction(a, tol=12.0):
    border = np.concatenate([a[0, :], a[-1, :], a[:, 0], a[:, -1]])
    bg = float(np.median(border))
    return float(np.mean(np.abs(a - bg) <= tol))


def exif_fields(img):
    try:
        ex = img.getexif()
    except Exception:
        return "", "", ""
    def get(name):
        v = ex.get(EXIF_NAMES.get(name, -1), "")
        return str(v).strip().replace("\t", " ").replace("\n", " ")[:80] if v else ""
    return get("Software"), get("Make"), get("Model")


def measure(args):
    root, code, shot = args
    row = measure_file(image_path(root, code, shot))
    row.update(code=code, shot=shot)
    return row


def measure_file(p):
    """The measures of one image file (FIELDS but code and shot); exists 0 when there is no such file."""
    row = {k: "" for k in FIELDS}
    row.update(exists=0)
    try:
        if not os.path.exists(p):
            return row
        row["exists"] = 1
        row["bytes"] = os.path.getsize(p)
        with Image.open(p) as img:
            row["width"], row["height"] = img.size
            row["software"], row["make"], row["model"] = exif_fields(img)
            a = grey_scaled(img)
        row["lap_var"] = round(laplacian_var(a), 2)
        row["tenengrad"] = round(tenengrad(a), 2)
        row["contrast"] = round(float(a.std()), 2)
        row["bg_frac"] = round(background_fraction(a), 4)
    except Exception as e:  # a broken file is a measure too: report it, go on
        row["error"] = type(e).__name__ + ": " + str(e)[:120]
    return row


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--candidates", required=True)
    ap.add_argument("--images", required=True, help="the folder holding <code>/<code>_<shot>_1_high.jpg")
    ap.add_argument("--out", required=True)
    ap.add_argument("--workers", type=int, default=4)
    ap.add_argument("--limit", type=int, default=0, help="first N specimens only (a trial run)")
    a = ap.parse_args(argv)
    # the database export is not always UTF-8 (photographer names such as "Zürich" come out as Latin-1): read the
    # codes only, replacing what cannot be decoded
    with open(a.candidates, newline="", encoding="utf-8", errors="replace") as f:
        codes = sorted({r["code"] for r in csv.DictReader(f, delimiter="\t") if r.get("code")})
    if a.limit:
        codes = codes[:a.limit]
    jobs = [(a.images, c, s) for c in codes for s in SHOTS]
    done = 0
    with open(a.out, "w", newline="") as out, ProcessPoolExecutor(max_workers=a.workers) as pool:
        w = csv.DictWriter(out, fieldnames=FIELDS, delimiter="\t")
        w.writeheader()
        for row in pool.map(measure, jobs, chunksize=16):
            w.writerow(row)
            done += 1
            if done % 2000 == 0:
                print(f"{done} of {len(jobs)} images", file=sys.stderr, flush=True)
    print(f"done: {len(codes)} specimens, {len(jobs)} images, written to {a.out}", file=sys.stderr)


if __name__ == "__main__":
    main()
