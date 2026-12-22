package org.calacademy.antweb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.geolocale.LocalityOverview;
import org.calacademy.antweb.geolocale.Region;
import org.calacademy.antweb.geolocale.Subregion;
import org.calacademy.antweb.home.StatisticsDb;
import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.Html;

/**
 * Two notes on the taxon pages (description.do, browse.do, images.do) seen in a place (Brian Fisher, 2026-10-29).
 *
 * Indet line. A specimen identified only to genus is filed under "<Genus> (indet)" (docs/numbers.md, "One form for
 * identified only to genus"). That name is not a species: no genus page listed it, so its page could be reached from no
 * genus page. Every genus page now says under its species: "Not identified to species: Lividopone (indet), 45 specimens
 * (4 imaged)", linked to the indet name's page of the same kind and place. In a place the numbers are the place's
 * specimens (the specimens the indet page lists there: country, adm1, bioregion, museum by Overview.getOverviewCriteria;
 * a region or subregion by its countries, Geolocale.regionCountriesSql); in all of AntWeb, every specimen. Imaged: with an
 * image of the ant (labels do not count, StatisticsDb.ANT_IMAGE), not red-flagged (2026-11-09). Shown only when N > 0; curated projects select no
 * specimens and show no line. It is not a species anywhere and changes no number of the page.
 *
 * Not recorded. The site keeps the last place in the session, so a visitor lands on Lividopone "in Afrotropical" without
 * choosing it, and the page said "0 Species Imaged (0 total)". When a genus, species or subspecies page is opened for a
 * place (country, adm1, region, subregion, bioregion, museum or a project other than allantwebants and worldants) and
 * the taxon is not on the place's list (TaxonSet.exists(): the row read for every page anyway) nor has a specimen there
 * (country and adm1 lists take valid names only from specimens, so a morphospecies collected there is not on the list
 * but is recorded), the page says at the top: "Lividopone is not recorded from Afrotropical. Recorded from: Malagasy.
 * See Lividopone in all of AntWeb." The bioregions are those whose list has the name (one query of bioregion_taxon).
 *
 * Specimens collected here not on the species list (Brian Fisher, 2026-10-30: "if there is a specimen that justifies
 * the presence of a genus in a place, I should be able to click to see the specimen"; views of 2026-11-02). The
 * specimens "of other names" of a genus in a place are the place's specimens (placeSpecimenCriteria; red-flagged ones
 * never count, SpecimenDb.notRedFlagged) filed under a species or subspecies name of the genus, identified to genus, of
 * a counted status, that is not a name of the list in the current view (ListView.otherNames; the indet name "Acropyga
 * (indet)" is one such name outside All specimen names), kept by genus in OtherNames:
 *   - genus lists: until 2026-11-02 the Other specimens column; replaced by the Not curated column (below);
 *   - the genus page in a place (description.do, browse.do, images.do), views Valid and Curated: "Specimens collected
 *     here not on the species list: 3 (names: Acropyga mz01, Acropyga mz02)", the number linked to the specimen
 *     search, each name to its page in the place. In all of AntWeb the indet line stays as it was (no place list).
 *
 * Not curated (Brian Fisher, 2026-11-02, 19:44): the genus rows of a place's list (countries, adm1s, museums, bioregions;
 * views Valid and Curated) show the specimens of the genus collected there whose name is not curated, counted nightly
 * (home.PlaceGenusCurationDb), linked to the genus page in the place in the view Not curated (notCuratedCellHtml,
 * notCuratedUrl), whose header gives the breakdown (NOT_CURATED_HEADER).
 *
 * Tested without a database by test.org.calacademy.antweb.PlaceTaxonNotesTest, the SQL against MySQL by
 * test.org.calacademy.antweb.home.PlaceTaxonNotesDbTest.
 */
public final class PlaceTaxonNotes {

    private PlaceTaxonNotes() {
    }

    /** The species part of the one name of a genus's specimens identified only to genus (2026-10-28). */
    public static final String INDET = "(indet)";

    /** Request attributes read by web/common/genusIndetLine.jsp and web/common/notRecorded.jsp. */
    public static final String INDET_LINE = "genusIndetLine";
    public static final String NOT_RECORDED = "notRecorded";
    /** Request attribute (a ListView.GenusRows) read by web/taxonReport.jsp: the genus rows of a subfamily's browse page in a place. */
    public static final String GENUS_ROWS = "placeGenusRows";

