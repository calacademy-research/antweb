package org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * AntWeb's preferred spelling of every valid country and adm1, with the other spellings an upload translates to it
 * (Phil Ward, 2026-11-29: curators want the list to write their files with). Read from the place table (geolocale) by
 * ReportAction for bioregionCountryList.do and its download (action=geographyNames), the same rows and columns as
 * tools/place/geography_names.py writes for TaxonWorks (the coordination board, 2026-11-24): level, country, value,
 * iso_code, live, variants. A row that is not valid and names a valid place is a variant of it; one that names
 * nothing (a retired unit) is left out. No database here: tests/GeographyNamesTest.
 */
public final class GeographyNames {

    /** One row of the place table: georank, parent, name, is_valid, valid_name, is_live, isoCode, bioregion. */
    public static final class Row {
        final String rank, parent, name, validName, iso, bioregion, source;
        final boolean valid, live;

        public Row(String rank, String parent, String name, boolean valid, String validName, boolean live, String iso, String bioregion) {
            this(rank, parent, name, valid, validName, live, iso, bioregion, null);
        }

        /** With geolocale.source: "adm2" marks an adm1 row that is a finer unit of its valid_name (GeolocaleMgr.ADM2_SOURCE). */
        public Row(String rank, String parent, String name, boolean valid, String validName, boolean live, String iso, String bioregion, String source) {
            this.source = source;
            this.rank = rank;
            this.parent = parent;
            this.name = name;
            this.valid = valid && blank(validName);
            this.validName = blank(validName) ? null : validName.trim();
            this.live = live;
            this.iso = blank(iso) ? "" : iso.trim();
            this.bioregion = blank(bioregion) ? "" : bioregion.trim();
        }
    }

    /** A valid country or adm1, as the list shows it. */
    public static final class Name {
        public final String level, country, value, iso, bioregion;
        public final boolean live;
        public final Set<String> variants = new TreeSet<>(Comparator.comparing((String v) -> v.toLowerCase(Locale.ROOT)).thenComparing(Comparator.naturalOrder()));
        public final List<Name> adm1s = new ArrayList<>();      // a country's adm1s, by name
        /** The variants of an adm1 that are finer units of it (adm2s: England's counties), a subset of variants. */
        public final Set<String> finer = new TreeSet<>(Comparator.comparing((String v) -> v.toLowerCase(Locale.ROOT)).thenComparing(Comparator.naturalOrder()));

        Name(String level, String country, String value, String iso, boolean live, String bioregion) {
            this.level = level;
            this.country = country;
            this.value = value;
            this.iso = iso;
            this.live = live;
            this.bioregion = bioregion;
        }

        /** Madagascar's six former provinces stay valid rows (the daily place report's table of Madagascar needs them),
         *  but are not to be used: their specimens are placed in a region by coordinates (2026-11-15). */
        public boolean former() {
            return "adm1".equals(level) && FORMER.getOrDefault(country, Collections.emptySet()).contains(value);
        }

        public String variantText() {
            return String.join(" | ", variants);
        }

        /** The other names of the adm1 itself: its variants without its finer units. */
        public String alsoText() {
            List<String> also = new ArrayList<>(variants);
            also.removeAll(finer);
            return String.join(" | ", also);
        }

        public String finerText() {
            return String.join(" | ", finer);
        }

        /** A country's variants are what curators wrote in the Country column for it (old names, spellings, parts such as
         *  Wales), not adm1s (Michele Esposito, 2026-12-05: "214 adm1s also accepted: England | ..." read as adm1s). */
        public String variantLabel() {
            return "country".equals(level) ? "in the Country column, also read as this country:" : "also accepted:";
        }

        /** What a country's adm1s are, where a familiar unit is not one (empty for every other name). Only once the
         *  place table says so (an adm1 of the country has finer units): the code is live before the data change, and
         *  the note must not contradict the list under it (review of #428). */
        public String note() {
            if (!"country".equals(level)) return "";
            for (Name a : adm1s) if (!a.finer.isEmpty()) return NOTES.getOrDefault(value, "");
            return "";
        }
    }

    /** United Kingdom: adm0, adm1, adm2 are a place hierarchy, so the four nations are the adm1s and the counties and
     *  districts the adm2s (Brian Fisher, 2026-12-05). */
    static final Map<String, String> NOTES = Map.of("United Kingdom",
        "The adm1s of the United Kingdom are England, Scotland, Wales and Northern Ireland. A county or district is the adm2.");

    /** Before an adm1's finer units on the page. For any country (the United Kingdom's note says they are its counties
     *  and districts). */
    public static String finerLabel() {
        // a method for the JSP: a JSP that reads the constant keeps the text it was compiled with until the JSP file
        // itself changes (staging showed the first wording after the text was changed here, 2026-12-05)
        return FINER_LABEL;
    }

