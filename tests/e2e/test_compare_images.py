"""Compare images (the ant team in Madagascar, 2026-12-10): an Advanced Search with Output "Compare images" shows the
images of a few species side by side, one column a species, with a choice of view and caste.

The page carries its data as JSON (script#compare_images_data): the columns in the order the names were pasted,
each with its specimens (types first) and their head, profile and dorsal shots. The browser checks (switching the
view, the caste, enlarging) are in test_browser.py. Read-only.
"""
import json
import re

import pytest
from urllib.parse import quote_plus

from antweb import BASE_URL, TIMEOUT, new_session

SEARCH = "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
NAMES = ["Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi"]
COMPARE = SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("\n".join(NAMES))


def _get(path):
    return new_session().get(BASE_URL + path, timeout=max(TIMEOUT, 120))


def _data(html):
    m = re.search(r'<script id="compare_images_data" type="application/json">(.*?)</script>', html, re.S)
    assert m, "the page has no compare_images_data"
    return json.loads(m.group(1))


def test_the_search_form_offers_compare_images():
    html = _get("/advSearch.do").text
    assert re.search(r'<input type="radio" name="output" value="compareImages"[^>]*>\s*<span>Compare images</span>', html), \
        "no Compare images choice among the visible Show results as buttons"
    assert re.search(r'<button type="submit" id="adv_search_button"', html), "no Search button with a word"


def test_columns_follow_the_pasted_names():
    r = _get(COMPARE)
    assert r.status_code == 200, r.status_code
    assert 'id="compare_images"' in r.text
    assert "\u00c2" not in r.text, "a character of the page is garbled (the page is not sent as UTF-8 text)"
    data = _data(r.text)
    names = [c["name"] for c in data["columns"]]
    assert names[:3] == NAMES or [n for n in names if n in NAMES] == NAMES, names
    for column in data["columns"]:
        assert column["url"].startswith("description.do?genus=mystrium&species="), column["url"]
        if column["name"] in NAMES:
            assert column["specimens"], "%s has no imaged specimen" % column["name"]
        # the images curators picked for the species come first (Brian 2026-12-12), then the types
        picked = [s["picked"] for s in column["specimens"]]
        assert picked == sorted(picked, reverse=True), "%s: picked specimens are not first: %s" % (column["name"], picked)
        # then, for a caste no curator picked, the suggested specimen (Brian 2026-12-13), then the types
        ranks = [-2 if s["picked"] else -1 if s.get("suggested") else 0 if s["type"] in ("holotype", "lectotype", "neotype") else 1 if s["type"] == "syntype"
                 else 2 if s["type"] in ("paratype", "paralectotype") else 3 if s["type"] else 9 for s in column["specimens"]]
        assert ranks == sorted(ranks), "%s: types are not first: %s" % (column["name"], ranks)
        for s in column["specimens"]:
            assert re.fullmatch(r"[a-z0-9._:/()#+-]+", s["code"]), s["code"]
            assert s["caste"] in ("worker", "major", "queen", "male", "other"), s
            assert s["shots"] and set(s["shots"]) <= {"h", "p", "d"}, s
    assert data["imgRoot"].startswith("http"), data["imgRoot"]
    # an image address as the page builds it exists
    s = next(s for c in data["columns"] for s in c["specimens"] if "h" in s["shots"])
    url = "%s/images/%s/%s_h_%d_med.jpg" % (data["imgRoot"], s["code"], s["code"], s["shots"]["h"][0])
    assert re.fullmatch(r"https?://[^/]+/images/[^/]+/[^/]+_h_\d+_med\.jpg", url), url


def test_the_other_criteria_of_the_search_apply():
    everywhere = sum(len(c["specimens"]) for c in _data(_get(COMPARE).text)["columns"])
    # since 2026-12-22 a place among the criteria names the species and their images come from all of AntWeb;
    # "Images from: This search only" (imagesFrom=search) shows the specimens of the place, as before
    comoros = sum(len(c["specimens"]) for c in _data(_get(COMPARE + "&country=Comoros&imagesFrom=search").text)["columns"])
    assert comoros < everywhere, (comoros, everywhere)
    widened = sum(len(c["specimens"]) for c in _data(_get(COMPARE + "&country=Comoros").text)["columns"])
    assert comoros <= widened <= everywhere, (comoros, widened, everywhere)


def test_a_name_without_specimens_is_named_above_the_table():
    r = _get(SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("\n".join(NAMES + ["Zzgenus zzspecies"])))
    assert r.status_code == 200
    assert "1 of 4 names found no specimens in this search: Zzgenus zzspecies" in re.sub(r"\s+", " ", r.text)
    assert "Zzgenus zzspecies" in [c["name"] for c in _data(r.text)["columns"]]


