"""API v4: the taxon lists follow the general rule of taxonomic counts (Brian Fisher, 2026-12-23).

The rule (docs/definitions.md D-NUM-5): "a specimen contributes to taxonomic counts up to the finest rank at which it
has been identified, and no further." "(indet)" is never a species, a placeholder such as "(myrmicinae)" is never a
genus, "(formicidae)" is never a subfamily, and "names AntCat calls unidentifiable or unrecognized are not "(indet)"
and not species".

His request for the API (2026-12-23 15:10, "Class 2, and this is my yes"), one test for each item:
  1. By default the species list returns species only, the genus list never returns placeholders such as
     "(myrmicinae)", and the subfamily list never returns "(formicidae)".
  2. Key holders can still get those names with an option (allNames=true); a status filter that asks for them
     (status=indetermined, unidentifiable, unrecognized) and a name asked for by taxonName= give them too.
  3. Specimen records do not change: every specimen is still returned with the name it has.
  4. Totals follow the list returned.
  5. The API page, llms.txt and docs/flows/api.md name the option, its values and an example; the front door too.
His four questions before publishing (19:18 the same day), a test for each (test_question_1 to _4): valid alone and
valid plus morphospecies are one request each (status=valid, status=valid,morphotaxon); the API does not resolve
synonyms (a name is a row); allNames=true is exactly the answer as it was; metaData.total is of every page where a
total is given (/v4/taxa, /v4/geoSpecimens with distinct=).
And: v3.1 is not changed (it answers as before while v4 is closed, and 410 once v4 is open).

The routes: /v4/taxa, /v4/distinctTaxa, /v4/geoSpecimens with distinct=, /v4/geolocaleTaxa, /v4/bioregionTaxa and
/v4/unimagedGeolocaleTaxa.

The data routes run against a small SQLite database, the counters against another (no MySQL needed). Run inside the
API image (CI, .github/workflows/tests.yaml) or locally with Flask and SQLAlchemy 1.4 installed:
  API_DIR=api/v3.1 python3 tests/unit/test_api_taxon_lists.py
"""
import contextlib
import datetime
import os
import sys

sys.path.insert(0, os.environ.get("API_DIR", "/api"))
import api  # noqa: E402
import api_keys  # noqa: E402
import api_v4  # noqa: E402

from sqlalchemy import create_engine, text  # noqa: E402
from sqlalchemy.orm import scoped_session, sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = next((d for d in (os.environ.get("REPO_DIR"), os.path.join(HERE, "..", ".."))
             if d and os.path.isfile(os.path.join(d, "docs", "flows", "api.md"))), None)

data_engine = create_engine("sqlite://", poolclass=StaticPool, connect_args={"check_same_thread": False})
api.Base.metadata.create_all(data_engine)
api.session = scoped_session(sessionmaker(bind=data_engine))
api.engine = data_engine            # /unimagedGeolocaleTaxa reads through api.engine
client = api.application.test_client()

api_v4.clock = lambda: datetime.datetime(2026, 12, 23, 10, 0, 15)
KEY = []

# (taxon name, rank, status, subfamily, genus, species, subspecies). The first block is what the default returns.
SPECIES = [
    ("myrmicinaepheidole megacephala", "species", "valid", "myrmicinae", "pheidole", "megacephala", None),
    ("myrmicinaepheidole mg001", "species", "morphotaxon", "myrmicinae", "pheidole", "mg001", None),
    ("myrmicinaepheidole synonyma", "species", "synonym", "myrmicinae", "pheidole", "synonyma", None),
    ("formicinaecamponotus maculatus", "species", "valid", "formicinae", "camponotus", "maculatus", None),
    ("formicinaecamponotus maculatus hova", "subspecies", "valid", "formicinae", "camponotus", "maculatus", "hova"),
]
NOT_SPECIES = [
    ("myrmicinaepheidole (indet)", "species", "indetermined", "myrmicinae", "pheidole", "(indet)", None),
    ("myrmicinaepheidole dubia", "species", "unidentifiable", "myrmicinae", "pheidole", "dubia", None),
    ("myrmicinaepheidole oldname", "species", "unrecognized", "myrmicinae", "pheidole", "oldname", None),
    ("myrmicinae(myrmicinae) (indet)", "species", "indetermined", "myrmicinae", "(myrmicinae)", "(indet)", None),
    ("(formicidae)(formicidae) (indet)", "species", "indetermined", "(formicidae)", "(formicidae)", "(indet)", None),
    # the shape of the name alone decides too, whatever its status says
    ("formicinaecamponotus (indet)", "species", "valid", "formicinae", "camponotus", "(indet)", None),
    ("myrmicinae(myrmicinae) m01", "species", "morphotaxon", "myrmicinae", "(myrmicinae)", "m01", None),
    ("formicinaeindet sp1", "species", "morphotaxon", "formicinae", "indet", "sp1", None),
]
GENERA = [
    ("myrmicinaepheidole", "genus", "valid", "myrmicinae", "pheidole", None, None),
    ("formicinaecamponotus", "genus", "valid", "formicinae", "camponotus", None, None),
    ("myrmicinaegenus01", "genus", "morphotaxon", "myrmicinae", "genus01", None, None),     # a morphogenus is a genus
]
NOT_GENERA = [
    ("myrmicinae(myrmicinae)", "genus", "morphotaxon", "myrmicinae", "(myrmicinae)", None, None),
    ("(formicidae)(formicidae)", "genus", "morphotaxon", "(formicidae)", "(formicidae)", None, None),
    ("formicinaeindet", "genus", "valid", "formicinae", "indet", None, None),
    ("myrmicinaeoldgenus", "genus", "unrecognized", "myrmicinae", "oldgenus", None, None),
]
SUBFAMILIES = [
    ("myrmicinae", "subfamily", "valid", "myrmicinae", None, None, None),
    ("formicinae", "subfamily", "valid", "formicinae", None, None, None),
]
NOT_SUBFAMILIES = [
    ("(formicidae)", "subfamily", "morphotaxon", "(formicidae)", None, None, None),
]
FAMILY = [("formicidae", "family", "valid", None, None, None, None)]
EVERY = SPECIES + NOT_SPECIES + GENERA + NOT_GENERA + SUBFAMILIES + NOT_SUBFAMILIES + FAMILY
N_SPECIMENS = len(SPECIES + NOT_SPECIES)     # one specimen for each species-rank name


