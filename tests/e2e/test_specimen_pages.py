"""Specimen and image pages: specimen.do, specimenImages.do, bigPicture.do, locality.do, collection.do and
the map page bigMap.do (road map step 2; docs/flows/specimen-and-image-pages.md).

Anonymous and read-only (GET only). The specimen is a georeferenced Camponotus specimen with images found
through the API; its images, locality, collection and map are reached by the links on its page. Pins the
answers to unknown codes: AntWeb's message page with HTTP 200. The Name History section is tested by
test_specimen_name_history.py, previous determinations by test_previous_determinations.py.
"""
import re
from html import unescape

import pytest

from public_pages import (assert_message, assert_ok, fetch, h1, imaged_specimen, links, message, params,
                          specimen_page, text, title)
from antweb import BASE_URL, new_session

BIG_PICTURE = re.compile(r"bigPicture\.do\?name=([^&'\"]+)&(?:amp;)?shot=(\w+)&(?:amp;)?number=(\d+)")
MAP_CALL = "drawGoogleMap"
COLLECTIONS = re.compile(r"<h3>\s*(\d+)&nbsp;collections?\s*</h3>")


def _specimen():
    code = imaged_specimen()
    r, page = specimen_page(code)
    assert_ok(r, f"specimen.do?code={code}")
    return code, page


def test_specimen_page_sections():
    """Title "<Genus species> <CODE> - AntWeb" (2026-12-21: one pattern for the Overview, Images and Map views; was
    "AntWeb Specimen: <Genus species> - <CODE>"), the three data sections, and links to the specimen's images, its
    locality, its collection and its map."""
    code, page = _specimen()
    r, _ = specimen_page(code)
    t = title(r)
    assert t.endswith(f" {code.upper()} - AntWeb") and not t.startswith("AntWeb Specimen"), t
    for section in ("Locality Information", "Collection Information", "Specimen Information"):
        assert f"<h3>{section}: " in page, f"{code}: no {section} section"
    for label in ("Located at: ", "Owned by: ", "Collection code: "):
        assert re.search(rf"<b(?: title=\"[^\"]*\")?>{label}</b>", page), f"{code}: no {label!r}"   # Located at, Owned by carry a title
    assert any(params(p).get("name", "").lower() == code for p in links(page, "specimenImages")), f"{code}: no Images link"
    assert links(page, "locality"), f"{code}: no locality link"
    assert links(page, "collection"), f"{code}: no collection link"
    assert any(params(p).get("specimen", "").lower() == code for p in links(page, "bigMap")), f"{code}: no Map link"


def test_specimen_citation_is_the_persistent_identifier():
    """Cite this page (2026-12-21): the citation names the specimen code and its taxon, and its address is the
    "Persistent Identifier" shown on the page (/specimen/CODE, upper case), not the address visited."""
    from html import unescape
    code, page = _specimen()
    pid = re.search(r"Persistent Identifier:\s*</h3>\s*<a href=\"([^\"]+)\"", page)
    assert pid, f"{code}: no Persistent Identifier"
    address = unescape(pid.group(1))
    assert address.endswith("/specimen/" + code.upper()), address
    printed = re.search(r'<input id="for_print" type="text" value="([^"]*)"', page)
    web = re.search(r'<input id="for_web" type="text" value="([^"]*)"', page)
    assert printed and web, f"{code}: no citation fields"
    printed, web = unescape(printed.group(1)), unescape(web.group(1))
    assert web == "URL: " + address, web
    assert printed.startswith(f"AntWeb. Specimen {code.upper()}, Camponotus "), printed
    assert printed.endswith(". Available from: " + address), printed
    assert "specimen.do" not in printed + web, "the citation copies the address visited"


def test_specimen_by_name_parameter():
    """specimen.do?name= is the same page as ?code= (older links), case does not matter."""
    code, _ = _specimen()
    r = fetch(f"/specimen.do?name={code.upper()}")
    assert_ok(r)
    assert title(r).endswith(code.upper() + " - AntWeb"), title(r)