def test_too_many_species_open_a_chooser():
    # Both reviews of 18 Dec and Brian Fisher: a limit leads on. Over 10 species, Compare images lists the species
    # with their specimen counts to choose up to 10, and offers View images of them all; no refusal.
    r = _get(SEARCH + "&output=compareImages&genusSearchType=equals&genus=Camponotus&country=Madagascar")
    assert r.status_code == 200
    assert "species at a time; this search finds" not in r.text, "still refused"
    data = _data(r.text)
    chooser = data.get("chooser")
    assert chooser and len(chooser) > 10, "no species to choose from"
    assert all(c["name"].startswith("Camponotus ") and c["specimens"] >= 1 for c in chooser), chooser[:3]
    counts = [c["specimens"] for c in chooser]
    assert counts == sorted(counts, reverse=True), "species not ordered by specimens with images"
    assert data["chooserMax"] == 10


def test_the_results_of_a_search_link_to_compare_images():
    r = _get(SEARCH + "&searchType=equals&name=" + quote_plus("\n".join(NAMES)))
    m = re.search(r'<a id="tb_compare_images"[^>]*href="([^"]+)"', r.text)
    assert m, "the specimen list has no Compare images link"
    assert "output=compareImages" in m.group(1) and "mystrium" in m.group(1).lower(), m.group(1)
    # the lists by species have the link too
    r = _get(SEARCH.replace("resultRank=specimen", "resultRank=species") + "&searchType=equals&name=" + quote_plus("\n".join(NAMES)))
    m = re.search(r'<a id="tb_compare_images"[^>]*href="([^"]+)"', r.text)
    assert m and "output=compareImages" in m.group(1) and "mystrium" in m.group(1).lower(), "the species list has no Compare images link"


def test_names_pasted_with_their_authors_are_found():
    """"Mystrium rogeri Forel, 1899" from a spreadsheet is Mystrium rogeri (review of #456)."""
    plain = _data(_get(COMPARE).text)
    r = _get(SEARCH + "&output=compareImages&searchType=equals&name="
             + quote_plus("Mystrium rogeri Forel, 1899\nMystrium mysticum Roger, 1862\nMystrium voeltzkowi Forel, 1897"))
    assert r.status_code == 200
    assert "found no specimens" not in r.text, "a name with its author is reported as not found"
    with_authors = _data(r.text)
    assert [(c["name"], len(c["specimens"])) for c in with_authors["columns"]] == [(c["name"], len(c["specimens"])) for c in plain["columns"]]


def test_a_specimen_is_suggested_where_no_curator_picked_one():
    """Brian Fisher 2026-12-13: where no curator picked a specimen for a species and caste, AntWeb suggests one (a full
    head, profile and dorsal set first, a non-type before a type, then the photographers curators pick most often).
    One per species and caste (minor worker, major, queen, male); never where that caste was picked; never a specimen that is also picked."""
    data = _data(_get(COMPARE).text)
    suggested_somewhere = False
    for column in data["columns"]:
        specimens = column["specimens"]
        def pick_caste(s):   # a minor worker and a major are each suggested (Brian Fisher 2026-12-15)
            return s["caste"]
        picked_castes = {pick_caste(s) for s in specimens if s["picked"]}
        by_caste = {}
        for s in specimens:
            assert not (s["picked"] and s.get("suggested")), s["code"]
            if s.get("suggested"):
                c = pick_caste(s)
                assert c not in picked_castes, "%s: a %s is suggested although one was picked" % (column["name"], c)
                assert c not in by_caste, "%s: two %s specimens suggested" % (column["name"], c)
                by_caste[c] = s
        for c, s in by_caste.items():
            suggested_somewhere = True
            same = [x for x in specimens if pick_caste(x) == c]
            full = [x for x in same if set(x["shots"]) == {"h", "p", "d"}]
            if full:
                assert set(s["shots"]) == {"h", "p", "d"}, "%s: suggested %s lacks a view, %s has all three" % (
                    column["name"], s["code"], full[0]["code"])
            if any(not x["type"] for x in full):
                assert not s["type"], "%s: a type is suggested over a non-type with all three views" % column["name"]
        for c in {pick_caste(s) for s in specimens} - picked_castes - {"other"}:
            assert c in by_caste, "%s: no %s picked and none suggested" % (column["name"], c)
    # Mystrium voeltzkowi has no picked worker (staging and production, 13 Dec)
    assert suggested_somewhere, "no specimen is suggested in the three Mystrium columns"


