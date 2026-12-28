#!/usr/bin/env python3
"""Small, real-shaped data set for the local test site (tools/localsite/run.sh). Never for a server.

What it does, on the local MySQL only (unix socket, root, no password):
  1. drops and recreates the database "ant" and the local login "antweb" (random password, written to the local
     db.properties that AntWeb reads);
  2. creates every table the repository knows (tools/datamodel/list_tables.py: the upgrade files; column order from
     doc/schema/live-schema-*.tsv). The repository holds no keys, defaults or indexes, so they are guessed: a
     column "id" is an AUTO_INCREMENT primary key, the main tables get the primary keys in KEYS below, everything
     else allows NULL. Tables that AntWeb creates itself (origin "code") are left to AntWeb;
  3. loads a few hundred rows: Formicidae with four subfamilies, a few genera and species (Mystrium: rogeri,
     mysticum, camillae, voeltzkowi, an indet, a subspecies), about 60 specimens (CASENT0172015..28 and six more
     fixed codes), places (Madagascar with adm1 Diana and others, Comoros, Mayotte, bioregion Malagasy, museum CASC),
     images of every shot type (label-only, ventral-only and field-only specimens included; image FILES are not
     made, so pictures show as broken), and the three test logins the end-to-end tests use
     (zztest_admin, zztest_uploader, zztest_noupload) with random passwords written to --accounts (chmod 600).

The counts stored on taxon, place and project rows are computed here from the specimens and images loaded, the
same way everywhere, so pages agree with each other; they are NOT produced by AntWeb's daily update.
"""
import argparse
import base64
import collections
import csv
import glob
import hashlib
import json
import os
import secrets
import subprocess
import sys

KEYS = {
    "taxon": "PRIMARY KEY (taxon_name), KEY (genus), KEY (subfamily), KEY (taxarank)",
    "specimen": "PRIMARY KEY (code), KEY specimen_taxon_name (taxon_name), KEY (country), KEY (genus)",
    "image": "KEY (image_of_id), UNIQUE KEY (image_of_id, shot_type, shot_number)",
    "project": "PRIMARY KEY (project_name)",
    "proj_taxon": "PRIMARY KEY (project_name, taxon_name)",
    "geolocale_taxon": "PRIMARY KEY (geolocale_id, taxon_name)",
    "bioregion": "PRIMARY KEY (name)",
    "bioregion_taxon": "PRIMARY KEY (bioregion_name, taxon_name)",
    "museum": "PRIMARY KEY (code)",
    "museum_taxon": "PRIMARY KEY (code, taxon_name)",
    "taxon_prop": "KEY (taxon_name)",
    "login_project": "PRIMARY KEY (login_id, project_name)",
    "login_country": "PRIMARY KEY (login_id, country)",
}
SKIP_TABLE_WORDS = ("*", "_bak", "bak_", "backup", "nonant_fix", "_deleted", "user_agentbak")


def q(v):
    if v is None:
        return "NULL"
    if isinstance(v, bool):
        return "1" if v else "0"
    if isinstance(v, (int, float)):
        return repr(v)
    return "'" + str(v).replace("\\", "\\\\").replace("'", "''") + "'"