@pytest.mark.parametrize("path, expected", [
    ("/specimen.do?code=zznotaspecimen0001", "No specimen with the code zznotaspecimen0001."),
    ("/specimenImages.do?code=zznotaspecimen0001", "No specimen with the code zznotaspecimen0001."),
    ("/bigPicture.do?code=zznotaspecimen0001&shot=h&number=1", "Image not found for code:zznotaspecimen0001 shot:h number:1"),
    ("/bigPicture.do?code=casent0103190", "Must specify code and shot, or imageId."),
    ("/locality.do?code=zzNoSuchLocality0001", "Locality not found for name:"),
    ("/collection.do?name=zzNoSuchCollection0001", "Collection not found - name:zzNoSuchCollection0001."),
    ("/collection.do?name=zz%20No%20Such", "Unsatisfactory collection code name. Perhaps looking for"),
    ("/bigMap.do?taxonName=zznotataxon", "No map found for target:"),
])
def test_unknown_code_message(path, expected):
    assert_message(fetch(path), expected, path)


@pytest.mark.parametrize("path, typed, sentence", [
    ("/specimen.do?code=casent9995966", "casent9995966", "No specimen with the code casent9995966."),
    ("/description.do?taxonName=zzzzqq", "zzzzqq", "AntWeb has no taxon named Zzzzqq."),
])
def test_not_found_is_a_normal_page_in_plain_words(path, typed, sentence):
    """Reviewers 2026-12-21: a missing code gave a page titled "message..." that read "Specimen:casent9995966 is not
    in the AntWeb database for overview:Africa. Go to All Antweb.", a missing name "zzzzqq does not exist in the
    database". Now a normal page (header, footer, title "Not found - AntWeb") that says what was not found, never names
    the place the visitor looked at before, keeps the typed text in the search box and links the search page and
    Browse taxa."""
    s = new_session()
    fetch("/country.do?name=Madagascar", session=s)     # the session's place must not show in the answer
    r = fetch(path, session=s)
    assert r.status_code == 200, r.status_code
    assert title(r) == "Not found - AntWeb", title(r)
    assert sentence in (message(r) or ""), message(r)
    assert "overview:" not in r.text and "is not in the AntWeb database" not in r.text
    assert "smart_box_header" in r.text and 'id="version"' in r.text, "not a normal site page (header, footer)"
    assert re.search(r'<input[^>]*smart_box_input[^>]*value="%s"' % re.escape(typed), r.text), "the search box lost the typed text"
    m = re.search(r'<div class="wide_left aw-not-found">(.*?)</div>', r.text, re.S)
    assert m and "/filters.do" in m.group(1) and "browse.do?name=formicidae" in m.group(1), "no links to search and Browse taxa"


@pytest.mark.parametrize("path", ["/locality.do?code=zzNoSuchLocality0001", "/collection.do?name=zzNoSuchCollection0001",
                                  "/description.do?genus=camponotus&rank=zzbadrank"])
def test_not_found_message_has_no_request_details(path):
    """Finding F12 (fixed 2026-10-26): the request details (requestInfo, isBot) go to the log, not the page.
    The locality message added them when the request had a Referer."""
    s = new_session()
    s.headers["Referer"] = BASE_URL + "/"
    r = fetch(path, session=s)
    got = message(r) or ""
    assert got, f"{path}: not a message page"
    for debug in ("requestInfo", "RequestInfo", "isBot:", "execute()"):
        assert debug not in got, f"{path}: {debug!r} in {got[:300]!r}"


def test_big_picture_without_parameters_is_a_message():
    """Finding F21 (fixed 2026-10-26): was the home page (Struts form validation sent it to the input page)."""
    assert_message(fetch("/bigPicture.do"), "Must specify code and shot, or imageId.")


def test_specimen_images_page_and_image_page():
    """specimenImages.do lists the images (N Images); each opens bigPicture.do, "Closeup of the <shot> of
    Specimen <code>"."""
    code, _ = _specimen()
    r = fetch(f"/specimenImages.do?code={code}")
    assert_ok(r)
    assert title(r).endswith(f" {code.upper()}: Images - AntWeb"), title(r)
    # "N Images", "N Images + label" (images of the ant, labels apart; 2026-10-27)
    assert re.search(r'<h2 class="display_count" data-images="\d+" data-labels="\d+">.*?(?:Images?\b|Label only)', r.text, re.S), "no 'N Images' heading"
    shots = BIG_PICTURE.findall(r.text)
    assert shots, f"{code}: no image links"
    name, shot, number = shots[0]
    assert name.lower() == code, shots[0]
    big = fetch(f"/bigPicture.do?name={name}&shot={shot}&number={number}")
    assert_ok(big)
    assert title(big).startswith("Closeup of the ") and code.upper() in title(big).upper(), title(big)
    assert links(big.text, "specimen") or f"specimen.do?name={code}" in big.text.lower(), "no link back to the specimen"


