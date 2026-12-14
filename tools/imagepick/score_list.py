"""Runs inside the throwaway scoring container (image_score_nightly.py): scores the images of a list (tab separated:
image id, specimen code, shot type, shot number) from a read-only image folder and writes one row each.

  python3 score_list.py list.tsv /images med out.tsv 2
"""
import csv
import sys
from concurrent.futures import ProcessPoolExecutor

import score_images as si

OUT = ["id", "code", "shot", "number"] + [f for f in si.FIELDS if f not in ("code", "shot")]


def one(args):
    root, size, (image_id, code, shot, number) = args
    row = si.measure_file(si.image_file(root, code, shot, number, size))
    row.update(id=image_id, code=code, shot=shot, number=number)
    return row


def main(listfile, root, size, outfile, workers):
    with open(listfile, newline="", encoding="utf-8") as f:
        items = [r for r in csv.reader(f, delimiter="\t") if len(r) == 4]
    with open(outfile, "w", newline="", encoding="utf-8") as out, ProcessPoolExecutor(max_workers=int(workers)) as pool:
        w = csv.DictWriter(out, fieldnames=OUT, delimiter="\t", extrasaction="ignore")
        w.writeheader()
        for row in pool.map(one, [(root, size, it) for it in items], chunksize=8):
            w.writerow(row)


if __name__ == "__main__":
    main(*sys.argv[1:6])