def test_a_species_page_without_a_pick_shows_the_suggested_specimen():
    """Brian Fisher 2026-12-14: a species without a picked worker shows the specimen AntWeb suggests (the rule of
    Compare images) under its head image, marked as suggested. Mystrium voeltzkowi has no picked worker."""
    html = _get("/description.do?genus=mystrium&species=voeltzkowi&rank=species").text
    m = re.search(r'class="suggested_specimen".*?specimen\.do\?code=([A-Za-z0-9_.-]+)', html, re.S)
    assert m, "the species page does not mark its suggested specimen"
    code = m.group(1).lower()
    data = _data(_get(SEARCH + "&output=compareImages&searchType=equals&name=" + quote_plus("Mystrium voeltzkowi")).text)
    workers = [s for c in data["columns"] for s in c["specimens"] if s["caste"] in ("worker", "major")]
    shown = [s for s in workers if s["code"].lower() == code]
    assert shown, "%s is not a worker of Mystrium voeltzkowi on Compare images" % code
    full = [s for s in workers if set(s["shots"]) == {"h", "p", "d"}]
    if full:
        assert set(shown[0]["shots"]) == {"h", "p", "d"}, "%s lacks a view, %s has all three" % (code, full[0]["code"])
    if any(not s["type"] for s in full):
        assert not shown[0]["type"], "a type is shown although a non-type has all three views"


# Michele Esposito, 2026-12-18: 259 CASENT codes pasted in the specimen code box, refused as "217 species".
# A list of specimen codes is shown by specimen (one row a specimen, in the pasted order), whatever the species.
MICHELE = """CASENT4105904 CASENT4108208 CASENT0143529 CASENT0166834 CASENT0169194 CASENT0192286 CASENT0261559
CASENT0261609 CASENT0265017 CASENT0272342 CASENT0369586 CASENT0801399 CASENT0803139 CASENT4024265 CASENT4024607
CASENT4024831 CASENT4024975 CASENT4025023 CASENT4025062 CASENT4025247 CASENT4025641 CASENT4025650 CASENT4025748
CASENT4025764 CASENT4025770 CASENT4025778 CASENT4025780 CASENT4025782 CASENT4025791 CASENT4025994""".split()


def test_a_list_of_specimen_codes_is_shown_by_specimen():
    r = _get(SEARCH + "&output=compareImages&specimenCodeSearchType=equals&specimenCode=" + quote_plus("\n".join(MICHELE)))
    assert r.status_code == 200, r.status_code
    assert "species at a time" not in r.text, "a list of specimen codes was refused for its number of species"
    data = _data(r.text)
    assert data.get("bySpecimen") is True, sorted(data)
    assert data["listed"] == len(MICHELE)
    codes = [row["code"] for row in data["rows"]]
    assert len(data["entries"]) == len(MICHELE), "every pasted code must be accounted for"
    if not codes:
        import pytest
        pytest.skip("none of these codes has images on this server")
    order = [c.lower() for c in MICHELE]
    assert codes == sorted(codes, key=order.index), "rows are not in the pasted order: %s" % codes
    for row in data["rows"]:
        assert row["shots"] and all(len(k) == 1 for k in row["shots"]), row   # a code list keeps every shot (label, ventral)
        assert row["caste"] in ("worker", "major", "queen", "male", "other"), row


class CompareImagesLimit:
    SPECIES = 10


def test_every_pasted_code_is_accounted_for():
    # review of 18 Dec: two Mystrium rogeri workers of one collecting event, a repeat and a code that matches nothing
    codes = ["CASENT0001154", "CASENT0001069", "CASENT0001154", "NO-MATCH-EXAMPLE"]
    r = _get(SEARCH + "&output=compareImages&specimenCodeSearchType=equals&specimenCode=" + quote_plus("\n".join(codes)))
    assert r.status_code == 200, r.status_code
    data = _data(r.text)
    report = data["report"]
    assert (report["pasted"], report["repeated"], report["unmatched"]) == (4, 1, 1), report
    assert [e["code"].lower() for e in data["entries"]] == ["casent0001154", "casent0001069", "no-match-example"], data["entries"]
    assert data["entries"][2]["status"] == "noMatch"
    assert [row["code"] for row in data["rows"]][:2] == ["casent0001154", "casent0001069"], "pasted order not kept"


def test_view_images_shows_the_specimens_of_any_search():
    # Brian Fisher 18 Dec: View images for any search, by specimen, in pages; no species limit
    r = _get(SEARCH + "&output=viewImages&searchType=equals&name=" + quote_plus("Mystrium rogeri"))
    assert r.status_code == 200, r.status_code
    data = _data(r.text)
    assert data.get("bySpecimen") is True and data.get("fromList") is False, sorted(data)
    assert data["rows"] and all(row["name"] == "Mystrium rogeri" for row in data["rows"]), data["rows"][:3]
    assert data["page"] == 1 and data["pages"] >= 1 and data["total"] >= len(data["rows"])


def test_view_images_of_a_large_search_is_paged_not_refused():
    # one=0: all specimens (View images opens with one specimen per species since 2026-12-22)
    r = _get(SEARCH + "&output=viewImages&one=0&genusSearchType=equals&genus=Camponotus&country=Madagascar&page=2")
    assert r.status_code == 200, r.status_code
    assert "species at a time" not in r.text
    data = _data(r.text)
    assert data["page"] == 2 and data["pages"] >= 2, (data["page"], data["pages"])
    assert len(data["rows"]) <= 300


