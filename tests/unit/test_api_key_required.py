"""The AntWeb API needs a free key (decided by Brian Fisher, 2026-12-23: "there is no issue to shut this down: just
direct them to the key request"). One step, no stages:

- a v4 data request without a key gets HTTP 401 with a clear JSON answer instead of data: the API needs a free key,
  where to register, how to send it. Every data route: the test walks the url maps, so a new route cannot be left
  open by mistake; the addresses that stay open without a key are an explicit list (api_v4.OPEN_WITHOUT_KEY);
- two addresses stay open without a key, the ones the uptime checks call: /v4/ (the API's front door) and
  /v3.1/site-check (Caddy sends it to the website, it never reaches the API). Also /v3.1/ (the signpost for old
  programs, read by the smoke run after each deploy) and OPTIONS requests;
- key holders see no change: the same answer, limits and counting (api_usage_daily); an unknown or revoked key is
  401 with the text it had;
- a refused request without a key is counted as a refusal on the row of all visitors without a key (key_id 0);
- the server setting v4KeyRequired=false in etc/api-db.properties brings the no-key level back without a deploy
  (the rollback); without the line a key is needed.

Uses the small SQLite databases of test_api_v4.py. Run inside the API image (CI, .github/workflows/tests.yaml):
  docker run --rm --entrypoint python -v "$PWD/tests/unit:/t:ro" -v "$PWD/docker/caddy:/caddy:ro" antweb/api:dev /t/test_api_key_required.py
or locally with Flask and SQLAlchemy 1.4 installed:
  API_DIR=api/v3.1 python3 tests/unit/test_api_key_required.py
"""
import contextlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import test_api_v4 as t  # noqa: E402  (the fixtures: data, keys, counters, clock)

api, api_keys, api_v4, client, get, text = t.api, t.api_keys, t.api_v4, t.client, t.get, t.text

REGISTER = "https://www.antweb.org/apiKey.do"
BODY = {
    "error": "api_key_required",
    "message": "The AntWeb API needs a free key. Register at https://www.antweb.org/apiKey.do; it takes a minute."
               " Send the key in the X-API-Key header.",
    "getAKey": REGISTER,
    "keyHeader": "X-API-Key",
    "documentation": "https://www.antweb.org/api.do",
}


@contextlib.contextmanager
def key_optional():
    """The rollback setting (v4KeyRequired=false): the no-key level as it was before 2026-12-23."""
    api.V4_KEY_REQUIRED = False
    try:
        yield
    finally:
        api.V4_KEY_REQUIRED = True


def usage_rows(sql, **params):
    with api_v4.usage.engine.connect() as c:
        return [tuple(r) for r in c.execute(text(sql), params)]


def test_the_open_addresses_are_an_explicit_list():
    assert api_v4.OPEN_WITHOUT_KEY == ("front",), api_v4.OPEN_WITHOUT_KEY
    rules = {r.endpoint: r.rule for r in api_v4.app.url_map.iter_rules()}
    # the whole v4 application: its front door and the one rule every data route goes through (no static files)
    assert rules == {"front": "/", "data": "/<name>"}, rules
    # v3.1: its front door only; every other rule is a data route (410 since v4 opened, below)
    assert api.UNCHECKED_ENDPOINTS == ("hello", "static"), api.UNCHECKED_ENDPOINTS


def test_every_v4_data_route_without_a_key_is_401_with_the_message():
    t.fresh_usage()
    names = sorted(api_v4.routes())
    assert len(names) >= 13 and "specimens" in names and "taxa" in names, names
    with t.opened():
        for rule in api_v4.app.url_map.iter_rules():
            if rule.endpoint in api_v4.OPEN_WITHOUT_KEY:
                continue
            assert rule.rule == "/<name>", "a new v4 rule must be on the list of open addresses or need a key: " + rule.rule
            for name in names:
                for query in ("", "?limit=1", "?ndjson=true", "?noSuchParameter=1", "?total=true"):
                    r = get("/v4/" + name + query)
                    assert r.status_code == 401, (name, query, r.status_code, r.get_data(as_text=True)[:200])
                    assert r.get_json() == BODY, (name, query, r.get_json())
    # nothing was counted as a request or as records, for nobody
    assert usage_rows("select count(*) from api_rate") == [(0,)]
    assert usage_rows("select sum(requests), sum(records) from api_usage_daily") == [(0, 0)]