SHOT_NAMES = {"h": "Head", "p": "Profile", "d": "Dorsal", "v": "Ventral", "l": "Label", "f": "Field"}


def _shots(code):
    """(shot, number) of the specimen's images in the order of its Images tab."""
    r = fetch(f"/specimenImages.do?code={code}")
    assert_ok(r)
    seen = []
    for _name, shot, number in BIG_PICTURE.findall(r.text):
        if (shot, number) not in seen:
            seen.append((shot, number))
    return r.text, seen


def test_images_tab_names_each_thumbnail():
    """specimenImages.do (2026-12-21): the shot name under each thumbnail (Head, Profile, Dorsal, Label)."""
    code, _ = _specimen()
    page, shots = _shots(code)
    labels = [text(m) for m in re.findall(r'<div class="shot_label">(.*?)</div>', page, re.S)]
    assert len(labels) == len(shots), f"{code}: {len(shots)} images, {len(labels)} names"
    for (shot, number), label in zip(shots, labels):
        expected = SHOT_NAMES.get(shot, "") + ("" if number == "1" else f" {number}")
        assert label == expected, f"{code} {shot}{number}: {label!r}"


def test_image_page_navigation_labels_and_licence():
    """bigPicture.do (2026-12-21): Previous and Next over the specimen's images in the order of its thumbnails,
    "Back to specimen", named thumbnails with the current one marked, a licence line under the image, the large
    JPEG beside the labelled original file, alt text on the image, and no "Date Uploaded: null"."""
    from html import unescape
    code, _ = _specimen()
    _page, shots = _shots(code)
    assert shots, f"{code}: no images"
    pages = {}
    for shot, number in shots[:3]:
        r = fetch(f"/bigPicture.do?name={code}&shot={shot}&number={number}")
        assert_ok(r)
        pages[(shot, number)] = r.text
    for index, (key, page) in enumerate(pages.items()):
        shot, number = key
        what = f"{code} {shot}{number}"
        nav = re.search(r'<div id="image_nav"[^>]*>(.*?)</div>', page, re.S)
        assert bool(nav) == (len(shots) > 1), f"{what}: Previous / Next shown for {len(shots)} image(s)"
        nav = nav.group(1) if nav else f"{index + 1} of {len(shots)}"   # a specimen with one image has no links
        assert f"{index + 1} of {len(shots)}" in text(nav), text(nav)
        prev = re.search(r'<a id="image_prev" rel="prev" href="([^"]+)"', nav)
        nxt = re.search(r'<a id="image_next" rel="next" href="([^"]+)"', nav)
        assert bool(prev) == (index > 0), f"{what}: Previous link"
        assert bool(nxt) == (index < len(shots) - 1), f"{what}: Next link"
        if prev:
            assert BIG_PICTURE.search(unescape(prev.group(1))).groups()[1:] == shots[index - 1], prev.group(1)
        if nxt:
            assert BIG_PICTURE.search(unescape(nxt.group(1))).groups()[1:] == shots[index + 1], nxt.group(1)
        back = re.search(r'<a id="back_to_specimen" href="([^"]+)">Back to specimen</a>', page)
        assert back and f"specimen.do?name={code}" in unescape(back.group(1)).lower(), f"{what}: no Back to specimen"
        assert "history.back()" not in page
        labels = [text(m) for m in re.findall(r'class="shot_label[^"]*"[^>]*>(.*?)</(?:a|span)>', page, re.S)]
        assert len(labels) == len(shots), f"{what}: {len(shots)} thumbnails, {len(labels)} names"
        current = re.findall(r'<span class="shot_label current" aria-current="true">(.*?)</span>', page, re.S)
        assert len(current) == 1 and text(current[0]).startswith(SHOT_NAMES[shot]), f"{what}: current thumbnail {current}"
        licence = re.search(r'<p id="image_licence"[^>]*>(.*?)</p>', page, re.S)
        assert licence, f"{what}: no licence line"
        assert '<a rel="license" href="https://creativecommons.org/licenses/by/4.0/"' in licence.group(1), licence.group(1)
        assert "CC BY 4.0" in text(licence.group(1)), text(licence.group(1))
        assert page.index('class="big_picture"') < page.index('id="image_licence"'), "the licence is under the image"
        assert "View Highest Resolution" not in page
        jpeg = re.search(r'<a id="large_jpeg" href="([^"]+)"[^>]*>Large JPEG</a>', page)
        assert jpeg and unescape(jpeg.group(1)).endswith(f"_{shot}_{number}_high.jpg"), f"{what}: Large JPEG link"
        original = re.search(r'<a id="original_file" href="([^"]+)"[^>]*>([^<]+)</a>', page)
        if original:
            is_tiff = unescape(original.group(1)).lower().endswith((".tif", ".tiff"))
            assert original.group(2) == ("Original file (TIFF, downloads)" if is_tiff else "Original file (JPEG)"), original.group(0)
        img = re.search(r'<div class="big_picture">\s*<img [^>]*alt="([^"]*)"', page)
        assert img, f"{what}: the image has no alt text"
        alt = unescape(img.group(1))
        assert code.upper() in alt and alt.startswith(("Label of" if shot == "l" else SHOT_NAMES[shot] + " view")), alt
        if shot != "l":
            assert "Camponotus" in alt, alt
        assert "Date Uploaded: null" not in text(page)
        day = re.search(r"<b>Date Uploaded:</b>\s*([^<]*)</li>", page)
        if day:
            assert re.fullmatch(r"\d{4}-\d{2}-\d{2}", day.group(1).strip()), f"{what}: Date Uploaded {day.group(1)!r}"
        assert "EXIF data:" not in page and "SpecimenImage(" not in page, f"{what}: admin lines shown to a visitor"