def test_the_search_form_offers_view_images():
    html = _get("/advSearch.do").text
    assert re.search(r'<input type="radio" name="output" value="viewImages"[^>]*>\s*<span>View images</span>', html), \
        "no View images choice on the search form"


def _taxon_tool(page, tool_id):
    import html as _html
    m = re.search(r'<a id="' + tool_id + r'"[^>]*href="([^"]+)"', _get(page).text)
    assert m, "no " + tool_id + " on " + page
    href = _html.unescape(m.group(1))
    return href[href.index("/advancedSearch.do"):]


@pytest.mark.parametrize("page,tools", [
    ("/images.do?genus=mystrium&rank=genus&project=allantwebants", ("taxon_view_images", "taxon_compare_species")),
    ("/images.do?genus=mystrium&species=rogeri&rank=species&project=allantwebants", ("taxon_view_images", "taxon_compare_species")),
    ("/images.do?subfamily=amblyoponinae&rank=subfamily&project=allantwebants", ("taxon_view_images",))])
def test_view_images_and_compare_images_lead_back_to_the_images_page(page, tools):
    """The Navigator, 27 Dec 2026: from the Images page of a genus, species or subfamily these two had no link back."""
    import html as _html
    for tool in tools:
        text = _get(_taxon_tool(page, tool)).text
        back = re.search(r'<a id="back_to_images_page"[^>]*href="([^"]+)"', text)
        assert back, tool + ": no way back to the Images page"
        href = _html.unescape(back.group(1))
        assert href.endswith(page), (tool, href)
        assert "imagesPage" not in re.search(r'<a id="edit_search"[^>]*href="([^"]+)"', text).group(1)
    overview = page.replace("/images.do", "/description.do")
    assert 'id="back_to_images_page"' not in _get(_taxon_tool(overview, tools[0])).text


def test_taxon_page_view_images_and_compare_species():
    # Brian Fisher 18 Dec: taxon pages offer View images and Compare species beside the old Compare Images
    page = "/description.do?genus=mystrium&rank=genus&countryName=Madagascar"
    vi = _taxon_tool(page, "taxon_view_images")
    assert "country=Madagascar" in vi and "genus=Mystrium" in vi.replace("genus=mystrium", "genus=Mystrium"), vi
    data = _data(_get(vi).text)
    assert data["rows"] and all(row["name"].lower().startswith("mystrium") for row in data["rows"]), data["rows"][:3]
    r = _get(_taxon_tool(page, "taxon_compare_species"))
    assert r.status_code == 200 and "Compare" in r.text
    # D-739 (29 Dec 2026): Overview of all species opens the Images tab, not the old Compare Images
    assert re.search(r'<a id="taxon_overview_of_all" href="images\.do\?', _get(page).text), "no Overview of all species to the Images tab"


# ---------------------------------------------------------------------------------------------------------------
# 2026-12-22, Brian Fisher, from the place page of Mayotte: (A) the Images tab of a place offers a map as the fourth
# image of a row; (B) View images shows one specimen per species on request, and from a place page; (C) Compare
# images of a search with a place takes the images of its species from all of AntWeb, with a switch.

MAYOTTE_IMAGES = "/taxonomicPage.do?rank=species&countryName=Mayotte&images=true&imgView=a"
ANOCHETUS_OF_COMOROS_AND_MAYOTTE = (SEARCH + "&output=compareImages&genusSearchType=equals&genus=Anochetus&places="
                                    + quote_plus("Comoros\r\nMayotte"))


def _row_maps(html):
    m = re.search(r'<script id="row_maps_data" type="application/json">(.*?)</script>', html, re.S)
    return json.loads(m.group(1)) if m else None


def test_place_images_tab_offers_a_map_as_the_fourth_image():
    html = _get(MAYOTTE_IMAGES).text
    assert 'id="fourth_image"' in html and "Fourth image:" in html, "no Fourth image switch on the species images of Mayotte"
    assert re.search(r'<a id="fourth_label"[^>]*aria-current="true"[^>]*>Label</a>', html), "Label is not the default"
    assert re.search(r'<a id="fourth_map"[^>]*href="[^"]*fourth=map[^"]*"[^>]*>Map of species</a>', html)
    assert re.search(r'<a id="fourth_specimen"[^>]*href="[^"]*fourth=specimen[^"]*"[^>]*>Map of specimen</a>', html)
    assert html.index('id="fourth_label"') < html.index('id="fourth_specimen"') < html.index('id="fourth_map"'), "Label | Map of specimen | Map of species"
    assert _row_maps(html) is None and 'class="row_map"' not in html, "maps are read without being asked for"