def names(rows):
    return sorted(r[0] for r in rows)


def binomials(rows, placeholder_genus=True):
    """"Genus species" as the distinct lists give it. placeholder_genus=False: without the names not identified to
    genus (v3.1 left them out already, 2026-10-22)."""
    out = set()
    for _n, _r, _s, _sf, genus, species, _ss in rows:
        if placeholder_genus or not (genus.startswith("(") or genus in ("indet", "undet")):
            out.add(api.initCap(genus) + " " + species)
    return sorted(out)


def setup():
    with data_engine.begin() as c:
        c.execute(text("create table specimen (code text primary key, localitycode text, taxon_name text, genus text,"
                       " species text, caste text, subcaste text, status text, country text, family text, flag text)"))
    s = api.session()
    for name, rank, status, subfamily, genus, species, subspecies in EVERY:
        s.add(api.Taxon(taxonName=name, taxarank=rank, status=status, subfamily=subfamily, genus=genus,
                        species=species, subspecies=subspecies, family="formicidae"))
        s.add(api.GeolocaleTaxon(geolocaleId=1, taxonName=name))
        s.add(api.BioregionTaxon(bioregionName="Malagasy", taxonName=name))
    s.add(api.Geolocale(id="1", name="Madagascar", georank="country", parent="Eastern Africa", isValid="1"))
    s.add(api.Bioregion(name="Malagasy"))
    for i, (name, _rank, status, subfamily, genus, species, subspecies) in enumerate(SPECIES + NOT_SPECIES):
        code = "casent%04d" % i
        s.add(api.Specimen(occurrenceId="o-" + code, code=code, taxonName=name, subfamily=subfamily, genus=genus,
                           species=species, subspecies=subspecies, family="formicidae", status=status,
                           country="Madagascar", decimalLatitude=-18.9, decimalLongitude=47.5))
    s.commit()
    api.session.remove()
    with data_engine.begin() as c:
        for i, (name, _rank, status, _sf, genus, species, _ss) in enumerate(SPECIES + NOT_SPECIES):
            c.execute(text("insert into specimen (code, taxon_name, genus, species, caste, status, country, family)"
                           " values (:c, :t, :g, :s, 'worker', :st, 'Madagascar', 'formicidae')"),
                      {"c": "casent%04d" % i, "t": name, "g": genus, "s": species, "st": status})
    usage = create_engine("sqlite://", poolclass=StaticPool, connect_args={"check_same_thread": False})
    with usage.begin() as c:
        c.execute(text("create table api_key (id integer primary key, prefix text, key_hash text unique, name text,"
                       " email text, institution text, project text, level text default 'registered',"
                       " status text default 'pending', per_minute int, per_day int, max_records int,"
                       " records_per_day int, confirm_token_hash text, confirm_expires datetime,"
                       " created datetime default current_timestamp, confirmed datetime, last_used datetime,"
                       " revoked datetime, note text)"))
        c.execute(text("create table api_usage_daily (day date not null, key_id int not null,"
                       " requests int not null default 0, records int not null default 0,"
                       " limited int not null default 0, primary key (day, key_id))"))
        c.execute(text("create table api_rate (bucket varchar(80) not null, period char(1) not null,"
                       " start datetime not null, requests int not null default 0, records int not null default 0,"
                       " primary key (bucket, period, start))"))
    api_v4.usage = api_keys.UsageStore(usage, "test-usage-password")
    key = api_keys.new_key()
    KEY.append(key)
    with usage.begin() as c:
        c.execute(text("insert into api_key (id, prefix, key_hash, name, email, project, level, status, per_minute,"
                       " per_day, max_records, records_per_day) values (1, :p, :h, 'c', 'c@example.org', 'test',"
                       " 'collaborator', 'active', 100000, 100000, 10000, 1000000)"),
                  {"p": api_keys.display_prefix(key), "h": api_keys.key_hash(key)})


