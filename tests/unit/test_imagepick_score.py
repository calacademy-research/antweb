"""Image auto-pick study (Brian Fisher, 2026-12-13): the measures of tools/imagepick/score_images.py rank a sharp image
above a blurred copy of it, a missing file is reported as missing, and a broken file as an error, never a crash."""
import os
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "imagepick"))
import score_images as si  # noqa: E402


def ant_like(path, blur=0):
    img = Image.new("RGB", (1600, 1200), (235, 235, 235))
    d = ImageDraw.Draw(img)
    for i in range(0, 600, 12):  # fine texture: sculpture on the cuticle
        d.line([(500 + i, 300), (500 + i, 900)], fill=(40, 30, 20), width=3)
    d.ellipse([450, 250, 1150, 950], outline=(20, 15, 10), width=6)
    if blur:
        img = img.filter(ImageFilter.GaussianBlur(blur))
    img.save(path, quality=90)


def test_sharp_beats_blurred_missing_and_broken_files():
    with tempfile.TemporaryDirectory() as root:
        for code, blur in (("sharp1", 0), ("blur1", 6)):
            os.makedirs(os.path.join(root, code))
            ant_like(si.image_path(root, code, "h"), blur)
        os.makedirs(os.path.join(root, "broken1"))
        with open(si.image_path(root, "broken1", "h"), "wb") as f:
            f.write(b"not a jpeg")
        sharp = si.measure((root, "sharp1", "h"))
        blur = si.measure((root, "blur1", "h"))
        assert sharp["exists"] == 1 and blur["exists"] == 1
        assert sharp["lap_var"] > 5 * blur["lap_var"], (sharp["lap_var"], blur["lap_var"])
        assert sharp["tenengrad"] > blur["tenengrad"]
        assert 0 < sharp["bg_frac"] < 1 and (sharp["width"], sharp["height"]) == (1600, 1200)
        missing = si.measure((root, "sharp1", "d"))
        assert missing["exists"] == 0 and missing["error"] == ""
        broken = si.measure((root, "broken1", "h"))
        assert broken["exists"] == 1 and broken["error"], broken


def test_whole_run_writes_one_row_per_image():
    with tempfile.TemporaryDirectory() as root:
        os.makedirs(os.path.join(root, "sharp1"))
        ant_like(si.image_path(root, "sharp1", "p"))
        cand = os.path.join(root, "c.tsv")
        with open(cand, "w") as f:
            f.write("code\ttaxon_name\tcaste\tis_type\tartist\tupload_date\tpicked\n")
            f.write("sharp1\tmyrmicinaex y\tworker\t0\tA\t2020-01-01\t1\n")
        with open(cand, "ab") as f:  # a Latin-1 photographer name, as the database export gives (2026-12-13)
            f.write("sharp2\tmyrmicinaex y\tworker\t0\tETH Z\xfcrich\t2020-01-01\t0\n".encode("latin-1"))
        out = os.path.join(root, "s.tsv")
        si.main(["--candidates", cand, "--images", root, "--out", out, "--workers", "1"])
        rows = open(out).read().strip().split("\n")
        assert len(rows) == 1 + 6, rows  # header, then h, p, d of the two specimens
        assert rows[0].split("\t") == si.FIELDS


if __name__ == "__main__":
    test_sharp_beats_blurred_missing_and_broken_files()
    test_whole_run_writes_one_row_per_image()
    print("ok")
