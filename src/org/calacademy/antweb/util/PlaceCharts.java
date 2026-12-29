package org.calacademy.antweb.util;

import java.util.*;

import com.google.gson.*;

/**
 * Place-page charts, option A (Brian Fisher, 2026-12-10: "I like A ... switch them now to A bars and progress";
 * canvas https://claude.ai/artifact/Qh4MLrkkyb9D1MQJNv6sET). Replaces the d3pie pies of web/overview-body.jsp with
 * bars drawn on the server: species and specimens per subfamily (the slices the pies used,
 * Overview.getTaxonSubfamilyDistJson and getSpecimenSubfamilyDistJson), the endemic / native / introduced bar
 * and the imaging progress bar, from the numbers of the page's statistics table. No script, readable on a phone.
 * Included by web/chart/placeCharts.jsp. Tests: PlaceChartsTest, tests/e2e/test_place_charts.py.
 */
public final class PlaceCharts {

    private PlaceCharts() {}

    public static final String BAR = "#556b83";
    public static final String TRACK = "#e4e9ef";
    public static final String DONE = "#2f7d5b";
    public static final String ENDEMIC = "#34495e";
    public static final String NATIVE = "#a9b6c4";
    public static final String INTRODUCED = "#c46b1a";

    /** One subfamily's number. */
    public static final class Slice {
        public final String label;
        public final int value;
        Slice(String label, int value) { this.label = label; this.value = value; }
    }

    /** The slices of the pies' JSON ("{label, value, color},{...}"), largest first; nothing for bad or empty input. */
    public static List<Slice> slices(String json) {
        List<Slice> out = new ArrayList<>();
        if (json == null || json.isBlank()) return out;
        try {
            JsonArray a = JsonParser.parseString("[" + json + "]").getAsJsonArray();
            for (JsonElement e : a) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                if (!o.has("label") || !o.has("value")) continue;
                int v = o.get("value").getAsInt();
                if (v > 0) out.add(new Slice(o.get("label").getAsString(), v));
            }
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
        out.sort(Comparator.comparingInt((Slice s) -> -s.value).thenComparing(s -> s.label));
        return out;
    }

    /** The row of the names (or specimens) that have no subfamily, in plain words (reviews of 21 Dec 2026). */
    public static final String NOT_PLACED = "Not placed in a subfamily";

    /** The row of the specimens identified only to family (PlaceSpecimens.FAMILY_ONLY, the label of their slice). */
    public static final String FAMILY_ONLY = org.calacademy.antweb.home.PlaceSpecimens.FAMILY_ONLY;

    /** A label that is no subfamily: blank, "Other", the family, or a placeholder in brackets ("(formicidae)"). */
    static boolean placeholder(String label) {
        String l = label == null ? "" : label.trim().toLowerCase(Locale.ROOT);
        return l.isEmpty() || l.equals("other") || l.equals("formicidae") || l.startsWith("(");
    }

    /**
     * The species column counted from the names of the place's default list (subfamily -> names, as
     * PlaceViewTotalDb.speciesBySubfamily reads them; reviews of 21 Dec 2026): one slice a subfamily, largest first,
     * so the column sums to the list. Names without a subfamily make one slice, NOT_PLACED, last; none when the list
     * has no such name.
     */
    public static List<Slice> listSlices(Map<String, Integer> bySubfamily) {
        List<Slice> out = new ArrayList<>();
        if (bySubfamily == null) return out;
        Map<String, Integer> named = new HashMap<>();
        int unplaced = 0;
        for (Map.Entry<String, Integer> e : bySubfamily.entrySet()) {
            int v = e.getValue() == null ? 0 : e.getValue();
            if (v <= 0) continue;
            if (placeholder(e.getKey())) { unplaced += v; continue; }
            String k = e.getKey().trim().toLowerCase(Locale.ROOT);
            named.merge(k.substring(0, 1).toUpperCase(Locale.ROOT) + k.substring(1), v, Integer::sum);
        }
        for (Map.Entry<String, Integer> e : named.entrySet()) out.add(new Slice(e.getKey(), e.getValue()));
        out.sort(Comparator.comparingInt((Slice x) -> -x.value).thenComparing(x -> x.label));
        if (unplaced > 0) out.add(new Slice(NOT_PLACED, unplaced));
        return out;
    }

    static String pct1(double part, double whole) { return String.format(Locale.ROOT, "%.1f", 100.0 * part / whole); }

    static String pct0(int part, int whole) {
        double p = 100.0 * part / whole;
        if (p > 0 && p < 1) return "less than 1%";
        return Math.round(p) + "%";
    }

