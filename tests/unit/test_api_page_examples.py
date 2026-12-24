"""The examples of the API page (api.do) are version 4 requests that work (Brian Fisher, 2026-12-24, decision D-606:
"every example to /v4/ with a key needed said once and each example tested with a key").

Each example address of web/documentation/api/apiV3_1-body.jsp is requested through the version 4 front door:
with a key the answer is HTTP 200, without a key HTTP 401 (api_key_required). The requests run against an empty
SQLite database (the tables of the API's own models, with the two places the examples name), so the test proves that the route exists in version 4, that
every parameter of the example is accepted and that the request is well formed; it does not prove what data a
request returns. An example whose route reads MySQL-only SQL is named in MYSQL_ONLY: for it the test proves only
that route, parameters and key are not refused (the end-to-end suite requests it on staging).

Run inside the API image (CI, .github/workflows/tests.yaml) or locally with Flask and SQLAlchemy 1.4 installed:
  API_DIR=api/v3.1 REPO_DIR=. python3 tests/unit/test_api_page_examples.py
"""
import contextlib
import datetime
import os
import re
import sys
from urllib.parse import quote

sys.path.insert(0, os.environ.get("API_DIR", "/api"))
import api  # noqa: E402
import api_keys  # noqa: E402
import api_v4  # noqa: E402

from sqlalchemy import create_engine, text  # noqa: E402
from sqlalchemy.orm import scoped_session, sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = next((d for d in (os.environ.get("REPO_DIR"), os.path.join(HERE, "..", ".."))
             if d and os.path.isfile(os.path.join(d, "web", "documentation", "api", "apiV3_1-body.jsp"))), None)
PAGE = os.path.join(REPO, "web", "documentation", "api", "apiV3_1-body.jsp") if REPO else None

# Routes that read with SQL only MySQL understands: their examples are checked for route and parameters only.
MYSQL_ONLY = ("unimagedGeolocaleTaxa",)

data_engine = create_engine("sqlite://", poolclass=StaticPool, connect_args={"check_same_thread": False})
api.Base.metadata.create_all(data_engine)
api.session = scoped_session(sessionmaker(bind=data_engine))
api.engine = data_engine
client = api.application.test_client()
api_v4.clock = lambda: datetime.datetime(2026, 12, 24, 10, 0, 15)
KEY = []


def setup():
    # the two places the examples name (a place the API does not know is answered with 404, not with an empty list)
    with data_engine.begin() as c:   # the table two routes read with SQL of their own
        c.execute(text("create table if not exists specimen (code text primary key, localitycode text, taxon_name text,"
                       " genus text, species text, caste text, subcaste text, status text, country text, adm1 text,"
                       " family text, flag text)"))
    s = api.session()
    s.add(api.Geolocale(id="1", name="Comoros", georank="country", parent="Eastern Africa", isValid="1"))
    s.add(api.Geolocale(id="2", name="California", georank="adm1", parent="United States", isValid="1"))
    s.commit()
    api.session.remove()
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


def examples():
    page = open(PAGE, encoding="utf-8").read()
    found = re.findall(r'<code class="example"><%= apiDomainApp %>(/\w+\?[^<]*)</code>', page)
    return [e.strip().replace("&amp;", "&") for e in found]


def test_the_page_has_its_examples():
    assert len(examples()) >= 40, "the examples of the API page are <code class=\"example\"> addresses: %d found" % len(examples())


def test_every_example_is_answered_by_version_4_with_a_key():
    bad = []
    for e in examples():
        route = e.split("?")[0].lstrip("/")
        url = "/v4" + quote(e, safe="/?&=,%")
        with opened():
            r = client.get(url, headers={"CF-Connecting-IP": "198.51.100.7", "X-API-Key": KEY[0]})
        if route in MYSQL_ONLY:
            # its SQL does not run on SQLite (HTTP 500 here); a refused parameter, route or key would be 400, 404, 401
            if r.status_code in (400, 401, 404, 410):
                bad.append((e, r.status_code, r.get_data(as_text=True)[:160]))
        elif r.status_code != 200:
            bad.append((e, r.status_code, r.get_data(as_text=True)[:160]))
    assert not bad, bad


def test_every_example_needs_a_key():
    for e in examples():
        with opened():
            r = client.get("/v4" + quote(e, safe="/?&=,%"), headers={"CF-Connecting-IP": "198.51.100.8"})
        assert r.status_code == 401 and r.get_json()["error"] == "api_key_required", (e, r.status_code)


def test_no_example_has_a_bare_ampersand():
    # In HTML text "&para", "&not", "&copy" and others are decoded even without a semicolon,
    # so "&parent=" would show as a pilcrow followed by "nt=". Every "&" of an example is written "&amp;".
    page = open(PAGE, encoding="utf-8").read()
    bad = re.findall(r'<code class="example">[^<]*&(?!amp;)[^<]*</code>', page)
    assert not bad, "examples with a bare & (write &amp;): %s" % bad[:3]


if __name__ == "__main__":
    if PAGE is None:
        print("  (the API page is not mounted, skipped)")
        sys.exit(0)
    setup()
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as ex:  # noqa: BLE001
                failed += 1
                print("FAIL", name, repr(ex)[:1500])
    sys.exit(1 if failed else 0)
