"""Specimens identified only to genus, and taxa not recorded from a place (Brian Fisher, 2026-10-29; docs/numbers.md
row 121 and section 5, docs/flows/taxon-pages.md).

On 2026-10-29 19,213 specimens were renamed onto 182 names "<Genus> (indet)". Lividopone (indet): 45 specimens (4
imaged), most from Madagascar, some from Mozambique.

  1. Indet line. Every genus page (description.do, browse.do, images.do; any place or all of AntWeb) says under its
     species "Not identified to species: Lividopone (indet), N specimens (M imaged)", linked to the indet name's page of
     the same kind and place; N and M are what that page lists. Checked on Lividopone (all of AntWeb) and on the day's
     genus of the API's indet names. In a place (2026-10-30) the line names every specimen collected there under a
     name not on the species list, the indet name among them (Lividopone, Mozambique; tests/e2e/test_list_sources.py).
  2. Not recorded. A genus or species page opened for a place whose list does not have it and where it was not
     collected says "<Taxon> is not recorded from <Place>.", "Recorded from: <the bioregions whose list has it>" and
     "See <Taxon> in all of AntWeb". Never on a page whose place has the taxon. Checked on Lividopone (Neotropical, not
     Malagasy, not Madagascar, not Mozambique) and on the day's genus against the API's bioregion lists.
  3. Lists. The genus of a specimen identified only to genus is on the country's and adm1's list (nightly set 2, from
     2026-10-29); the indet name is not a species row. Lividopone on the Mozambique and Afrotropical genus lists;
     pending until compute.log has the set 2 line (numbers_sample.GENUS_ROWS_LOG), so this test is not in [parallel]
     (it logs in to read compute.log).

Read-only. The data on staging is a copy of production; a test skips with a reason when its sample has no data.
"""
import re
from html import unescape
from urllib.parse import quote_plus

import pytest

import numbers_sample as ns

LIVIDOPONE = "subfamily=dorylinae&genus=lividopone&rank=genus"
LINE = re.compile(r'Not identified to species: <a href="([^"]+)">([^<]+)</a>, (\d[\d,]*) specimens? \((\d[\d,]*) imaged\)')
NOTICE = "is not recorded from"


def indet_line(html):
    """(url, name, N, M) of the genus page's indet line, or None."""
    m = LINE.search(html)
    if not m:
        return None
    return unescape(m.group(1)), unescape(m.group(2)), ns.n(m.group(3)), ns.n(m.group(4))


def browse_header(html):
    """(specimens, imaged) of a species browse page's header ("45 Specimens (4 imaged)"; "No Specimens")."""
    m = re.search(r'<h2 class="display_count">(.*?)</h2>', html, re.S)
    assert m, "no header on the species page"
    text = ns.text_of(m.group(1))
    if text.startswith("No "):
        return 0, 0
    n = re.match(r"([\d,]+)", text)
    imaged = re.search(r"\(\s*([\d,]+)\s*imaged\)", text)
    return ns.n(n.group(1)), ns.n(imaged.group(1)) if imaged else 0


ANT_SUBFAMILIES = {"agroecomyrmecinae", "amblyoponinae", "aneuretinae", "apomyrminae", "dolichoderinae", "dorylinae",
                   "ectatomminae", "formicinae", "heteroponerinae", "leptanillinae", "martialinae", "myrmeciinae",
                   "myrmicinae", "paraponerinae", "ponerinae", "proceratiinae", "pseudomyrmecinae"}


# PlaceTotals.UNIDENTIFIED_GENERA: genus values that mean "not identified to genus"
UNIDENTIFIED_GENERA = ("indet", "undet", "(indet)", "((indet))")


def indet_genera():
    """Genera with an indet name in AntWeb: [(subfamily, genus lower case, genus taxon name)] from the API."""
    rows = ns.api_all("taxa?species=" + quote_plus("(indet)") + "&taxarank=species", max_pages=4) or []
    out = []
    for r in rows:
        name, parent = r.get("taxonName") or "", r.get("parentTaxonName") or ""
        # ants only: a non-ant genus (e.g. Acrida, a grasshopper, uploaded as "acridinaeacrida (indet)") is never on a list
        family = (r.get("family") or "formicidae").lower()
        if family != "formicidae" or (r.get("subfamily") or "").lower() not in ANT_SUBFAMILIES:
            continue
        # identified to genus only (PlaceTotals.isIdentifiedToGenus, 2026-10-30): "formicinaeindet (indet)" (genus "indet"
        # or "undet") is identified to subfamily, makes no genus row anywhere and is no sample here
        genus = (r.get("genus") or "").strip().lower()
        if genus in UNIDENTIFIED_GENERA or genus.startswith("("):
            continue
        if name.endswith(" (indet)") and parent and r.get("subfamily") and r.get("genus") and not parent.startswith("("):
            out.append((r["subfamily"].lower(), r["genus"].lower(), parent))
    return sorted(set(out))