    /** Request attribute (a ListView.SubfamilyRows) read by web/taxonReport.jsp: the subfamily rows of the family's browse page in a place (B77, 2026-11-03). */
    public static final String SUBFAMILY_ROWS = "placeSubfamilyRows";
    /** Request attribute (String) read by web/showBrowse-body.jsp: the header of a genus page in the view Not curated. */
    public static final String NOT_CURATED_HEADER = "notCuratedHeader";
    /** Request attribute (a ListView.PlaceSpecimens) read by web/taxonReport.jsp: one genus's specimens collected here, by name. */
    public static final String PLACE_SPECIMENS = "placeSpecimens";

    /** "dorylinaelividopone" -> "dorylinaelividopone (indet)". */
    public static String indetName(String genusTaxonName) {
        return genusTaxonName == null ? null : genusTaxonName + " " + INDET;
    }

    /** All of AntWeb: the indet line counts every specimen, the notice never shows. */
    public static boolean isAllOfAntWeb(Overview overview) {
        if (overview == null) return true;
        String name = overview.getName();
        return Project.ALLANTWEBANTS.equals(name) || Project.WORLDANTS.equals(name);
    }

    /**
     * SQL condition (starting with " and ", on the table named specimen) that selects the place's specimens: "" for all of
     * AntWeb; null for a place that selects no specimens (a curated project, the fossil list).
     */
    public static String placeSpecimenCriteria(Overview overview) {
        if (isAllOfAntWeb(overview)) return "";
        if (overview instanceof Region || overview instanceof Subregion) {
            // The countries of a region or subregion, as its own Specimens number counts them (2026-10-20).
            String rc = "(" + Geolocale.regionCountriesSql(" and r.id = " + ((Geolocale) overview).getId()) + ")";
            return " and (specimen.country in (select rc.cname from " + rc + " rc where rc.island = 0)"
                + " or specimen.island_country in (select rc.cname from " + rc + " rc where rc.island = 1))";
        }
        if (overview instanceof Country || overview instanceof Adm1 || overview instanceof Bioregion || overview instanceof Museum) {
            String c = overview.getOverviewCriteria();
            return c == null || c.isEmpty() ? null : c;
        }
        return null;
    }

    /**
     * placeSpecimenCriteria as disjoint parts whose union is the same specimens, each part servable by one index
     * (ListView.placeSpecimensSql, 2026-11-09): a country its specimens of specimen.country
     * (country_adm1_idx), then those of island_country that are not of specimen.country; every other place its one
     * condition. Null when the place selects no specimens.
     */
    public static java.util.List<String> placeSpecimenParts(Overview overview) {
        String c = placeSpecimenCriteria(overview);
        if (c == null) return null;
        if (overview instanceof Country && overview.getName() != null) {
            String n = org.calacademy.antweb.util.DBUtil.sqlLiteral(overview.getName());
            return java.util.Arrays.asList(" and specimen.country = " + n,
                " and specimen.island_country = " + n + " and not (specimen.country <=> " + n + ")");
        }
        return java.util.Collections.singletonList(c);
    }

    // ------------------------------------------------------------------------------------------------- indet line

    /** One parameter (the indet name): the specimens N and those with an image of the ant M. */
    public static String indetCountSql(String placeCriteria) {
        // imaged: a photo of the ant, the specimen not red-flagged (Brian Fisher, 2026-11-09: its photos are not counted)
        return "select count(*), coalesce(sum(case when " + org.calacademy.antweb.home.SpecimenDb.notRedFlagged("specimen")
            + " and exists (select 1 from image i where i.image_of_id = specimen.code and "
            + StatisticsDb.ANT_IMAGE + ") then 1 else 0 end), 0) from specimen where specimen.taxon_name = ?"
            + (placeCriteria == null ? "" : placeCriteria);
    }

