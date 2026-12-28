"""Map marker popups: titles shown decoded, links encoded once (no server needed).

Bug of 2026-10-22: on group.do?id=80 the map popups showed "West+Bengal%2C+India" and linked
locality.do?code=loc22.8%252C88.3 ("Locality not found"). Map.java sends locality names and codes
form-encoded (and the maps stored in object_map hold them so); drawMap.js showed them as they came
and encoded the code a second time. Collection maps linked locality.do with a collection code.

This runs the real web/maps/sdk/drawMap.js and web/maps/drawGoogleMap.js under Node
(tests/unit/map_popups_harness.js, a stand-in for Leaflet) with map function calls as Map.java
writes them, and checks every popup:
  - no "%25" followed by two hex digits in a link (double encoding);
  - the title is decoded and HTML-escaped;
  - locality popups link locality.do?code=<code encoded once>, collection popups collection.do?name=,
    specimen popups specimen.do?name=;
  - a missing code ('' or the 'null' that older stored maps hold) gives no link.

Run: python3 tests/unit/test_map_popups.py   (also in .github/workflows/tests.yaml; needs node)
"""
import html
import json
import os
import re
import shutil
import subprocess
import tempfile
from urllib.parse import quote

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
HARNESS = os.path.join(ROOT, "tests", "unit", "map_popups_harness.js")
DOUBLE_ENCODED = re.compile(r"%25[0-9A-Fa-f]{2}")
DOMAIN = "'https://www.antweb.org/'"


def run(calls):
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False) as f:
        f.write("\n".join(calls) + "\n")
        name = f.name
    try:
        out = subprocess.run([node, HARNESS, ROOT, name], capture_output=True, text=True, timeout=60)
    finally:
        os.unlink(name)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def links(popup):
    return [html.unescape(h) for h in re.findall(r'href="([^"]*)"', popup)]


def title(popup):
    m = re.search(r"<b>(.*?)</b>", popup)
    return html.unescape(m.group(1)) if m else None


def test_group_map_popup():
    # As stored for group 80 (International Pest Ant Registry) and read back by ObjectMapDb.getMap().
    call = ("drawGoogleMapLocalities('small', 'map1',new Array(22.8,-1.5),new Array(88.3,36.8),"
            "new Array('West+Bengal%2C+India','Nairobi'),new Array('loc22.8%2C88.3','KE%23N%C3%A9'), " + DOMAIN + ");")
    (popups,) = run([call])
    assert len(popups) == 2, popups
    assert title(popups[0]) == "West Bengal, India", popups[0]
    assert links(popups[0]) == ["/locality.do?code=loc22.8%2C88.3"], popups[0]
    assert links(popups[1]) == ["/locality.do?code=KE%23N%C3%A9"], popups[1]
    for p in popups:
        for link in links(p):
            assert not DOUBLE_ENCODED.search(link), link
    print("Group (and country, adm1, museum, search) map popups: decoded title, link encoded once.")


def test_locality_and_collection_popups():
    locality = ("drawGoogleMapLocality('small', 'map2',-18.9,47.5,new Array('Ambohidahy+%3Cb%3E'),"
                "new Array('BLF1234+a'), " + DOMAIN + ");")
    collection = "drawGoogleMapCollection('small', 'map3',-18.9,47.5,new Array('BLF%2F01'), " + DOMAIN + ");"
    loc, col = run([locality, collection])
    assert title(loc[0]) == "Ambohidahy <b>", loc[0]           # shown as text, not markup
    assert "<b>Ambohidahy <b>" not in loc[0], loc[0]
    assert links(loc[0]) == ["/locality.do?code=BLF1234%20a"], loc[0]
    assert links(col[0]) == ["/collection.do?name=BLF%2F01"], col[0]
    print("Locality and collection map popups link their own pages.")


def test_plain_codes_with_special_characters():
    """Locality codes are stored as written since 2026-10-22 (they were stored URL-encoded: Ahi_%3C5m).
    Map.java form-encodes the plain code once (HttpUtil.encode), drawMap.js decodes it once and builds the
    link with one encodeURIComponent: <, ", ?, > and \u00e7 each appear once encoded, never as %25."""
    from urllib.parse import quote_plus
    codes = ["Ahi_<5m", 'KM55""805', "MontagnedesFran\u00e7ais_150", "Bequia_Peggy?s_Rock", "a>b&c#d"]
    form = [quote_plus(c, safe="") for c in codes]   # as java.net.URLEncoder (UTF-8) writes them
    n = len(codes)
    call = ("drawGoogleMapLocalities('small', 'map6',new Array(" + ",".join(["%d.5" % i for i in range(n)]) + "),new Array("
            + ",".join(["2.5"] * n) + "),new Array(" + ",".join("'x%d'" % i for i in range(n)) + "),new Array("
            + ",".join("'%s'" % f for f in form) + "), " + DOMAIN + ");")
    (popups,) = run([call])
    assert len(popups) == n, popups
    for code, popup in zip(codes, popups):
        expected = "/locality.do?code=" + quote(code, safe="-_.!~*'()")   # encodeURIComponent
        assert links(popup) == [expected], (code, popup)
        assert not DOUBLE_ENCODED.search(expected), expected
    print("Plain locality codes with <, \", ?, > and \u00e7: map popups link them encoded once.")