def test_place_images_species_view_with_map():
    html = _get(MAYOTTE_IMAGES + "&fourth=map").text
    assert re.search(r'<a id="fourth_map"[^>]*aria-current="true"', html), "Map is not marked as chosen"
    assert re.search(r'<a id="fourth_label"[^>]*href="[^"]*"', html) and "fourth=map" not in re.search(r'<a id="fourth_label"[^>]*href="([^"]*)"', html).group(1), \
        "the label is not one click away"
    data = _row_maps(html)
    assert data is not None, "no map data on the page"
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert keys, "no row has a map box"
    assert len(set(keys)) == len(keys), "two rows share a map key"
    mapped = [k for k in keys if data["points"].get(k)]
    assert mapped, "no row of Mayotte's species has a georeferenced specimen there"
    # the maps are of Mayotte: every place lies about the island (12.6 to 13.1 S, 44.9 to 45.4 E)
    for k in mapped:
        for lat, lon in data["points"][k]:
            assert -13.5 <= lat <= -12.3 and 44.7 <= lon <= 45.6, (k, lat, lon)
    assert data["cut"] is False
    # head, profile and dorsal stay; the label is not shown beside the map
    assert "_l_1_" not in html.split('id="page_data"')[1].split('id="row_maps_data"')[0], "a label image is still shown beside the map"
    assert "Bigger map" in html and "/common/smallMap.js" in html, "the link to the big map or the map script is missing"


def test_place_images_genus_view_has_a_map_and_subfamily_view_none():
    genus = _get(MAYOTTE_IMAGES.replace("rank=species", "rank=genus") + "&fourth=map").text
    assert re.search(r'<a id="fourth_map"[^>]*>Map of genus</a>', genus)
    data = _row_maps(genus)
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', genus)
    assert data and keys and any(data["points"].get(k) for k in keys), "no genus of Mayotte has a map"
    assert all(" " not in k for k in keys), "a genus row's key is its genus: " + str(keys[:3])
    subfamily = _get(MAYOTTE_IMAGES.replace("rank=species", "rank=subfamily") + "&fourth=map").text
    assert 'id="fourth_image"' not in subfamily and _row_maps(subfamily) is None, "the subfamily view offers a map"
    # Shot Head (the default): the switch is there (2026-12-22: nobody found it behind Shot All), no map is read, and
    # the map choice opens Shot All with the map; Label keeps the Shot
    head_only = _get(MAYOTTE_IMAGES.replace("&imgView=a", "")).text
    assert 'id="fourth_image"' in head_only and _row_maps(head_only) is None, "Shot Head: the switch is shown, no map is read"
    map_href = re.search(r'<a id="fourth_map"[^>]*href="([^"]*)"', head_only).group(1)
    assert "imgView=a" in map_href and "fourth=map" in map_href and "imgView=h" not in map_href, map_href
    # no fourth image in Shot Head: none is marked, and Label opens Shot All (three reviewers, 27 Dec 2026)
    assert not re.search(r'<a id="fourth_\w+"[^>]*aria-current="true"', head_only)
    profile_map = _get(MAYOTTE_IMAGES.replace("&imgView=a", "&imgView=p") + "&fourth=map").text
    assert _row_maps(profile_map) is None and not re.search(r'<a id="fourth_map"[^>]*aria-current="true"', profile_map), \
        "Shot Profile shows no map, so the map is not marked as shown"
    label_href = re.search(r'<a id="fourth_label"[^>]*href="([^"]*)"', profile_map).group(1)
    assert "imgView=a" in label_href and "fourth=" not in label_href, label_href
    # Species to Genera keeps the Shot and the map (2026-12-22)
    species_map = _get(MAYOTTE_IMAGES + "&fourth=map").text
    genera_href = re.search(r'<a id="images_menu_genus"[^>]*href="([^"]*)"', species_map).group(1)
    assert "rank=genus" in genera_href and "imgView=a" in genera_href and "fourth=map" in genera_href, genera_href


def test_place_images_map_of_specimen():
    """2026-12-22 (Brian Fisher: "what about the map of specimen?"): where the specimen of the row's photographs was
    collected: one place a row, which may lie outside the place (the best images of a name may be from elsewhere)."""
    html = _get(MAYOTTE_IMAGES + "&fourth=specimen").text
    assert re.search(r'<a id="fourth_specimen"[^>]*aria-current="true"', html), "Map of specimen is not marked as chosen"
    assert not re.search(r'<a id="fourth_map"[^>]*aria-current="true"', html)
    data = _row_maps(html)
    assert data is not None, "no map data on the page"
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert keys and all(" " not in k and k == k.lower() for k in keys), "a row's key is its specimen's code: " + str(keys[:3])
    mapped = [k for k in keys if data["points"].get(k)]
    assert mapped, "no specimen shown on Mayotte's species images has coordinates"
    for k in mapped:
        assert len(data["points"][k]) == 1, (k, data["points"][k])
        lat, lon = data["points"][k][0]
        assert -90 <= lat <= 90 and -180 <= lon <= 180, (k, lat, lon)
    for k in keys:   # the code of the map is the specimen of the row's photographs
        assert ("/images/" + k + "/") in html.lower(), k
    assert "bigMap.do?specimen=" in html and "No coordinates for this specimen" in html
    assert "_l_1_" not in html.split('id="page_data"')[1].split('id="row_maps_data"')[0], "a label image is still shown beside the map"
    shot = re.search(r'<a id="img_view_h"[^>]*href="([^"]*)"', html).group(1)
    assert "fourth=specimen" in shot, shot
    genera_href = re.search(r'<a id="images_menu_genus"[^>]*href="([^"]*)"', html).group(1)
    assert "rank=genus" in genera_href and "imgView=a" in genera_href and "fourth=specimen" in genera_href, genera_href
    genus = _get(MAYOTTE_IMAGES.replace("rank=species", "rank=genus") + "&fourth=specimen").text
    assert re.search(r'<a id="fourth_specimen"[^>]*aria-current="true"[^>]*>Map of specimen</a>', genus)
    assert re.search(r'<a id="fourth_map"[^>]*>Map of genus</a>', genus)
    gdata = _row_maps(genus)
    assert gdata and any(gdata["points"].get(k) for k in re.findall(r'class="row_map" data-key="([^"]*)"', genus))