@contextlib.contextmanager
def opened():
    api.V4_OPEN = True
    try:
        yield
    finally:
        api.V4_OPEN = False


def get(url, expect=200):
    with opened():
        r = client.get(url, headers={"CF-Connecting-IP": "198.51.100.7", "X-API-Key": KEY[0]})
    assert r.status_code == expect, (url, r.status_code, r.get_data(as_text=True)[:400])
    return r


def body(url):
    return get(url).get_json()


def taxa(query):
    return sorted(t["taxonName"] for t in body("/v4/taxa?limit=500&" + query)["taxa"])


def listed(url, field, name="taxonName"):
    return sorted(row[name] for row in body(url)[field])


GEO = "/v4/geolocaleTaxa?geolocaleName=Madagascar&limit=500"
BIO = "/v4/bioregionTaxa?bioregionName=Malagasy&limit=500"
UNIMAGED = "/v4/unimagedGeolocaleTaxa?geolocaleName=Madagascar&limit=500"
DISTINCT = "/v4/distinctTaxa?country=Madagascar&limit=500&taxarank="
NEAR = "/v4/geoSpecimens?coords=-18.9,47.5&radius=5&limit=500"


# --- item 1: the default ------------------------------------------------------------------------------------------

def test_item_1_the_species_list_returns_species_only():
    assert taxa("taxarank=species") == names(r for r in SPECIES if r[1] == "species")
    assert taxa("taxarank=subspecies") == names(r for r in SPECIES if r[1] == "subspecies")
    # the statuses of the default list: every status but the three that are not species
    statuses = {t["status"] for t in body("/v4/taxa?limit=500&taxarank=species")["taxa"]}
    assert statuses == {"valid", "morphotaxon", "synonym"}, statuses
    assert not statuses & set(api_v4.NOT_SPECIES_STATUSES)
    # the lists of a place, of a bioregion and of the names without an image (species and subspecies together there)
    assert listed(GEO + "&taxarank=species", "geolocaleTaxa") == names(SPECIES)
    assert listed(BIO + "&taxarank=species", "bioregionTaxa") == names(SPECIES)
    assert sorted(body(UNIMAGED)["unimagedGeolocaleTaxaDict"][i]["taxonName"]
                  for i in range(len(SPECIES))) == names(SPECIES)
    assert body(UNIMAGED)["metaData"]["unimagedGeolocaleTaxaCount"] == len(SPECIES)
    # the names the specimens carry
    assert body(DISTINCT + "species")["taxarank"] == binomials(SPECIES)
    assert body(NEAR + "&distinct=species")["species"] == binomials(SPECIES)


def test_item_1_the_genus_list_never_returns_placeholders():
    assert taxa("taxarank=genus") == names(GENERA)
    assert listed(GEO + "&taxarank=genus", "geolocaleTaxa") == names(GENERA)
    assert listed(BIO + "&taxarank=genus", "bioregionTaxa") == names(GENERA)
    # from the specimens: a genus known only from "(indet)" is a genus; "(myrmicinae)", "(formicidae)" and indet are not
    assert body(DISTINCT + "genus")["genera"] == ["camponotus", "pheidole"]
    assert body(NEAR + "&distinct=genus")["genera"] == ["camponotus", "pheidole"]


def test_item_1_the_subfamily_list_never_returns_formicidae_in_parentheses():
    assert taxa("taxarank=subfamily") == names(SUBFAMILIES)
    assert listed(GEO + "&taxarank=subfamily", "geolocaleTaxa") == names(SUBFAMILIES)
    assert listed(BIO + "&taxarank=subfamily", "bioregionTaxa") == names(SUBFAMILIES)
    assert body(DISTINCT + "subfamily")["subfamilies"] == ["formicinae", "myrmicinae"]
    assert body(NEAR + "&distinct=subfamily")["subfamilies"] == ["formicinae", "myrmicinae"]


def test_item_1_a_list_of_every_rank_follows_the_rule_row_by_row():
    """Without taxarank= each row is judged at its own rank; the family row is not touched."""
    assert taxa("") == names(SPECIES + GENERA + SUBFAMILIES + FAMILY)
    assert taxa("genus=pheidole") == names(r for r in SPECIES + GENERA if r[4] == "pheidole")
    assert body("/v4/taxa?taxarank=species")["metaData"]["names"] == "identified"
    assert get("/v4/distinctTaxa?taxarank=genus&ndjson=true").headers["X-AntWeb-Names"] == "identified"


# --- item 2: the option -------------------------------------------------------------------------------------------

