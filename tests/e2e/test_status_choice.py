"""The views of lists, Brian Fisher 2026-11-02 (docs/numbers.md "Views of lists", StatusSet, ListView); they replace the
status choice of 2026-10-30 and the "Names from" selector.

List pages (taxonomicPage.do, browse.do, images.do) show four buttons, a segmented control (not a menu), the same on
every kind of list; Fossil only when the list has fossil names in the place (2026-11-02, hidden otherwise):

  valid   Valid               names AntCat calls valid ("N Valid species and subspecies (of M taxa, valid and curated)", N = Valid
                              species / subspecies of the place page)
  curated Curated (default)   Valid + curated morphospecies ("N taxa (S species, T subspecies, M morphospecies), valid and curated"); vetted, its first
                              name, still opens it
  all     All specimen names  Curated + every other morphospecies and indet name ("N species · M names identified only
                              to genus · K unidentifiable or unrecognized names" since 2026-12-23; the parts add up to the rows)
  fossil  Fossil              valid fossil names ("N Fossil species")

The header counts the rows of the view, and the views nest (Valid <= Curated <= All specimen names). Old values still
answer: validmorpho (Valid + morphospecies of 10-30), all determined, all indetermined, complete, type -> all; valid
extant -> valid; valid fossil -> fossil; specimen=true (the old Names from) -> all. A view is kept in the page's own links
(the Overview, Taxa and Images tabs, the buttons) and never in the session: a page opened without statusSet is Curated.

For the day's place of every kind (numbers_sample): the default, each view's header against the place page's Valid
species and the rows listed, the tab links; on Madagascar: the old values; the genus list and the browse and images
pages of a genus. Read-only, anonymous, staging copy of production.
"""
import re
from html import unescape

import pytest

import numbers_sample as ns

PENDING = "the place numbers are those of the last nightly run; after an upload they are pending"
CHOICES = ("valid", "curated", "all", "fossil")
LABELS = {"valid": "Valid", "curated": "Curated", "all": "All specimen names", "fossil": "Fossil"}
GEOLOCALE_KINDS = ("country", "adm1", "region", "subregion")
OLD_VALUES = {"valid extant": "valid", "valid fossil": "fossil", "all determined": "all", "validmorpho": "all",
              "all indetermined": "all", "complete": "all", "type": "all", "Valid (with fossils)": "valid",
              "vetted": "curated"}
SWITCH = re.compile(r'<span id="change_status" class="view-buttons" data-status-set="([^"]*)">(.*?)</span>\s*</div>', re.S)
BUTTON = re.compile(r'<a class="view-btn( is-current)?" data-status-choice="([^"]+)"[^>]*href="([^"]+)">([^<]*)</a>')

_PLACES = {}


def places():
    if "all" not in _PLACES:
        _PLACES["all"] = ns.one_place_of_each_kind("status-choice")
    if not _PLACES["all"]:
        pytest.skip("no place found (API /geolocales, /bioregions, museums.do, projects.do) " + ns.day_note())
    return _PLACES["all"]


def default_of(p):
    """The default view of the place's lists (StatusSet.defaultChoice): Curated (2026-11-02); a museum's lists open with
    All specimen names (D-725, 27 Dec 2026)."""
    return ns.open_view(p)


def buttons(html):
    """The view buttons of a page: [(choice, label, href, current)], [] when the page has none."""
    m = SWITCH.search(html or "")
    if not m:
        return []
    return [(unescape(b[1]), unescape(b[3]), unescape(b[2]), bool(b[0])) for b in BUTTON.findall(m.group(2))]


def expected_buttons(fossil_rows):
    """The views a list offers: Fossil only when its Fossil view has rows (2026-11-02)."""
    return list(CHOICES) if fossil_rows else [c for c in CHOICES if c != "fossil"]


def fossil_rows(p, rank="species"):
    """The header number of the place's list in the view Fossil (0 when none), or None when not read."""
    html = ns.fetch(p.list_url(rank, "fossil"))
    return None if html is None else (ns.header(html)[0] or 0)