EBUROPONE_IMAGES = "/images.do?subfamily=dorylinae&genus=eburopone&rank=genus&project=allantwebants&imgView=a"


def _switch_words(html):
    return re.findall(r'<a id="fourth_\w+"[^>]*>([^<]*)</a>', html)


def test_genus_images_tab_has_the_choice_of_the_fourth_image():
    """2026-12-27 (Brian Fisher, 26 Dec, from the images page of Eburopone): images.do has the choice of place pages
    (D-524): Label, Map of specimen, Map of species. The maps are of all of AntWeb when the page has no place."""
    label = _get(EBUROPONE_IMAGES).text
    assert _switch_words(label) == ["Label", "Map of specimen", "Map of species"], _switch_words(label)
    assert re.search(r'<a id="fourth_label"[^>]*aria-current="true"', label) and _row_maps(label) is None
    html = _get(EBUROPONE_IMAGES + "&fourth=map").text
    assert re.search(r'<a id="fourth_map"[^>]*aria-current="true"', html)
    data = _row_maps(html)
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert data and keys and len(set(keys)) == len(keys), keys[:3]
    assert all(" " in k for k in keys) and any(data["points"].get(k) for k in keys), "a species row's key is its name: " + str(keys[:3])
    assert set(data["points"]) and all("eburopone" in k for k in data["points"]), "only the genus's places are read"
    assert "_l_1_" not in html.split('id="page_data"')[1].split('id="row_maps_data"')[0], "a label image is still shown beside the map"
    here = _get(EBUROPONE_IMAGES.replace("project=allantwebants", "countryName=Madagascar") + "&fourth=map").text
    for places in _row_maps(here)["points"].values():
        assert all(-26 <= lat <= -11 and 43 <= lon <= 51 for lat, lon in places), "a place outside Madagascar"


def test_genus_images_tab_map_of_specimen_and_other_shots():
    html = _get(EBUROPONE_IMAGES + "&fourth=specimen").text
    data = _row_maps(html)
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert data and keys and all(" " not in k for k in keys), "a row's key is its specimen's code: " + str(keys[:3])
    assert any(len(data["points"].get(k) or []) == 1 for k in keys)
    head = _get(EBUROPONE_IMAGES.replace("&imgView=a", "&imgView=h") + "&fourth=map").text
    assert _row_maps(head) is None and len(_switch_words(head)) == 3, "Shot Head: the switch is shown, no map is read"


def test_subfamily_images_tab_has_map_of_genus():
    html = _get("/images.do?subfamily=dorylinae&rank=subfamily&project=allantwebants&imgView=a&fourth=map").text
    assert _switch_words(html) == ["Label", "Map of specimen", "Map of genus"], _switch_words(html)
    data = _row_maps(html)
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert data and keys and all(" " not in k for k in keys) and data["points"].get("eburopone"), keys[:5]


def test_species_images_tab_has_map_of_specimen_only():
    """The rows of a species are specimens: a map of the species would be the same in every row."""
    path = "/images.do?genus=mystrium&species=rogeri&rank=species&project=allantwebants&imgView=a"
    html = _get(path + "&fourth=specimen").text
    assert _switch_words(html) == ["Label", "Map of specimen"], _switch_words(html)
    data = _row_maps(html)
    keys = re.findall(r'class="row_map" data-key="([^"]*)"', html)
    assert data and keys and any(data["points"].get(k) for k in keys), keys[:3]
    asked = _get(path + "&fourth=map").text
    assert _row_maps(asked) is None and re.search(r'<a id="fourth_label"[^>]*aria-current="true"', asked)


def _place_view_images(path):
    import html as _html
    m = re.search(r'<a id="place_view_images"[^>]*href="([^"]+)"', _get(path).text)
    assert m, "no View images on " + path
    href = _html.unescape(m.group(1))
    return href[href.index("/advancedSearch.do"):]