def test_item_2_all_names_gives_the_list_as_it_was():
    assert taxa("taxarank=species&allNames=true") == names(r for r in SPECIES + NOT_SPECIES if r[1] == "species")
    assert taxa("taxarank=genus&allNames=true") == names(GENERA + NOT_GENERA)
    assert taxa("taxarank=subfamily&allNames=true") == names(SUBFAMILIES + NOT_SUBFAMILIES)
    assert taxa("allNames=true") == names(EVERY)
    assert taxa("taxarank=species&allNames=false") == taxa("taxarank=species")
    assert listed(GEO + "&allNames=true", "geolocaleTaxa") == names(EVERY)
    assert listed(BIO + "&allNames=true", "bioregionTaxa") == names(EVERY)
    assert body(UNIMAGED + "&allNames=true")["metaData"]["unimagedGeolocaleTaxaCount"] == len(SPECIES + NOT_SPECIES)
    # the distinct lists as they were: species without the names not identified to genus (rule of 2026-10-22)
    every = SPECIES + NOT_SPECIES
    assert body(DISTINCT + "species&allNames=true")["taxarank"] == binomials(every, placeholder_genus=False)
    assert body(NEAR + "&distinct=species&allNames=true")["species"] == binomials(every)
    assert body(DISTINCT + "genus&allNames=true")["genera"] == sorted({r[4] for r in every})
    assert body(DISTINCT + "subfamily&allNames=true")["subfamilies"] == sorted({r[3] for r in every})
    m = body("/v4/taxa?taxarank=species&allNames=true")["metaData"]
    assert m["names"] == "allNames" and m["parameters"] == [{"taxarank": "species", "allNames": "true"}], m


def test_item_2_a_status_filter_that_asks_for_them_gives_them():
    for status in api_v4.NOT_SPECIES_STATUSES:
        want = names(r for r in EVERY if r[2] == status)
        assert want and taxa("status=" + status) == want, status
        assert listed(GEO + "&status=" + status, "geolocaleTaxa") == want
        assert body("/v4/taxa?status=" + status)["metaData"]["names"] == "allNames"
    assert body(DISTINCT + "species&status=indetermined")["taxarank"] == ["Pheidole (indet)"]
    # any other status filter keeps the default
    assert taxa("status=valid&taxarank=species") == names(
        r for r in SPECIES if r[1] == "species" and r[2] == "valid")
    assert taxa("status=morphotaxon") == ["myrmicinaegenus01", "myrmicinaepheidole mg001"]


def test_item_2_a_name_asked_for_by_name_is_given():
    for name in ("myrmicinaepheidole (indet)", "myrmicinae(myrmicinae)", "(formicidae)", "myrmicinaepheidole dubia"):
        assert taxa("taxonName=" + name.replace(" ", "%20")) == [name], name
    assert listed(GEO + "&taxonName=(formicidae)", "geolocaleTaxa") == ["(formicidae)"]
    assert listed(BIO + "&taxonName=(formicidae)", "bioregionTaxa") == ["(formicidae)"]


def test_item_2_all_names_is_true_or_false_and_only_on_the_list_routes():
    r = get("/v4/taxa?allNames=yes", expect=400)
    assert r.get_json()["error"] == "allNames must be true or false.", r.get_json()
    for route in ("taxa", "distinctTaxa", "geoSpecimens", "geolocaleTaxa", "bioregionTaxa", "unimagedGeolocaleTaxa"):
        assert "allNames" in api_v4.accepted(api_v4.routes()[route]), route
    for route in ("specimens", "images", "taxaImages", "measurements", "geolocales", "bioregions", "geoSpeciesStats"):
        r = get("/v4/" + route + "?allNames=true", expect=400)
        assert "Unknown parameter: allNames" in r.get_json()["error"], (route, r.get_json())
    for wrong in ("allnames", "all_names", "indet", "includeIndet", "placeholders"):
        r = get("/v4/taxa?%s=true" % wrong, expect=400)
        assert r.get_json()["didYouMean"] == {wrong: ["allNames"]}, r.get_json()


# --- item 3: specimen records -------------------------------------------------------------------------------------

def test_item_3_every_specimen_is_returned_with_the_name_it_has():
    b = body("/v4/specimens?country=Madagascar&limit=500")
    got = sorted((s["antwebTaxonName"], s["genus"], s["species"], s["status"]) for s in b["specimens"])
    want = sorted((r[0], api.initCap(r[4]), r[5], r[2]) for r in SPECIES + NOT_SPECIES)
    assert got == want, got
    assert b["metaData"]["total"] == N_SPECIMENS and "names" not in b["metaData"], b["metaData"]
    for query in ("species=(indet)", "genus=(myrmicinae)", "subfamily=(formicidae)", "status=unrecognized",
                  "status=unidentifiable", "status=indetermined"):
        assert body("/v4/specimens?" + query)["specimens"], query
    near = body(NEAR)
    assert len(near["specimens"]) == N_SPECIMENS and "names" not in near["metaData"], near["metaData"]


# --- item 4: totals -----------------------------------------------------------------------------------------------