def schema_sql(repo):
    out = subprocess.run([sys.executable, os.path.join(repo, "tools/datamodel/list_tables.py"), "--json"],
                         check=True, capture_output=True, text=True).stdout
    tables = json.loads(out)["tables"]
    live = collections.OrderedDict()
    snaps = sorted(glob.glob(os.path.join(repo, "doc/schema/live-schema-*.tsv")))
    if snaps:
        with open(snaps[-1], newline="") as f:
            for r in csv.reader(f, delimiter="\t"):
                if len(r) >= 4 and r[3] == "BASE TABLE":
                    live.setdefault(r[0], []).append((r[1], r[2]))
    sql, made = [], []
    for name in sorted(tables):
        t = tables[name]
        if any(w in name.lower() for w in SKIP_TABLE_WORDS) or t.get("origin") == "code":
            continue
        cols = list(live.get(name, []))
        have = {c.lower() for c, _ in cols}
        for c, ty in t.get("columns", {}).items():
            if c.lower() not in have:
                cols.append((c, ty))
                have.add(c.lower())
        if not cols:
            continue
        defs = []
        pk = KEYS.get(name, "")
        pk = [x.strip() for x in pk[pk.find("(") + 1:pk.find(")")].split(",")] if pk.startswith("PRIMARY KEY") else []
        for c, ty in cols:
            ty = (ty or "varchar(255)").strip()
            low = ty.lower()
            if c.lower() == "id" and low.startswith(("int", "bigint")):
                defs.append(f"`{c}` {ty} NOT NULL AUTO_INCREMENT PRIMARY KEY")
            elif low.startswith("timestamp"):
                dflt = " DEFAULT CURRENT_TIMESTAMP" if c.lower() in ("created", "modified") else " DEFAULT NULL"
                defs.append(f"`{c}` timestamp NULL{dflt}")
            elif c in pk:
                defs.append(f"`{c}` {ty} NOT NULL")
            else:
                defs.append(f"`{c}` {ty} NULL")
        if name in KEYS:
            defs.append(KEYS[name])
        sql.append(f"CREATE TABLE `{name}` (\n  " + ",\n  ".join(defs) + "\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;")
        made.append(name)
    sql.append("CREATE VIEW taxon_image AS select t.taxon_name, t.subfamily, t.genus, t.species, t.subspecies, s.code, "
               "i.id AS uid, i.shot_type, i.shot_number, i.artist, i.copyright, i.license, i.upload_date, i.has_tiff "
               "from taxon t join specimen s join image i where t.taxon_name = s.taxon_name and s.code = i.image_of_id;")
    return sql, made


def hash_password(plain):
    """As src/org/calacademy/antweb/util/PasswordHash.java (and tools/staging/create-test-accounts.py)."""
    salt = secrets.token_bytes(16)
    digest = hashlib.pbkdf2_hmac("sha256", plain.encode("utf-8"), salt, 600_000, 32)
    b64 = lambda b: base64.b64encode(b).decode("ascii")  # noqa: E731
    return f"pbkdf2_sha256$600000${b64(salt)}${b64(digest)}"


# ---------------------------------------------------------------------------------------------------------------
# The data. Taxon names are AntWeb's keys: subfamily + genus + " " + species (+ " " + subspecies), lower case.

SUBFAMILIES = ["amblyoponinae", "myrmicinae", "formicinae", "ponerinae", "dolichoderinae"]
GENERA = [  # subfamily, genus, author
    ("amblyoponinae", "mystrium", "Roger, 1862"), ("amblyoponinae", "stigmatomma", "Roger, 1859"),
    ("myrmicinae", "pheidole", "Westwood, 1839"), ("myrmicinae", "tetramorium", "Mayr, 1855"),
    ("formicinae", "camponotus", "Mayr, 1861"), ("ponerinae", "anochetus", "Mayr, 1861"),
    ("myrmicinae", "nesomyrmex", "Wheeler, 1910"), ("dolichoderinae", "linepithema", "Mayr, 1866"),
]
SPECIES = [  # genus, species, subspecies, status, author, introduced-in-Madagascar
    ("mystrium", "rogeri", None, "valid", "Forel, 1899", False),
    ("mystrium", "mysticum", None, "valid", "Roger, 1862", False),
    ("mystrium", "camillae", None, "valid", "Emery, 1889", False),
    ("mystrium", "voeltzkowi", None, "valid", "Forel, 1897", False),
    ("mystrium", "oberthueri", None, "valid", "Forel, 1897", False),
    ("mystrium", "(indet)", None, "indetermined", None, False),
    ("mystrium", "mg01", None, "morphotaxon", None, False),
    ("stigmatomma", "besucheti", None, "valid", "Baroni Urbani, 1978", False),
    ("pheidole", "megacephala", None, "valid", "(Fabricius, 1793)", True),
    ("pheidole", "longispinosa", None, "valid", "Forel, 1891", False),
    ("pheidole", "megacephala", "scabrior", "valid", "Forel, 1891", False),
    ("tetramorium", "bicarinatum", None, "valid", "(Nylander, 1846)", True),
    ("tetramorium", "(indet)", None, "indetermined", None, False),
    ("camponotus", "hova", None, "valid", "Forel, 1891", False),
    ("camponotus", "maculatus", None, "valid", "(Fabricius, 1782)", False),
    ("camponotus", "hova", "radamae", "valid", "Forel, 1891", False),
    ("anochetus", "madagascarensis", None, "valid", "Forel, 1887", False),
    ("anochetus", "grandidieri", None, "valid", "Forel, 1891", False),
    # the species page of tests/e2e/test_downloads_need_login.py and others (description.do?genus=nesomyrmex&species=clavipilis)
    ("nesomyrmex", "clavipilis", None, "valid", "Csosz & Fisher, 2016", False),
    ("linepithema", "humile", None, "valid", "(Mayr, 1868)", True),
]
# Old names: taxon rows with a current valid name and no specimens (the search box: "Iridomyrmex humilis: now
# Linepithema humile", test_an_old_name_is_suggested_and_opens_its_page). subfamily, genus, species, status, current
OLD_NAMES = [("dolichoderinae", "iridomyrmex", "humilis", "obsolete combination", "dolichoderinaelinepithema humile")]
SUBFAMILY_OF = {g: s for s, g, _ in GENERA}