def test_view_images_from_the_mayotte_place_page_is_one_per_species():
    href = _place_view_images("/country.do?name=Mayotte")
    # one per species is the default (2026-12-22): the link names no one=
    assert "country=Mayotte" in href and "output=viewImages" in href and "one=" not in href, href
    data = _data(_get(href).text)
    assert data.get("onePerSpecies") is True and data.get("bySpecimen") is True, sorted(data)
    names = [row["name"] for row in data["rows"]]
    assert names and len(set(names)) == len(names), "a species has more than one row"
    assert not any("(indet)" in n for n in names), "specimens not identified to species are listed as a species"
    assert data["total"] >= len(names) and data["imagesFrom"] == "all", (data["total"], data.get("imagesFrom"))
    assert all(row.get("picked") or row.get("suggested") or row["caste"] == "other" for row in data["rows"]), \
        "a row is neither the picked nor the suggested specimen of its species"
    assert all("inSearch" in row for row in data["rows"])
    # every specimen of the place (the button turned off): more rows, counted as specimens
    every = _data(_get(href + "&one=0").text)
    assert "onePerSpecies" not in every and every["total"] >= 1, every.get("total")
    # View images of every specimen stays the specimens of the search; From is offered since 22 Dec 2026 (it was
    # not: "imagesFrom" not in the data), This search by default, all of AntWeb when the address says so
    assert every.get("imagesFrom") == "search" and every.get("imagesFromExplicit") is True, (every.get("imagesFrom"), every.get("imagesFromExplicit"))
    assert all(row["country"] == "Mayotte" for row in every["rows"]), "View images of every specimen stays the specimens of the search"
    assert not any("inSearch" in row for row in every["rows"]) and "all of AntWeb" not in every["countLine"], every["countLine"]
    chosen = _data(_get(href + "&one=0&imagesFrom=search").text)
    assert chosen["imagesFrom"] == "search" and chosen["total"] == every["total"] and chosen["countLine"] == every["countLine"]
    wide = _data(_get(href + "&one=0&imagesFrom=all").text)
    assert "onePerSpecies" not in wide and wide["imagesFrom"] == "all" and wide.get("imagesFromExplicit") is True, sorted(wide)
    assert wide["total"] >= every["total"] and "from all of AntWeb" in wide["countLine"], (wide["total"], every["total"], wide["countLine"])
    assert all("inSearch" in row for row in wide["rows"]), "all of AntWeb: the rows do not say which the search finds"
    # the best of this search only: no specimen from elsewhere
    here = _data(_get(href + "&imagesFrom=search").text)
    assert here["imagesFrom"] == "search" and here["total"] <= data["total"] and here["total"] <= every["total"], \
        (here["total"], data["total"], every["total"])
    assert all(row["country"] == "Mayotte" for row in here["rows"]), [r["country"] for r in here["rows"]][:5]


def test_view_images_one_per_species_of_a_large_search_is_paged():
    r = _get(SEARCH + "&output=viewImages&one=1&country=Madagascar&page=2")
    assert r.status_code == 200, r.status_code
    data = _data(r.text)
    assert data.get("onePerSpecies") is True and data["page"] == 2 and data["pages"] >= 2, (data.get("page"), data.get("pages"))
    assert 0 < len(data["rows"]) <= 300
    names = [row["name"] for row in data["rows"]]
    assert len(set(names)) == len(names)


def test_view_images_of_one_species_is_every_specimen_unless_asked():
    data = _data(_get(SEARCH + "&output=viewImages&searchType=equals&name=" + quote_plus("Mystrium rogeri")).text)
    assert "onePerSpecies" not in data and "imagesFrom" not in data, sorted(data)
    one = _data(_get(SEARCH + "&output=viewImages&one=1&searchType=equals&name=" + quote_plus("Mystrium rogeri")).text)
    assert one.get("onePerSpecies") is True and len(one["rows"]) == 1 and one["total"] == 1, (one.get("total"), len(one["rows"]))
    assert "imagesFrom" not in one, "a search without a place has no Images from switch"


COMOROS_AND_MAYOTTE_IMAGES = SEARCH + "&output=viewImages&places=" + quote_plus("Comoros\r\nMayotte")


