"""API v4: the taxon lists follow the general rule of taxonomic counts (Brian Fisher, 2026-12-23 15:10).

"a specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no further":
"(indet)" is never a species, a placeholder such as "(myrmicinae)" is never a genus, "(formicidae)" is never a
subfamily, and names AntCat calls unidentifiable or unrecognized are not species. One test for each item of his
request:
  1. by default the species list returns species only, the genus list no placeholders, the subfamily list no
     "(formicidae)"
  2. allNames=true gives those names (so do status=indetermined and the like, and a name asked for by taxonName=)
  3. specimen records do not change: every specimen is returned with the name it has
  4. totals follow the list returned
  5. the API page and llms.txt name the option with an example

Read-only. Items 1 to 4 need the staging test key (ANTWEB_TEST_API_KEY, antweb.py); item 5 reads public pages.
The same rules on a small database of their own: tests/unit/test_api_taxon_lists.py.
"""
import pytest
import requests

from antweb import API_KEY_ENV, API_KEY_HEADER, BASE_URL, IS_PRODUCTION, TIMEOUT, api_test_key, new_session

NOT_SPECIES_STATUSES = ("indetermined", "unidentifiable", "unrecognized")
PAGE = 500


def v4(route, query):
    """The JSON of /v4/<route>?<query> with the staging test key; skips without it."""
    if IS_PRODUCTION:
        pytest.skip("the test key is a staging key")
    if not api_test_key():
        pytest.skip(f"{API_KEY_ENV} is not set: v4 cannot be asked")
    headers = {API_KEY_HEADER: api_test_key(), "User-Agent": new_session().headers["User-Agent"]}
    r = requests.get(f"{BASE_URL}/v4/{route}?{query}", timeout=max(TIMEOUT, 120), headers=headers, allow_redirects=False)
    if r.status_code == 401:
        pytest.skip("the server refused the test key: make a new one with tools/api/create-test-key.py")
    assert r.status_code == 200, (route, query, r.status_code, r.text[:300])
    return r.json()


def placeholder(value):
    """A value that says "not identified to this rank": in parentheses, or indet / undet."""
    v = (value or "").strip().lower()
    return v.startswith("(") or v in ("indet", "undet")


def not_at_its_rank(t):
    """Why a /taxa row is not a species, genus or subfamily under the rule, or None."""
    rank = t.get("taxarank")
    if (t.get("status") or "").lower() in NOT_SPECIES_STATUSES:
        return "status " + t["status"]
    if rank in ("species", "subspecies") and (placeholder(t.get("species")) or placeholder(t.get("genus"))):
        return "not identified to species"
    if rank == "genus" and placeholder(t.get("genus")):
        return "a placeholder genus"
    if rank == "subfamily" and placeholder(t.get("subfamily")):
        return "a placeholder subfamily"
    return None


def test_item_1_the_default_lists_hold_no_unidentified_names():
    """The species, genus and subfamily lists of /v4/taxa, and the names /v4/distinctTaxa reads from the specimens of
    Madagascar: no "(indet)", no "(myrmicinae)", no "(formicidae)", no unidentifiable or unrecognized name."""
    for query in ("taxarank=species&genus=pheidole", "taxarank=species&genus=camponotus", "taxarank=genus",
                  "taxarank=subfamily", "subfamily=myrmicinae&taxarank=genus"):
        body = v4("taxa", query + f"&limit={PAGE}")
        assert body["metaData"].get("names") == "identified", (query, body["metaData"])
        wrong = [(t["taxonName"], not_at_its_rank(t)) for t in body["taxa"] if not_at_its_rank(t)]
        assert body["taxa"] and not wrong, (query, wrong[:5])
    for rank, field in (("species", "taxarank"), ("genus", "genera"), ("subfamily", "subfamilies")):
        got = v4("distinctTaxa", f"country=Madagascar&taxarank={rank}&limit={PAGE}")[field]
        wrong = [n for n in got if n and ("(" in n or n.split(" ")[0].lower() in ("indet", "undet"))]
        assert got and not wrong, (rank, wrong[:5])
    for query in ("taxarank=genus", "taxarank=species"):
        rows = v4("geolocaleTaxa", f"geolocaleName=Madagascar&{query}&limit={PAGE}")["geolocaleTaxa"]
        wrong = [(t["taxonName"], not_at_its_rank(t)) for t in rows if not_at_its_rank(t)]
        assert rows and not wrong, (query, wrong[:5])


def test_item_2_all_names_gives_them_and_so_does_a_status_filter():
    """allNames=true returns the names the default leaves out (the "(indet)" names of the species list, the
    placeholder genera); status=indetermined returns "(indet)" names without it; a name asked for by name is given."""
    default = v4("taxa", "taxarank=species&genus=pheidole&total=true&limit=1")["metaData"]["total"]
    every = v4("taxa", "taxarank=species&genus=pheidole&allNames=true&total=true&limit=1")["metaData"]
    assert every["names"] == "allNames" and every["total"] > default, (default, every)
    indet = v4("taxa", f"status=indetermined&limit={PAGE}")
    assert indet["metaData"]["names"] == "allNames", indet["metaData"]
    assert indet["taxa"] and all(t["status"] == "indetermined" for t in indet["taxa"]), indet["taxa"][:3]
    name = indet["taxa"][0]["taxonName"]
    by_name = v4("taxa", "taxonName=" + requests.utils.quote(name, safe=""))["taxa"]
    assert [t["taxonName"] for t in by_name] == [name], by_name
    genera = v4("taxa", f"taxarank=genus&allNames=true&limit={PAGE}")
    assert genera["metaData"]["total"] > v4("taxa", "taxarank=genus&limit=1")["metaData"]["total"], genera["metaData"]
    # allNames is true or false
    key = {API_KEY_HEADER: api_test_key(), "User-Agent": new_session().headers["User-Agent"]}
    r = requests.get(BASE_URL + "/v4/taxa?allNames=yes", timeout=TIMEOUT, headers=key, allow_redirects=False)
    assert r.status_code == 400 and r.json()["error"] == "allNames must be true or false.", r.text[:200]