def test_locality_page_lists_the_specimens_collection():
    """locality.do: title "Locality <name> - AntWeb", "Locality: <name>", "N collection(s)" (numbers.md #66) and a
    link to each collection, the specimen's own among them."""
    code, page = _specimen()
    loc = links(page, "locality")[0]
    coll = params(links(page, "collection")[0])["name"].lower()
    r = fetch(loc)
    assert_ok(r, loc)
    assert title(r).startswith("Locality ") and title(r).endswith(" - AntWeb") and title(r) != "Locality - AntWeb", title(r)
    assert any(h.startswith("Locality: ") for h in h1(r.text)), h1(r.text)
    m = COLLECTIONS.search(r.text)
    assert m, f"{loc}: no 'N collections' heading"
    shown = {params(p).get("name", "").lower() for p in links(r.text, "collection")}
    assert 1 <= len(shown) <= int(m.group(1)), (m.group(1), len(shown))
    assert coll in shown, f"{loc}: collection {coll} of {code} not listed"


def test_collection_page_lists_the_specimen():
    """collection.do: "Collection: <code>" and the collection's specimens, the specimen among them."""
    code, page = _specimen()
    path = links(page, "collection")[0]
    r = fetch(path)
    assert_ok(r, path)
    coll = params(path)["name"]
    assert title(r).upper() == f"COLLECTION {coll.upper()} - ANTWEB", title(r)
    assert any(h.upper().startswith("COLLECTION: " + coll.upper()) for h in h1(r.text)), h1(r.text)
    codes = {(params(p).get("name") or params(p).get("code") or "").lower() for p in links(r.text, "specimen")}
    assert code in codes, f"{path}: {code} not listed ({len(codes)} specimens)"


