package org.calacademy.antweb;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.calacademy.antweb.util.Html;

/**
 * The numbers over every map of AntWeb, counted and written in one place (Brian Fisher, 27 Dec 2026, D-719): "1,404
 * specimens · 302 unique map points · 17 specimens without coordinates", and under it "333 recorded localities". Until
 * then the map of a genus counted a pair of coordinates as a locality and the map of a search counted a locality code
 * as one, and both said "localities" (306 and 333 for the same specimens of Eburopone).
 *   Map point: a distinct pair of latitude and longitude among the specimens. A pair with a 0 is no coordinates, as
 *     everywhere on the maps.
 *   Recorded locality: a distinct locality code; of specimens without a code, a distinct locality name within its
 *     country and province. Codes are compared without regard to case. Localities are never merged: two codes with the
 *     same name or the same coordinates are two. A specimen with neither code nor name has no recorded locality.
 * No database and no server settings: MapCountsTest. Definitions D-NUM-11 and D-NUM-12 (docs/definitions.md); the page
 * that explains them to readers: web/documentation/mapCounts.jsp.
 */
public final class MapCounts {

    /** Between the first line (specimens and map points) and the second (localities, what the dots are). */
    public static final String LINE = "\n";
    private static final String DOT = " \u00b7 ";

    private int specimens = 0;
    private int without = 0;
    private final Set<Long> points = new HashSet<>();
    private final Set<String> localities = new HashSet<>();

    public static boolean located(float lon, float lat) {
        return lon != 0.0f && lat != 0.0f;
    }

    private static long pointKey(float lon, float lat) {
        return ((long) Float.floatToIntBits(lon) << 32) | (Float.floatToIntBits(lat) & 0xffffffffL);
    }

    private static String part(String value) {
        String v = value == null ? "" : value.strip();
        return "null".equals(v) ? "" : v.toLowerCase(Locale.ROOT);
    }

    /** The recorded locality of a specimen (see the class): null when it has neither a code nor a name. */
    public static String localityKey(String code, String name, String country, String adm1) {
        String c = part(code);
        if (!c.isEmpty()) return "code:" + c;
        String n = part(name);
        return n.isEmpty() ? null : "name:" + n + "\t" + part(adm1) + "\t" + part(country);
    }

    /** The key of a dot of a map by locality: the locality at one map point (a locality with two pairs has two). */
    public static String dotKey(String localityKey, float lon, float lat) {
        return localityKey + "\t" + pointKey(lon, lat);
    }

    /** One specimen. */
    public void add(String localityCode, String localityName, String country, String adm1, float lon, float lat) {
        ++specimens;
        if (located(lon, lat)) points.add(pointKey(lon, lat));
        else ++without;
        String key = localityKey(localityCode, localityName, country, adm1);
        if (key != null) localities.add(key);
    }

    public int specimens() { return specimens; }
    public int points() { return points.size(); }
    public int without() { return without; }
    public int localities() { return localities.size(); }

    private static String n(long number) {
        return String.format(Locale.US, "%,d", number);
    }

    private static String count(long number, String one, String many) {
        return n(number) + " " + (number == 1 ? one : many);
    }

    static String withoutWords(int number) {
        return count(number, "specimen without coordinates", "specimens without coordinates");
    }

    /** "1,404 specimens · 302 unique map points · 17 specimens without coordinates" (the last only when there are any). */
    public String pointsLine() {
        return count(specimens, "specimen", "specimens") + DOT + count(points.size(), "unique map point", "unique map points")
            + (without > 0 ? DOT + withoutWords(without) : "");
    }

    /** "333 recorded localities"; null when no specimen has one. */
    public String localitiesLine() {
        return localities.isEmpty() ? null : count(localities.size(), "recorded locality", "recorded localities");
    }

    /**
     * Both lines, as kept with a map (Map.getSubtitle, object_map.subtitle). lead: what stands before the numbers
     * ("26 species: "); notes: sentences after the localities; null or "" when there is none.
     */
    public String text(String lead, String notes) {
        String second = localitiesLine();
        boolean noted = notes != null && !notes.isBlank();
        if (noted) second = second == null ? notes.strip() : second + ". " + notes.strip();
        return (lead == null ? "" : lead) + pointsLine() + (second == null ? "" : LINE + second);
    }

    /**
     * The sentence of a map that cannot draw all its map points. sample: an even sample of them (a taxon's map); else
     * the first by species name (the map of a list of specimens). "": every point is drawn.
     */
    public static String cutNote(int drawn, int points, boolean sample) {
        if (drawn >= points) return "";
        return "The map shows " + n(drawn) + " of the " + n(points) + " map points, " + (sample
            ? "an even sample (the most it can draw), so empty areas may still have records."
            : "the first by species name (the most it can draw); narrow the search to see the others.");
    }

    /**
     * The lines as HTML: the first as it is, the second in a line of its own, both escaped by the caller's rule (html:
     * Map.subtitleHtml, which holds no text of a visitor or a record). withoutHref: the address of the specimens
     * without coordinates, not escaped (null: the words are not a link).
     */
    public static String html(String html, String withoutHref) {
        if (html == null) return "";
        int cut = html.indexOf(LINE);
        String first = cut < 0 ? html : html.substring(0, cut), second = cut < 0 ? null : html.substring(cut + LINE.length());
        if (withoutHref != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([\\d,]+ specimens? without coordinates)").matcher(first);
            if (m.find()) first = first.substring(0, m.start()) + "<a id=\"map_without\" rel=\"nofollow\" href=\"" + Html.escAttr(withoutHref) + "\">"
                + m.group(1) + "</a>" + first.substring(m.end());
        }
        return first + (second == null ? "" : "<span class=\"map_localities\" style=\"display:block;font-weight:normal\">" + second + "</span>");
    }

    /** The counts of rows held in memory (the results of a search). codes: the specimens counted; null for every row. */
    public static MapCounts of(java.util.Collection<String> codes, List<org.calacademy.antweb.search.ResultItem> rows) {
        MapCounts counts = new MapCounts();
        Set<String> counted = codes == null ? null : new HashSet<>(codes);
        if (rows != null) for (org.calacademy.antweb.search.ResultItem item : rows) {
            if (item == null || (counted != null && !counted.contains(item.getCode()))) continue;
            counts.add(item.getLocalityCode(), item.getLocalityName(), item.getCountry(), item.getAdm1(), item.getDecimalLongitude(), item.getDecimalLatitude());
        }
        return counts;
    }
}
