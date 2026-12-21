"""Images from anywhere (Brian Fisher, 2026-10-27; docs/numbers.md rows 44 and 120, docs/flows/taxon-pages.md).

AntWeb exists to help people identify what they found: a user picks a place and wants to see and identify its
species. Specimen counts stay per place; images help identification wherever the specimen came from.

  1. images.do of a species reached with a place (countryName, adm1Name, bioregionName, museumCode) shows every imaged
     specimen of the name in AntWeb; the place's specimens come first, marked "from <place>"; placeOnly=true shows the
     place's specimens only (the view before 2026-10-27). Checked on the case curator Michele Esposito reported
     (Leptogenys purpurea, Indonesia: the genus page showed CASENT0270569 from Papua New Guinea, the species page did
     not) against the API's specimen records, and on the day's species of the day's places of each of those kinds:
     the marked specimens are first, and they are exactly the specimens placeOnly=true shows.
  2. A specimen with label images only (a label image may show the pinned ant with its labels) is shown in both views,
     after the imaged specimens of its group, its cell saying "Label only", and never counted as imaged (Brian Fisher,
     2026-11-14; until then placeOnly=true showed nothing for it: CASENT0810329, museum NHMB).
  3. The Images column of a place's list: one number, "N Images" (Brian Fisher 2026-10-28; from 10-27 to 10-28
     "T Images (P from Comoros)", which wrapped and showed "( from Comoros)" where the number script blanks a 0),
     images of the ant only (labels never count, Brian Fisher 2026-10-27): N = the images of the name in AntWeb (the
     allantwebants list row, nightly set 4) = the API recount of every specimen of the name and, since 2026-10-28
     (decision 3), of its synonyms (/taxa?currentValidName; /taxaImages, shot types other than l); "No Images" only when N = 0; never a second number or "from <place>"; the definition under the
     list says what the number counts and that the place's specimens come first on the images page.
  5. The species page's line "Imaged: worker (12 specimens), queen (2), male (1)" (row 120) = the API recount: the
     name's specimens with an image of the ant (/taxaImages, label images left out), by caste (/specimens), red-flagged
     specimens left out (2026-11-09; the flag read from the specimen page).

Read-only, anonymous. The data on staging is a copy of production; a test skips with a reason when its sample has no
data. List rows are those of the last nightly run (set 4); after an upload they can be pending.
"""
import re
from html import unescape
from urllib.parse import quote_plus, parse_qs

import pytest

import numbers_sample as ns
from test_numbers_images import OLD_SET_4, fetch_all_view, images_by_code, images_cell, list_row_cells, name_images, old_set_4

PENDING = "list rows are those of the last nightly run (set 4); after an upload they are pending"
# The allantwebants rows were set to 0 by set 4 and never counted again until 2026-10-27 (PR #291); the cell then
# shows the place's number. Pending until the first nightly set 4 with ProjTaxonCountDb.imageCrawlProjects: a country's
# row whose number is the recount of the country's own specimens.
ALLANTWEB_PENDING = ("the AntWeb-wide row (allantwebants) is not counted yet: pending until nightly set 4 counts it "
                     "(compute.log line 'AntWeb-wide list Images counted')")
MICHELE = "/images.do?subfamily=ponerinae&genus=leptogenys&species=purpurea&rank=species&countryName=Indonesia"
MICHELE_SPECIES = "/description.do?subfamily=ponerinae&genus=leptogenys&species=purpurea&rank=species"
MICHELE_REP = "casent0270569"
MAX_ROWS = 4
PAGE = 500
CASTES = ("worker", "queen", "male", "other")


# ------------------------------------------------------------------------------------------- parsing

def shown_specimens(html):
    """The specimens of a species images page in the All view, in order: (code, marked "from <place>")."""
    out = []
    for chunk in html.split('<div class="data_overlay"><a href="')[1:]:
        m = re.match(r'[^"]*specimenImages\.do\?name=([^"&]+)[^"]*">.*?</a>(\s*<span class="from_place")?', chunk, re.S)
        if m:
            out.append((unescape(m.group(1)).strip().lower(), bool(m.group(2))))
    return out


def api_specimens(genus, species, max_pages=6):
    return ns.api_all(f"specimens?genus={quote_plus(genus)}&species={quote_plus(species)}", max_pages=max_pages)


def ant_imaged_codes(taxon_name):
    """Codes of the name's specimens with an image of the ant (/taxaImages, labels left out); None when over a page."""
    body = ns.api(f"taxaImages?taxonName={quote_plus(taxon_name)}&limit={PAGE}")
    if body is None:
        return None
    images = [(sp.get("specimenCode") or sp.get("code") or "", (i.get("shotType") or "").strip().lower())
              for t in ns.api_rows(body) for sp in (t.get("specimen") or []) for i in (sp.get("images") or [])]
    if len(images) >= PAGE:
        return None
    return {c.strip().lower() for c, shot in images if shot != "l"}