def test_localities_at_one_map_point_share_a_dot_whose_popup_names_each():
    """Brian Fisher, 27 Dec 2026 (D-719): one dot per map point. Localities recorded at the same coordinates were dots
    exactly on top of each other, so only one could be read; now one popup names each of them (the first ten)."""
    def call(n, name):
        return ("drawGoogleMapLocalities('small', '" + name + "',new Array(" + ",".join(["-18.4"] * n + ["-19.1"]) + "),new Array("
                + ",".join(["48.8"] * n + ["48.8"]) + "),new Array(" + ",".join("'place%d'" % i for i in range(n + 1)) + "),new Array("
                + ",".join("'C%d'" % i for i in range(n + 1)) + "), " + DOMAIN + ");")
    (three, twelve) = run([call(3, "mp1"), call(12, "mp2")])
    assert len(three) == 2, three
    assert "3 recorded localities here:" in three[0] and links(three[0]) == ["/locality.do?code=C%d" % i for i in range(3)], three[0]
    assert "recorded localities here" not in three[1] and links(three[1]) == ["/locality.do?code=C3"], three[1]
    assert "12 recorded localities here:" in twelve[0] and len(links(twelve[0])) == 10 and "and 2 more" in twelve[0], twelve[0]
    # a map stored before that day sends a locality once per species: it is one locality (review of #552)
    (again,) = run(["drawGoogleMapLocalities('small', 'mp3',new Array(-18.4,-18.4,-18.4),new Array(48.8,48.8,48.8),"
                    "new Array('a','a','b'),new Array('C1','C1','C2'), " + DOMAIN + ");"])
    assert len(again) == 1 and "2 recorded localities here:" in again[0] and links(again[0]) == ["/locality.do?code=C1", "/locality.do?code=C2"], again


def test_missing_code_has_no_link():
    calls = [
        "drawGoogleMapLocalities('small', 'map4',new Array(1.5,2.5),new Array(3.5,4.5),"
        "new Array('null','Somewhere'),new Array('null',''), " + DOMAIN + ");",
    ]
    (popups,) = run(calls)
    assert all(not links(p) for p in popups), popups
    assert title(popups[1]) == "Somewhere", popups[1]
    print("A locality without a code gets no link (was locality.do?code=null).")


def test_specimen_popups_unchanged():
    call = ("drawGoogleMapSpecimens('small', 'map5',new Array(1.5,2.5),new Array(3.5,4.5),"
            "new Array('Camponotus maculatus','Pheidole megacephala'),new Array('casent0103190','casent0922067'),"
            "new Array('https://static.antweb.org/images/x.jpg',''), " + DOMAIN + ");")
    (popups,) = run([call])
    assert links(popups[0]) == ["/specimen.do?name=casent0103190"], popups[0]
    assert title(popups[0]) == "Camponotus maculatus"
    assert 'src="https://static.antweb.org/images/x.jpg"' in popups[0]
    assert "<img" not in popups[1]
    print("Specimen map popups link specimen.do once.")


def test_java_sends_encoded_values():
    """Map.java writes locality names/codes and collection codes form-encoded, through jsString."""
    src = open(os.path.join(ROOT, "src/org/calacademy/antweb/Map.java"), encoding="utf-8").read()
    assert "jsString(formEncode(localityName))" in src and "jsString(formEncode(localityCode))" in src
    assert "jsString(formEncode(collectionCode))" in src
    assert "theArrayString.append(jsString(value))" in src
    print("Map.java sends the values drawMap.js decodes.")


LINK_BUILDER = re.compile(r"(locality|collection|place)\.do\?(code|name|placeName)=")
ENCODE_ONCE = re.compile(r"Html\.url\(|encodeCode|encodeURIComponent\(")
ENCODE_TWICE = re.compile(r"(Html\.url|HttpUtil\.encode\w*|encodeURIComponent)\(\s*(Html\.url|HttpUtil\.encode\w*|encodeURIComponent)\(")


