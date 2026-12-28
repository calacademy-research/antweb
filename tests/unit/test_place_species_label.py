#!/usr/bin/env python3
"""Place pages label the Species row "Species, subspecies and morphospecies" (Brian Fisher, 2026-10-29).

Every kind of place page (country, adm1, region, subregion, bioregion, museum, project) shows its "Taxonomic diversity"
table from one file, web/overview-body.jsp: the row data-stat="species" is labelled "Species / subspecies /
morphospecies" (the number counts valid names and morphospecies, the counting rules of 2026-10-28), the row
data-stat="valid" keeps "Valid species and subspecies", and every place page uses that file. The admin check number
under a genus list names the same label (web/taxonReportBody.jsp).

The rule of the list numbers (Brian Fisher, 2026-11-11, after the Fossil Ants page said "Valid species and subspecies 3"
beside a list of 868):
 1. Every number on a place page is the header of the list its link opens.
 2. The species lines are in the same order on every place page: first "Valid species and subspecies", then
    "Species, subspecies and morphospecies".
 3. "Valid species and subspecies" = the rows of the list's view Valid (statusSet=valid).
 4. "Species, subspecies and morphospecies" = the rows of the list's default view, Curated (statusSet=curated).
The same lines and links on every place page. The AntCat list and Fossil Ants have the same two views, counted with
their fossil names (StatusSet.OWN_SET_CHOICES; Fossil Ants 856 valid, 868 with its 12 morphospecies), so only texts
differ there: no "living (non-fossil)", no mention of the view All specimen names (they have none); their Valid number
is the stored list total of their view Valid, never valid_species_count. Every other place page's texts are as they
were.

Run: python3 tests/unit/test_place_species_label.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WEB = os.path.join(ROOT, "web")
PLACE_PAGES = ["country.jsp", "adm1.jsp", "region.jsp", "subregion.jsp", "bioregion.jsp", "museum.jsp", "project.jsp"]


def read(name):
    with open(os.path.join(WEB, name), encoding="utf-8") as f:
        return f.read()


OTHER_PAGES = {
    "subfamiliesDef": '"Valid subfamilies. Specimens identified only to family, and subfamily names not in AntCat, are not counted."',
    "generaDef": ': "Valid genera, and morphogenera with a curated morphospecies here. Genera represented here only by specimens without species-level identifications are not counted; they are listed under All specimen names."',
    "validDef": '". Excludes morphospecies and unidentified taxa."',
    "speciesDef": ': "Valid species and subspecies, and curated morphospecies (morphospecies a curator has added to a list). "',
}


def list_rule(body):
    # rule 2: one Valid row, before the Species row, on every page (no second place for it)
    assert body.count('<tr data-stat="valid"') == 1 and body.count('<tr data-stat="species"') == 1
    assert body.index('<tr data-stat="valid"') < body.index('<tr data-stat="species"'), "the Valid line is not before the Species line"
    # rules 3 and 4: the same links on every page (the two lists have the views valid and curated too)
    # (the view the place's lists open with: Curated; of a museum All specimen names, D-725)
    assert 'String openView = "&statusSet=" + org.calacademy.antweb.StatusSet.defaultChoice(overview);' in body
    assert '"species&statusSet=" + org.calacademy.antweb.StatusSet.LIST_VALID' in body
    for cell in ('listBase + "subfamily" + openView', 'listBase + "genus" + openView', 'listBase + "species" + openView'):
        assert cell in body, cell
    # rule 3 on the two lists: the stored rows of their view Valid (the fourth list total); no line until it is counted;
    # valid_species_count (valid names that are not fossils) only on the other pages
    assert 'boolean ownViews = org.calacademy.antweb.StatusSet.hasOwnStatusSets(overview.getName());' in body
    assert ('int validShown = !ownViews ? overview.getValidSpeciesCount()\n'
            '      : viewTotals != null && viewTotals.length > 3 ? viewTotals[3] : -1;') in body
    assert '<% if (validShown > 0) { %>\n<tr data-stat="valid" data-n="<%= validShown %>">' in body
    assert 'Formatter.commaFormat(validShown)' in body
    assert body.count("overview.getValidSpeciesCount()") == 1, "valid_species_count is shown somewhere besides the Valid line of the other lists"
    # the texts: one per line; every other page's text as it was; on the two lists nothing of living, extant or
    # non-fossil names and no view they do not have
    # a museum documents its collection, a geographic page the known fauna (Brian Fisher, 27 Dec 2026, 16:19, D-729)
    assert "A museum page documents the collection, so every morphospecies is included" in body
    assert 'held[2] < 0 ? "Species, subspecies and morphospecies represented in the collection. "' in body   # not counted yet
    assert "because codes assigned independently can stand for the same species" in body
    # "to me that phrase does not make sense" (Brian Fisher, 27 Dec 2026, D-726): one line at the head says it
    assert "the number opens it" not in body.replace('no "(the number opens it)" and', ""), "the phrase is back"
    assert 'Select a number to view the corresponding list.</p>' in body
    assert "These counts reflect the museum's specimens recorded in AntWeb." in body
    # a museum's texts (D-725): what it holds, with the genera that have no species identified on a line of their own
    assert '"Genera represented in the collection, including specimens identified only to genus."' in body
    assert '<tr data-stat="genera-no-species"' in body and '"&genera=nospecies"' in body
    texts = dict(re.findall(r'String (subfamiliesDef|generaDef|validDef|speciesDef) = (.*?);\n', body, re.S))
    assert list(texts) == ["subfamiliesDef", "generaDef", "validDef", "speciesDef"], list(texts)
    for name, code in texts.items():
        assert OTHER_PAGES[name] in code, f"{name}: the text of the other place pages changed: {code}"
    assert "ownViews" not in texts["subfamiliesDef"], "the Subfamilies text is the same on every page"
    assert texts["validDef"].startswith('"Currently valid, formally named" + (ownViews ? "" : ", extant") + " species and subspecies on " + listName'), texts["validDef"]
    for name in ("generaDef", "speciesDef"):
        own = texts[name].split("ownViews ? ", 1)[1].split("\n      : ", 1)[0]
        for word in ("living", "extant", "non-fossil", "extinct", "All specimen names", "equals"):
            assert word not in own, f"{name}: the text of the AntCat list and Fossil Ants says {word!r}: {own}"
    assert 'ownViews ? "Valid genera, and the morphogenera on the list."' in texts["generaDef"]
    assert 'ownViews ? "Valid species and subspecies, and the morphospecies on the list."' in texts["speciesDef"]
    for old in ("placePageValidView", "Valid living species", "defaultViewName", "validViewName", "Valid (with fossils)\"",
                "so this number equals"):
        assert old not in body, old
    # the two lists' views (StatusSet): Valid, Curated, Valid extant, Valid fossil; Curated the default; Valid = status valid
    java = open(os.path.join(ROOT, "src/org/calacademy/antweb/StatusSet.java"), encoding="utf-8", newline="").read().replace("\r\n", "\n")
    assert "public final static String[] OWN_SET_CHOICES = {LIST_VALID, LIST_VETTED, VALID_EXTANT, VALID_FOSSIL};" in java
    own_choice = java.split("public static String ownChoice(String value) {", 1)[1].split("\n    }\n", 1)[0]
    assert own_choice.rstrip().endswith("return LIST_VETTED;"), own_choice
    own_set = java.split("static StatusSet ownStatusSet(String ownChoice) {", 1)[1].split("\n    }\n", 1)[0]
    assert "if (LIST_VALID.equals(ownChoice)) return new StatusSet(Status.VALID);" in own_set
    assert "if (LIST_VETTED.equals(ownChoice)) return new StatusSet(VALID_WITH_FOSSIL);" in own_set
    default = java.split("public static String defaultChoice(String placeType, String overviewName) {", 1)[1].split("\n    }\n", 1)[0]
    assert default.rstrip().endswith("return org.calacademy.antweb.home.PlaceTotals.MUSEUM.equals(placeType) ? LIST_ALL : LIST_VETTED;"), default
    # the fourth list total: counted and stored for the two lists only
    db = open(os.path.join(ROOT, "src/org/calacademy/antweb/home/PlaceViewTotalDb.java"), encoding="utf-8").read()
    assert 'public static final String VALID_SPECIES = "validspecies";' in db
    assert "storesValidSpecies(place) ? listRows(place, Rank.SPECIES, StatusSet.LIST_VALID) : -1);" in db
    assert "return storesValidSpecies(overview) ? 4 : 3;" in db


def main():
    body = read("overview-body.jsp")
    rows = dict(re.findall(r'<tr data-stat="(\w+)"[^\n]*?><td class="ps_name">([^<]*)</td>', body))
    assert rows.get("species") == "Taxa: species, subspecies and morphospecies", rows.get("species")
    assert '<td class="ps_name"><%= validName %></td>' in body
    # a museum's fossil species are counted apart, so its line says extant (Brian Fisher, 27 Dec 2026, 17:50, D-731)
    assert 'String validName = isMuseum ? "Valid extant species and subspecies" : "Valid species and subspecies";' in body
    # species, subspecies and morphospecies said apart, on every kind of place page (Brian Fisher, 28 Dec 2026, D-732)
    assert "TaxonWords.kinds(kinds[0], kinds[1], kinds[2])" in body and "if (kinds != null && kinds[0] + kinds[1] + kinds[2] != speciesShown) kinds = null;" in body
    # a museum whose names are not stored by kind yet keeps the numbers its page had (D-731)
    assert 'in the collection. " : Formatter.commaFormat(held[2]) + (held[2] == 1 ? " valid extant species or subspecies, "' in body
    assert "TaxonWords.noteHtml(AntwebProps.getDomainApp(), true)" in body and "TaxonWords.museumNoteHtml(" in body and "Counts represent names" not in body
    assert "boolean museumNotCounted = isMuseum && generaShown > 0 && (viewTotals == null || viewTotals[0] < 0);" in body
    assert ">Species / subspecies<" not in body, "the old label is still on the place pages"
    list_rule(body)
    for page in PLACE_PAGES:
        assert 'value="/overview-body.jsp"' in read(page), page + " does not use overview-body.jsp"
    assert "it should equal Taxa on the" in read("taxonReportBody.jsp")
    print(f"Species, subspecies and morphospecies on {len(PLACE_PAGES)} kinds of place page; Valid species and subspecies kept.")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