def selector(html):
    """(view, label) the switch marks as current, or (None, None) when the page has none."""
    m = SWITCH.search(html or "")
    if not m:
        return None, None
    current = [b for b in buttons(html) if b[3]]
    return unescape(m.group(1)), (current[0][1] if len(current) == 1 else None)


_STATS = {}


def stats_of(p):
    key = repr(p)
    if key not in _STATS:
        _STATS[key] = ns.place_stats(ns.fetch(p.page) or "")
    return _STATS[key]


def default_list(p, rank="species"):
    return f"/taxonomicPage.do?rank={rank}&{p.params}"


def test_lists_open_with_the_default_of_their_kind_of_place():
    """Without statusSet a list opens with the default view, Curated, on every kind of place; its header equals the list
    with that view named. The switch is four buttons (not a menu), in the order Valid, Curated, All specimen names,
    Fossil, one marked current; the "Names from" selector is gone."""
    wrong, checked = [], []
    for p in places():
        html = ns.fetch(default_list(p))
        if html is None:
            continue
        choice, label = selector(html)
        if choice != default_of(p) or label != LABELS[default_of(p)]:
            wrong.append(f"{p}: the list without statusSet shows {choice!r} ({label!r}), expected {default_of(p)!r}")
            continue
        fossils = fossil_rows(p)
        if fossils is not None:
            want = expected_buttons(fossils)
            if [b[0] for b in buttons(html)] != want or [b[1] for b in buttons(html)] != [LABELS[c] for c in want]:
                wrong.append(f"{p}: the buttons are {[(b[0], b[1]) for b in buttons(html)]}, expected {want} ({fossils} fossil rows)")
        if 'id="status_choice"' in html or 'id="names_from_toggle"' in html:
            wrong.append(f"{p}: a menu (status or Names from) is still shown")
        explicit = ns.fetch(p.list_url("species", default_of(p)))
        if explicit is not None and ns.header(explicit) != ns.header(html):
            wrong.append(f"{p}: without statusSet {ns.header(html)[1]!r}, with statusSet={default_of(p)} {ns.header(explicit)[1]!r}")
        checked.append(repr(p))
    if not checked:
        pytest.skip("no place list read " + ns.day_note())
    assert not wrong, f"{len(checked)} places {ns.day_note()}:\n" + "\n".join(wrong)


def test_each_choice_header_equals_the_place_page_number():
    """Valid = Valid species and subspecies (and its "of M" = Species, subspecies and morphospecies); the views nest
    (Valid <= Curated <= All specimen names); every header = the rows its page lists; the switch marks the view; its
    words say what the list shows."""
    wrong, stored, checked = [], [], []
    # All specimen names (Brian Fisher, 2026-12-23 15:10): "the header counts species only, then says what else is
    # listed"; ns.header gives the sum of its parts (data-rows), compared with the rows below
    words = {"valid": "Valid species", "curated": "valid and curated", "all": " tax", "fossil": "Fossil species"}
    for p in places():
        stats = stats_of(p)
        if "species" not in stats:
            continue
        headers = {}
        for choice in CHOICES:
            html = ns.fetch(p.list_url("species", choice))
            if html is None:
                continue
            n, text = ns.header(html)
            if n is None:
                wrong.append(f"{p} {choice}: no header ({text!r})")
                continue
            headers[choice] = n
            if selector(html)[0] != choice:
                wrong.append(f"{p} {choice}: the selector shows {selector(html)}")
            # a museum's fossil species are counted apart, so its Valid header says extant (27 Dec 2026, D-731)
            said = "Valid extant species" if choice == "valid" and p.kind == "museum" else words[choice]
            if n and said not in text:
                wrong.append(f"{p} {choice}: header {text!r} does not say {said!r}")
            rows = len(ns.list_rows(html))
            if rows != n:
                wrong.append(f"{p} {choice}: header {text!r}, {rows} rows listed")
            if choice == "valid":
                if n != stats.get("valid", 0):
                    stored.append(f"{p} valid: header {n}, place page Valid species {stats.get('valid', 0)}")
                of = re.search(r"\(of ([\d,]+) taxa(?:, valid and curated| held)\)", text)
                if n and (not of or ns.n(of.group(1)) != stats["species"]):
                    wrong.append(f"{p} valid: header {text!r}, place page Species {stats['species']}")
        if {"valid", "curated", "all"} <= set(headers) and not headers["valid"] <= headers["curated"] <= headers["all"]:
            wrong.append(f"{p}: species headers {headers}: expected valid <= curated <= all")
        checked.append(repr(p))
    if not checked:
        pytest.skip("no place page with data-stat numbers " + ns.day_note())
    pending_rules = stored and ns.counting_rules_counted() is False
    if not pending_rules:
        wrong += stored
    assert not wrong, f"{len(checked)} places {ns.day_note()} ({PENDING}):\n" + "\n".join(wrong)
    if pending_rules:
        pytest.skip(ns.rules_pending_note("counting rules of 2026-10-28") + ":\n" + "\n".join(stored))