def test_item_4_totals_follow_the_list_returned():
    for query, default, every in (
            ("taxarank=species", [r for r in SPECIES if r[1] == "species"],
             [r for r in SPECIES + NOT_SPECIES if r[1] == "species"]),
            ("taxarank=genus", GENERA, GENERA + NOT_GENERA),
            ("taxarank=subfamily", SUBFAMILIES, SUBFAMILIES + NOT_SUBFAMILIES),
            ("", SPECIES + GENERA + SUBFAMILIES + FAMILY, EVERY)):
        m = body("/v4/taxa?limit=500&" + query)["metaData"]
        assert (m["total"], m["taxonCount"], m["returned"], m["complete"]) == (len(default),) * 3 + (True,), (query, m)
        m = body("/v4/taxa?limit=500&allNames=true&" + query)["metaData"]
        assert (m["total"], m["taxonCount"], m["returned"]) == (len(every),) * 3, (query, m)
        # a page: the total is of the whole list, and the pages hold exactly that list
        m = body("/v4/taxa?limit=1&" + query)["metaData"]
        assert m["total"] == len(default) and m["returned"] == 1 and m["complete"] is (len(default) == 1), m
        walked = []
        for offset in range(0, len(default), 2):
            walked += [t["taxonName"] for t in body("/v4/taxa?limit=2&offset=%d&%s" % (offset, query))["taxa"]]
        assert walked == names(default), (query, walked)
    # the counts of the other lists are the names returned
    assert body(DISTINCT + "species")["metaData"]["count"] == len(binomials(SPECIES))
    assert body(DISTINCT + "genus")["metaData"]["count"] == 2
    assert body(DISTINCT + "subfamily")["metaData"]["count"] == 2
    m = body(NEAR + "&distinct=genus")["metaData"]
    assert (m["count"], m["total"], m["returned"], m["names"]) == (2, 2, 2, "identified"), m
    m = body(NEAR + "&distinct=genus&allNames=true")["metaData"]
    assert m["total"] == m["count"] == len({r[4] for r in SPECIES + NOT_SPECIES}), m
    assert body(GEO + "&taxarank=genus")["metaData"]["geolocaleCount"] == len(GENERA)
    assert body(BIO + "&taxarank=genus")["metaData"]["bioregionCount"] == len(GENERA)
    assert get("/v4/taxa?taxarank=genus&ndjson=true").headers["X-AntWeb-Total"] == str(len(GENERA))


# --- item 5: what the API says about it ---------------------------------------------------------------------------

def test_item_5_the_front_door_and_the_documentation_name_the_option():
    names_block = get("/v4/").get_json()["names"]
    assert names_block == api_v4.NAMES and "allNames=true" in names_block["allNames"], names_block
    assert sorted(names_block["routes"]) == sorted(
        "/v4/" + r for r in ("taxa", "distinctTaxa", "geoSpecimens", "geolocaleTaxa", "bioregionTaxa",
                             "unimagedGeolocaleTaxa")), names_block["routes"]
    for word in ("(indet)", "(myrmicinae)", "(formicidae)", "unidentifiable", "unrecognized"):
        assert word in names_block["identified"], word
    if REPO is None:
        print("     (the repository's documentation is not here: not read)")
        return
    for path, example in (
            ("web/documentation/api/apiV3_1-body.jsp", "/v4/taxa?taxarank=species&amp;genus=pheidole&amp;allNames=true"),
            ("web/llms.txt", "/v4/taxa?taxarank=species&genus=pheidole&allNames=true"),
            ("docs/flows/api.md", "/v4/taxa?taxarank=species&genus=pheidole&allNames=true")):
        page = open(os.path.join(REPO, path), encoding="utf8").read()
        for words in ("allNames=true", "allNames=false", "metaData.names", example, "(indet)", "(myrmicinae)",
                      "(formicidae)", "unidentifiable", "unrecognized", "status=indetermined"):
            assert words in page, (path, words)
        assert "\u2014" not in page.split("allNames", 1)[1][:3000], path      # no em-dash


# --- Brian Fisher's four questions before publishing (2026-12-23 19:18) --------------------------------------------

STATUS_ROUTES = (        # (url without status, list field, name field): the list routes that take status=
    ("/v4/taxa?limit=500&taxarank=species", "taxa", "taxonName"),
    (GEO + "&taxarank=species", "geolocaleTaxa", "taxonName"),
    (BIO + "&taxarank=species", "bioregionTaxa", "taxonName"),
    (UNIMAGED, "unimagedGeolocaleTaxaDict", "taxonName"),
)


def of_status(rows, *statuses):
    return [r for r in rows if r[2] in statuses]