def test_link_builders_encode_once():
    """Every place that writes a locality.do, collection.do or place.do link in src/ and web/ encodes the
    value exactly once (Html.url, HttpUtil.encodePath via encodeCode, or encodeURIComponent in drawMap.js).
    Found 2026-10-22: specimenReport.jsp and locality-body.jsp put collection codes in links unencoded."""
    bad = []
    for top in ("src", "web"):
        for dirpath, _dirs, names in os.walk(os.path.join(ROOT, top)):
            for name in names:
                if not name.endswith((".java", ".jsp", ".js")):
                    continue
                path = os.path.join(dirpath, name)
                in_comment = False   # inside a JSP <%-- --%> comment (file headers, 2026-10-29): no code there
                for n, line in enumerate(open(path, encoding="utf-8", errors="replace"), 1):
                    code = line.strip()
                    if name.endswith(".jsp"):
                        was = in_comment
                        if "<%--" in code and "--%>" not in code.split("<%--", 1)[1]:
                            in_comment = True
                        if "--%>" in code:
                            in_comment = False
                        if was or code.startswith("<%--"):
                            continue
                    if not LINK_BUILDER.search(code) or code.startswith(("//", "*", "/*", "<!--")) or "http://localhost" in code:
                        continue
                    if "LINKS = {" in code or "DBUtilSimple" in path or "// " in code.split(LINK_BUILDER.search(code).group(0))[0]:
                        continue
                    if not ENCODE_ONCE.search(code) or ENCODE_TWICE.search(code):
                        bad.append(f"{os.path.relpath(path, ROOT)}:{n}: {code[:160]}")
    assert not bad, "links not encoded exactly once:\n" + "\n".join(bad)
    print("Every locality/collection/place link builder encodes once.")


def test_search_map_popup_counts_and_links_the_localitys_specimens():
    """2026-12-21 (Brian Fisher): the popup of a locality on the map of a search shows the locality's name, how many
    specimens and species of this search are there, and a link to those specimens (the same search, that locality)."""
    search = ("/advancedSearch.do?searchMethod=advancedSearch&genus=Pheidole&country=Madagascar&output=mapSpecimen"
              "&resultRank=species&page=2&localityCode=old&localityCodeSearchType=contains")
    call = ("drawGoogleMapLocalities('small', 'map9',new Array(-18.9,-12.3),new Array(47.5,49.1),"
            "new Array('For%C3%AAt+d%27Ambre','R.S.+Manongarivo'),new Array('BLF1234+a',''), " + DOMAIN
            + ",[1033,1],[12,1]);")
    old_call = call.replace(",[1033,1],[12,1]", "")
    # a map of one locality passes its place as numbers and its counts as one-element lists
    one = ("drawGoogleMapLocalities('small', 'map10',-18.9,47.5,new Array('Ambohidahy'),new Array('BLF7'), " + DOMAIN + ",[7],[2]);")
    with_search, single, without_page, stored = run(["//location " + search, call, one, "//location", call, old_call])
    assert "7 specimens of 2 species in this search" in html.unescape(single[0]) and len(links(single[0])) == 2, single[0]
    first = with_search[0]
    assert title(first) == "For\u00eat d'Ambre", first
    assert "1,033 specimens of 12 species in this search" in html.unescape(first), first
    assert "1 specimen of 1 species in this search" in html.unescape(with_search[1]), with_search[1]
    hrefs = links(first)
    assert hrefs[0] == "/locality.do?code=BLF1234%20a", hrefs
    assert len(hrefs) == 2, hrefs
    target = hrefs[1]
    assert target.startswith("/advancedSearch.do?searchMethod=advancedSearch&genus=Pheidole&country=Madagascar"), target
    assert target.endswith("&localityCodeSearchType=equals&localityCode=BLF1234%20a&resultRank=specimen&output=list"), target
    for gone in ("output=mapSpecimen", "page=2", "localityCode=old", "resultRank=species", "SearchType=contains"):
        assert gone not in target, gone
    assert len(links(with_search[1])) == 0, "a locality without a code got a link"
    # not a search's page (a stored map of a group or a place): the counts, no link to a search
    assert "1,033 specimens of 12 species" in html.unescape(without_page[0]) and len(links(without_page[0])) == 1, without_page[0]
    # a map stored before 2026-12-21 has no counts: the popup as it was
    assert "specimens of" not in stored[0] and links(stored[0]) == ["/locality.do?code=BLF1234%20a"], stored[0]
    print("Search map popups: locality name, specimens and species of the search there, link to those specimens.")


def main():
    test_search_map_popup_counts_and_links_the_localitys_specimens()
    test_group_map_popup()
    test_locality_and_collection_popups()
    test_plain_codes_with_special_characters()
    test_localities_at_one_map_point_share_a_dot_whose_popup_names_each()
    test_missing_code_has_no_link()
    test_specimen_popups_unchanged()
    test_java_sends_encoded_values()
    test_link_builders_encode_once()


if __name__ == "__main__":
    main()