def test_old_values_still_answer_with_the_nearest_choice():
    """Addresses with the removed choices (and specimen=true, the old Names from) still answer 200 and show the mapped
    view; only the four views are offered."""
    p = ns.madagascar()
    wrong = []
    fossils = fossil_rows(p)
    for old, new in OLD_VALUES.items():
        r = ns.session().get(ns.BASE_URL + p.list_url("species", old), timeout=ns.SLOW)
        if r.status_code != 200:
            wrong.append(f"statusSet={old!r}: HTTP {r.status_code}")
            continue
        if selector(r.text)[0] != new:
            wrong.append(f"statusSet={old!r}: the selector shows {selector(r.text)}, expected {new!r}")
        offered = [b[0] for b in buttons(r.text)]
        want = expected_buttons(fossils or new == "fossil")
        if fossils is not None and offered != want:
            wrong.append(f"statusSet={old!r}: the switch offers {offered}")
    r = ns.session().get(ns.BASE_URL + f"/taxonomicPage.do?rank=species&{p.params}&specimen=true", timeout=ns.SLOW)
    if r.status_code != 200 or selector(r.text)[0] != "all":
        wrong.append(f"specimen=true: HTTP {r.status_code}, the switch shows {selector(r.text)}, expected 'all'")
    assert not wrong, "Madagascar species list:\n" + "\n".join(wrong)


def test_choice_is_kept_in_the_page_links_not_in_the_session():
    """The view is in the page's Taxa and Images tabs and its Overview link; each button links its view; the same
    session then opens a list without statusSet: it has the default again."""
    wrong, checked = [], []
    s = ns.new_session()
    for p in places():
        other = "fossil"
        html = ns.fetch(p.list_url("species", other), s)
        if html is None:
            continue
        # the Overview, Taxa and Images tabs of the place (overviewHeading.jsp, <div class="links">)
        block = re.search(r'<div class="links">(.*?)<div id="antcat_view">', html, re.S)
        page = block.group(1) if block else ""
        tabs = re.findall(r'href="([^"]*taxonomicPage\.do\?[^"]*)"', page)
        overview = re.search(r'<li><a href="([^"]*)">Overview</a></li>', page)
        if overview and "statusSet=" + other not in unescape(overview.group(1)):
            wrong.append(f"{p}: Overview link without the choice: {overview.group(1)}")
        if not tabs:
            wrong.append(f"{p}: no Taxa or Images tab links")
        for t in tabs:
            if "statusSet=" + other not in unescape(t):
                wrong.append(f"{p}: tab link without the choice: {t}")
        links = {b[0]: b[2] for b in buttons(html)}
        if sorted(links) != sorted(CHOICES):
            wrong.append(f"{p}: the switch offers {sorted(links)}")
        for c, u in links.items():
            if unescape(u).count("statusSet=") != 1 or "statusSet=" + c not in unescape(u):
                wrong.append(f"{p}: the {c} link is {u}")
        again = ns.fetch(default_list(p), s)
        if again is not None and selector(again)[0] != default_of(p):
            wrong.append(f"{p}: after statusSet={other}, the list without statusSet shows {selector(again)}")
        checked.append(repr(p))
    if not checked:
        pytest.skip("no place list read " + ns.day_note())
    assert not wrong, f"{len(checked)} places {ns.day_note()}:\n" + "\n".join(wrong)