def check_line(page, params, where):
    """The genus page's indet line agrees with the indet page it links to; returns N (0 when no line)."""
    html = ns.get(f"/{page}.do?{params}")
    line = indet_line(html)
    if line is None:
        return 0
    url, name, n, m = line
    assert name.endswith(" (indet)"), (where, name)
    assert f"/{page}.do?" in url and "species=%28indet%29" in url, (where, "links to the indet page of the same kind", url)
    browse = url.replace(f"/{page}.do?", "/browse.do?") + "&statusSet=all"
    shown = browse_header(ns.get(browse))
    assert (n, m) == shown, f"{where} {page}: the line says {n} specimens ({m} imaged), the indet page lists {shown}: {browse}"
    return n


OTHER_LINE = re.compile(r'<div id="genus_other_names"[^>]*data-other-specimens="(\d+)"[^>]*>(.*?)</div>', re.S)


def check_other_line(page, params, where):
    """The genus page's line in a place (2026-10-30): specimens collected there not on the species list; when the indet
    name is among them, its link is the indet page of the same kind and place. Returns N (0 when no line)."""
    html = ns.get(f"/{page}.do?{params}")
    m = OTHER_LINE.search(html)
    if not m:
        return 0
    line = m.group(2)
    assert "Specimens collected here not on the species list:" in ns.text_of(line), (where, line)
    for href, name in re.findall(r'<a href="([^"]+)">([^<]+)</a>', line):
        if unescape(name).endswith(" (indet)"):
            assert f"/{page}.do?" in unescape(href) and "species=%28indet%29" in href, (where, href)
    return int(m.group(1))


def test_genus_page_names_its_specimens_identified_only_to_genus():
    """Brian Fisher, 2026-10-29: the indet page could be reached from no genus page. Lividopone in all of AntWeb and in
    Mozambique, on the three page kinds; N and M = the indet page's own header."""
    n_all = [check_line(p, LIVIDOPONE + "&project=allantwebants", "Lividopone, all of AntWeb") for p in ("description", "browse", "images")]
    if n_all == [0, 0, 0]:
        pytest.skip("no Lividopone (indet) specimens on this server")
    assert len(set(n_all)) == 1 and n_all[0] > 0, ("one number on the three pages", n_all)
    # In a place (2026-10-30) the line names every specimen collected there under a name not on the species list; the
    # indet name is one of them: "Specimens collected here not on the species list: N (names: Lividopone (indet))".
    n_moz = [check_other_line(p, LIVIDOPONE + "&countryName=Mozambique", "Lividopone, Mozambique") for p in ("description", "browse", "images")]
    assert len(set(n_moz)) == 1, ("one number on the three pages", n_moz)
    assert n_moz[0] < n_all[0], ("Mozambique has some of them, not all", n_moz, n_all)
    # Not a species anywhere: the indet name is no row of the Mozambique list.
    rows = ns.api_rows(ns.api("geolocaleTaxa?country=Mozambique&taxonName=" + quote_plus("dorylinaelividopone (indet)")))
    assert not rows, "Lividopone (indet) is a row of the Mozambique list"


def test_day_genus_indet_line():
    """The day's genus with an indet name: its line in all of AntWeb agrees with its indet page."""
    genera = indet_genera()
    if not genera:
        pytest.skip("the API lists no (indet) names")
    for subfamily, genus, _parent in ns.pick(genera, 2, "indet-line"):
        n = check_line("browse", f"subfamily={subfamily}&genus={genus}&rank=genus&project=allantwebants", f"{genus} {ns.day_note()}")
        assert n >= 0