    static String n(int v) { return String.format(Locale.ROOT, "%,d", v); }

    static String section(String title, String note, String body) {
        return "<div class=\"pc_section\"><h3 class=\"pc_title\">" + Html.esc(title) + "</h3>"
            + (note == null || note.isEmpty() ? "" : "<div class=\"pc_note\">" + note + "</div>") + body + "</div>";
    }

    /** Horizontal bars, largest first; each label and number opens linkBase + the subfamily (lower case). */
    public static String bars(String title, String note, List<Slice> slices, String linkBase) {
        if (slices == null || slices.isEmpty()) return "";
        int max = 1;
        for (Slice s : slices) max = Math.max(max, s.value);
        StringBuilder b = new StringBuilder("<div class=\"pc_bars\">");
        for (Slice s : slices) {
            String href = Html.escAttr(linkBase + Html.url(s.label.toLowerCase(Locale.ROOT)));
            if (NOT_PLACED.equals(s.label)) {   // names without a subfamily (listSlices): no subfamily page to open
                b.append("<div class=\"pc_row\"><span class=\"pc_label\">").append(Html.esc(s.label)).append("</span>")
                 .append("<span class=\"pc_track\"><span class=\"pc_fill\" style=\"width:").append(pct1(s.value, max)).append("%\"></span></span>")
                 .append("<span class=\"pc_num\">").append(n(s.value)).append("</span></div>");
                continue;
            }
            b.append("<div class=\"pc_row\"><a class=\"pc_label\" href=\"").append(href).append("\">").append(Html.esc(s.label.replace('_', ' '))).append("</a>")
             .append("<span class=\"pc_track\"><span class=\"pc_fill\" style=\"width:").append(pct1(s.value, max)).append("%\"></span></span>")
             .append("<a class=\"pc_num\" href=\"").append(href).append("\">").append(n(s.value)).append("</a></div>");
        }
        return section(title, note, b.append("</div>").toString());
    }

    /**
     * Species and specimens per subfamily in one chart, two columns (Brian Fisher, 2026-12-12: "combine the species
     * and specimens per subfamily into one chart with two columns rather than two long charts"). One row a
     * subfamily, in the order of its species; subfamilies with specimens and no species come last, their species cell
     * empty. Each column's bars are scaled to that column's largest. Without specimens (a species-list-only place) the
     * species bars alone; empty when there is neither.
     */
    public static String subfamilies(List<Slice> species, List<Slice> specimens, String linkBase) {
        return subfamilies(species, specimens, linkBase, false);
    }

    /**
     * fromList (reviews of 21 Dec 2026): the species are listSlices (the names of the place's default list). Then the
     * chart has no row for a placeholder ("(Formicidae)", "Other", blank) unless the list has names without a
     * subfamily: those make the row NOT_PLACED, which is no link and carries the specimens of the placeholder slices.
     */
    public static String subfamilies(List<Slice> species, List<Slice> specimens, String linkBase, boolean fromList) {
        return subfamilies(species, specimens, linkBase, fromList, false);
    }

    /** museum: the words of a collection, not of a place (D-727: the texts name no view, "a museum page should describe
     *  the collection"). A chart of the list's stored names is marked data-from-list. */
    public static String subfamilies(List<Slice> species, List<Slice> specimens, String linkBase, boolean fromList, boolean museum) {
        String html = subfamiliesChart(species, specimens, linkBase, fromList, museum);
        return fromList ? html.replaceFirst("class=\"pc_section", "data-from-list=\"1\" class=\"pc_section") : html;
    }

