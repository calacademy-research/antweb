#!/usr/bin/env python3
"""adm1_boxes_gadm.py: the bounding boxes of adm1s from GADM's level 1 outlines, as SQL to run by hand.

Why: Brian Fisher, 2026-12-07: "bounding boxes from the GADM outlines (many current ones are too small)". Since
2026-12-06 the adm1 of nine countries is GADM level 1 (uk_adm1_hierarchy.sql, be_/fj_/six_adm1_gadm_level1.sql; Serbia
since rs_adm1_gadm_level1.sql). The
boxes of the new adm1s were made from the boxes of their units (adm1_boxes_from_units.sql), but many units' boxes are
a geocoded point, so such a box is too small or missing (Kosovo, Lithuania, Malta, Slovenia: mostly none). The upload
report tells a curator that a specimen's coordinates are outside its adm1 by this box, and the daily bounding box
check lists an adm1 whose box does not fit its own specimens.

What it does: for each country it reads GADM 4.1 level 1 (one file a country from geodata.ucdavis.edu; kept in
--cache, never in the repository: GADM's licence does not allow redistribution), finds the outline of each AntWeb
adm1 by name, and prints SQL that writes bounding_box_fixed (left, bottom, right, top; the upload reads it before
bounding_box) with a margin of 0.01 degrees (about 1 km: a specimen on the coast). Nothing is printed while an adm1
of a country has no outline (the names are listed instead). An outline across the date line gets no box. Written
for seven countries (DEFAULT_COUNTRIES); the United Kingdom and Fiji keep AntWeb's own boxes unless --countries
names them.

    python3 tools/place/adm1_boxes_gadm.py --names                 the GADM names of every country (to check a match)
    python3 tools/place/adm1_boxes_gadm.py --units SRB             GADM's level 2 units of a country with their level 1
    python3 tools/place/adm1_boxes_gadm.py > /root/adm1_boxes_gadm.sql
    then: the SQL file on staging, reload the places, and after the checks the same on production.

The SQL holds names with letters outside ASCII: run it with mysql --default-character-set=utf8mb4.
tests/unit/test_adm1_boxes_gadm.py tests it without the network.
"""
import argparse
import datetime
import io
import json
import os
import re
import sys
import unicodedata
import urllib.request
import zipfile

GADM_URL = "https://geodata.ucdavis.edu/gadm/gadm4.1/json/gadm41_{iso}_{level}.json.zip"
ISO = {"United Kingdom": "GBR", "Belgium": "BEL", "Fiji": "FJI", "Azerbaijan": "AZE", "Kosovo": "XKO", "Latvia": "LVA",
       "Lithuania": "LTU", "Malta": "MLT", "Slovenia": "SVN", "Serbia": "SRB"}