def test_question_1_valid_alone_and_valid_plus_morphospecies_are_one_request_each():
    """status=valid: valid names only, no morphospecies (status morphotaxon). status=valid,morphotaxon: both, in
    one request, on every list route that takes status=. Synonyms are in neither."""
    morpho = "myrmicinaepheidole mg001"
    for url, field, name in STATUS_ROUTES:
        both_ranks = "taxarank=species" not in url or field != "taxa"      # the place lists give subspecies too
        want = [r for r in SPECIES if both_ranks or r[1] == "species"]
        valid = listed(url + "&status=valid", field, name)
        assert valid == names(of_status(want, "valid")) and morpho not in valid, (url, valid)
        assert listed(url + "&status=morphotaxon", field, name) == [morpho], url
        both = listed(url + "&status=valid,morphotaxon", field, name)
        assert both == names(of_status(want, "valid", "morphotaxon")) and morpho in both, (url, both)
        assert "myrmicinaepheidole synonyma" not in both, url
        assert listed(url + "&status=%20valid%20,,morphotaxon,", field, name) == both, url
        assert body(url + "&status=valid,morphotaxon")["metaData"]["names"] == "identified", url
    # the names read from the specimen records
    assert body(DISTINCT + "species&status=valid")["taxarank"] == binomials(of_status(SPECIES, "valid"))
    assert body(DISTINCT + "species&status=valid,morphotaxon")["taxarank"] == binomials(
        of_status(SPECIES, "valid", "morphotaxon"))
    # the total follows; a list that asks for one of the three statuses asks for those names
    m = body("/v4/taxa?taxarank=species&status=valid,morphotaxon&limit=1")["metaData"]
    assert m["total"] == len(of_status([r for r in SPECIES if r[1] == "species"], "valid", "morphotaxon")), m
    got = taxa("taxarank=species&status=morphotaxon,indetermined")
    assert got == names(of_status([r for r in SPECIES + NOT_SPECIES], "morphotaxon", "indetermined")), got
    assert body("/v4/taxa?status=morphotaxon,indetermined")["metaData"]["names"] == "allNames"
    # not added anywhere else: on the specimen records status= is one status, as before; and v3.1 is as it was
    assert body("/v4/specimens?status=valid,morphotaxon")["specimens"] == []
    with_up = client.get("/taxa?status=valid,morphotaxon&up=1")
    assert with_up.status_code == 200 and with_up.get_json()["taxa"] == [], with_up.get_data(as_text=True)[:200]


def test_question_2_the_api_does_not_resolve_synonyms_a_name_is_a_row():
    """No list resolves a synonym to its accepted name: each returns the names as AntWeb files them. Where a place's
    list, or the specimens of a place, hold a synonym and its accepted name, both are returned, as two names.
    (Whether they hold one is decided upstream: the upload and the daily name update file specimens under the
    current valid name.) status=valid leaves the synonym out. So these are numbers of names, not of species."""
    synonym, accepted = "myrmicinaepheidole synonyma", "myrmicinaepheidole megacephala"
    for url, field, name in STATUS_ROUTES:
        got = listed(url, field, name)
        assert synonym in got and accepted in got, (url, got)
        assert synonym not in listed(url + "&status=valid", field, name), url
    for got in (body(DISTINCT + "species")["taxarank"], body(NEAR + "&distinct=species")["species"]):
        assert "Pheidole synonyma" in got and "Pheidole megacephala" in got, got
    assert "Pheidole synonyma" not in body(DISTINCT + "species&status=valid")["taxarank"]
    row = [t for t in body("/v4/taxa?taxonName=myrmicinaepheidole%20synonyma")["taxa"]][0]
    assert row["status"] == "synonym" and "currentValidName" in row, row
    import inspect
    for fn in (api.getGeolocaleTaxa, api.getBioregionTaxa, api.getUnimagedGeolocaleTaxa, api.getDistinctTaxa,
               api.getGeoSpecimens):
        code = inspect.getsource(fn)
        assert "currentValidName" not in code and "current_valid_name" not in code, fn.__name__


def test_question_3_all_names_is_exactly_the_answer_as_it_was():
    """allNames=true gives, on every affected route and rank, exactly the list the route gave before: the answer of
    the unchanged v3.1 code path (v4 closed, up=1). That is every name, except where the route already left some
    out before this change: the species list of /distinctTaxa never held names not identified to genus."""
    def before(url):
        r = client.get(url.replace("/v4/", "/") + "&up=1")
        assert r.status_code == 200, (url, r.status_code)
        return r.get_json()

    def rows_of(b):
        return [v for v in b.values() if isinstance(v, list)][0]
    urls = ["/v4/taxa?limit=500", GEO, BIO, UNIMAGED]      # byCaste=1 (a union) does not run on SQLite: on MySQL by hand
    for rank in ("species", "subspecies", "genus", "subfamily"):
        urls += ["/v4/taxa?limit=500&taxarank=" + rank, GEO + "&taxarank=" + rank, BIO + "&taxarank=" + rank,
                 UNIMAGED + "&taxarank=" + rank]
    for rank in ("species", "genus", "subfamily"):
        urls += [DISTINCT + rank, NEAR + "&distinct=" + rank]
    for url in urls:
        was = rows_of(before(url))
        strip = lambda rows: [{k: v for k, v in r.items()} if isinstance(r, dict) else r for r in rows]  # noqa: E731
        now = rows_of(body(url + "&allNames=true&allFamilies=true" if ("distinctTaxa" in url or "geoSpecimens" in url)
                           else url + "&allNames=true"))
        assert strip(now) == strip(was), (url, len(now), len(was))
        assert len(rows_of(body(url))) <= len(was), url
    # the one list that does not hold every name with allNames=true, as before 2026-12-23 (rule of 2026-10-22)
    species = body(DISTINCT + "species&allNames=true")["taxarank"]
    assert "Pheidole (indet)" in species and "Pheidole oldname" in species and "Pheidole dubia" in species, species
    assert not [n for n in species if n.startswith("(") or n.lower().startswith("indet ")], species
    assert api.initCap("(myrmicinae)") + " (indet)" in body(NEAR + "&distinct=species&allNames=true")["species"]


