"""Nightly image scores (Brian Fisher, 2026-12-14: "for every image that is uploaded we score it; and over time we may
find a way to improve the scoring, little by little"; yes to 20,000 images a night from 22:00 Pacific, medium files).
The pure parts of tools/imagepick/image_score_nightly.py: which images it picks, the rows it writes, when it stops."""
import datetime
import os
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "imagepick"))
import image_score_nightly as n  # noqa: E402


def test_candidates_are_unscored_ant_views_oldest_first():
    sql = n.candidates_sql(20000)
    assert "left join image_score s on s.image_id = i.id" in sql and "s.image_id is null" in sql
    assert "i.shot_type in ('h', 'p', 'd')" in sql, "labels are never scored"
    # rows of an older version are scored again, after the images never scored (2026-12-15: medium files to high)
    assert "s.scorer_version <> '%s'" % n.VERSION in sql and n.VERSION != "1.0"
    assert sql.rstrip().endswith("order by s.image_id is not null, i.id limit 20000")


def test_rows_are_written_with_nulls_and_quotes():
    rows = [{"id": "7", "code": "casent0001", "shot": "h", "number": "1", "exists": 1, "bytes": 1200, "width": 800,
             "height": 600, "lap_var": 12.5, "tenengrad": 340.0, "contrast": 41.2, "bg_frac": 0.61, "error": ""},
            {"id": "8", "code": "o'brien1", "shot": "p", "number": "2", "exists": 0, "bytes": "", "width": "",
             "height": "", "lap_var": "", "tenengrad": "", "contrast": "", "bg_frac": "", "error": ""}]
    sql = n.insert_statements(rows, "1.0", batch=1)
    assert len(sql) == 2
    assert sql[0].startswith("insert into image_score (image_id, image_of_id, shot_type, shot_number, file_exists")
    assert "(7, 'casent0001', 'h', 1, 1, 1200, 800, 600, 12.5, 340.0, 41.2, 0.61, null, '1.0', now())" in sql[0]
    assert "'o\\'brien1'" in sql[1] and "(8, 'o\\'brien1', 'p', 2, 0, null, null, null, null, null, null, null, null" in sql[1]
    assert "on duplicate key update image_of_id = values(image_of_id)" in sql[0] and "scorer_version = values(scorer_version)" in sql[0], \
        "a row scored again by a newer version replaces the old one"


def test_it_stops_at_00_45_and_never_runs_into_the_daily_update():
    t = datetime.datetime(2026, 12, 14, 22, 0)
    assert n.stop_time(t) == datetime.datetime(2026, 12, 15, 0, 45)
    assert n.stop_time(datetime.datetime(2026, 12, 15, 0, 30)) == datetime.datetime(2026, 12, 15, 0, 45)
    # started by hand in the day: at most 4 hours, and never into 04:30-09:30 (the daily update and its morning)
    assert n.stop_time(datetime.datetime(2026, 12, 15, 11, 0)) == datetime.datetime(2026, 12, 15, 15, 0)
    assert n.stop_time(datetime.datetime(2026, 12, 15, 2, 0)) == datetime.datetime(2026, 12, 15, 4, 30)
    assert n.stop_time(datetime.datetime(2026, 12, 15, 5, 0)) is None


def test_the_medium_file_is_scored_and_a_sharp_image_beats_a_blurred_one():
    # Pillow and numpy are only in the scoring container and in the Tests step that installs them
    try:
        from PIL import Image, ImageDraw, ImageFilter
        import score_images as si
    except ImportError:
        print("skipped (no Pillow or numpy here): the medium file test")
        return
    with tempfile.TemporaryDirectory() as root:
        for code, blur in (("sharp1", 0), ("blur1", 6)):
            os.makedirs(os.path.join(root, code))
            img = Image.new("RGB", (900, 700), (235, 235, 235))
            d = ImageDraw.Draw(img)
            for i in range(0, 400, 10):
                d.line([(250 + i, 150), (250 + i, 550)], fill=(40, 30, 20), width=3)
            if blur:
                img = img.filter(ImageFilter.GaussianBlur(blur))
            img.save(si.image_file(root, code, "h", 1, "med"), quality=90)
        assert si.image_file(root, "sharp1", "h", 1, "med").endswith("sharp1/sharp1_h_1_med.jpg")
        sharp = si.measure_file(si.image_file(root, "sharp1", "h", 1, "med"))
        blur = si.measure_file(si.image_file(root, "blur1", "h", 1, "med"))
        assert sharp["exists"] == 1 and sharp["lap_var"] > 5 * blur["lap_var"]
        assert si.measure_file(si.image_file(root, "sharp1", "p", 1, "med"))["exists"] == 0


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
    print("image score nightly: OK")
