#!/usr/bin/env python3
"""
geography_names.py: the shared list of geography names, for TaxonWorks and AntCat (the coordination board,
2026-11-24: one list kept in git, so that AntWeb and TaxonWorks write the same spellings). AntWeb owns the content:
the file is an export of AntWeb's place table (geolocale), made again after every place change, never written by
hand. Read-only.

  python3 geography_names.py                      the list on standard output (on antweb-prod)
  python3 geography_names.py --out FILE           the list into FILE
  python3 geography_names.py --project /root/antweb-next     on staging

One row per valid country and adm1 (tab-separated, UTF-8, a header line):
  level     country or adm1
  country   for an adm1, its country's valid name
  value     the name to use, as AntWeb writes it
  iso_code  the country's two-letter ISO 3166-1 code, where AntWeb has one (countries only)
  live      1 when the place is listed on the site
  variants  every old name or other spelling AntWeb translates to the value (geolocale rows that are not valid
            and name it as their valid name), separated by " | ". For an adm1 these include its adm2 names
            (geolocale.source = 'adm2': the United Kingdom's counties and districts under its four nations, Brian
            Fisher 2026-12-05): AntWeb takes such a name in the Adm1 column, stores the adm1 and keeps the name as
            the adm2. A reader that maps a variant to its value must keep the variant as the adm2 for these; the
            page bioregionCountryList.do lists them apart ("its adm2 names").

Rows that are not valid and name no valid place (retired units) are left out. Madagascar's six former provinces
are valid rows with live 0: do not use them, their specimens are placed by coordinates. The first file was made
by hand on 2026-11-25 (4,638 names); this script makes the same file (tests/unit/test_geography_names.py).
"""
import argparse
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import coordinate_country as cc  # noqa: E402  (the database login and the read-only mysql session)

HEADER = ["level", "country", "value", "iso_code", "live", "variants"]
SQL = ("select hex(georank), hex(ifnull(parent, '')), hex(name), ifnull(is_valid, 0), hex(ifnull(valid_name, '')), ifnull(is_live, 0),"
       " hex(ifnull(isoCode, '')) from geolocale where georank in ('country', 'adm1')")


def blank(text):
    """The place table holds the texts "none" and "null" for no value."""
    return text is None or text.strip().lower() in ("", "none", "null")


def names_table(rows):
    """rows: (georank, parent, name, is_valid, valid_name, is_live, iso code) of the place table. Returns the file's rows,
    countries first, then the adm1s by country, each sorted by name."""
    valid = {}                                                   # (level, country, name) -> [iso, live, set of variants]
    country_of = {}                                              # any country name -> the valid one
    for rank, parent, name, is_valid, valid_name, live, iso in rows:
        if rank == "country":
            if int(is_valid or 0) == 1 and blank(valid_name):
                valid[("country", "", name)] = [("" if blank(iso) else iso.strip()), int(live or 0), set()]
                country_of[name] = name
    olds = [(name, valid_name) for rank, parent, name, is_valid, valid_name, live, iso in rows
            if rank == "country" and not (int(is_valid or 0) == 1 and blank(valid_name)) and not blank(valid_name)]
    changed = True
    while changed:                                               # an old name may lead to another old name: until none is left
        changed = False
        for name, valid_name in olds:
            if name not in country_of and valid_name in country_of:
                country_of[name] = country_of[valid_name]
                valid[("country", "", country_of[valid_name])][2].add(name)
                changed = True
    for rank, parent, name, is_valid, valid_name, live, iso in rows:
        if rank == "adm1" and int(is_valid or 0) == 1 and blank(valid_name) and parent in country_of:
            valid.setdefault(("adm1", country_of[parent], name), ["", int(live or 0), set()])
    not_valid = {}                                               # (country row, name) -> valid_name, of adm1 rows that are not valid
    for rank, parent, name, is_valid, valid_name, live, iso in rows:
        if rank == "adm1" and not (int(is_valid or 0) == 1 and blank(valid_name)) and not blank(valid_name):
            not_valid.setdefault((parent, name), valid_name)
    for rank, parent, name, is_valid, valid_name, live, iso in rows:
        if rank != "adm1" or (int(is_valid or 0) == 1 and blank(valid_name)) or blank(valid_name) or parent not in country_of:
            continue
        key = ("adm1", country_of[parent], valid_name)
        # 2026-12-06: a name may lead to the adm1 through other names (another name of an adm2: Durham -> Durham,
        # County -> England); a few steps at most, so that rows naming each other end (GeographyNames.java does the same)
        via, steps = valid_name, 0
        while key not in valid and steps < 4 and (parent, via) in not_valid and not_valid[(parent, via)] != via:
            via, steps = not_valid[(parent, via)], steps + 1
            key = ("adm1", country_of[parent], via)
        if key in valid and name != key[2]:
            valid[key][2].add(name)
    order = sorted(valid, key=lambda k: (k[0] != "country", k[1].lower(), k[2].lower(), k[2]))
    return [[level, country, value, valid[(level, country, value)][0], str(valid[(level, country, value)][1]),
             " | ".join(sorted(valid[(level, country, value)][2] - {value}, key=lambda v: (v.lower(), v)))] for level, country, value in order]


def text_of(table):
    clean = lambda cell: str(cell).replace("\t", " ").replace("\n", " ")
    return "".join("\t".join(clean(c) for c in line) + "\n" for line in [HEADER] + table)


def main():
    a = argparse.ArgumentParser(description=__doc__.split("\n\n")[0], formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--project", default=None, help="AntWeb project folder (default /root/antweb or /root/antweb-next)")
    a.add_argument("--container", default="antweb_mysql_1")
    a.add_argument("--out", default=None, help="write the list here (default: standard output)")
    args = a.parse_args()
    project = args.project or cc.default_project()
    rows = [(cc.unhex(r[0]), cc.unhex(r[1]), cc.unhex(r[2]), r[3], cc.unhex(r[4]), r[5], cc.unhex(r[6])) for r in cc.run_sql(project, SQL, args.container)]
    table = names_table(rows)
    text = text_of(table)
    if args.out:
        with open(args.out + ".part", "w", encoding="utf-8") as f:
            f.write(text)
        os.replace(args.out + ".part", args.out)
        countries = sum(1 for r in table if r[0] == "country")
        print("geography names: " + format(len(table), ",") + " names (" + format(countries, ",") + " countries, " + format(len(table) - countries, ",")
              + " adm1s), " + format(sum(len(r[5].split(" | ")) for r in table if r[5]), ",") + " variants, in " + args.out)
    else:
        sys.stdout.write(text)


if __name__ == "__main__":
    main()