def test_not_recorded_notice():
    """Brian Fisher, 2026-10-29: Lividopone in Afrotropical said "0 Species Imaged (0 total)" with no explanation and no
    way out. A place without the taxon says so, names the bioregions that have it and links all of AntWeb."""
    html = ns.get(f"/images.do?{LIVIDOPONE}&bioregionName=Neotropical")
    text = ns.text_of(html)
    assert "Lividopone is not recorded from Neotropical." in text, text[:400]
    m = re.search(r'id="not_recorded".*?</div>', html, re.S)
    assert m, "no notice block"
    block = m.group(0)
    assert "Recorded from:" in block and "bioregionName=Malagasy" in block, block
    assert "Neotropical" not in re.sub(r"is not recorded from Neotropical", "", ns.text_of(block)), block
    assert "project=allantwebants" in block and "See Lividopone in all of AntWeb" in ns.text_of(block), block
    # Never where the taxon is recorded: on the list (Malagasy, Madagascar) or collected there (Mozambique: indet only).
    # Mozambique only when its Lividopone (indet) specimens are not red-flagged: a red-flagged specimen records nothing
    # (one red-flag rule, 2026-10-30), and staging's copy of production still has them flagged (see below).
    places = ["bioregionName=Malagasy", "countryName=Madagascar", "project=allantwebants"]
    moz = ns.api_rows(ns.api("specimens?genus=lividopone&species=" + quote_plus("(indet)") + "&country=Mozambique&limit=10"))
    if moz and not _red_flagged((moz[0].get("specimenCode") or "").lower()):
        places.append("countryName=Mozambique")
    for params in places:
        for page in ("description", "browse", "images"):
            assert NOTICE not in ns.text_of(ns.get(f"/{page}.do?{LIVIDOPONE}&{params}")), (page, params)


def test_day_genus_not_recorded_notice():
    """The day's genus with an indet name, in a bioregion whose list does not have it: the notice names exactly the
    bioregions whose list has it (API /bioregionTaxa); in one of those, no notice."""
    genera = indet_genera()
    bioregions = [b.name for b in ns.bioregions()]
    if not genera or not bioregions:
        pytest.skip("no indet names or bioregions from the API")
    for subfamily, genus, parent in ns.pick(genera, 2, "not-recorded"):
        listed = sorted({r.get("bioregionName") for r in ns.api_rows(ns.api("bioregionTaxa?taxonName=" + quote_plus(parent)))} - {None})
        params = f"subfamily={subfamily}&genus={genus}&rank=genus"
        others = [b for b in bioregions if b not in listed]
        if others:
            place = ns.pick(others, 1, "nr" + genus)[0]
            html = ns.get(f"/browse.do?{params}&bioregionName={quote_plus(place)}")
            m = re.search(r'id="not_recorded".*?</div>', html, re.S)
            assert m, f"{genus} in {place}: no notice {ns.day_note()}"
            named = sorted(set(re.findall(r"bioregionName=([A-Za-z]+)", m.group(0))))
            assert named == listed, (genus, place, named, listed, ns.day_note())
        if listed:
            html = ns.get(f"/browse.do?{params}&bioregionName={quote_plus(listed[0])}")
            assert NOTICE not in ns.text_of(html), (genus, listed[0], ns.day_note())


def _red_flagged(code):
    """True when the specimen page says the specimen has a red flag (kept off every list: country, adm1, bioregion and
    museum lists, one rule since 2026-10-30, SpecimenDb.notRedFlagged)."""
    if not code:
        return False
    html = ns.fetch(f"/specimen.do?code={quote_plus(code)}") or ""
    return "Red Flag" in html


