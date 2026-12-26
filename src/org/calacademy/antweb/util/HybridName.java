package org.calacademy.antweb.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A hybrid of two species of one genus, as a curator writes it in the species column: "invicta x richteri" (D-700,
 * Brian Fisher, 26 Dec 2026). The zoological Code names no hybrids, so AntCat has none, TaxonWorks' hybrid names are for
 * plants, and GBIF files such a specimen at the genus. AntWeb does the same: the specimen keeps the name the curator
 * wrote, counts as a specimen and for its genus and subfamily, and is never a species (status indetermined, as "(indet)").
 *
 * Stored without spaces, "invicta_x_richteri" (a name's words are its genus, species and subspecies everywhere), shown
 * with them.
 */
public final class HybridName {

    private HybridName() {}

    // the second parent may repeat the genus, whole or as a letter: "invicta x Solenopsis richteri", "invicta x S. richteri"
    private static final Pattern WRITTEN = Pattern.compile("([a-z]{3,})\\s*(?:\\s[x\u00d7]\\s|\u00d7)\\s*(?:[a-z]+\\.?\\s+)?([a-z]{3,})");
    private static final Pattern STORED = Pattern.compile("([a-z]{3,})_x_([a-z]{3,})");

    /** The species column as AntWeb stores it, "invicta_x_richteri", or null when it is no hybrid. */
    public static String epithet(String speciesColumn) {
        if (speciesColumn == null) return null;
        String s = speciesColumn.trim().toLowerCase(Locale.ROOT);
        Matcher m = WRITTEN.matcher(s);
        if (!m.matches()) return STORED.matcher(s).matches() ? s : null;
        return m.group(1).equals(m.group(2)) ? null : m.group(1) + "_x_" + m.group(2);
    }

    /** A stored name (an epithet, a taxon name) that is a hybrid's. */
    public static boolean is(String name) {
        return name != null && name.contains("_x_") && STORED.matcher(name.toLowerCase(Locale.ROOT)).find();
    }

    /** The name as it is written on a page: "Solenopsis invicta x richteri". Any other text comes back as it is. */
    public static String shown(String name) {
        return is(name) ? name.replace("_x_", " x ") : name;
    }
}