    private static String subfamiliesChart(List<Slice> species, List<Slice> specimens, String linkBase, boolean fromList, boolean museum) {
        if (species == null) species = new ArrayList<>();
        String listWords = "Species, subspecies and morphospecies " + (museum ? "held by this museum" : "on this place's list");
        if (specimens == null || specimens.isEmpty()) {
            return bars("Taxa by subfamily", listWords + ", largest first; a name"
                + " opens that subfamily here.", species, linkBase);
        }
        if (species.isEmpty() && specimens.isEmpty()) return "";
        // Brian Fisher, 24 Dec 2026: "Specimens identified only to family: give them their own row in 'specimens by
        // subfamily', so that the rows add up to the total." The names of the list without a subfamily are the names of
        // those specimens, so their species number stands in that row (FAMILY_ONLY instead of NOT_PLACED). Any other
        // specimens without a subfamily of the taxon table ("Other": an old or misspelt subfamily) have the row
        // NOT_PLACED, whether or not the list has such a name: until then they had no row unless it did, and the
        // column was short of Specimens (Malagasy 389, CASC 90).
        boolean familyOnly = false;
        for (Slice s : specimens) if (FAMILY_ONLY.equals(s.label)) familyOnly = true;
        Map<String, Integer> sp = new LinkedHashMap<>();
        for (Slice s : species) sp.put(familyOnly && NOT_PLACED.equals(s.label) ? FAMILY_ONLY : s.label, s.value);
        Map<String, Integer> spec = new HashMap<>();
        List<String> rows = new ArrayList<>(sp.keySet());
        for (Slice s : specimens) {   // specimens sorted largest first
            String label = !FAMILY_ONLY.equals(s.label) && fromList && placeholder(s.label) ? NOT_PLACED : s.label;
            spec.merge(label, s.value, Integer::sum);
            if (!rows.contains(label)) rows.add(label);
        }
        int maxSp = 1;
        for (Slice s : species) maxSp = Math.max(maxSp, s.value);
        int maxSpec = 1;
        for (int v : spec.values()) maxSpec = Math.max(maxSpec, v);
        StringBuilder b = new StringBuilder("<div class=\"pc_bars\"><div class=\"pc_row2 pc_head2\"><span></span>"
            + "<span class=\"pc_colhead\">Taxa</span><span class=\"pc_colhead\">Specimens</span></div>");
        for (String label : rows) {
            String href = Html.escAttr(linkBase + Html.url(label.toLowerCase(Locale.ROOT)));
            boolean plain = (fromList && NOT_PLACED.equals(label)) || FAMILY_ONLY.equals(label);   // no subfamily page to open
            if (plain && FAMILY_ONLY.equals(label)) b.append("<div class=\"pc_row2\"><span class=\"pc_label\" title=\"")
                .append(Html.escAttr(org.calacademy.antweb.home.PlaceSpecimens.FAMILY_ONLY_TITLE)).append("\">").append(Html.esc(label)).append("</span>");
            else if (plain) b.append("<div class=\"pc_row2\"><span class=\"pc_label\">").append(Html.esc(label)).append("</span>");
            else b.append("<div class=\"pc_row2\"><a class=\"pc_label\" href=\"").append(href).append("\">").append(Html.esc(label.replace('_', ' '))).append("</a>");
            Integer a = sp.get(label);
            b.append("<span class=\"pc_cell\">");
            if (a != null && plain) b.append("<span class=\"pc_track\"><span class=\"pc_fill\" style=\"width:").append(pct1(a, maxSp)).append("%\"></span></span>")
                            .append("<span class=\"pc_num\">").append(n(a)).append("</span>");
            else if (a != null) b.append("<span class=\"pc_track\"><span class=\"pc_fill\" style=\"width:").append(pct1(a, maxSp)).append("%\"></span></span>")
                            .append("<a class=\"pc_num\" href=\"").append(href).append("\">").append(n(a)).append("</a>");
            b.append("</span><span class=\"pc_cell\">");
            Integer c = spec.get(label);
            if (c != null) b.append("<span class=\"pc_track\"><span class=\"pc_fill pc_fill2\" style=\"width:").append(pct1(c, maxSpec)).append("%\"></span></span>")
                            .append("<span class=\"pc_num2\">").append(n(c)).append("</span>");
            b.append("</span></div>");
        }
        b.append("</div>");
        return section("Taxa and specimens by subfamily", listWords + ", and the"
            + (museum ? " specimens it holds" : " specimens in AntWeb from this place") + ", most taxa first; a name opens that subfamily here.", b.toString())
            .replaceFirst("class=\"pc_section\"", "class=\"pc_section pc_wide\"");   // the whole width of the charts
    }

    /** One place in a chart of the parts of a place: its name, its page and its number. */
    public static final class Bar {
        public final String label;
        public final String url;
        public final int value;
        public Bar(String label, String url, int value) { this.label = label; this.url = url; this.value = value; }
    }