def test_item_3_specimen_records_keep_their_names():
    """/v4/specimens returns the specimens identified only to genus, with the name they have, and says nothing about
    names; their number is the same with and without the taxon lists' default."""
    body = v4("specimens", "status=indetermined&country=Madagascar&limit=20")
    assert body["specimens"], "no specimen of Madagascar is identified only to genus"
    assert "names" not in body["metaData"], body["metaData"]
    for s in body["specimens"]:
        assert s["status"] == "indetermined" and "(indet)" in (s["species"] or ""), (s["specimenCode"], s["species"])
    one = body["specimens"][0]
    again = v4("specimens", "specimenCode=" + requests.utils.quote(one["specimenCode"], safe=""))["specimens"]
    assert [(s["specimenCode"], s["antwebTaxonName"]) for s in again] == [(one["specimenCode"], one["antwebTaxonName"])]
    # the genus filter still finds them
    genus = one["genus"]
    of_genus = v4("specimens", f"genus={requests.utils.quote(genus)}&species=(indet)&country=Madagascar&limit=5")
    assert of_genus["specimens"] and of_genus["metaData"]["total"] >= 1, (genus, of_genus["metaData"])


def test_item_4_totals_follow_the_list_returned():
    """metaData.total of /v4/taxa is the number of names the pages hold, with and without allNames; the counts of the
    other lists are the names returned."""
    for query in ("taxarank=species&genus=mystrium", "taxarank=species&genus=mystrium&allNames=true",
                  "taxarank=subfamily", "taxarank=subfamily&allNames=true"):
        names, total, offset = [], None, 0
        while True:
            body = v4("taxa", f"{query}&limit=50&offset={offset}")
            if total is None:
                total = body["metaData"]["total"]
            assert body["metaData"]["taxonCount"] == body["metaData"]["returned"] == len(body["taxa"]), body["metaData"]
            names += [t["taxonName"] for t in body["taxa"]]
            if body["metaData"]["complete"] or not body["taxa"]:
                break
            offset += 50
        assert total == len(names) == len(set(names)), (query, total, len(names))
        if "allNames" not in query:
            for t in v4("taxa", f"{query}&limit={PAGE}")["taxa"]:
                assert not_at_its_rank(t) is None, (query, t["taxonName"])
    body = v4("distinctTaxa", f"country=Madagascar&taxarank=genus&limit={PAGE}")
    assert body["metaData"]["count"] == len(body["genera"]), body["metaData"]
    body = v4("geolocaleTaxa", f"geolocaleName=Madagascar&taxarank=genus&limit={PAGE}")
    assert body["metaData"]["geolocaleCount"] == len(body["geolocaleTaxa"]), body["metaData"]


def test_valid_alone_and_valid_plus_morphospecies_are_one_request_each():
    """Brian Fisher, 2026-12-23 19:18: "valid, formally described species only" (status=valid, no morphospecies) and
    "valid species plus recognized morphospecies" (status=valid,morphotaxon) are one request each; the total of the
    second is the sum of the two statuses, counted across all pages."""
    base = "taxarank=species&subfamily=myrmicinae&total=true&limit=50"
    valid = v4("taxa", base + "&status=valid")
    morpho = v4("taxa", base + "&status=morphotaxon")
    both = v4("taxa", base + "&status=valid,morphotaxon")
    assert valid["taxa"] and {t["status"] for t in valid["taxa"]} == {"valid"}, valid["taxa"][:2]
    assert {t["status"] for t in both["taxa"]} <= {"valid", "morphotaxon"}, both["taxa"][:2]
    assert both["metaData"]["total"] == valid["metaData"]["total"] + morpho["metaData"]["total"], (
        both["metaData"], valid["metaData"]["total"], morpho["metaData"]["total"])
    assert both["metaData"]["total"] > len(both["taxa"]) == 50, both["metaData"]     # the total is not the page
    assert both["metaData"]["names"] == "identified", both["metaData"]
    place = v4("geolocaleTaxa", f"geolocaleName=Madagascar&taxarank=species&status=valid,morphotaxon&limit={PAGE}")
    assert {t["status"] for t in place["geolocaleTaxa"]} == {"valid", "morphotaxon"}, place["metaData"]


@pytest.mark.parametrize("path, example", [
    ("/api.do", "/v4/taxa?taxarank=species&amp;genus=pheidole&amp;allNames=true"),
    ("/llms.txt", "/v4/taxa?taxarank=species&genus=pheidole&allNames=true"),
])
def test_item_5_the_api_page_and_llms_txt_name_the_option(path, example):
    r = new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 60))
    assert r.status_code == 200, (path, r.status_code)
    for words in ("allNames=true", "metaData.names", example, "(indet)", "(myrmicinae)", "(formicidae)",
                  "status=indetermined", "status=valid,morphotaxon", "species richness"):
        assert words in r.text, (path, words)