# ------------------------------------------------------------------------------------------- 1. species images page

def test_species_images_page_shows_images_from_anywhere_with_the_place_first():
    """Michele's case: images.do of Leptogenys purpurea with countryName=Indonesia shows images of specimens from
    outside Indonesia (the representative CASENT0270569 of Papua New Guinea when it has images); the Indonesian
    specimens come first and are marked; placeOnly=true shows Indonesian specimens only."""
    html = fetch_all_view(MICHELE)
    if not html:
        pytest.skip(MICHELE + ": not a normal page")
    shown = shown_specimens(html)
    if not shown:
        pytest.skip(MICHELE + ": no imaged specimen (data)")
    rows = api_specimens("leptogenys", "purpurea")
    if rows is None:
        pytest.skip("the API's specimens of Leptogenys purpurea: more than 6 pages")
    country = {ns.specimen_code(r): (r.get("country") or "") for r in rows}
    wrong = []
    codes = [c for c, _ in shown]
    marked = [c for c, m in shown if m]
    if not any(country.get(c) and country.get(c) != "Indonesia" for c in codes):
        wrong.append(f"no specimen from outside Indonesia shown: {codes[:10]}")
    rep = [r for r in rows if ns.specimen_code(r) == MICHELE_REP and int(r.get("imageCount") or 0) > 0]
    if rep and MICHELE_REP not in codes:
        wrong.append(f"{MICHELE_REP} (the representative, {rep[0].get('country')}) is not shown")
    first_unmarked = next((i for i, (_, m) in enumerate(shown) if not m), len(shown))
    if any(m for _, m in shown[first_unmarked:]):
        wrong.append(f"a marked specimen after an unmarked one: {shown}")
    for c in marked:
        if country.get(c) not in (None, "Indonesia"):
            wrong.append(f"{c} marked from Indonesia, the API says {country.get(c)}")
    for c in set(codes) - set(marked):
        if country.get(c) == "Indonesia":
            wrong.append(f"{c} is from Indonesia (API) but not marked")
    if not marked and "No specimens from Indonesia are imaged yet" not in html:
        wrong.append('no Indonesian specimen shown, and no "No specimens from Indonesia are imaged yet"')
    if 'class="images_place_only"' not in html:
        wrong.append('no "Only specimens from Indonesia" link')
    only = fetch_all_view(MICHELE + "&placeOnly=true")
    if only:
        only_codes = [c for c, _ in shown_specimens(only)]
        foreign = [c for c in only_codes if country.get(c) not in (None, "Indonesia")]
        if foreign:
            wrong.append(f"placeOnly=true shows specimens from elsewhere: {foreign[:5]}")
        if set(only_codes) != set(marked):
            wrong.append(f"placeOnly=true shows {sorted(only_codes)}, the default view marks {sorted(marked)}")
    assert not wrong, f"{MICHELE}:\n" + "\n".join(wrong)


def _species_with_images(p):
    """A species row of the place's list with images of the place (1 to 300 specimens): (name, images.do params)."""
    html = ns.fetch(p.list_url("species"))
    rows = []
    for r in ns.list_rows(html or ""):
        count, _link, images, params = list_row_cells(r["html"])
        if r["name"] and count and count <= 300 and images and params:
            rows.append((r["name"], params))
    got = ns.pick(rows, 1, "anywhere-species" + repr(p))
    return got[0] if got else None


def test_place_specimens_first_and_place_only_shows_them():
    """The day's species of the day's country, adm1, bioregion and museum: the specimens marked "from <place>" come
    first and are exactly those images.do?...&placeOnly=true shows; the default view shows at least as many."""
    places = [p for p in ns.one_place_of_each_kind("anywhere") if p.kind in ("country", "adm1", "bioregion", "museum")]
    wrong, checked = [], []
    for p in places:
        got = _species_with_images(p)
        if not got:
            continue
        name, params = got
        path = "/images.do?" + params
        page, only = fetch_all_view(path), fetch_all_view(path + "&placeOnly=true")
        if not page or not only:
            continue
        shown, only_codes = shown_specimens(page), [c for c, _ in shown_specimens(only)]
        marked = [c for c, m in shown if m]
        first_unmarked = next((i for i, (_, m) in enumerate(shown) if not m), len(shown))
        if any(m for _, m in shown[first_unmarked:]):
            wrong.append(f"{p} {name}: a marked specimen after an unmarked one")
        if set(marked) != set(only_codes):
            wrong.append(f"{p} {name}: marked {sorted(marked)[:8]}, placeOnly=true shows {sorted(only_codes)[:8]}")
        if len(shown) < len(only_codes):
            wrong.append(f"{p} {name}: {len(shown)} specimens from anywhere, fewer than the place's {len(only_codes)}")
        checked.append(f"{p} {name}")
    if not checked:
        pytest.skip("no species with images on the lists of the day's places " + ns.day_note())
    assert not wrong, f"{len(checked)} species {ns.day_note()}:\n" + "\n".join(wrong)