    /**
     * The species of each part of a place (Brian Fisher, 2026-12-11: a country's adm1s, a bioregion's or a subregion's
     * countries; "for afrotropics you can quickly see what country has the most species"): most first, at most max
     * bars and a line for the rest; parts with no species are left out. Empty when fewer than two parts have species.
     */
    public static String richness(String title, String note, List<Bar> bars, int max) {
        List<Bar> list = new ArrayList<>();
        if (bars != null) for (Bar b : bars) if (b != null && b.value > 0) list.add(b);
        if (list.size() < 2) return "";
        list.sort(Comparator.comparingInt((Bar b) -> -b.value).thenComparing(b -> b.label));
        int top = list.get(0).value;
        // across the whole width of the charts, the bars in two columns (Brian Fisher 2026-12-12: no large white space
        // beside a long chart); one column on a phone
        StringBuilder b = new StringBuilder("<div class=\"pc_bars pc_cols\">");
        int shown = Math.min(max, list.size());
        for (int i = 0; i < shown; i++) richnessRow(b, list.get(i), top);
        b.append("</div>");
        // the rest folded away; a click shows every place (Brian Fisher 2026-12-12), no script needed
        if (list.size() > shown) {
            b.append("<details class=\"pc_more\"><summary>Show all ").append(n(list.size())).append("</summary><div class=\"pc_bars pc_cols\">");
            for (int i = shown; i < list.size(); i++) richnessRow(b, list.get(i), top);
            b.append("</div></details>");
        }
        return section(title, note, b.toString()).replaceFirst("class=\"pc_section\"", "class=\"pc_section pc_wide\"");
    }

    private static void richnessRow(StringBuilder b, Bar x, int top) {
        String href = Html.escAttr(x.url);
        b.append("<div class=\"pc_row\" title=\"").append(Html.escAttr(x.label)).append("\"><a class=\"pc_label\" href=\"").append(href).append("\">").append(Html.esc(x.label)).append("</a>")
         .append("<span class=\"pc_track\"><span class=\"pc_fill\" style=\"width:").append(pct1(x.value, top)).append("%\"></span></span>")
         .append("<a class=\"pc_num\" href=\"").append(href).append("\">").append(n(x.value)).append("</a></div>");
    }

    /** The valid species and subspecies split into endemic, native also elsewhere, and introduced. */
    public static String endemism(int valid, int endemic, int introduced) {
        if (valid <= 0 || endemic < 0 || introduced < 0 || endemic + introduced > valid) return "";
        int nat = valid - endemic - introduced;
        StringBuilder b = new StringBuilder("<div class=\"pc_stack\">");
        if (endemic > 0) b.append("<span style=\"width:").append(pct1(endemic, valid)).append("%;background:").append(ENDEMIC).append("\"></span>");
        if (nat > 0) b.append("<span style=\"width:").append(pct1(nat, valid)).append("%;background:").append(NATIVE).append("\"></span>");
        if (introduced > 0) b.append("<span style=\"width:").append(pct1(introduced, valid)).append("%;background:").append(INTRODUCED).append("\"></span>");
        b.append("</div><div class=\"pc_legend\">")
         .append("<span><i style=\"background:").append(ENDEMIC).append("\"></i>Endemic ").append(n(endemic)).append(" (").append(pct0(endemic, valid)).append(")</span>")
         .append("<span><i style=\"background:").append(NATIVE).append("\"></i>Native, also elsewhere ").append(n(nat)).append("</span>")
         .append("<span><i style=\"background:").append(INTRODUCED).append("\"></i>Introduced ").append(n(introduced)).append("</span></div>");
        return section("Endemic and introduced", "Of the " + n(valid) + " valid species and subspecies.", b.toString());
    }

    /** One progress bar: "label  n of total (p%)". */
    public static String progress(String label, int part, int total) {
        return progress(label, part, total, null);
    }

    /** noun: what is counted: "1,219 of 1,354 taxa (90%)"; null: the numbers alone. */
    public static String progress(String label, int part, int total, String noun) {
        if (total <= 0 || part < 0 || part > total) return "";
        return "<div class=\"pc_progress\"><div class=\"pc_progress_head\"><span>" + Html.esc(label) + "</span><b>"
            + n(part) + " of " + n(total) + (noun == null ? "" : " " + Html.esc(noun)) + " (" + TaxonWords.percent(part, total) + ")</b></div>"
            + "<span class=\"pc_track pc_track_round\"><span class=\"pc_fill\" style=\"width:" + pct1(part, total)
            + "%;background:" + DONE + "\"></span></span></div>";
    }

    /**
     * The imaging progress section (Brian Fisher, 2026-12-11: "we don't care how many of the specimens are imaged, we
     * care how many of the species from that place are imaged"): the species and morphospecies of the place's list in
     * its default view (stored nightly, PlaceViewTotalDb.speciesNames) with an image of the ant from any specimen in
     * AntWeb (StatisticsDb.antImagedNamesKept; label images never count), and a link to the list's images view.
     * placeWord: "country", "museum", ... Empty when not counted.
     */
    public static String speciesImaged(int imaged, int total, String placeWord, String imagesViewUrl) {
        return speciesImaged(imaged, total, placeWord, imagesViewUrl, null, -1, -1, null);
    }