def test_view_images_opens_with_one_specimen_per_species():
    """Brian Fisher 2026-12-22: View images opens with one specimen per species; "All specimens" (one=0) shows the
    imaged specimens of the search. No parameter and one=1 are the same page."""
    one = _data(_get(COMOROS_AND_MAYOTTE_IMAGES).text)
    assert one.get("onePerSpecies") is True and one.get("oneOffered") is True, sorted(one)
    names = [row["name"] for row in one["rows"]]
    assert len(names) >= 2 and len(set(names)) == len(names), "a species has more than one row"
    assert one["imagesFrom"] == "all"
    old = _data(_get(COMOROS_AND_MAYOTTE_IMAGES + "&one=1").text)
    assert old.get("onePerSpecies") is True and old["total"] == one["total"]
    every = _data(_get(COMOROS_AND_MAYOTTE_IMAGES + "&one=0").text)
    assert "onePerSpecies" not in every and every.get("oneOffered") is True, sorted(every)
    # all specimens are the specimens of the search; the From switch is offered with This search chosen (22 Dec
    # 2026; before, no switch). All of AntWeb by choice: test_view_images_from_the_mayotte_place_page_is_one_per_species
    assert every.get("imagesFrom") == "search" and every.get("imagesFromExplicit") is True, (every.get("imagesFrom"), every.get("imagesFromExplicit"))
    assert not any("inSearch" in row for row in every["rows"]), "all specimens: rows read from all of AntWeb"
    assert "all of AntWeb" not in every["countLine"], every["countLine"]
    here = _data(_get(COMOROS_AND_MAYOTTE_IMAGES + "&imagesFrom=search").text)
    assert here.get("onePerSpecies") is True and here["imagesFrom"] == "search"
    assert every["total"] > here["total"], f"all specimens {every['total']} rows, one per species {here['total']}"


def test_view_images_of_one_species_and_of_pasted_codes_open_with_all_specimens():
    data = _data(_get(SEARCH + "&output=viewImages&searchType=equals&name=" + quote_plus("Mystrium rogeri")).text)
    assert "onePerSpecies" not in data and "oneOffered" not in data, sorted(data)
    assert data["total"] > 1 and all(row["name"] == "Mystrium rogeri" for row in data["rows"])
    codes = ["CASENT0001154", "CASENT0001069"]
    pasted = _data(_get(SEARCH + "&output=viewImages&specimenCodeSearchType=equals&specimenCode=" + quote_plus("\n".join(codes))).text)
    # A pasted list opens with all its specimens, in the pasted order, and never with one per species. Since 23 Dec
    # 2026 it has the switch (oneOffered) exactly when One per species would show fewer rows: when the specimen that
    # stands for some imaged row (stand) is another specimen of the list; one=1 then shows one per species, and
    # the data still carries every row (the page's script leaves the others out).
    assert pasted.get("fromList") is True and "onePerSpecies" not in pasted, sorted(pasted)
    assert [row["code"].upper() for row in pasted["rows"]] == codes, [row["code"] for row in pasted["rows"]]
    fewer = any(row["stand"] != row["code"] for row in pasted["rows"])
    assert (pasted.get("oneOffered") is True) == fewer and ("oneLine" in pasted) == fewer, (fewer, sorted(pasted))
    one = _data(_get(SEARCH + "&output=viewImages&one=1&specimenCodeSearchType=equals&specimenCode=" + quote_plus("\n".join(codes))).text)
    assert one.get("fromList") is True and (one.get("onePerSpecies") is True) == fewer, (fewer, sorted(one))
    assert [row["code"] for row in one["rows"]] == [row["code"] for row in pasted["rows"]]
    assert [row["stand"] for row in one["rows"]] == [row["stand"] for row in pasted["rows"]]


def _specimens(data):
    return {c["name"]: [s["code"] for s in c["specimens"]] for c in data["columns"]}


def test_compare_images_of_a_place_search_takes_images_from_all_of_antweb():
    all_antweb = _data(_get(ANOCHETUS_OF_COMOROS_AND_MAYOTTE).text)
    assert all_antweb.get("imagesFrom") == "all", "All AntWeb is not the default of a search with a place"
    here = _data(_get(ANOCHETUS_OF_COMOROS_AND_MAYOTTE + "&imagesFrom=search").text)
    assert here.get("imagesFrom") == "search"
    a, h = _specimens(all_antweb), _specimens(here)
    assert len(a) >= 3, "fewer than the three Anochetus of Comoros and Mayotte: " + str(sorted(a))
    assert set(h) <= set(a), "a species of the search is missing with All AntWeb"
    n_all, n_here = sum(len(v) for v in a.values()), sum(len(v) for v in h.values())
    assert n_all > n_here, f"All AntWeb shows {n_all} specimens, This search only {n_here}"
    for name, codes in h.items():
        assert set(codes) <= set(a[name]), name + ": a specimen of the search is not among those of all AntWeb"
    # the specimens the search itself finds are marked, and only those
    marked = {s["code"] for c in all_antweb["columns"] for s in c["specimens"] if s.get("inSearch")}
    assert marked == {code for codes in h.values() for code in codes}, "the marks do not match the search's own specimens"
    assert not any("inSearch" in s for c in here["columns"] for s in c["specimens"])
    countries = {s["country"] for c in all_antweb["columns"] for s in c["specimens"]}
    assert countries - {"Comoros", "Mayotte"}, "no specimen from outside Comoros and Mayotte with All AntWeb"


def test_compare_images_without_a_place_has_no_images_from_switch():
    data = _data(_get(COMPARE).text)
    assert "imagesFrom" not in data
    html = _get(COMPARE).text
    assert re.search(r'id="ci_from"[^>]*style="display:none"', html), "the switch is not hidden in the page as served"