LABEL_ONLY_CASE = ("/images.do?subfamily=myrmicinae&genus=pheidole&species=acutilobata&rank=species&museumCode=NHMB",
                   "casent0810329")


def test_a_label_only_specimen_is_shown_in_both_views():
    """2. CASENT0810329 (Pheidole acutilobata, owned by NHMB) has a label image only (production 2026-11-13). It is
    shown on the NHMB images page in the view of all of AntWeb and with placeOnly=true, in the All view and in the head
    view, says "Label only", and the place note counts it apart from the imaged specimens."""
    path, code = LABEL_ONLY_CASE
    page = fetch_all_view(path)
    if not page or code not in page.lower():
        pytest.skip(f"{code} is not on {path} here")
    imaged = ant_imaged_codes("myrmicinaepheidole acutilobata")
    if imaged is None or code in imaged:
        pytest.skip(f"{code} has an image of the ant here (or the API could not tell): no longer a label-only case")

    def cell_text(html):
        """The image count of the specimen's own cell in the All view ("Label only", "No Images", "3 Images")."""
        m = re.search(r'<div class="data_overlay"><a href="[^"]*specimenimages\.do\?name=' + re.escape(code)
                      + r'[^"]*">.*?<div class="ratio_has_images">(.*?)</div>', html.lower(), re.S)
        return ns.text_of(m.group(1)).strip() if m else None
    only = fetch_all_view(path + "&placeOnly=true") or ""
    shown = shown_specimens(page)
    assert (code, True) in shown, f"{code} not marked as NHMB's in the view of all of AntWeb: {shown[:6]}"
    assert code in [c for c, _ in shown_specimens(only)], "placeOnly=true does not show the label-only specimen"
    assert cell_text(page) == "label only", f"its cell in the view of all of AntWeb says {cell_text(page)!r}"
    assert cell_text(only) == "label only", f"its cell with placeOnly=true says {cell_text(only)!r}"
    assert 'data-place-label-only="1"' in page and 'data-place-imaged="0"' in page, "the place note does not count it apart"
    assert "with label images only comes first" in page
    assert "The other images below are of specimens collected elsewhere" in page, "the note says all images are from elsewhere"
    # the head view (no thumbs cookie) shows its label too
    head = (ns.fetch(path + "&placeOnly=true") or "").lower()
    assert re.search(r'<div class="name"><a href="[^"]*specimenimages\.do\?name=' + code, head), \
        "the head view of placeOnly=true has no cell of the label-only specimen"


# ------------------------------------------------------------------------------------------- 3. Images column

def _comoros():
    for r in ns.geolocales("country"):
        if r.get("geolocaleName") == "Comoros":
            return ns.geolocale_place(r)
    return None


def _in_place(p, specimen):
    """True when an API specimen record is of the place, for a country (the one kind whose field is known); None
    for the other kinds."""
    if p.kind != "country":
        return None
    return (specimen.get("country") or "").lower() == p.name.lower()