    /** The words of the two measures (Brian Fisher, 28 Dec 2026, D-732): images of the taxon from anywhere, and images of
     *  specimens from the place or held by the museum. */
    public static final String COVERAGE_WORLDWIDE = "Image coverage \u2014 worldwide";
    public static final String COVERAGE_HERE = "Image coverage \u2014 specimens from ";

    /**
     * here: "China" or "this collection"; hereImaged of hereTotal: the valid species and subspecies with an image of a specimen from there, as
     * Imaging progress counts them once a day (ImagingProgressDb: imagedHere of total); below 0: not counted for this place, no second bar.
     */
    public static String speciesImaged(int imaged, int total, String placeWord, String imagesViewUrl, String here, int hereImaged, int hereTotal, String progressUrl) {
        String bar = progress(COVERAGE_WORLDWIDE, imaged, total, "taxa");
        if (bar.isEmpty()) return "";
        String second = here == null || hereImaged < 0 ? "" : progress(COVERAGE_HERE + here, hereImaged, hereTotal, "valid species and subspecies");
        return "<div class=\"pc_section\"><h3 class=\"pc_title\">Imaging progress</h3>" + bar
            + "<div class=\"pc_note\">Taxa on this " + Html.esc(placeWord == null ? "place" : placeWord)
            + "'s list represented by specimen images from anywhere in AntWeb. Label images are not counted."
            + " See which: <a href=\"" + Html.escAttr(imagesViewUrl) + "\">species images</a>.</div>"
            + (second.isEmpty() ? "" : "<div class=\"pc_here\">" + second + "<div class=\"pc_note\">Counted for valid species and subspecies only, once a day: those with an image of a specimen "
                + ("this collection".equals(here) ? "held by this museum" : "collected here") + (progressUrl == null ? "" : ". More: <a href=\"" + Html.escAttr(progressUrl) + "\">Imaging progress</a>") + ".</div></div>") + "</div>";
    }

    /** The style rules of the charts (once per page). */
    public static final String CSS = "<style>"
        + ".place_charts{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:28px 40px;margin:20px 0;max-width:1000px;font-size:14px}"
        + ".pc_title{margin:0 0 4px;font-size:16px}.pc_note{color:#52606d;font-size:13px;margin-bottom:10px}"
        + ".pc_bars{display:flex;flex-direction:column;gap:8px}"
        + ".pc_wide{grid-column:1/-1}.pc_cols{display:block;column-count:2;column-gap:48px}.pc_cols .pc_row{break-inside:avoid;margin-bottom:8px}@media (max-width:700px){.pc_cols{column-count:1}}.pc_row2{display:grid;grid-template-columns:130px minmax(0,1fr) minmax(0,1fr);gap:10px 18px;align-items:center}"
        + ".pc_cell{display:grid;grid-template-columns:minmax(0,1fr) 64px;gap:8px;align-items:center}.pc_num2{text-align:right}"
        + ".pc_colhead{font-size:13px;color:#52606d;font-weight:bold}.pc_fill2{background:#8a9db1}"
        + ".pc_more summary{cursor:pointer;color:#1a5c8a;margin:8px 0;font-size:13px}.pc_more[open] summary{margin-bottom:8px}"
        + ".pc_row{display:grid;grid-template-columns:130px minmax(0,1fr) 60px;gap:10px;align-items:center}"
        + ".pc_label{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.pc_num{text-align:right;font-weight:bold}"
        + ".pc_track{display:block;height:16px;background:" + TRACK + ";border-radius:3px}"
        + ".pc_track_round{height:14px;border-radius:7px}.pc_track_round .pc_fill{border-radius:7px}"
        + ".pc_fill{display:block;height:100%;background:" + BAR + ";border-radius:3px;min-width:2px}"
        + ".pc_progress{margin-bottom:12px}.pc_progress_head{display:flex;flex-wrap:wrap;justify-content:space-between;gap:0 10px;margin-bottom:5px}"
        + ".pc_stack{display:flex;height:24px;border-radius:4px;overflow:hidden;margin-bottom:8px}.pc_stack span{display:block;height:100%}"
        + ".pc_legend{display:flex;flex-wrap:wrap;gap:6px 18px}.pc_legend i{display:inline-block;width:12px;height:12px;border-radius:2px;margin-right:6px;vertical-align:-1px}"
        + "@media (max-width:480px){.pc_label{white-space:normal;overflow-wrap:anywhere}.pc_row{grid-template-columns:110px minmax(0,1fr) 52px}"
        + ".pc_cols{column-count:1}.pc_row2{grid-template-columns:92px minmax(0,1fr) minmax(0,1fr);gap:8px}.pc_cell{grid-template-columns:minmax(0,1fr) 50px;gap:4px}}"
        + "</style>";
}
