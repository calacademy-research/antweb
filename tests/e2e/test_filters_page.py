"""The All filters page (filters.do, 2026-12-19): every filter on one screen in four groups, the smart box on top,
a link to the classic form, and a search sent from it that finds specimens. Anonymous and read-only.
"""
from antweb import BASE_URL, TIMEOUT, new_session


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def test_the_page_shows_the_groups_and_the_place_lists():
    r = _get("/filters.do")
    assert r.status_code == 200, r.status_code
    html = r.text
    for group in ("Taxon", "Place", "Collecting", "Specimen"):
        assert "<legend>%s</legend>" % group in html, group
    assert "name='country'" in html and "name='bioregion'" in html, "the place lists are missing"
    assert 'class="smart_box ' in html and "/advSearch.do" in html


def test_a_search_from_the_page_finds_specimens():
    # what the page sends for genus Mystrium, country Madagascar, View images (empty fields are left out by the page)
    r = _get("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
             "&resultRank=specimen&genusSearchType=equals&genus=Mystrium&country=Madagascar&output=viewImages")
    assert r.status_code == 200 and "Mystrium" in r.text, r.status_code


def test_header_and_classic_form_link_the_new_page():
    html = _get("/advSearch.do").text
    assert 'id="adv_try_new"' in html and "/filters.do" in html
    assert 'advanced_search_link"><a href="' in html and '/filters.do">Advanced search</a>' in html


# Reviewers' round of 2026-12-21: pasted lists, more filters, the place check, stored values under text fields.

def _json(path, params):
    r = new_session().get(BASE_URL + path, params=params, timeout=max(TIMEOUT, 60))
    assert r.status_code == 200, (params, r.status_code)
    assert "json" in r.headers.get("Content-Type", ""), r.headers.get("Content-Type")
    return r.json()


def test_the_page_has_the_list_boxes_and_more_filters():
    html = _get("/filters.do").text
    assert "<legend>Paste a list</legend>" in html and 'id="af_codes"' in html and 'id="af_names"' in html
    assert 'id="af_more"' in html and 'name="localityName"' in html and 'name="created"' in html
    assert 'value="genusList"' in html and "searchForm.js" in html


def test_the_place_check_names_a_misspelt_place_and_a_shared_name():
    results = _json("/suggest.do", {"type": "place", "q": "Comoros\nMadagasgar\nGeorgia"})["results"]
    by = {r["entry"]: r for r in results}
    assert by["Comoros"]["status"] == "ok", by["Comoros"]
    assert by["Madagasgar"]["status"] == "none" and by["Madagasgar"].get("nearest") == "Madagascar", by["Madagasgar"]
    assert by["Georgia"]["status"] == "choice", by["Georgia"]
    entries = [c["entry"] for c in by["Georgia"]["choices"]]
    assert "country:Georgia" in entries and "adm1:Georgia (United States)" in entries, entries


def test_a_place_written_with_its_kind_is_searched():
    base = ("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
            "&resultRank=genus&output=list&places=")
    r = _get(base + "country%3AGeorgia")
    assert r.status_code == 200 and "Georgia" in r.text and "Not enough search criteria" not in r.text, r.status_code
    r = _get(base + "adm1%3AGeorgia+%28United+States%29")
    assert r.status_code == 200 and "Georgia" in r.text and "Not enough search criteria" not in r.text, r.status_code


def test_stored_collectors_are_suggested_most_frequent_first():
    import time
    data = {}
    for _ in range(18):                      # the lists are read after the start (postInitialize): wait up to 3 minutes
        data = _json("/suggest.do", {"type": "collectedBy", "q": "fisher"})
        if data.get("loaded"):
            break
        time.sleep(10)
    assert data.get("loaded"), "the stored values were not read"
    values = data["values"]
    assert 1 <= len(values) <= 12, len(values)
    counts = [v["count"] for v in values]
    assert counts == sorted(counts, reverse=True) and counts[0] > 0, counts
    assert all("fisher" in v["value"].lower() for v in values), values
    assert _json("/suggest.do", {"type": "method", "q": "zzzzqqqq"})["values"] == []