def test_question_4_total_is_of_every_page_where_a_total_is_given():
    """/v4/taxa and /v4/geoSpecimens with distinct=: metaData.total is the number of every matching name, on a first
    page of any size and on a later page with total=true, and the pages add up to it. The other four list routes
    give no metaData.total: their count is the number of names in the answer (the page)."""
    for url, field, n in (("/v4/taxa?taxarank=species", "taxa", len([r for r in SPECIES if r[1] == "species"])),
                          ("/v4/taxa?taxarank=species&allNames=true", "taxa",
                           len([r for r in SPECIES + NOT_SPECIES if r[1] == "species"])),
                          (NEAR.replace("&limit=500", "") + "&distinct=species", "species", len(binomials(SPECIES))),
                          (NEAR.replace("&limit=500", "") + "&distinct=genus&allNames=true", "genera",
                           len({r[4] for r in SPECIES + NOT_SPECIES}))):
        assert n > 2, url
        seen = []
        for offset in range(0, n, 2):
            b = body(url + "&limit=2&offset=%d&total=true" % offset)
            m = b["metaData"]
            assert m["total"] == n and m["returned"] == len(b[field]) <= 2, (url, offset, m)
            assert m["complete"] is (offset + 2 >= n), (url, offset, m)
            seen += b[field]
        assert len(seen) == n, (url, len(seen), n)
        first = body(url + "&limit=1")["metaData"]
        assert first["total"] == n and first["returned"] == 1, (url, first)
        assert "total" not in body(url + "&limit=2&offset=2")["metaData"], url      # later pages: only when asked
    for url, count in ((DISTINCT.replace("&limit=500", "") + "species", "count"),
                       (GEO.replace("&limit=500", "") + "&taxarank=species", "geolocaleCount"),
                       (BIO.replace("&limit=500", "") + "&taxarank=species", "bioregionCount"),
                       (UNIMAGED.replace("&limit=500", ""), "unimagedGeolocaleTaxaCount")):
        m = body(url + "&limit=2")["metaData"]
        assert "total" not in m and "complete" not in m and m[count] == 2, (url, m)
        r = get(url + "&limit=2&total=true", expect=400)
        assert "Unknown parameter: total" in r.get_json()["error"], url
    assert sorted(api_v4.PAGING["routes"]) == ["/v4/geoSpecimens", "/v4/measurements", "/v4/specimens", "/v4/taxa"]


def test_the_date_it_went_live_is_one_value_in_every_text():
    """api_v4.NAMES_SINCE is the date; the front door, the API page, llms.txt and docs/flows/api.md give that one
    (tools/api/set-names-since.sh sets all of them)."""
    since = api_v4.NAMES_SINCE
    import re
    assert re.fullmatch(r"\d{4}-\d{2}-\d{2}", since), since
    front = get("/v4/").get_json()["names"]
    assert front["since"] == since and "before " + since in front["allNames"], front
    if REPO is None:
        print("     (the repository's documentation is not here: not read)")
        return
    for path, words in (("web/documentation/api/apiV3_1-body.jsp", "(since %s)"), ("web/llms.txt", "(since %s)"),
                        ("docs/flows/api.md", "**Live since:** %s")):
        page = open(os.path.join(REPO, path), encoding="utf8").read()
        part = page[page.index("allNames") - 3000:page.index("allNames") + 6000]
        assert words % since in part, (path, words % since)
    script = open(os.path.join(REPO, "tools/api/set-names-since.sh"), encoding="utf8").read() if os.path.isfile(
        os.path.join(REPO, "tools/api/set-names-since.sh")) else None
    if script is not None:
        for path in ("api/v3.1/api_v4.py", "web/documentation/api/apiV3_1-body.jsp", "web/llms.txt", "docs/flows/api.md"):
            assert path in script, path