def test_the_message_names_the_registration_page_and_the_header():
    t.fresh_usage()
    with t.opened():
        j = get("/v4/specimens?country=Madagascar").get_json()
    assert REGISTER in j["message"] and j["getAKey"] == REGISTER == api_keys.GET_A_KEY_URL, j
    assert "X-API-Key" in j["message"] and j["keyHeader"] == api_keys.KEY_HEADER, j
    assert "free key" in j["message"] and "it takes a minute" in j["message"], j["message"]
    assert j["message"] == api_keys.KEY_REQUIRED_MESSAGE and j["error"] == api_keys.KEY_REQUIRED_ERROR
    assert "specimens" not in j and "metaData" not in j, "no data without a key"


def test_the_monitor_addresses_answer_200_without_a_key():
    t.fresh_usage()
    with t.opened():
        r = client.get("/v4/")
        j = r.get_json()
        assert r.status_code == 200 and j["name"] == "Antweb API v4" and j["status"] == "open", (r.status_code, j)
        assert j["getAKey"] == REGISTER and j["keyHeader"] == "X-API-Key", j
        assert j["routes"] == ["/v4/" + n for n in sorted(api_v4.routes())], j["routes"]
        for k in ("limits", "fieldNames", "paging", "countries", "families", "documentation", "terms",
                  "guideForPrograms", "terms_of_use", "contact", "citation", "license"):
            assert k in j, k
        # it says a key is needed, and no longer promises data without one
        assert j["keyRequired"] is True and "needs a free key" in j["message"] and REGISTER in j["message"], j["message"]
        assert j["limits"]["registeredKey"] == {"requestsPerMinute": 60, "requestsPerDay": 5000,
                                                "recordsPerAnswer": 500, "recordsPerDay": 50000}, j["limits"]
        assert isinstance(j["limits"]["withoutKey"], str) and REGISTER in j["limits"]["withoutKey"], j["limits"]
        assert "without a key are per visitor" not in j["limits"]["note"], j["limits"]["note"]
        # the front door of v3.1 (the smoke run after each deploy reads it): 200, "ended", v4 open
        r = client.get("/")
        j = r.get_json()
        assert r.status_code == 200 and j["name"] == "Antweb API V3.1" and j["status"] == "ended", (r.status_code, j)
        assert j["v4"]["status"] == "open" and j["v4"]["getAKey"] == REGISTER, j["v4"]
        # the front door with a key sent by mistake, good or bad: still 200
        assert get("/v4/", key=t.KEYS["revoked"]).status_code == 200
        # OPTIONS (what a browser asks before a request with the key header) never needs a key
        r = client.open("/v4/specimens", method="OPTIONS")
        assert r.status_code == 200 and "GET" in r.headers.get("Allow", ""), (r.status_code, dict(r.headers))
    assert usage_rows("select count(*) from api_usage_daily") == [(0,)], "the front doors are not counted"


def test_site_check_never_reaches_the_api():
    """/v3.1/site-check is the website's own uptime check: Caddy hands it to Tomcat before the API's /v3.1/* route,
    so the API's key rule cannot touch it."""
    if t.CADDY is None:
        print("  (docker/caddy not mounted, skipped)")
        return
    for name in ("Caddyfile", "Caddyfile.common"):
        text_ = open(os.path.join(t.CADDY, name)).read()
        at = text_.index("handle /v3.1/site-check {")
        block = text_[at:text_.index("handle_path /v3.1/*", at)]
        assert "rewrite * /util.do?action=isBusy" in block and "reverse_proxy antweb:8080" in block, name
        assert "api:5000" not in block, name


def test_a_valid_key_sees_no_change_and_is_counted():
    t.fresh_usage()
    with t.opened():
        r = get("/v4/specimens?country=Madagascar&limit=7", key=t.KEYS["registered"])
        j = r.get_json()
        assert r.status_code == 200 and len(j["specimens"]) == 7, (r.status_code, r.get_data(as_text=True)[:200])
        assert j["metaData"]["level"] == "key" and r.headers["X-AntWeb-Level"] == "key"
        assert j["metaData"]["total"] == 40 and j["metaData"]["recordsLeftToday"] == 50000 - 7, j["metaData"]
        assert "specimenCode" in j["specimens"][0] and "localityCode" in j["specimens"][0]
        # the limits of a registered key: 500 records an answer
        r = get("/v4/specimens?limit=9999", key=t.KEYS["registered"])
        assert r.status_code == 200 and len(r.get_json()["specimens"]) == 40 and r.get_json()["metaData"]["limit"] == 500
        # a key's own limits still hold (2 a minute), with the text for key holders
        assert get("/v4/taxa?limit=1", key=t.KEYS["tight"]).status_code == 200
        assert get("/v4/taxa?limit=1", key=t.KEYS["tight"]).status_code == 200
        r = get("/v4/taxa?limit=1", key=t.KEYS["tight"])
        assert r.status_code == 429 and "the limit for your key: 2 requests a minute" in r.get_json()["error"], r.get_json()
    rows = usage_rows("select key_id, requests, records, limited from api_usage_daily order by key_id")
    assert rows == [(1, 2, 47, 0), (6, 2, 0, 1)], rows       # per key; no row for visitors without a key