COUNTRIES = [  # name, region, subregion, iso2, iso3, lat, lon, is_island
    ("Madagascar", "Africa", "Eastern Africa", "MG", "MDG", -19.0, 46.7, 1),
    ("Comoros", "Africa", "Eastern Africa", "KM", "COM", -11.9, 43.4, 1),
    ("Mayotte", "Africa", "Eastern Africa", "YT", "MYT", -12.8, 45.15, 1),
    ("Mauritius", "Africa", "Eastern Africa", "MU", "MUS", -20.3, 57.6, 1),
]
ADM1 = {  # country: [(adm1, lat, lon)]
    "Madagascar": [("Diana", -12.9, 49.2), ("Sava", -14.3, 49.9), ("Analamanga", -18.9, 47.5), ("Toliara", -23.35, 43.7)],
    "Comoros": [("Grande Comore", -11.7, 43.35), ("Anjouan", -12.2, 44.4)],
    "Mayotte": [("Mamoudzou", -12.78, 45.23)],
    "Mauritius": [("Black River", -20.37, 57.4)],
}
FIXED_CODES = [f"casent{n:07d}" for n in range(172015, 172029)]
SIX_CODES = ["casent0005966", "casent0101240", "casent0101670", "casent0104561", "casent0103190", "casent0101609"]
# shot types: h head, p profile, d dorsal, v ventral, l label, f field
SHOTS_FULL = ["h", "p", "d", "l"]