    /** {N, M} of the genus's indet name in the place, or null when the place selects no specimens. */
    public static int[] countIndet(Connection connection, String genusTaxonName, Overview overview) throws SQLException {
        String criteria = placeSpecimenCriteria(overview);
        if (criteria == null || genusTaxonName == null) return null;
        try (PreparedStatement stmt = connection.prepareStatement(indetCountSql(criteria))) {
            stmt.setString(1, indetName(genusTaxonName));
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return new int[] {0, 0};
                return new int[] {r.getInt(1), r.getInt(2)};
            }
        }
    }

    /** "45 specimens (4 imaged)", "1 specimen (0 imaged)". */
    public static String specimensText(int n, int m) {
        return TaxonPages.number(n) + (n == 1 ? " specimen" : " specimens") + " (" + TaxonPages.number(m) + " imaged)";
    }

    /** The line, or null when N is 0: "Not identified to species: <a>Lividopone (indet)</a>, 45 specimens (4 imaged)". */
    public static String indetLineHtml(String genusDisplayName, int n, int m, String url) {
        if (n <= 0) return null;
        return "<div id=\"genus_indet\" class=\"genus_indet\" style=\"margin:10px 0;\">Not identified to species: <a href=\""
            + Html.escAttr(url) + "\">" + Html.esc(genusDisplayName + " " + INDET) + "</a>, " + specimensText(n, m) + "</div>";
    }

    /** The page of the indet name: same page kind (description.do, browse.do, images.do), same place. */
    public static String indetUrl(String targetDo, String subfamily, String genus, Overview overview) {
        String params = "subfamily=" + Html.url(subfamily) + "&genus=" + Html.url(genus) + "&species=" + Html.url(INDET) + "&rank=species";
        return AntwebProps.getDomainApp() + "/" + targetDo + "?" + params + "&" + placeParams(overview);
    }

    // ------------------------------------------------------------------------------------------------- not recorded

    /** Whether the notice can apply: a genus, species or subspecies page in a place (not all of AntWeb). */
    public static boolean placeHasList(Overview overview, String rank) {
        if (overview == null || isAllOfAntWeb(overview)) return false;
        if (!Rank.GENUS.equals(rank) && !Rank.SPECIES.equals(rank) && !Rank.SUBSPECIES.equals(rank)) return false;
        return overview instanceof Geolocale || overview instanceof Bioregion || overview instanceof Museum || overview instanceof Project;
    }

    /**
     * One query (parameters: the name, then childrenPattern(name)): whether a specimen of the taxon, not red-flagged, is in the place. A
     * genus: its names ("Lividopone (indet)" included); a species: the name and its subspecies; a subspecies: the name.
     */
    public static String placeSpecimenSql(String placeCriteria) {
        // a red-flagged specimen does not record the taxon in the place (one red-flag rule for every list, 2026-10-30;
        // staging 2026-10-30: the red-flagged Afrotropical Amblyopone specimens hid the notice)
        return "select 1 from specimen where (specimen.taxon_name = ? or specimen.taxon_name like ?)"
            + " and " + org.calacademy.antweb.home.SpecimenDb.notRedFlagged("specimen") + placeCriteria + " limit 1";
    }

    /** name + " %" for LIKE, with LIKE's own characters escaped (morphogenera have "_"). */
    public static String childrenPattern(String taxonName) {
        return taxonName.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + " %";
    }

    /** The bioregions whose list has the name (parameter: the name). */
    public static final String BIOREGIONS_SQL = "select bioregion_name from bioregion_taxon where taxon_name = ? order by bioregion_name";

    /**
     * The notice's HTML, or null when the taxon is on the place's list or recorded there. onList: the page's TaxonSet
     * exists (read for every page anyway).
     */
    public static String notRecorded(Connection connection, Taxon taxon, Overview overview, boolean onList, String targetDo) throws SQLException {
        if (onList || taxon == null || !placeHasList(overview, taxon.getRank())) return null;
        String name = taxon.getTaxonName();
        if (name == null) return null;
        String criteria = placeSpecimenCriteria(overview);
        if (criteria != null && !criteria.isEmpty()) {
            try (PreparedStatement stmt = connection.prepareStatement(placeSpecimenSql(criteria))) {
                stmt.setString(1, name);
                stmt.setString(2, childrenPattern(name));
                try (ResultSet r = stmt.executeQuery()) {
                    if (r.next()) return null;   // collected there: recorded, though not on the list
                }
            }
        }
        List<String> bioregions = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(BIOREGIONS_SQL)) {
            stmt.setString(1, name);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) bioregions.add(r.getString(1));
            }
        }
        return notRecordedHtml(taxon.getPrettyName(), placeName(overview), bioregions, targetDo, taxonParams(taxon));
    }

    /** "Lividopone is not recorded from Afrotropical." + "Recorded from: Malagasy." + "See Lividopone in all of AntWeb." */
    public static String notRecordedHtml(String taxonDisplay, String placeDisplay, List<String> bioregions, String targetDo, String taxonParams) {
        String base = AntwebProps.getDomainApp() + "/" + targetDo + "?" + taxonParams;
        StringBuilder b = new StringBuilder();
        b.append("<div id=\"not_recorded\" class=\"not_recorded\" style=\"margin:10px 0;padding:8px 12px;border:1px solid #d4b106;background:#fffbe6;\">");
        b.append(Html.esc(taxonDisplay)).append(" is not recorded from ").append(Html.esc(placeDisplay)).append(".");
        if (bioregions != null && !bioregions.isEmpty()) {
            b.append("<br>Recorded from: ");
            for (int i = 0; i < bioregions.size(); i++) {
                if (i > 0) b.append(", ");
                String bio = bioregions.get(i);
                b.append("<a href=\"").append(Html.escAttr(base + "&bioregionName=" + Html.url(bio))).append("\">").append(Html.esc(bio)).append("</a>");
            }
            b.append(".");
        }
        b.append("<br><a href=\"").append(Html.escAttr(base + "&project=" + Project.ALLANTWEBANTS)).append("\">See ")
            .append(Html.esc(taxonDisplay)).append(" in all of AntWeb</a>");
        return b.append("</div>").toString();
    }

    // ------------------------------------------------------------------------------------------------- other names

    /** The specimens collected in a place under names not on its species list, by genus (one query, otherNamesSql). */
    public static final class OtherNames {

        /** One genus: its specimens of other names, and the names ({taxon_name, species, subspecies, taxarank, count}). */
        public static final class Genus {
            public final String subfamily;
            public final String genus;
            public int specimens;
            public final List<String[]> names = new ArrayList<>();

            Genus(String subfamily, String genus) {
                this.subfamily = subfamily;
                this.genus = genus;
            }

            /** "Acropyga", "Form_gen-afrc-za01" */
            public String displayName() {
                return capitalized(genus);
            }
        }

        private final Map<String, Genus> byGenus = new LinkedHashMap<>();

        static String key(String subfamily, String genus) {
            return (subfamily == null ? "" : subfamily.toLowerCase(Locale.ROOT)) + "|" + (genus == null ? "" : genus.toLowerCase(Locale.ROOT));
        }

        /** Adds one name's specimens (also for tests). */
        public void add(String subfamily, String genus, String taxonName, String species, String subspecies, String taxarank, int count) {
            if (genus == null || count <= 0) return;
            Genus g = byGenus.computeIfAbsent(key(subfamily, genus), k -> new Genus(subfamily, genus));
            g.specimens += count;
            g.names.add(new String[] {taxonName, species, subspecies, taxarank, String.valueOf(count)});
        }

        /** The genus row's specimens of other names (by the row's subfamily and genus), or null when none. */
        public Genus genus(String subfamily, String genus) {
            return byGenus.get(key(subfamily, genus));
        }

        public boolean isEmpty() { return byGenus.isEmpty(); }

        public java.util.Collection<Genus> genera() { return byGenus.values(); }
    }

    /** "3 specimens not curated" (the Not curated cell's title, Brian Fisher, 2026-11-02). */
    public static String notCuratedTitle(int n) {
        return String.format(Locale.US, "%,d", n) + (n == 1 ? " specimen" : " specimens") + " not curated";
    }

    /**
     * The Not curated cell of a genus row (Brian Fisher, 2026-11-02; replaces Other specimens): the stored number, linked
     * to the genus page in the place in the view Not curated (notCuratedUrl); "" when 0 or not counted.
     */
    public static String notCuratedCellHtml(int n, String url) {
        if (n <= 0) return "";
        String data = " class=\"not-curated\" data-not-curated=\"" + n + "\" title=\"" + Html.escAttr(notCuratedTitle(n)) + "\"";
        // "762 Specimens", like the species lists' specimen counts (Brian Fisher, 2026-11-03)
        String text = String.format(Locale.US, "%,d", n) + (n == 1 ? " Specimen" : " Specimens");
        if (url == null) return "<span" + data + ">" + text + "</span>";
        return "<a" + data + " href=\"" + Html.escAttr(url) + "\">" + text + "</a>";
    }

    /** The genus page in the place in the view Not curated: browse.do?subfamily=..&genus=..&rank=genus&<place>&statusSet=notcurated. */
    public static String notCuratedUrl(String subfamily, String genus, Overview overview) {
        return AntwebProps.getDomainApp() + "/browse.do?subfamily=" + Html.url(subfamily) + "&genus=" + Html.url(genus) + "&rank=genus&"
            + placeParams(overview) + "&statusSet=" + StatusSet.LIST_NOT_CURATED;
    }

    /** More names than this: the search takes the genus alone (a search box value is a list of names, docs/numbers.md 5.3). */
    public static final int MAX_SEARCH_NAMES = 30;

    /**
     * The search criteria of a genus's specimens of other names, to add to the place's specimen search: the genus, and
     * unless allNames, the species parts of the names ("genusSearchType=equals&genus=acropyga&speciesSearchType=equals&
     * species=mz01, mz02"). allNames (no species on the list): every specimen of the genus collected there.
     */
    public static String searchParams(OtherNames.Genus g, boolean allNames) {
        String p = "genusSearchType=equals&genus=" + Html.url(g.genus);
        if (allNames) return p;
        java.util.LinkedHashSet<String> species = new java.util.LinkedHashSet<>();
        for (String[] n : g.names) if (n[1] != null && !n[1].isEmpty()) species.add(n[1]);
        if (species.isEmpty() || species.size() > MAX_SEARCH_NAMES) return p;
        return p + "&speciesSearchType=equals&species=" + Html.url(String.join(", ", species));
    }

    /**
     * The fields of Advanced Search that select the specimens of a museum or place, URL-encoded: only fields the search
     * form has and the search filters on (AdvancedSearch: sp.museum, sp.country or sp.island_country, sp.adm1,
     * sp.bioregion; region=, subregion= and project= since 2026-12-21: AdvancedSearch.regionCondition and
     * projectCondition). "" for all of AntWeb (no filter is right). Null only without a place. Until 2026-12-21 the
     * links passed museum=<title>, which the search does not read, and region=, subregion= and project=, which it
     * did not read then, so they listed every specimen in AntWeb.
     */
    public static String specimenSearchCriteria(Overview overview) {
        if (overview == null) return null;
        if (overview instanceof Museum) return "museumCode=" + Html.url(((Museum) overview).getCode());
        if (overview instanceof Adm1) return "country=" + Html.url(((Adm1) overview).getParent()) + "&adm1=" + Html.url(overview.getName());
        if (overview instanceof Country) return "country=" + Html.url(overview.getName());
        if (overview instanceof Bioregion) return "bioregion=" + Html.url(overview.getName());
        if (overview instanceof Region) return "region=" + Html.url(overview.getName());
        if (overview instanceof Subregion) return "subregion=" + Html.url(overview.getName());
        if (overview instanceof Project) {
            if (isAllOfAntWeb(overview)) return "";
            // a project by its key (project=madants): the specimens of the names on its species list
            String key = overview.getName();
            return key == null || !key.matches("[A-Za-z0-9_]{1,60}") ? null : "project=" + Html.url(key);
        }
        return null;
    }

    /**
     * The address of the "List all specimens ..." link of a museum, place or project page; null where the page shows
     * no such link: without a place, and on the Bolton World Catalog page (project=worldants; Brian Fisher,
     * 2026-12-21: the catalog is a list of names, so the page offers no specimen list at all).
     */
    public static String allSpecimensUrl(Overview overview) {
        if (overview != null && Project.WORLDANTS.equals(overview.getName())) return null;
        return specimensUrl(overview);
    }

    /** The specimen search of every specimen of a museum, place, project or all of AntWeb; null without a place. */
    public static String specimensUrl(Overview overview) {
        String c = specimenSearchCriteria(overview);
        if (c == null) return null;
        return AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae"
            + (c.isEmpty() ? "" : "&" + c) + "&resultRank=specimen";
    }

    /**
     * The words of the link to allSpecimensUrl, not escaped: "List all specimens held by MCZC, Cambridge", "List all
     * specimens collected in Comoros", "List all specimens in All AntWeb" (a project by its title, never its key).
     */
    public static String allSpecimensLabel(Overview overview) {
        if (overview == null) return "List all specimens";
        if (overview instanceof Museum) return "List all specimens held by " + overview.getName();
        if (overview instanceof Project) {
            String title = ((Project) overview).getTitle();
            return "List all specimens in " + (title == null || title.isEmpty() ? "AntWeb" : title);
        }
        return "List all specimens collected in " + overview.getName();
    }

    /** The place's specimen search ("List all specimens collected in <place>"), or null (no place search). */
    public static String placeSearchUrl(Overview overview) {
        if (isAllOfAntWeb(overview)) return null;
        return specimensUrl(overview);
    }

    /** "Acropyga mz01", "Acropyga (indet)", "Pheidole a x" */
    public static String nameDisplay(OtherNames.Genus g, String[] name) {
        StringBuilder b = new StringBuilder(g.displayName());
        if (name[1] != null && !name[1].isEmpty()) b.append(" ").append(name[1]);
        if (name[2] != null && !name[2].isEmpty()) b.append(" ").append(name[2]);
        return b.toString();
    }

    /** The page of one name in the place: same page kind (description.do, browse.do, images.do). */
    public static String nameUrl(String targetDo, OtherNames.Genus g, String[] name, Overview overview) {
        String rank = Rank.SUBSPECIES.equals(name[3]) ? Rank.SUBSPECIES : Rank.SPECIES;
        String p = "subfamily=" + Html.url(g.subfamily) + "&genus=" + Html.url(g.genus) + "&species=" + Html.url(name[1]);
        if (Rank.SUBSPECIES.equals(rank)) p += "&subspecies=" + Html.url(name[2]);
        return AntwebProps.getDomainApp() + "/" + targetDo + "?" + p + "&rank=" + rank + "&" + placeParams(overview);
    }

    /** Names shown on the genus page's line; more: "and N more". */
    public static final int MAX_LINE_NAMES = 12;

    /**
     * The genus page's line in a place, or null when none: "Specimens collected here not on the species list: <a>3</a>
     * (names: <a>Acropyga mz01</a>, <a>Acropyga mz02</a>)". searchUrl: the specimen search of those specimens (null:
     * the number is not linked); targetDo: the page kind the names link to.
     */
    public static String otherNamesLineHtml(OtherNames.Genus g, String searchUrl, String targetDo, Overview overview) {
        if (g == null || g.specimens <= 0) return null;
        StringBuilder b = new StringBuilder();
        b.append("<div id=\"genus_other_names\" class=\"genus_indet\" data-other-specimens=\"").append(g.specimens)
            .append("\" style=\"margin:10px 0;\">Specimens collected here not on the species list: ");
        if (searchUrl == null) b.append(g.specimens);
        else b.append("<a rel=\"nofollow\" href=\"").append(Html.escAttr(searchUrl)).append("\">").append(g.specimens).append("</a>");
        b.append(" (names: ");
        int shown = 0;
        for (String[] name : g.names) {
            if (shown == MAX_LINE_NAMES) break;
            if (shown > 0) b.append(", ");
            b.append("<a href=\"").append(Html.escAttr(nameUrl(targetDo, g, name, overview))).append("\">")
                .append(Html.esc(nameDisplay(g, name))).append("</a>");
            shown++;
        }
        if (g.names.size() > shown) b.append(" and ").append(g.names.size() - shown).append(" more");
        return b.append(")</div>").toString();
    }

    /** "acropyga" -> "Acropyga" */
    static String capitalized(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ------------------------------------------------------------------------------------------------- helpers

    /** The taxon's own parameters, encoded: "subfamily=...&genus=...&species=...&rank=species". */
    public static String taxonParams(Taxon taxon) {
        String rank = taxon.getRank();
        String p = "subfamily=" + Html.url(taxon.getSubfamily()) + "&genus=" + Html.url(taxon.getGenus());
        if (Rank.SPECIES.equals(rank) || Rank.SUBSPECIES.equals(rank)) p += "&species=" + Html.url(taxon.getSpecies());
        if (Rank.SUBSPECIES.equals(rank)) p += "&subspecies=" + Html.url(taxon.getSubspecies());
        return p + "&rank=" + Html.url(rank);
    }

    /** The place's parameters (Overview.getParams) with each value URL-encoded; project=allantwebants for all of AntWeb. */
    public static String placeParams(Overview overview) {
        if (isAllOfAntWeb(overview)) return "project=" + Project.ALLANTWEBANTS;
        StringBuilder b = new StringBuilder();
        for (String pair : overview.getParams().split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            if (b.length() > 0) b.append("&");
            if (eq < 0) b.append(Html.url(pair));
            else b.append(pair, 0, eq + 1).append(Html.url(pair.substring(eq + 1)));
        }
        return b.toString();
    }

    /** The place as the page names it: "Mozambique", "Toliara, Madagascar", "Afrotropical", a museum's or project's name. */
    public static String placeName(Overview overview) {
        if (overview instanceof Adm1) return overview.getTitle();
        String name = null;
        if (overview instanceof Bioregion) name = ((Bioregion) overview).getDisplayName();
        if (overview instanceof Museum) name = ((Museum) overview).getDisplayName();
        if (overview instanceof Project) name = ((Project) overview).getDisplayName();
        if (name == null) name = overview.getTitle();
        if (name == null) name = overview.getName();
        return name;
    }
}