def test_list_images_column_shows_the_images_in_antweb():
    """Row 44: on Comoros and the day's places of every kind, species rows show one number (Brian Fisher 2026-10-28):
    "N Images" or "No Images", never a second number or "from <place>", and N = the API's images of the ant of every
    specimen of the name (/taxaImages, label shots left out). N is the allantwebants list row (nightly set 4), so a row
    is pending until set 4 counted it."""
    places = [p for p in [_comoros()] + ns.one_place_of_each_kind("anywhere-column") if p is not None]
    wrong, checked, left_out = [], [], []
    for p in places:
        html = ns.fetch(p.list_url("species"))
        if not html:
            continue
        rows = []
        for r in ns.list_rows(html):
            cell = re.search(r'<div class="list_extras images[^"]*">(.*?)</div>', r["html"], re.S)
            if cell:
                text = ns.text_of(cell.group(1))
                if "from " in text or " in " in text or "(" in text or len(re.findall(r"[\d,]+", text)) > 1:
                    wrong.append(f"{p} {r['name']}: Images cell {text!r}: one number only, no place")
                if "images_total" in cell.group(1) or cell.group(1).count("<span") > 1:
                    wrong.append(f"{p} {r['name']}: Images cell {cell.group(1)!r}: one number span only")
            q = re.search(r"href='[^']*(?:images|browse)\.do\?([^']*)'", r["html"])
            if r["name"] and cell and q:
                rows.append((r["name"], cell.group(1), parse_qs(unescape(q.group(1)))))
        for name, cell, q in ns.pick(rows, MAX_ROWS, "anywhere-column" + repr(p)):
            total = images_cell(cell)
            text = ns.text_of(cell)
            if total is None:
                wrong.append(f"{p} {name}: Images cell {text!r} is neither 'No Images' nor 'N Images'")
                continue
            genus, species = (q.get("genus") or [""])[0], (q.get("species") or [""])[0]
            if not genus or not species:
                left_out.append(f"{p} {name}: not recounted (no genus and species in its link)")
                continue
            got = name_images(name, genus, species)
            if isinstance(got, str):
                left_out.append(f"{p} {name}: {got}")
                continue
            ant, every, codes, exact = got
            recount = sum(ant.get(c, 0) for c in codes)
            if not exact and total >= recount:
                left_out.append(f"{p} {name}: {text!r} >= {recount} (synonyms not listed by the API: '>=' only)")
                continue
            if recount != total and old_set_4(total, ant, every, codes):
                left_out.append(f"{p} {name}: {text!r}, {OLD_SET_4}")
                continue
            mine = [s for s in (api_specimens(genus, species, max_pages=4) or []) if (s.get("antwebTaxonName") or "").lower() == name]
            place_codes = [ns.specimen_code(s) for s in mine if _in_place(p, s)]
            if recount > total and _in_place(p, {}) is not None and total == sum(ant.get(c, 0) for c in place_codes):
                left_out.append(f"{p} {name}: {text!r}, {ALLANTWEB_PENDING}")
                continue
            if recount > total and ns.allantweb_images_counted() is False:
                # staging's compute.log has no set 4 that counted the AntWeb-wide list: every cell shows the place's
                # own number (any kind of place) until it has (2026-10-28, staging after a refresh or a skipped set 4)
                left_out.append(f"{p} {name}: {text!r}, {ALLANTWEB_PENDING}")
                continue
            if recount > total:
                # Brian Fisher, 2026-11-09: images of red-flagged specimens are not counted (flag read from the specimen page)
                kept = ns.without_red_flagged(ant, codes)
                if kept is None:
                    left_out.append(f"{p} {name}: {text!r} < {recount}, too many specimens to look up red flags")
                    continue
                if kept[1]:
                    if ns.red_flag_images_counted() is False:
                        left_out.append(f"{p} {name}: {text!r}, red-flagged {kept[1]}: pending until the nightly run counts"
                                        " images without red-flagged specimens")
                        continue
                    recount = sum(kept[0].get(c, 0) for c in codes)
            if recount != total:
                wrong.append(f"{p} {name}: {text!r}, the API's specimens of the name and its synonyms have {recount} images of the ant")
            checked.append(f"{p} {name}")
    if not checked and not wrong:
        pytest.skip("no species row recounted " + ns.day_note() + "; left out: " + "; ".join(left_out[:10]))
    assert not wrong, f"{len(checked)} rows {ns.day_note()} ({PENDING}); left out: {left_out[:10]}:\n" + "\n".join(wrong)


def test_list_says_what_the_images_column_counts():
    """The Images note under a place's list: images of the ant, label images not counted (Brian Fisher 2026-10-27);
    the number is the name's images in all of AntWeb, the place's come first on its images page (Brian Fisher
    2026-10-28, list notes)."""
    p = _comoros() or ns.madagascar()
    html = ns.get(p.list_url("species"))
    m = re.search(r'<span id="images-definition"[^>]*>(.*?)</span>', html, re.S)   # the span also has a class
    assert m, f"{p}: no definition of the Images column under the list"
    text = unescape(m.group(1))
    # Brian Fisher 2026-10-28 (list notes): one number, label images not counted, the place's images first
    assert text == ("Images: the images of the ant (head, profile, dorsal and other views) of that name in all of AntWeb,"
                    " from specimens collected anywhere. Specimen label images are not counted. Click the number to see"
                    f" the images; those from {p.name} come first."), text
    assert "in brackets" not in text and "first number" not in text and "parenthes" not in text, text
    # folded under an arrow like "About this list" (2026-11-04)
    notes = re.search(r'<details id="list-notes"[^>]*>(.*?)</details>', html, re.S)
    assert notes and "<summary>Notes on specimen and image counts</summary>" in notes.group(1), f"{p}: no list notes heading"
    assert "counts marked with an asterisk (*) include every" in unescape(notes.group(1)), notes.group(1)