def build_rows():
    taxa, order = {}, []

    def taxon(name, rank, **kw):
        row = dict(taxon_name=name, taxarank=rank, family="formicidae", kingdom_name="animalia",
                   phylum_name="arthropoda", class_name="insecta", order_name="hymenoptera", fossil=0, antcat=1,
                   pending=0, source="worldants", insert_method="worldants", status="valid", available=1,
                   type=0, original_combination=1, access_group=1, subfamily_count=0, genus_count=0, species_count=0,
                   specimen_count=0, image_count=0)
        row.update(kw)
        taxa[name] = row
        order.append(name)
        return row

    aid = [430000]

    def nid():
        aid[0] += 1
        return aid[0]

    taxon("formicidae", "family", parent_taxon_name="hymenoptera", author_date="Latreille, 1809", antcat_id=nid())
    for s in SUBFAMILIES:
        taxon(s, "subfamily", subfamily=s, parent_taxon_name="formicidae", author_date="Forel, 1893", antcat_id=nid())
    for s, g, auth in GENERA:
        taxon(s + g, "genus", subfamily=s, genus=g, parent_taxon_name=s, author_date=auth, antcat_id=nid(),
              bioregion="Malagasy", country="Madagascar")
    species_rows = []
    for g, sp, ssp, status, auth, introduced in SPECIES:
        s = SUBFAMILY_OF[g]
        name = f"{s}{g} {sp}" + (f" {ssp}" if ssp else "")
        valid = status == "valid"
        r = taxon(name, "subspecies" if ssp else "species", subfamily=s, genus=g, species=sp, subspecies=ssp,
                  parent_taxon_name=s + g, status=status, author_date=auth,
                  author_date_html=auth, antcat=1 if valid else 0, antcat_id=nid() if valid else None,
                  source="worldants" if valid else "specimen1.txt",
                  insert_method="worldants" if valid else "specimenUpload",
                  current_valid_name=None, bioregion="Malagasy" if valid else None,
                  country="Madagascar" if valid else None)
        species_rows.append((name, g, sp, ssp, status, introduced))
        _ = r

    for s, g, sp, status, current in OLD_NAMES:
        taxon(f"{s}{g} {sp}", "species", subfamily=s, genus=g, species=sp, parent_taxon_name=s + g, status=status,
              current_valid_name=current, author_date="Mayr, 1868", antcat_id=nid(), original_combination=0)

    # Specimens. Each: code, taxon, country, adm1, caste, shots, type_status
    spec = []

    def add(code, tname, country, adm1, caste="worker", shots=(), type_status=None, museum="CASC"):
        spec.append(dict(code=code, tname=tname, country=country, adm1=adm1, caste=caste, shots=list(shots),
                         type_status=type_status, museum=museum))

    A = "amblyoponinaemystrium "
    plan = [  # the 14 codes of the Compare images tests: four Mystrium species, different places and shot sets
        (A + "rogeri", "Madagascar", "Diana", "worker", SHOTS_FULL, None),
        (A + "rogeri", "Madagascar", "Diana", "queen", SHOTS_FULL, None),
        (A + "rogeri", "Madagascar", "Sava", "male", ["h", "p", "d", "l"], None),
        (A + "rogeri", "Madagascar", "Analamanga", "worker", ["h", "p"], None),
        (A + "mysticum", "Madagascar", "Diana", "worker", SHOTS_FULL, None),
        (A + "mysticum", "Madagascar", "Toliara", "worker", SHOTS_FULL + ["v"], None),
        (A + "mysticum", "Comoros", "Grande Comore", "queen", ["h", "p", "d"], None),
        (A + "camillae", "Madagascar", "Sava", "worker", SHOTS_FULL, None),
        (A + "camillae", "Mayotte", "Mamoudzou", "worker", ["h", "p", "d", "l"], None),
        (A + "voeltzkowi", "Madagascar", "Diana", "worker", SHOTS_FULL, "syntype of Mystrium voeltzkowi"),
        (A + "voeltzkowi", "Madagascar", "Toliara", "worker", ["l"], None),            # label only
        (A + "voeltzkowi", "Comoros", "Anjouan", "worker", ["v"], None),               # ventral only
        (A + "oberthueri", "Madagascar", "Diana", "worker", ["f"], None),              # field only
        (A + "(indet)", "Madagascar", "Diana", "worker", ["h", "p", "d", "l"], None),
    ]
    for code, (t, c, a, caste, shots, ts) in zip(FIXED_CODES, plan):
        add(code, t, c, a, caste, shots, ts)
    six = [
        (A + "rogeri", "Madagascar", "Diana", "worker", SHOTS_FULL, "holotype of Mystrium rogeri"),
        ("myrmicinaepheidole megacephala", "Madagascar", "Analamanga", "worker", SHOTS_FULL, None),
        ("myrmicinaetetramorium bicarinatum", "Mauritius", "Black River", "worker", SHOTS_FULL, None),
        ("formicinaecamponotus hova", "Madagascar", "Toliara", "worker", ["h", "p", "d"], None),
        ("ponerinaeanochetus madagascarensis", "Madagascar", "Sava", "queen", SHOTS_FULL, None),
        ("amblyoponinaestigmatomma besucheti", "Comoros", "Grande Comore", "worker", ["h", "p", "d", "l"], None),
    ]
    for code, (t, c, a, caste, shots, ts) in zip(SIX_CODES, six):
        add(code, t, c, a, caste, shots, ts)
    # The four codes of test_sort_of_a_pasted_code_list_keeps_the_codes (tests/e2e/test_browser.py).
    for code, t in [("casent0040404", "formicinaecamponotus hova"), ("casent0040404-d01", "formicinaecamponotus hova"),
                    ("casent0063687", "ponerinaeanochetus grandidieri"), ("casent0063687-d11", "ponerinaeanochetus grandidieri")]:
        add(code, t, "Madagascar", "Analamanga", "worker", [])
    # A second imaged specimen of a species in Comoros: All specimens of Comoros and Mayotte shows more rows than One
    # per species from the same search (test_view_images_opens_with_one_specimen_per_species).
    add("casent0172030", A + "mysticum", "Comoros", "Anjouan", "worker", ["h", "p"])
    # A spread of further specimens so that lists have more than one row: every species, most without images.
    n = 400100
    places = [(c, a) for c in ADM1 for a, _, _ in ADM1[c]]
    for i, (name, g, sp, ssp, status, introduced) in enumerate(species_rows):
        for k in range(3):
            c, a = places[(i * 3 + k) % len(places)]
            if k == 0:
                c, a = "Madagascar", ["Diana", "Sava", "Analamanga", "Toliara"][i % 4]
            n += 1
            shots = ["h", "p", "d", "l"] if k == 0 and i % 2 == 0 else []
            add(f"casent{n:07d}", name, c, a, ["worker", "queen", "male"][k % 3], shots)
    return taxa, order, species_rows, spec


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--repo", required=True)
    ap.add_argument("--socket", required=True)
    ap.add_argument("--accounts", required=True)
    ap.add_argument("--db-properties", required=True)
    ap.add_argument("--sql-only", action="store_true", help="print the SQL instead of loading it")
    a = ap.parse_args()

    sql = ["DROP DATABASE IF EXISTS ant;", "CREATE DATABASE ant CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci;", "USE ant;"]
    db_password = secrets.token_urlsafe(18)
    for host in ("localhost", "127.0.0.1", "%"):
        sql.append(f"DROP USER IF EXISTS 'antweb'@'{host}';")
        sql.append(f"CREATE USER 'antweb'@'{host}' IDENTIFIED BY {q(db_password)};")
        sql.append(f"GRANT ALL ON ant.* TO 'antweb'@'{host}';")
    schema, made = schema_sql(a.repo)
    sql += schema
    made = set(made)

    def ins(table, rows):
        if table not in made:
            print(f"seed: table {table} is not in the repository's schema; skipped", file=sys.stderr)
            return
        for r in rows:
            cols = ", ".join(f"`{c}`" for c in r)
            sql.append(f"INSERT INTO `{table}` ({cols}) VALUES ({', '.join(q(v) for v in r.values())});")

    taxa, order, species_rows, spec = build_rows()

    # --- places
    geo, gid = [], 0
    geo_id = {}

    def place(name, georank, parent, region, subregion, country, lat, lon, **kw):
        nonlocal gid
        gid += 1
        geo_id[(georank, name)] = gid
        row = dict(id=gid, name=name, georank=georank, is_valid=1, is_un=1 if georank == "country" else 0,
                   source="UN" if georank != "adm1" else "localsite", valid_name=None, parent=parent, region=region,
                   subregion=subregion, country=country, bioregion="Malagasy" if georank in ("country", "adm1") else None,
                   is_live=1, is_use_children=0, is_use_parent_region=0, latitude=str(lat) if lat is not None else None,
                   longitude=str(lon) if lon is not None else None,
                   centroid=f"{lat}, {lon}" if lat is not None else None,
                   bounding_box=(f"{lon - 2}, {lat - 2}, {lon + 2}, {lat + 2}" if lat is not None else None),
                   subfamily_count=0, genus_count=0, species_count=0, specimen_count=0, image_count=0,
                   imaged_specimen_count=0, endemic_species_count=0, introduced_species_count=0,
                   valid_species_count=0, specimen_local_count=0, rev=1, is_island=0)
        row.update(kw)
        geo.append(row)
        return row

    place("Africa", "region", None, None, None, None, None, None)
    place("Eastern Africa", "subregion", "Africa", "Africa", None, None, None, None)
    for name, region, sub, iso2, iso3, lat, lon, island in COUNTRIES:
        place(name, "country", sub, region, sub, None, lat, lon, isoCode=iso2, iso3Code=iso3, is_island=island)
    for c, lst in ADM1.items():
        for name, lat, lon in lst:
            place(name, "adm1", c, "Africa", "Eastern Africa", c, lat, lon)
    latlon = {(c, n): (la, lo) for c, lst in ADM1.items() for n, la, lo in lst}

    # --- specimens and images
    specimens, images = [], []
    img_id = 0
    for i, s in enumerate(spec):
        t = taxa[s["tname"]]
        la, lo = latlon[(s["country"], s["adm1"])]
        shots = s["shots"]
        # One locality shared by two species: the 5th fixed code (Mystrium mysticum, Diana) lies where the 1st
        # (Mystrium rogeri, Diana) does, so a map of both has a split dot (test_map_species_sharing_a_locality_get_a_split_dot).
        j = 0 if s["code"] == FIXED_CODES[4] else i
        specimens.append(dict(
            code=s["code"], taxon_name=s["tname"], family="formicidae", subfamily=t["subfamily"], genus=t["genus"],
            species=t.get("species"), subspecies=t.get("subspecies"), kingdom_name="animalia",
            phylum_name="arthropoda", class_name="insecta", order_name="hymenoptera",
            type_status=s["type_status"], country=s["country"], adm1=s["adm1"], adm2=None,
            localityname=f"{s['adm1']}, forest station {i % 5 + 1}", localitycode=f"LOC{i % 9 + 1:03d}",
            collectioncode=f"BLF{10000 + i}", biogeographicregion="Malagasy", bioregion="Malagasy",
            decimal_latitude=round(la + (j % 7) * 0.01, 5), decimal_longitude=round(lo + (j % 5) * 0.01, 5),
            elevation=100 + 50 * (i % 12), habitat="rainforest" if i % 2 else "dry forest",
            method="sifted litter" if i % 3 else "hand collected", microhabitat="ex rotten log",
            ownedby="CASC", locatedat="CASC", museum=s["museum"], collectedby="B.L. Fisher et al.",
            determinedby="B.L. Fisher", life_stage="1 " + s["caste"], caste=s["caste"],
            is_worker=int(s["caste"] == "worker"), is_queen=int(s["caste"] == "queen"),
            is_male=int(s["caste"] == "male"), medium="pin", access_group=1, access_login=1,
            datecollectedstart=f"20{10 + i % 9:02d}-0{1 + i % 9}-1{i % 9}", datecollectedstartstr=f"20{10 + i % 9:02d}-0{1 + i % 9}-1{i % 9}",
            status=t["status"], original_taxon_name=s["tname"], is_introduced=0, flag=None, upload_id=1,
            image_count=len(shots), region="Africa", subregion="Eastern Africa",
            island_country=s["country"], last_modified="2026-12-01 10:00:00",
            spcmrecorddate="2026-12-01 10:00:00", created="2026-12-01 10:00:00"))
        for sh in shots:
            img_id += 1
            images.append(dict(id=img_id, shot_type=sh, source_table="specimen", image_of_id=s["code"], shot_number=1,
                               artist=1, copyright=1, license=1, upload_date="2026-11-20 09:00:00", has_tiff=0,
                               image_upload_id=1))

    # --- counts, one rule for every page (docs/definitions.md): Images = pictures showing the ant (not labels);
    # an imaged specimen has at least one such picture; a species is counted where it has a specimen.
    ANT_SHOTS = {"h", "p", "d", "v", "f"}
    ant_imgs = collections.Counter(im["image_of_id"] for im in images if im["shot_type"] in ANT_SHOTS)
    sp_by_taxon = collections.defaultdict(list)
    for s in specimens:
        sp_by_taxon[s["taxon_name"]].append(s)

    def lineage(tname):
        t = taxa[tname]
        out = [tname]
        if t["taxarank"] in ("species", "subspecies"):
            out.append(t["subfamily"] + t["genus"])
        if t["taxarank"] != "subfamily" and t.get("subfamily"):
            out.append(t["subfamily"])
        out.append("formicidae")
        return list(dict.fromkeys(out))

    def counts(sel_specimens, listed_taxa):
        """Per taxon rows (taxon_name -> counts) and totals for a set of specimens and listed species."""
        per = collections.defaultdict(lambda: dict(specimen_count=0, image_count=0, subfamily_count=0, genus_count=0,
                                                   species_count=0))
        present = set(listed_taxa) | {s["taxon_name"] for s in sel_specimens}
        for s in sel_specimens:
            for n in lineage(s["taxon_name"]):
                per[n]["specimen_count"] += 1
                per[n]["image_count"] += ant_imgs.get(s["code"], 0)
        sp = {n for n in present if taxa[n]["taxarank"] in ("species", "subspecies")}
        for n in sp:
            for up in lineage(n)[1:]:
                per[up]["species_count"] += 1
            per[n]["species_count"] = 1
        genera = {taxa[n]["subfamily"] + taxa[n]["genus"] for n in sp}
        for g in genera:
            per[g]  # make the row
            per[taxa[g]["subfamily"]]["genus_count"] += 1
            per["formicidae"]["genus_count"] += 1
        subs = {taxa[g]["subfamily"] for g in genera}
        for s_ in subs:
            per[s_]
        per["formicidae"]["subfamily_count"] = len(subs)
        valid = [n for n in sp if taxa[n]["status"] == "valid" and taxa[n]["taxarank"] == "species"]
        tot = dict(subfamily_count=len(subs), genus_count=len(genera), species_count=len(sp),
                   valid_species_count=len(valid), specimen_count=len(sel_specimens),
                   image_count=sum(ant_imgs.get(s["code"], 0) for s in sel_specimens),
                   imaged_specimen_count=sum(1 for s in sel_specimens if ant_imgs.get(s["code"], 0)))
        return per, tot

    all_species = [n for n in order if taxa[n]["taxarank"] in ("species", "subspecies")
                   and not taxa[n].get("current_valid_name")]   # an old name is on no list
    per_all, tot_all = counts(specimens, all_species)
    for n, c in per_all.items():
        taxa[n].update(c)
    ins("taxon", [taxa[n] for n in order])
    ins("specimen", specimens)
    ins("image", images)
    ins("artist", [dict(id=1, name="April Nobile", active=1, curator_id=1)])
    ins("copyright", [dict(id=1, copyright="California Academy of Sciences, 2000-2026", year=2026)])
    ins("license", [dict(id=1, license="Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)")])

    introduced = {n for n, g, sp, ssp, st, intro in species_rows if intro}

    def taxon_set_rows(per, extra):
        rows = []
        for n in order:
            if n in per:
                r = dict(taxon_name=n, **per[n])
                r.update(extra(n))
                rows.append(r)
        return rows

    # --- places: counts and taxon lists
    for g in geo:
        if g["georank"] == "country":
            sel = [s for s in specimens if s["country"] == g["name"]]
        elif g["georank"] == "adm1":
            sel = [s for s in specimens if s["country"] == g["country"] and s["adm1"] == g["name"]]
        else:
            sel = specimens
        per, tot = counts(sel, [])
        g.update(tot)
        g["specimen_local_count"] = tot["specimen_count"]
        g["introduced_species_count"] = len([n for n in per if n in introduced])
        if g["georank"] in ("country", "adm1"):
            ins_rows = taxon_set_rows(per, lambda n: dict(insert_method="specimen", source="specimen", rev=1,
                                                         is_introduced=int(n in introduced), is_endemic=0,
                                                         specimen_local_count=per[n]["specimen_count"]))
            for r in ins_rows:
                r["geolocale_id"] = g["id"]
            g["_taxa"] = ins_rows
    ins("geolocale", [{k: v for k, v in g.items() if not k.startswith("_")} for g in geo])
    for g in geo:
        ins("geolocale_taxon", g.get("_taxa", []))
    ins("un_country", [dict(name=c[0], un_region=c[1], un_subregion=c[2], bioregion="Malagasy") for c in COUNTRIES])
    ins("country", [dict(name=c[0], iso_code=c[3]) for c in COUNTRIES])
    ins("adm1", [dict(name=n) for c in ADM1 for n, _, _ in ADM1[c]])

    bio = []
    for name, title in [("Malagasy", "Malagasy"), ("Afrotropical", "Afrotropical"), ("Neotropical", "Neotropical")]:
        sel = specimens if name == "Malagasy" else []
        per, tot = counts(sel, [])
        r = dict(name=name, title=title, description=f"{title} bioregion", endemic_species_count=0,
                 introduced_species_count=len(introduced) if sel else 0, specimen_local_count=tot["specimen_count"], **tot)
        bio.append(r)
        if sel:
            ins_rows = taxon_set_rows(per, lambda n: dict(insert_method="specimen", source="specimen",
                                                         is_introduced=int(n in introduced), is_endemic=0))
            for x in ins_rows:
                x["bioregion_name"] = name
            r["_taxa"] = ins_rows
    ins("bioregion", [{k: v for k, v in b.items() if not k.startswith("_")} for b in bio])
    for b in bio:
        ins("bioregion_taxon", b.get("_taxa", []))

    per, tot = counts(specimens, [])
    ins("museum", [dict(code="CASC", name="California Academy of Sciences", title="California Academy of Sciences, San Francisco, CA, USA",
                        active=1, specimen_local_count=tot["specimen_count"], **tot)])
    rows = taxon_set_rows(per, lambda n: dict(insert_method="specimen"))
    for x in rows:
        x["code"] = "CASC"
    ins("museum_taxon", rows)

    projects = []
    valid_names = [n for n in order if taxa[n]["status"] == "valid"]
    for pname, title, sel, listed in [
        ("allantwebants", "All AntWeb", specimens, all_species),
        ("worldants", "Bolton World Catalog", specimens, [n for n in all_species if taxa[n]["status"] == "valid"]),
        ("fossilants", "Fossil", [], []),
    ]:
        per, tot = counts(sel, listed)
        tot.pop("specimen_local_count", None)
        projects.append(dict(project_name=pname, project_title=title, is_live=1, source="localsite", scope="GLOBAL",
                             species_list_mappable=0, root="formicidae", **tot))
        rows = taxon_set_rows(per, lambda n: dict(source="worldants" if pname == "worldants" else "specimen", rev=1,
                                                  is_endemic=0, is_introduced=0))
        if pname == "worldants":
            rows = [r for r in rows if r["taxon_name"] in valid_names]
        for x in rows:
            x["project_name"] = pname
        ins("proj_taxon", rows)
    ins("project", projects)

    # --- groups and logins (the same test logins as on staging; passwords are local and random)
    ins("ant_group", [
        dict(id=1, name="California Academy of Sciences", abbrev="CAS", admin_login_id=1, upload_specimens=1, upload_count=1,
             last_specimen_upload="2026-12-01 10:00:00", first_specimen_upload="2010-01-01 10:00:00"),
        dict(id=2, name="ZZ Test Group (staging only)", abbrev="zztest", admin_login_id=11, upload_specimens=1, upload_count=0),
    ])
    accounts = [("zztest_admin", "ANTWEB_TEST_ADMIN", 10, 1, 1, 1), ("zztest_uploader", "ANTWEB_TEST_UPLOADER", 11, 0, 1, 1),
                ("zztest_noupload", "ANTWEB_TEST_NOUPLOAD", 12, 0, 0, 0)]
    lines = ["# Local test site logins (tools/localsite/seed.py). Local only; made new at every seed."]
    logins = [dict(id=1, first_name="Local", last_name="Curator", email="local-curator@example.org", name="localcurator",
                   password=hash_password(secrets.token_urlsafe(18)), group_id=1, is_admin=0, is_upload_specimens=1,
                   is_upload_images=1, must_reset=0, session_version=0, inactive=0)]
    for name, env, lid, admin, up_s, up_i in accounts:
        pw = secrets.token_urlsafe(18)
        lines += [f"{env}_USER={name}", f"{env}_PASSWORD={pw}"]
        logins.append(dict(id=lid, first_name="ZZ Test", last_name=name, email=f"{name}@example.org", name=name,
                           password=hash_password(pw), group_id=2, is_admin=admin, is_upload_specimens=up_s,
                           is_upload_images=up_i, upload_as="11" if admin else None, must_reset=0, session_version=0,
                           inactive=0))
    ins("login", logins)
    ins("server", [dict(is_down_time=0, debug="")])
    ins("statistics", [dict(specimens=tot_all["specimen_count"], extant_taxa=len(all_species),
                            specimens_imaged=tot_all["imaged_specimen_count"],
                            species_imaged=len({s["taxon_name"] for s in specimens if ant_imgs.get(s["code"], 0)}),
                            valid_species_imaged=len({s["taxon_name"] for s in specimens if ant_imgs.get(s["code"], 0)
                                                      and taxa[s["taxon_name"]]["status"] == "valid"}),
                            total_images=sum(ant_imgs.values()), total_taxa=len(order), proj_taxa=0, login_id=1,
                            action="localsite seed", exec_time="0")])

    text = "\n".join(sql) + "\n"
    if a.sql_only:
        sys.stdout.write(text)
        return
    r = subprocess.run(["mysql", "--socket", a.socket, "-u", "root", "--default-character-set=utf8mb3"],
                       input=text, text=True, capture_output=True)
    if r.returncode != 0:
        sys.stderr.write(r.stderr[-2000:])
        sys.exit("seed: loading failed")
    for path, body in ((a.accounts, "\n".join(lines) + "\n"), (a.db_properties, f"user=antweb\npassword={db_password}\n")):
        fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
        with os.fdopen(fd, "w") as f:
            f.write(body)
    print(f"seed: {len(made)} tables, {len(order)} taxa, {len(specimens)} specimens, {len(images)} image rows, "
          f"{len(geo)} places, {len(logins)} logins; logins in {a.accounts} (not printed)")


if __name__ == "__main__":
    main()