# AntWeb's valid adm1s of the nine countries (the files that made them; test_the_adm1s_are_those_of_the_files...).
ADM1S = {
    "United Kingdom": ["England", "Northern Ireland", "Scotland", "Wales"],
    "Belgium": ["Région de Bruxelles-Capitale", "Région wallonne", "Vlaams Gewest"],
    "Fiji": ["Central", "Eastern", "Northern", "Rotuma", "Western"],
    "Azerbaijan": ["Absheron", "Aran", "Daglig-Shirvan", "Ganja-Qazakh", "Kalbajar-Lachin", "Lankaran", "Nakhchivan",
                   "Quba-Khachmaz", "Shaki-Zaqatala", "Yukhari-Karabakh"],
    "Kosovo": ["Gnjilane", "Kosovska Mitrovica", "Pećki", "Pristina", "Prizren", "Uroševac", "Đakovica"],
    "Latvia": ["Kurzeme", "Latgale", "Rīga", "Vidzeme", "Zemgale"],
    "Lithuania": ["Alytaus apskritis", "Kauno apskritis", "Klaipėdos apskritis", "Marijampolės apskritis",
                  "Panevėžio apskritis", "Šiaulių apskritis", "Tauragės apskritis", "Telšių apskritis", "Utenos apskritis",
                  "Vilniaus apskritis"],
    "Malta": ["Għawdex", "Nofsinhar", "Tramuntana", "Xlokk", "Ċentrali"],
    "Slovenia": ["Gorenjska", "Goriška", "Jugovzhodna Slovenija", "Koroška", "Notranjsko-kraška", "Obalno-kraška",
                 "Osrednjeslovenska", "Podravska", "Pomurska", "Savinjska", "Spodnjeposavska", "Zasavska"],
    # rs_adm1_gadm_level1.sql (2026-12-07); not in DEFAULT_COUNTRIES: --countries Serbia, after that file has run
    "Serbia": ["Beograd", "Borski okrug", "Braničevski okrug", "Jablanički okrug", "Južnobanatski okrug", "Južnobački okrug",
               "Kolubarski okrug", "Mačvanski okrug", "Moravički okrug", "Nišavski okrug", "Pirotski okrug", "Podunavski okrug",
               "Pomoravski okrug", "Pčinjski okrug", "Rasinski okrug", "Raški okrug", "Severnobanatski okrug", "Severnobački okrug",
               "Srednjebanatski okrug", "Sremski okrug", "Toplički okrug", "Zaječarski okrug", "Zapadnobački okrug",
               "Zlatiborski okrug", "Šumadijski okrug"],
}

# Other names GADM may write for an AntWeb adm1 (AntWeb writes Belgium's regions as ISO 3166-2 does).
OTHER_NAMES = {
    ("Belgium", "Région de Bruxelles-Capitale"): ["Bruxelles", "Brussels", "Brussel"],
    ("Belgium", "Région wallonne"): ["Wallonie", "Wallonia"],
    ("Belgium", "Vlaams Gewest"): ["Vlaanderen", "Flanders"],
    # GADM 4.1 writes these two counties by their town (the other eight in the genitive, as ISO does)
    ("Lithuania", "Šiaulių apskritis"): ["Šiauliai"],
    ("Lithuania", "Telšių apskritis"): ["Telšiai"],
    ("Serbia", "Beograd"): ["GradBeograd"],     # GADM: "Južno-Banatski", "GradBeograd"; AntWeb as ISO: "Južnobanatski okrug"
}

# The countries written without --countries: the seven whose adm1 boxes came from their units' boxes or are missing.
# The United Kingdom's four nations and Fiji's divisions have boxes of their own that fit their specimens (the daily
# bounding box check lists none); GADM 4.1 gives England no name (two unnamed outlines), and two of Fiji's divisions
# lie across the date line.
DEFAULT_COUNTRIES = ["Azerbaijan", "Belgium", "Kosovo", "Latvia", "Lithuania", "Malta", "Slovenia"]

LETTERS = str.maketrans({"đ": "d", "Đ": "d", "ħ": "h", "Ħ": "h", "ı": "i", "ə": "a", "Ə": "a", "ł": "l", "Ł": "l", "ø": "o", "Ø": "o"})
UNIT_WORDS = re.compile(r"\b(apskritis|okrug|county|region|division)\b")


def key(name):
    """A name for comparing: no accents, no case, no spaces or signs, without the word for the kind of unit."""
    text = unicodedata.normalize("NFKD", (name or "").translate(LETTERS))
    text = "".join(c for c in text if not unicodedata.combining(c)).lower()
    return re.sub(r"[^a-z0-9]+", "", UNIT_WORDS.sub(" ", text))


def box(geometry):
    """(left, bottom, right, top) of a Polygon or MultiPolygon: every part counts."""
    xs, ys = [], []

    def walk(part):
        if part and isinstance(part[0], (int, float)):
            xs.append(part[0])
            ys.append(part[1])
        else:
            for p in part:
                walk(p)
    walk(geometry["coordinates"])
    return (min(xs), min(ys), max(xs), max(ys))