def test_the_texts_tell_names_from_species_and_say_what_all_names_restores():
    """Brian Fisher's wording of 2026-12-23 19:46 in every text: the previous name-selection behavior; a status filter
    excludes synonyms and does not resolve them, so valid names only can underestimate species richness and all
    names can overestimate it; the five endpoints that take several statuses, and /v4/specimens takes one."""
    block = api_v4.NAMES
    for key, words in (("namesNotSpecies", "should not be interpreted directly as species richness"),
                       ("namesNotSpecies", "excludes synonyms rather than converting them to their accepted names"),
                       ("namesNotSpecies", "underestimate"), ("namesNotSpecies", "overestimate"),
                       ("status", "status=valid,morphotaxon"), ("status", "/v4/specimens takes one status"),
                       ("allNames", "previous name-selection behavior"), ("allNames", "/v4/distinctTaxa"),
                       ("totals", "across all pages"), ("totals", "only the number of names in the current response")):
        assert words in block[key], (key, words)
    five = ["/v4/taxa", "/v4/distinctTaxa", "/v4/geolocaleTaxa", "/v4/bioregionTaxa", "/v4/unimagedGeolocaleTaxa"]
    assert block["statusRoutes"] == five, block["statusRoutes"]
    # the list is the code's: exactly the routes that call the comma-list filter
    import ast
    calls = set()
    for fn in ast.walk(ast.parse(open(api.__file__, encoding="utf8").read())):
        if isinstance(fn, ast.FunctionDef):
            for node in ast.walk(fn):
                if (isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute)
                        and node.func.attr in ("status_filter", "status_values")):
                    calls.add(fn.name)
    assert sorted("/v4/" + r for r, e in api_v4.routes().items() if e in calls) == sorted(five), calls
    # /v4/geoSpecimens takes no status, with or without distinct= (Brian Fisher, 19:50: say which it is)
    for url in (NEAR + "&distinct=species&status=valid", NEAR + "&status=valid", NEAR + "&distinct=genus&status=valid,morphotaxon"):
        r = get(url, expect=400)
        assert "Unknown parameter: status" in r.get_json()["error"], (url, r.get_json())
    assert "/v4/geoSpecimens takes no status at all, with or without distinct=" in block["status"], block["status"]
    for word in ("precisely", "exactly"):
        assert word not in block["allNames"], word      # the data keeps changing: it is the selection that is as before
    if REPO is None:
        print("     (the repository's documentation is not here: not read)")
        return
    for path in ("web/documentation/api/apiV3_1-body.jsp", "web/llms.txt", "docs/flows/api.md"):
        page = open(os.path.join(REPO, path), encoding="utf8").read()
        part = page[page.index("allNames") - 3000:]
        plain = part.replace("<code>", "").replace("</code>", "").replace("`", "")
        for words in ("status=valid,morphotaxon", "species richness", "previous name-selection behavior",
                      "not identified to genus", "excludes synonyms", "underestimate", "overestimate",
                      "only specimen", "across all pages", "takes one status",
                      "geoSpecimens takes no status at all, with or without distinct="):
            assert words in plain, (path, words)
        for route in five:
            assert route.replace("/v4", "") in plain, (path, route)
        listed_five = "/taxa, /distinctTaxa, /geolocaleTaxa, /bioregionTaxa and /unimagedGeolocaleTaxa"
        assert listed_five in plain.replace("/v4/", "/"), (path, "the five endpoints of status, in one list")


# --- v3.1 is not changed ------------------------------------------------------------------------------------------

def test_v31_is_not_changed():
    """While v4 is closed v3.1 answers (with up=1) every name as before, takes no allNames and says nothing about
    names; once v4 is open every v3.1 data route is 410, as before."""
    def v31(url):
        r = client.get(url + "&up=1")
        assert r.status_code == 200, (url, r.status_code, r.get_data(as_text=True)[:300])
        return r.get_json()
    b = v31("/taxa?limit=500")
    assert sorted(t["taxonName"] for t in b["taxa"]) == names(EVERY) and "names" not in b["metaData"]
    assert sorted(t["taxonName"] for t in v31("/taxa?limit=500&taxarank=genus")["taxa"]) == names(GENERA + NOT_GENERA)
    every = SPECIES + NOT_SPECIES
    assert v31("/distinctTaxa?limit=500&taxarank=species")["taxarank"] == binomials(every, placeholder_genus=False)
    assert v31("/distinctTaxa?limit=500&taxarank=genus")["genera"] == sorted({r[4] for r in every})
    assert v31("/distinctTaxa?limit=500&taxarank=subfamily")["subfamilies"] == sorted({r[3] for r in every})
    assert len(v31("/geolocaleTaxa?geolocaleName=Madagascar&limit=500")["geolocaleTaxa"]) == len(EVERY)
    assert len(v31("/bioregionTaxa?bioregionName=Malagasy&limit=500")["bioregionTaxa"]) == len(EVERY)
    assert v31("/unimagedGeolocaleTaxa?geolocaleName=Madagascar&limit=500")["metaData"][
        "unimagedGeolocaleTaxaCount"] == len(every)
    assert client.get("/taxa?allNames=true&up=1").status_code == 400
    with opened():
        assert client.get("/taxa?taxarank=species&up=1").status_code == 410


def test_one_definition_for_every_route():
    """The rule is written once (api_v4.NAMED_TAXON, api_v4.NAMED_SPECIMEN) and applied by one helper for each kind of
    list (named_taxa, named_specimens); every list route calls it."""
    import ast
    tree = ast.parse(open(api.__file__, encoding="utf8").read())
    calls = {}
    for fn in ast.walk(tree):
        if isinstance(fn, ast.FunctionDef):
            for node in ast.walk(fn):
                if (isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute)
                        and node.func.attr in ("named_taxa", "named_specimens")):
                    calls.setdefault(fn.name, set()).add(node.func.attr)
    assert calls == {"getTaxa": {"named_taxa"}, "getGeolocaleTaxa": {"named_taxa"},
                     "getBioregionTaxa": {"named_taxa"}, "getUnimagedGeolocaleTaxa": {"named_taxa"},
                     "getDistinctTaxa": {"named_specimens"}, "getGeoSpecimens": {"named_specimens"}}, calls
    assert sorted(api_v4.NAMES_ROUTES) == sorted(calls)
    assert api_v4.NOT_SPECIES_STATUSES == ("indetermined", "unidentifiable", "unrecognized")


if __name__ == "__main__":
    setup()
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:  # noqa: BLE001
                failed += 1
                import traceback
                traceback.print_exc()
                print("FAIL", name, repr(e))
    sys.exit(1 if failed else 0)