def test_genus_rows_of_specimens_identified_only_to_genus():
    """Brian Fisher, 2026-10-29 (a specimen counts at each rank it is identified to): Lividopone, known in Mozambique only
    from Lividopone (indet), is on the Mozambique and Afrotropical genus lists, and the day's indet genus is on the list
    of the country with most of its indet specimens. Pending until nightly set 2 has run with this rule.

    Red flags (Brian Fisher, 2026-10-30: one rule for red flags on every list): a red-flagged specimen makes no row on
    any list, country, adm1, bioregion or museum. The Mozambique and Afrotropical lists are checked only when the
    Mozambique Lividopone (indet) specimens are not red-flagged; otherwise that part is skipped (staging 2026-10-30: a
    copy of production from before Brian Fisher ticked Afrotropical in the Bioregion Map Manager, flagged)."""
    if ns.genus_rows_from_specimens_built() is False:
        pytest.skip("pending until nightly set 2 builds the genus rows (compute.log line 'Set 2 done (... "
                    + ns.GENUS_ROWS_LOG + ")')")
    moz = ns.api_rows(ns.api("specimens?genus=lividopone&species=" + quote_plus("(indet)") + "&country=Mozambique&limit=10"))
    if not moz:
        pytest.skip("no Lividopone (indet) specimen from Mozambique on this server")
    # Red-flagged specimens are kept off every list (one rule, 2026-10-30). Mozambique's Lividopone were flagged "genus
    # outside its native bioregions" until Brian Fisher ticked Afrotropical in the Bioregion Map Manager (production,
    # 2026-10-30); a copy of production made before then, or before the next upload of the group, still has them flagged.
    # Only a specimen that is not red-flagged puts Lividopone on the Mozambique and Afrotropical lists (Afrotropical may
    # also have it from another country's specimens, so with every Mozambique specimen flagged nothing is asserted).
    flagged = [_red_flagged(r.get("specimenCode") or r.get("code")) for r in moz]
    skipped_lists = None
    if all(flagged):
        skipped_lists = (f"the {len(moz)} Lividopone (indet) specimens of Mozambique read are red-flagged (kept off every"
                         " list, 2026-10-30): the Mozambique and Afrotropical genus lists are not checked")
    else:
        for url in ("/taxonomicPage.do?rank=genus&countryName=Mozambique&statusSet=all",
                    "/taxonomicPage.do?rank=genus&bioregionName=Afrotropical&statusSet=all"):
            assert "genus=lividopone" in ns.get(url).lower(), (
                f"Lividopone is not on {url} ({flagged.count(False)} of {len(moz)} Mozambique Lividopone (indet) specimens"
                " are not red-flagged)")
        assert NOTICE not in ns.text_of(ns.get(f"/images.do?{LIVIDOPONE}&bioregionName=Afrotropical"))
    valid_countries = {r.get("geolocaleName") for r in ns.geolocales("country")}
    # Only a genus that counts as a genus (valid or morphotaxon; PlaceTotals.countsAsGenus) makes a list row: a synonym
    # genus's indet specimens (Chronoxenus (indet), Chronoxenus a junior synonym of Bothriomyrmex, Lieberman et al.
    # 2026) make none. Staging 2026-12-12, sample day 739963: Sri Lanka.
    counted = ns.counted_genus_names()
    sample = [g for g in indet_genera() if counted is None or g[2].lower() in counted]
    for subfamily, genus, parent in ns.pick(sample, 2, "genus-rows"):
        rows = ns.api_all(f"specimens?genus={quote_plus(genus)}&species=" + quote_plus("(indet)"), max_pages=4) or []
        by_country = {}
        for r in rows:
            c = r.get("country")
            if c in valid_countries:
                by_country[c] = by_country.get(c, 0) + 1
        if not by_country:
            continue
        country = max(sorted(by_country), key=lambda c: by_country[c])
        listed = ns.api_rows(ns.api(f"geolocaleTaxa?country={quote_plus(country)}&taxonName={quote_plus(parent)}"))
        if not listed and all(_red_flagged(r.get("specimenCode") or r.get("code")) for r in rows if r.get("country") == country):
            continue   # red-flagged specimens are kept off every list
        assert listed, f"{parent} is not on the list of {country} ({by_country[country]} indet specimens) {ns.day_note()}"
    if skipped_lists:
        pytest.skip(skipped_lists)



def test_bioregion_lists_have_no_genus_of_invalid_names_only():
    """Brian Fisher, 2026-10-29: Formica was listed as an Afrotropical genus (114 genera) with no species on its
    Afrotropical page: six unidentifiable or unavailable AntCat names from Afrotropical type localities, such as Formica
    chufejif Forskal, 1775 (Yemen), were put on the bioregion list under their own name. Bioregion lists from AntCat now
    take valid names only, as country lists do. Pending until a nightly AntCat import has rebuilt the lists."""
    if ns.bioregion_valid_names_imported() is False:
        pytest.skip("pending until the nightly AntCat import (compute.log line 'AntCat import done ("
                    + ns.BIOREGION_VALID_LOG + ")')")
    html = ns.get("/description.do?genus=formica&species=chufejif&rank=species")
    m = re.search(r"Biogeographic regions.*?</", html, re.S)
    region_part = html[m.start():m.start() + 600] if m else ""
    assert "Afrotropical" not in region_part.split("Distribution Notes")[0], "Formica chufejif is on the Afrotropical list"
    # the list rows only: the header's "Change View" menu links the session's last taxon (here Formica chufejif)
    genera = ns.list_rows(ns.get("/taxonomicPage.do?rank=genus&bioregionName=Afrotropical&statusSet=all"))
    assert genera, "no rows on the Afrotropical genus list"
    names = {(r.get("name") or "").lower() for r in genera}
    assert "formicinaeformica" not in names, "Formica is on the Afrotropical genus list"