# ------------------------------------------------------------------------------------------- 5. imaged castes

def imaged_castes(html):
    """The data of the species page's "Imaged:" line: caste -> imaged specimens, or None without the line."""
    m = re.search(r'<div id="imaged_castes"([^>]*)>', html)
    if not m:
        return None
    return {k: int(v) for k, v in re.findall(r'data-([a-z]+)="(\d+)"', m.group(1))}


def _day_species():
    """The day's species of Madagascar's list with images (at most 300 specimens): (description.do path, taxon name,
    genus, species), or None."""
    p = ns.madagascar()
    html = ns.fetch(p.list_url("species")) or ""
    rows = []
    for r in ns.list_rows(html):
        count, _link, images, params = list_row_cells(r["html"])
        q = parse_qs(params or "")
        genus, species = (q.get("genus") or [""])[0], (q.get("species") or [""])[0]
        if r["name"] and count and count <= 300 and images and genus and species and r["name"].count(" ") == 1:
            rows.append(("/description.do?taxonName=" + quote_plus(r["name"]), r["name"], genus, species))
    got = ns.pick(rows, 1, "anywhere-castes")
    return got[0] if got else None


def test_species_page_imaged_castes_equal_a_recount():
    """Row 120: the species page's "Imaged:" line (Leptogenys purpurea and the day's species of Madagascar) = the
    name's specimens from anywhere with an image of the ant (/taxaImages, labels left out), by caste (/specimens)."""
    wrong, checked = [], []
    for case in [(MICHELE_SPECIES, "ponerinaeleptogenys purpurea", "leptogenys", "purpurea"), _day_species()]:
        if not case:
            continue
        path, name, genus, species = case
        html = ns.fetch(path)
        if not html:
            continue
        shown = imaged_castes(html)
        if shown is None:
            wrong.append(f"{path}: no 'Imaged:' line")
            continue
        rows = api_specimens(genus, species)
        imaged = ant_imaged_codes(name)
        if rows is None or imaged is None:
            continue
        recount = {c: 0 for c in CASTES + ("unknown",)}
        for r in rows:
            if (r.get("antwebTaxonName") or "").lower() != name or ns.specimen_code(r) not in imaged:
                continue
            caste = (r.get("caste") or "").strip().lower()
            recount[caste if caste in CASTES else "unknown"] += 1
        if shown != recount:
            # Brian Fisher, 2026-11-09: a red-flagged specimen is not counted as imaged (ImagedCastes counts live, so no
            # nightly wait); the API has no flag, so the imaged specimens are looked up on their pages, only now
            kept = ns.without_red_flagged({c: 1 for c in imaged})
            if kept is None:
                continue
            for r in rows:
                if ns.specimen_code(r) in kept[1] and (r.get("antwebTaxonName") or "").lower() == name:
                    caste = (r.get("caste") or "").strip().lower()
                    recount[caste if caste in CASTES else "unknown"] -= 1
        if shown != recount:
            wrong.append(f"{path} ({name}): the page says {shown}, the API recount {recount}")
        checked.append(name)
    if not checked:
        pytest.skip("no species page recounted (data, or more than one API page) " + ns.day_note())
    assert not wrong, f"{checked} {ns.day_note()}:\n" + "\n".join(wrong)



# ------------------------------------------------------------------------------------------- 6. large genera

def test_large_genera_have_an_image_on_a_place_genus_images_page():
    """Brian Fisher, 2026-10-29: the Afrotropical genus images page listed Crematogaster and Pheidole under "Genera with
    no image in AntWeb", though both have many imaged Afrotropical species. Their name list in the place was over
    10,000 characters and was dropped (Taxon.getUnpickedFromSpeciesSet); names are now checked in groups
    (Taxon.setStrChunks, TaxonImageNamesTest)."""
    html = ns.get("/taxonomicPage.do?rank=genus&bioregionName=Afrotropical&images=true")
    assert "pheidole" in html.lower(), "Pheidole is not on the Afrotropical genus images page"
    m = re.search(r"with no image in AntWeb \([\d,]+\):</b>(.*?)(?:<br|</div>|</details>|$)", html, re.S)
    unimaged = re.sub(r"<[^>]+>", " ", m.group(1)) if m else ""
    for genus in ("Pheidole", "Crematogaster"):
        assert genus not in unimaged, f"{genus} is listed with no image: {unimaged.strip()[:300]}"