def test_genus_list_choices():
    """Genus lists offer the same views on the genus rows; the views nest (Valid <= Curated <= All specimen names: a genus
    known here only from specimens identified to genus is in All specimen names only, ListView.keepGenus); Curated lists
    no more genera than the place page's Genera counts (valid genera and morphogenera of the list; Curated leaves out
    placeholders such as "(myrmicinae)", genera known only from "(indet)" specimens and morphogenera with no curated
    morphospecies); every header = the rows listed. The place's Genera is stored by the nightly run: pending until a run
    has counted by the genera and subfamilies rule of 2026-10-30."""
    wrong, stored, checked = [], [], []
    for p in places():
        stats = stats_of(p)
        if "genera" not in stats:
            continue
        headers = {}
        for choice in CHOICES:
            html = ns.fetch(p.list_url("genus", choice))
            if html is None:
                continue
            n, text = ns.header(html)
            if n is None or len(ns.list_rows(html)) != n:
                wrong.append(f"{p} genus {choice}: header {text!r}, {len(ns.list_rows(html))} rows listed")
                continue
            headers[choice] = n
        if "curated" in headers and "all" in headers:
            if headers["curated"] > stats["genera"]:
                stored.append(f"{p}: place page Genera {stats['genera']}, Curated list {headers['curated']} (lists {headers})")
            if not headers.get("valid", 0) <= headers["curated"] <= headers["all"]:
                wrong.append(f"{p}: genus list headers {headers}: expected valid <= curated <= all")
        checked.append(repr(p))
    if not checked:
        pytest.skip("no genus list read " + ns.day_note())
    pending_rules = stored and (ns.counting_rules_counted() is False or ns.genera_rule_counted() is False)
    if not pending_rules:
        wrong += stored
    assert not wrong, f"{len(checked)} places {ns.day_note()} ({PENDING}):\n" + "\n".join(wrong)
    if pending_rules:
        pytest.skip(ns.rules_pending_note("counting rules of 2026-10-28 and the genera and subfamilies rule of 2026-10-30") + ":\n" + "\n".join(stored))


def test_genus_browse_and_images_pages_follow_the_choice():
    """The day's genus of Madagascar: browse.do and images.do open with the default (Curated), each view changes the
    list (valid <= curated <= all species), and browse.do's header in Curated equals the genus row's Species on the
    Curated list (its link keeps the view). A species page (its specimens) shows no switch."""
    p = ns.madagascar()
    html = ns.fetch(p.list_url("genus"))
    if html is None:
        pytest.skip("Madagascar's genus list not readable")
    rows = []
    for r in ns.list_rows(html):
        m = re.search(r"<a href='([^']*browse\.do\?[^']*)'><span class='numbers'>(\d+)</span>(?: Species)?</a>", r["html"])
        if m and 2 <= int(m.group(2)) <= 300:
            rows.append((re.sub(r"&statusSet=[^&]*", "", re.sub(r"^https?://[^/]+", "", unescape(m.group(1)))), int(m.group(2))))
    if not rows:
        pytest.skip("no genus of Madagascar with 2 to 300 species")
    link, count = ns.pick(rows, 1, "status-choice-genus")[0]
    wrong = []
    for page in ("browse", "images"):
        url = link.replace("/browse.do?", f"/{page}.do?")
        plain = ns.fetch(url)
        if plain is None:
            continue
        if selector(plain)[0] != "curated":
            wrong.append(f"{url}: opens with {selector(plain)}, expected curated")
        if page == "browse":
            n = {}
            for c in CHOICES:
                b = ns.fetch(url + "&statusSet=" + c)
                if b is None:
                    continue
                n[c] = ns.header(b)[0]
                if selector(b)[0] != c:
                    wrong.append(f"{url} {c}: the selector shows {selector(b)}")
            if {"valid", "curated", "all"} <= set(n) and not n["valid"] <= n["curated"] <= n["all"]:
                wrong.append(f"{url}: headers {n}: expected valid <= curated <= all")
            if n.get("curated") is not None and n["curated"] != count:
                wrong.append(f"{url}: Curated header {n['curated']}, the genus row says {count} Species")
            species = re.search(r'href="[^"]*description\.do\?([^"]*rank=species[^"]*)"', ns.fetch(url + "&statusSet=curated") or "")
            if species:
                sp = ns.fetch("/browse.do?" + unescape(species.group(1)))
                if sp is not None and selector(sp)[0] is not None:
                    wrong.append(f"species page /browse.do?{species.group(1)} shows a status selector")
    assert not wrong, f"Madagascar {link} {ns.day_note()}:\n" + "\n".join(wrong)