def test_an_unknown_or_revoked_key_is_401_as_before():
    t.fresh_usage()
    with t.opened():
        for bad in (t.KEYS["revoked"], t.KEYS["pending"], api_keys.new_key(), "aw_short", "not-a-key", ""):
            r = get("/v4/specimens?limit=1", key=bad)
            assert r.status_code == 401, (bad[:6], r.status_code)
            assert r.get_json() == {"error": "This API key is not valid. Get a free key at " + REGISTER + "."}, r.get_json()
        # a key in the web address: 400 with its own text, as before (it says where the key belongs)
        r = get("/v4/specimens?apiKey=" + t.KEYS["registered"])
        assert r.status_code == 400 and "X-API-Key header" in r.get_json()["error"], r.get_json()
        # an address that is no route: 404, as before
        assert get("/v4/noSuchRoute").status_code == 404


def test_a_refused_request_without_a_key_is_counted_as_a_refusal():
    t.fresh_usage()
    with t.opened():
        for _ in range(3):
            assert get("/v4/specimens?limit=1").status_code == 401
        assert get("/v4/taxa", ip="203.0.113.9").status_code == 401
    # key_id 0 = all visitors without a key: 4 refusals, no request, no record
    assert usage_rows("select key_id, requests, records, limited from api_usage_daily") == [(0, 0, 0, 4)]
    # if the counter database fails, the answer is still the 401 (the refusal does not depend on the count)
    store = api_v4.usage

    class Broken:
        def __getattr__(self, name):
            raise RuntimeError("counter database is down")
    api_v4.usage = Broken()
    try:
        with t.opened():
            r = get("/v4/specimens?limit=1")
            assert r.status_code == 401 and r.get_json() == BODY, (r.status_code, r.get_json())
    finally:
        api_v4.usage = store


def test_while_v4_is_closed_nothing_changes():
    t.fresh_usage()
    r = get("/v4/specimens?limit=1")
    assert r.status_code == 503 and r.get_json()["error"] == api_v4.NOT_OPEN_MESSAGE, r.get_json()
    assert get("/v4/specimens?limit=1", key=t.KEYS["admin"]).status_code == 200


def test_the_setting_is_one_line_and_a_key_is_needed_without_it():
    f = api.readV4KeyRequired
    assert f({}, env={}) is True and f({"v4Open": "true"}, env={}) is True
    for off in ("false", "False", " no ", "0", "off"):
        assert f({"v4KeyRequired": off}, env={}) is False, off
    for on in ("true", "", "yes", "1", "anything else"):
        assert f({"v4KeyRequired": on}, env={}) is True, on
    assert f({"v4KeyRequired": "true"}, env={"API_V4_KEY_REQUIRED": "false"}) is False     # tests and development
    assert api.V4_KEY_REQUIRED is True, "a key is needed unless the server's settings file says otherwise"


def test_the_rollback_setting_brings_the_no_key_level_back():
    t.fresh_usage()
    with t.opened(), key_optional():
        r = get("/v4/specimens?limit=100")
        j = r.get_json()
        assert r.status_code == 200 and len(j["specimens"]) == 25 and j["metaData"]["level"] == "no key", r.status_code
        front = client.get("/v4/").get_json()
        assert front["keyRequired"] is False and front["limits"]["withoutKey"]["recordsPerAnswer"] == 25, front["limits"]
        assert front["message"] == "The AntWeb API v4 is open. Send your free key in the X-API-Key header."
    assert usage_rows("select key_id, requests, records, limited from api_usage_daily") == [(0, 1, 25, 0)]


if __name__ == "__main__":
    t.setup()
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