def test_specimen_map():
    """bigMap.do?specimen=<code>: "<Genus species> <CODE>: Map - AntWeb" with a drawn map and the specimen's three
    tabs, Map among them (it was left out on this page until 2026-12-21)."""
    code, page = _specimen()
    path = next(p for p in links(page, "bigMap") if params(p).get("specimen"))
    r = fetch(path)
    assert_ok(r, path)
    assert title(r).endswith(f" {code.upper()}: Map - AntWeb"), title(r)
    assert MAP_CALL in r.text, f"{path}: no map drawn"
    tabs = re.search(r'<div class="links" id="specimen_tabs">(.*?)</div>', r.text, re.S)
    assert tabs, f"{path}: no specimen tabs"
    assert re.findall(r"<li[^>]*>(?:<a [^>]*>)?([A-Za-z]+)", tabs.group(1)) == ["Overview", "Images", "Map"], tabs.group(1)
    assert '<li class="current" aria-current="page">Map</li>' in tabs.group(1), tabs.group(1)


def test_specimen_map_is_the_same_when_reloaded():
    """Finding F9 (fixed 2026-10-26): the first request of a session mapped the specimen's whole species."""
    code, _ = _specimen()
    s = new_session()
    first = fetch(f"/bigMap.do?specimen={code}", session=s)
    second = fetch(f"/bigMap.do?specimen={code}", session=s)
    assert title(first) == title(second), (title(first), title(second))


@pytest.mark.parametrize("path", [
    "/bigMap.do?taxonName=formicinae&project=allantwebants",
    "/bigMap.do?countryName=Madagascar",
])
def test_taxon_and_place_maps(path):
    r = fetch(path)
    assert_ok(r, path)
    assert title(r).startswith("Map of "), title(r)
    assert MAP_CALL in r.text, f"{path}: no map drawn"


def test_map_needs_parameters():
    assert_message(fetch("/bigMap.do"), "Enter parameters for a map")


@pytest.mark.parametrize("path, expected", [
    ("/bigpicture.do?code=zznotaspecimen0001&shot=h&number=1", "Image not found for code:zznotaspecimen0001"),
    ("/specimenimages.do?code=zznotaspecimen0001", "No specimen with the code zznotaspecimen0001."),
])
def test_lower_case_aliases(path, expected):
    """Old lower-case addresses forward to the same actions."""
    assert_message(fetch(path), expected, path)


def test_lower_case_map_alias():
    r = fetch("/bigmap.do?taxonName=formicinae&project=allantwebants")
    assert_ok(r)
    assert title(r).startswith("Map of "), title(r)


# Design rule 8 (2026-12-09): scientific names of genus rank and below are in italics.
H1_HTML = re.compile(r"<h1[^>]*>(.*?)</h1>", re.S | re.I)


@pytest.mark.parametrize("path, name, italic", [
    ("/description.do?genus=nesomyrmex&species=clavipilis&rank=species", "Nesomyrmex clavipilis", True),
    ("/description.do?genus=camponotus&rank=genus", "Camponotus", True),
    ("/description.do?subfamily=formicinae&rank=subfamily", "Formicinae", False),
])
def test_taxon_title_name_is_italic_from_genus_down(path, name, italic):
    r = fetch(path)
    assert_ok(r, path)
    heads = H1_HTML.findall(r.text)
    assert any(name in text(h) for h in heads), f"{path}: {name} not in a heading: {[text(h) for h in heads]}"
    found = any(re.search(r"<i>\s*" + re.escape(name) + r"\s*</i>", h) for h in heads)
    assert found == italic, f"{path}: {name} {'is not' if italic else 'is'} in italics in the title: {heads}"


def test_a_morphospecies_code_in_a_title_is_not_italic():
    """Brian Fisher 2026-12-16: "(indet)" and morphospecies codes are not valid names: upright; the genus keeps its
    italics."""
    path = "/description.do?genus=pheidole&species=mg048&rank=species"
    r = fetch(path)
    assert_ok(r, path)
    heads = H1_HTML.findall(r.text)
    assert any(re.search(r"<i>\s*Pheidole\s*</i>\s*mg048", h) for h in heads), f"{path}: expected <i>Pheidole</i> mg048 in the title: {heads}"


def test_specimen_title_taxon_name_is_italic():
    code, page = _specimen()
    heads = H1_HTML.findall(page)
    assert any(re.search(r"<i>\s*[A-Z][a-z]+[^<]*</i>", h) for h in heads), f"{code}: no name in italics in the title: {heads}"
    assert not any(re.search(r"<i>[^<]*" + re.escape(code.upper()), h) for h in heads), f"{code}: the specimen code is in italics"