def crosses_date_line(b):
    """An outline on both sides of 180 degrees: its smallest and largest longitude are more than half the world apart."""
    return b[2] - b[0] > 180


def names_of(feature):
    p = feature.get("properties") or {}
    names = [p.get("NAME_1")]
    for field in ("VARNAME_1", "NL_NAME_1"):
        names += [n for n in (p.get(field) or "").split("|")]
    return [n.strip() for n in names if n and n.strip() and n.strip() != "NA"]


def match(country, features):
    """({adm1: box}, [adm1s without an outline]) for a country: an adm1 is the outline one of whose names (GADM's
    name, its other names, its local name) compares equal to the adm1's name or one of OTHER_NAMES. An outline is
    used once; an adm1 whose name fits two outlines is left without one."""
    by_key = {}
    for f in features:
        for n in names_of(f):
            by_key.setdefault(key(n), []).append(f)
    found, missing, used = {}, [], set()
    for adm1 in ADM1S[country]:
        hits = []
        for name in [adm1] + OTHER_NAMES.get((country, adm1), []):
            for f in by_key.get(key(name), []):
                if id(f) not in [id(h) for h in hits]:
                    hits.append(f)
        if len(hits) == 1 and id(hits[0]) not in used:
            used.add(id(hits[0]))
            found[adm1] = box(hits[0]["geometry"])
        else:
            missing.append(adm1)
    return found, missing


def quote(text):
    return "'" + text.replace("\\", "\\\\").replace("'", "''") + "'"


def sql(boxes, date, margin=0.01):
    """The SQL for {country: {adm1: box}}: backup, one update a box (margin added), checks, rollback."""
    backup = "place_adm1_box_bak_" + date
    countries = ", ".join(quote(c) for c in sorted(boxes))
    out = ["-- adm1_boxes_gadm.sql, made by tools/place/adm1_boxes_gadm.py on " + date + ": bounding_box_fixed of adm1s from",
           "-- GADM 4.1 level 1 outlines (margin " + str(margin) + " degrees). Run once, on staging and then on production,",
           "-- with mysql --default-character-set=utf8mb4; then reload the places.",
           "set names utf8mb4;",
           "",
           "-- 1. Backup (the rollback at the end reads it).",
           "create table " + backup + " as select id, parent, name, bounding_box, bounding_box_fixed from geolocale"
           " where georank='adm1' and is_valid=1 and parent in (" + countries + ");",
           "",
           "-- 2. The boxes: left, bottom, right, top."]
    skipped = []
    for country in sorted(boxes):
        for adm1 in sorted(boxes[country]):
            b = boxes[country][adm1]
            if crosses_date_line(b):
                skipped.append(country + ": " + adm1)
                continue
            text = "%.6f, %.6f, %.6f, %.6f" % (b[0] - margin, b[1] - margin, b[2] + margin, b[3] + margin)
            out.append("update geolocale set bounding_box_fixed='" + text + "' where georank='adm1' and is_valid=1 and parent="
                       + quote(country) + " and binary name = binary " + quote(adm1) + ";")
    for name in skipped:
        out.append("-- no box written, the outline lies across the date line (the row keeps its box): " + name)
    out += ["",
            "-- 3. Check: every adm1 with the box it had and the box it has now. Expected: each new box lies inside its",
            "--    country and is no smaller than the old one where the old one came from the units.",
            "select g.parent, g.name, b.bounding_box_fixed as box_before, g.bounding_box_fixed as box_now from geolocale g join "
            + backup + " b on b.id=g.id order by g.parent, g.name;",
            "",
            "-- Rollback (then reload the places):",
            "-- update geolocale g join " + backup + " b on b.id=g.id set g.bounding_box_fixed=b.bounding_box_fixed;",
            "-- drop table " + backup + ";"]
    return "\n".join(out) + "\n"