def test_a_museum_shows_what_it_holds():
    """Brian Fisher, 27 Dec 2026 (D-725, D-726): "for museums: it is an uncurated view to what they have: so if you remove
    the 5 from the list: how can we know they actually have these exciting records that need to be studied". The lists
    of CASC open with All specimen names; the genus list's header counts genera, never a placeholder such as
    "(myrmicinae)"; genera=nospecies lists the genera without species-level identifications, each with its specimens linked to their
    list; genera=higher the specimens identified only to subfamily or family; the texts of the page do not say "(the number opens it)"."""
    page = ns.get("/museum.do?museumCode=CASC")
    assert "the number opens it" not in page and "Select a number to view the corresponding list." in page
    assert "These counts reflect the museum's specimens recorded in AntWeb." in page
    assert "Taxon counts include species, subspecies and eligible morphospecies. These counts describe the inventory and may differ from species richness." in page
    html = ns.get("/taxonomicPage.do?rank=genus&museumCode=CASC")
    assert selector(html)[0] == "all", selector(html)
    rows, text = ns.header(html)
    listed = ns.list_rows(html)
    assert rows == len(listed), (text, len(listed))
    assert re.match(r"[\d,]+ gen(us|era)( · [\d,]+ without species-level identifications)?( · [\d,]+ names? not in AntCat)?$", text), text
    held = re.search(r"([\d,]+) without species-level identifications", text)
    few = ns.get("/taxonomicPage.do?rank=genus&museumCode=CASC&statusSet=all&genera=nospecies")
    few_rows = ns.list_rows(few)
    assert re.match(r"[\d,]+ gen(us|era) without species-level identifications( · [\d,]+ specimen records?)?$", ns.header(few)[1]) or not few_rows, ns.header(few)
    assert len(few_rows) == ns.header_counts(few) == (ns.n(held.group(1)) if held else 0), (text, ns.header(few))
    for r in few_rows:
        assert "No specimen here has a species-level identification" in r["html"], r["html"][:300]
    assert not any(re.search(r">\s*\(", r["html"].split("description.do?")[-1][:200]) for r in listed), "a placeholder row on the genus list"
    higher = ns.get("/taxonomicPage.do?rank=genus&museumCode=CASC&statusSet=all&genera=higher")
    assert 'id="held-higher-link"' in html and "identified only to subfamily or family" in ns.header(higher)[1], ns.header(higher)
    assert all("genera=" not in unescape(b[2]) for b in buttons(few)), "a view button keeps genera=nospecies"
    curated = ns.header(ns.get("/taxonomicPage.do?rank=genus&museumCode=CASC&statusSet=curated"))[0]
    assert curated <= ns.header_counts(html), (curated, text)
    stats = ns.place_stats(page)
    if 'data-view-counted="true"' not in page:
        pytest.skip("CASC's list totals are not counted yet by the daily update")
    assert 'id="museum-not-counted"' not in page, "the page says its counts are old although they are counted"
    assert stats["genera"] == ns.header_counts(html), (stats, text)
    # D-731: "4,247 valid extant species and subspecies, 4,633 morphospecies and 1 valid fossil species" add up to Species
    assert "Valid extant species and subspecies" in page
    said = re.search(r'id="taxon-kinds" data-species="(\d+)" data-subspecies="(\d+)" data-morphospecies="(\d+)">([^<]*)<', page)   # D-732
    assert said, "the museum's page does not say what its taxa are"
    fossils = re.search(r"; ([\d,]+) of the species and subspecies (?:is a fossil|are fossils)", said.group(4))
    assert sum(int(said.group(i)) for i in (1, 2, 3)) == stats["species"], (said.group(0), stats)
    assert int(said.group(1)) + int(said.group(2)) - (ns.n(fossils.group(1)) if fossils else 0) == stats["valid"], (said.group(0), stats)
    valid = ns.header(ns.get("/taxonomicPage.do?rank=species&museumCode=CASC&statusSet=valid"))[1]
    assert re.match(r"[\d,]+ Valid extant species and subspecies(?:: [^(]+)? \(of [\d,]+ taxa held\)$", valid), valid
    assert stats.get("genera-no-species", 0) == len(few_rows), (stats, text)