    public static final String FINER_LABEL = "its adm2 names (the level below the adm1); written in the Adm1 column, each is stored as the adm2:";

    static final Map<String, Set<String>> FORMER = Map.of("Madagascar",
        Set.of("Antananarivo", "Antsiranana", "Fianarantsoa", "Mahajanga", "Toamasina", "Toliara"));

    private GeographyNames() {
    }

    /** The place table holds the texts "none" and "null" for no value. */
    static boolean blank(String s) {
        if (s == null) return true;
        String t = s.trim().toLowerCase(Locale.ROOT);
        return t.isEmpty() || "none".equals(t) || "null".equals(t);
    }

    /** The valid countries A to Z, each with its valid adm1s A to Z; every name with its variants. */
    public static List<Name> countries(List<Row> rows) {
        Map<String, Name> countries = new HashMap<>();
        Map<String, String> countryOf = new HashMap<>();         // any country name -> the valid one
        for (Row r : rows) {
            if ("country".equals(r.rank) && r.valid && r.name != null) {
                countries.put(r.name, new Name("country", "", r.name, r.iso, r.live, r.bioregion));
                countryOf.put(r.name, r.name);
            }
        }
        boolean changed = true;
        while (changed) {                                        // an old name may lead to another old name (review of #421)
            changed = false;
            for (Row r : rows) {
                if ("country".equals(r.rank) && !r.valid && r.validName != null && r.name != null && !countryOf.containsKey(r.name)
                        && countryOf.containsKey(r.validName)) {
                    countryOf.put(r.name, countryOf.get(r.validName));
                    if (!r.name.equals(r.validName)) countries.get(countryOf.get(r.validName)).variants.add(r.name);
                    changed = true;
                }
            }
        }
        Map<String, Name> adm1s = new LinkedHashMap<>();         // valid country + "\u0000" + adm1 -> its Name
        for (Row r : rows) {
            if ("adm1".equals(r.rank) && r.valid && r.name != null && countryOf.containsKey(r.parent)) {
                String c = countryOf.get(r.parent);
                adm1s.putIfAbsent(c + "\u0000" + r.name, new Name("adm1", c, r.name, "", r.live, r.bioregion));
            }
        }
        Map<String, Row> notValid = new HashMap<>();
        for (Row r : rows) {
            if ("adm1".equals(r.rank) && !r.valid && r.name != null) notValid.putIfAbsent(r.parent + "\u0000" + r.name, r);
        }
        for (Row r : rows) {
            if (!"adm1".equals(r.rank) || r.valid || r.validName == null || r.name == null || !countryOf.containsKey(r.parent)) continue;
            Name target = adm1s.get(countryOf.get(r.parent) + "\u0000" + r.validName);
            boolean finer = GeolocaleMgr.isAdm2Source(r.source);
            // 2026-12-06: another name of a finer unit (Durham -> Durham, County -> England) is listed with the adm1's
            // adm2 names; a few steps at most, so that rows naming each other end
            String via = r.validName;
            for (int step = 0; step < 4 && target == null && via != null; step++) {
                Row to = notValid.get(r.parent + "\u0000" + via);
                if (to == null || to == r) break;
                finer = finer || GeolocaleMgr.isAdm2Source(to.source);
                via = to.validName;
                target = via == null ? null : adm1s.get(countryOf.get(r.parent) + "\u0000" + via);
                if (target != null && !GeolocaleMgr.isAdm2Source(to.source)) finer = false;   // a name of a name of the adm1 itself
            }
            if (target != null && !r.name.equals(target.value)) {
                target.variants.add(r.name);
                if (finer) target.finer.add(r.name);
            }
        }
        Comparator<Name> byValue = Comparator.comparing((Name n) -> n.value.toLowerCase(Locale.ROOT)).thenComparing(n -> n.value);
        for (Name a : adm1s.values()) countries.get(a.country).adm1s.add(a);
        List<Name> out = new ArrayList<>(countries.values());
        out.sort(byValue);
        for (Name c : out) c.adm1s.sort(byValue);
        return out;
    }

    /** The download: the file of tools/place/geography_names.py (tab-separated, a header line, countries first). */
    public static String tsv(List<Name> countries) {
        StringBuilder s = new StringBuilder("level\tcountry\tvalue\tiso_code\tlive\tvariants\n");
        for (Name c : countries) line(s, c);
        for (Name c : countries) for (Name a : c.adm1s) line(s, a);
        return s.toString();
    }

    private static void line(StringBuilder s, Name n) {
        s.append(n.level).append('\t').append(clean(n.country)).append('\t').append(clean(n.value)).append('\t').append(clean(n.iso)).append('\t')
            .append(n.live ? "1" : "0").append('\t').append(clean(n.variantText())).append('\n');
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