@pytest.mark.parametrize("path", ["/endemic.do?geolocaleId=2", "/introduced.do?bioregionName=Malagasy"])
def test_endemic_and_introduced_names_are_italic(path):
    r = fetch(path)
    assert_ok(r, path)
    rows = re.findall(r"<br>\d+\. <a href='[^']*/description\.do\?taxonName=[^']+'>(.*?)</a>", r.text)
    if not rows:
        pytest.skip(f"{path}: no names listed on this server")
    plain = [x for x in rows if not re.fullmatch(r"<i>[^<]+</i>", x.strip())]
    assert not plain, f"{path}: {len(plain)} of {len(rows)} names not in italics, for example {plain[:3]}"


def test_the_amiss_email_has_the_page_in_its_text_and_an_address():
    """Brian Fisher, 2026-12-17: "See something amiss? Send us an email." put the address of the page in the subject,
    where it is not a link, and a group without a curator address got a link to nobody. Now the subject names the
    specimen and the text opens with the address of the page (util/AmissLink)."""
    import html as html_lib
    from urllib.parse import unquote
    code, page = _specimen()
    # 2026-12-29 (D-743): the link opens the feedback form (tests/e2e/test_feedback_reports.py); without the page's
    # script it is still this email link.
    m = re.search(r'<a id="amiss-report" class="amiss-report" href="([^"]+)"', page)
    assert m, "no amiss-report link on the specimen page"
    href = html_lib.unescape(m.group(1))
    assert re.match(r"mailto:[^@?\s]+@[^@?\s]+\.[a-z]+\?subject=", href), href
    subject, body = href.split("?subject=", 1)[1].split("&body=", 1)
    assert unquote(subject).startswith(f"AntWeb: specimen {code.upper()}, "), unquote(subject)
    assert "antweb.org/" not in unquote(subject), "the address of the page is not in the subject"
    first_line = unquote(body).split("\r\n", 1)[0]
    assert first_line.startswith("Page: http") and first_line.endswith(f"/specimen/{code.upper()}"), first_line


def test_a_text_that_is_no_taxon_leads_to_the_localities_and_the_museum():
    """28 Dec 2026 (whole tasks, F3): "Mont Galoko", the name of localities, and MCZC, a museum, answered only "AntWeb has
    no taxon named ...". The not-found page leads on (NotFound.elsewhere); the box itself is as it was (D-498)."""
    r = fetch("/description.do?taxonName=Mont%20Galoko")
    m = re.search(r'<p id="not_found_locality">.*?href="([^"]+)"', r.text, re.S)
    assert m, message(r)
    opened = fetch("/" + unescape(m.group(1)).split("/", 3)[3])
    assert opened.status_code == 200, opened.status_code
    assert "Localities" in opened.text and "Galoko" in opened.text, title(opened)
    r = fetch("/description.do?taxonName=MCZC")
    m = re.search(r'<p id="not_found_museum">.*?href="[^"]*(/museum\.do\?code=MCZC)"', r.text, re.S)
    assert m, message(r)
    assert "Museum of Comparative Zoology" in fetch(m.group(1)).text


def test_a_locality_counts_no_red_flagged_specimen():
    """D-NUM-6, D-571 (28 Dec 2026: Galoko_520 had 464 specimens on its page, 461 in the list of localities): the page's
    searches leave red-flagged specimens out; when there are any, a line says how many and shows them."""
    page = fetch("/locality.do?code=Galoko_520").text
    if "Locality not found" in page:
        pytest.skip("no locality Galoko_520 on this server")
    m = re.search(r"href='([^']*)'>Show All Specimens", page)
    assert m and "redFlagOption=exclude" in m.group(1), "the locality's search does not leave red-flagged specimens out"
    rows = sum(int(n) for n in re.findall(r'<td class="num" data-v="(\d+)">', page))
    found = re.search(r"Showing [\d,]+(?:&ndash;|\u2013)[\d,]+ of ([\d,]+)", fetch("/" + unescape(m.group(1)).split("/", 3)[3]).text)
    assert found, "the search of the locality says no number"
    assert rows <= int(found.group(1).replace(",", "")), (rows, found.group(1))