def test_a_subfamily_list_links_the_specimens_identified_only_to_family():
    """D-NAM-9 as of 27 Dec 2026 (D-728): "(formicidae)" is no row of the subfamily list of a museum; the link under the
    header opens the specimens identified only to subfamily or family, so none of them is lost."""
    html = ns.get("/taxonomicPage.do?rank=subfamily&museumCode=CASC")
    assert not any(re.search(r">\s*\((?:formicidae|[a-z]+inae)\)", r["html"], re.I) for r in ns.list_rows(html)), "a placeholder row on the subfamily list"
    link = re.search(r'<a id="held-higher-link" href="([^"]+)"', html)
    if not link and 'id="held-higher-link"' not in ns.get("/taxonomicPage.do?rank=genus&museumCode=CASC"):
        pytest.skip("CASC has no specimen identified only to subfamily or family on this server")
    assert link, "no link to the specimens identified only to subfamily or family"
    target = unescape(link.group(1))
    page = ns.get(target[target.index("/taxonomicPage.do"):])
    assert "identified only to subfamily or family" in ns.header(page)[1], ns.header(page)
    assert ns.list_rows(page), "the link opens an empty list"


def test_the_numbers_of_every_museum_are_those_of_its_lists():
    """Brian Fisher, 27 Dec 2026, 17:50 (D-731): "verify that the museum totals agree with their linked lists". Every
    museum of the Museums page, each its Genera, Species and Valid extant species against the headers of the lists the
    numbers open, and the parts of the Species text against their sum. A museum without a species is left out."""
    wrong, looked_at = [], 0
    for p in ns.museums():
        page = ns.fetch(p.page) or ""
        stats = ns.place_stats(page)
        if not stats.get("species"):
            continue
        if 'data-view-counted="true"' not in page:
            assert 'id="museum-not-counted"' in page, f"{p.name}: not counted by the rule of today and the page does not say so"
            continue
        looked_at += 1
        genera, species = ns.get(f"/taxonomicPage.do?rank=genus&{p.params}"), ns.get(f"/taxonomicPage.do?rank=species&{p.params}")
        valid = ns.get(f"/taxonomicPage.do?rank=species&{p.params}&statusSet=valid")
        found = {"genera": ns.header_counts(genera), "species": ns.header_counts(species), "valid": ns.header(valid)[0] or 0}
        shown = {k: stats.get(k, 0) for k in found}
        if found != shown:
            wrong.append(f"{p.name}: page {shown}, lists {found}")
        said = re.search(r'id="taxon-kinds" data-species="(\d+)" data-subspecies="(\d+)" data-morphospecies="(\d+)">([^<]*)<', page)   # D-732
        parts = [int(x) for x in said.groups()[:3]] if said else []
        fossils = re.search(r"; ([\d,]+) of the species and subspecies (?:is a fossil|are fossils)", said.group(4)) if said else None
        if not parts or sum(parts) != stats["species"] or parts[0] + parts[1] - (ns.n(fossils.group(1)) if fossils else 0) != stats.get("valid", 0):
            wrong.append(f"{p.name}: Species {stats['species']}, Valid {stats.get('valid', 0)}, the text says {parts}")
    assert not wrong, "\n".join(wrong)
    if not looked_at:
        pytest.skip("no museum is counted by the daily update yet")