def build(fetch, date, countries=None, margin=0.01):
    """(sql or None, problems): fetch(iso) gives the level 1 features of a country. No SQL while an adm1 of any
    country has no outline: the problems name it and the names GADM has."""
    boxes, problems = {}, []
    for country in countries or DEFAULT_COUNTRIES:
        features = fetch(ISO[country])
        found, missing = match(country, features)
        if missing:
            problems.append(country + ": no single outline for " + ", ".join(missing) + ". GADM has: "
                            + "; ".join(sorted(" / ".join(names_of(f)) for f in features)))
        boxes[country] = found
    return (None if problems else sql(boxes, date, margin)), problems


def unit_lines(features):
    """GADM's level 2 units, one line each: level 1 name, unit name, its other names, its kind; tab-separated, sorted."""
    def clean(value):
        return "" if value in (None, "NA") else str(value).strip()
    lines = []
    for f in features:
        p = f.get("properties") or {}
        lines.append("\t".join(clean(p.get(k)) for k in ("NAME_1", "NAME_2", "VARNAME_2", "TYPE_2")))
    return sorted(lines)


def fetch_gadm(iso, cache, level=1):
    """The features of a country at a level from the cache, or from GADM (then kept in the cache)."""
    path = os.path.join(cache, "gadm41_" + iso + "_" + str(level) + ".json")
    if not os.path.exists(path):
        os.makedirs(cache, exist_ok=True)
        with urllib.request.urlopen(GADM_URL.format(iso=iso, level=level), timeout=120) as answer:
            data = answer.read()
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            inner = [n for n in z.namelist() if n.endswith(".json")]
            if len(inner) != 1:
                raise SystemExit("GADM file of " + iso + ": expected one .json inside, found " + str(z.namelist()))
            with open(path, "wb") as f:
                f.write(z.read(inner[0]))
    with open(path, encoding="utf-8") as f:
        return json.load(f)["features"]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--cache", default="/root/gadm-cache", help="where the GADM files are kept (not in the repository)")
    ap.add_argument("--names", action="store_true", help="print GADM's names of each country and what matched; no SQL")
    ap.add_argument("--date", default=datetime.date.today().strftime("%Y%m%d"), help="for the backup table's name")
    ap.add_argument("--margin", type=float, default=0.01)
    ap.add_argument("--units", metavar="ISO", help="print GADM's level 2 units of a country (ISO 3166 alpha-3, as GADM "
                    "writes it) with the level 1 of each; no SQL")
    ap.add_argument("--countries", help="comma-separated, in place of: " + ", ".join(DEFAULT_COUNTRIES))
    args = ap.parse_args(argv)
    fetch = lambda iso: fetch_gadm(iso, args.cache)
    if args.units:
        if not re.fullmatch(r"[A-Z]{3}", args.units):
            print("--units takes three capital letters, as GADM writes the country (SRB)", file=sys.stderr)
            return 1
        print("level 1\tunit\tother names\tkind")
        for line in unit_lines(fetch_gadm(args.units, args.cache, level=2)):
            print(line)
        return 0
    if args.names:
        for country in sorted(ADM1S):
            features = fetch(ISO[country])
            found, missing = match(country, features)
            print(country + " (" + ISO[country] + "): " + str(len(features)) + " outlines, " + str(len(found)) + " of "
                  + str(len(ADM1S[country])) + " adm1s matched" + ("; MISSING " + ", ".join(missing) if missing else ""))
            for f in features:
                print("    " + " / ".join(names_of(f)) + "  " + "%.3f, %.3f, %.3f, %.3f" % box(f["geometry"]))
        return 0
    countries = [c.strip() for c in args.countries.split(",")] if args.countries else None
    unknown = [c for c in countries or [] if c not in ADM1S]
    if unknown:
        print("NOT WRITTEN: no such country here: " + ", ".join(unknown), file=sys.stderr)
        return 1
    text, problems = build(fetch, args.date, countries=countries, margin=args.margin)
    if problems:
        for p in problems:
            print("NOT WRITTEN: " + p, file=sys.stderr)
        return 1
    sys.stdout.write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
