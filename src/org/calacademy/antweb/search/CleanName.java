package org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The cleaned form of a name as AntCat defines it (Names::CleanName, app/services/names/clean_name.rb in the antcat
 * repository; Brian Fisher, 2026-12-21: the cleaned protonym is what a type search shows and matches): lower case,
 * parenthesized parts (a subgenus) removed, connecting terms between words ("var.", "subsp.": AntCat's
 * Name::CONNECTING_TERMS, https://antcat.org/wiki/12) removed, spaces squeezed, the first letter a capital. A name
 * that is only "Genus (Subgenus)" cleans to the subgenus. Tests: CleanNameTest (AntCat's own spec examples).
 */
public final class CleanName {

    private CleanName() { }

    /** AntCat's Name::CONNECTING_TERMS, in its order. */
    public static final List<String> CONNECTING_TERMS = Arrays.asList(
        "ab.", "f.", "f.interm.", "form.", "m.", "morph.", "n.", "nat.", "r.", "ssp.", "st.", "subp.", "subsp.", "v.", "var.");

    private static final Pattern SUBGENUS_NAME = Pattern.compile("^[A-Z][a-z]+ \\(([A-Z][a-z]+)\\)$");
    private static final Pattern CONNECTING;
    static {
        StringBuilder b = new StringBuilder(" (?:");
        for (int i = 0; i < CONNECTING_TERMS.size(); i++) b.append(i > 0 ? "|" : "").append(Pattern.quote(CONNECTING_TERMS.get(i)));
        CONNECTING = Pattern.compile(b.append(") ").toString());
    }

    /** Is this word a connecting term (any case)? */
    public static boolean isConnectingTerm(String word) {
        return word != null && CONNECTING_TERMS.contains(word.toLowerCase(Locale.ROOT));
    }

    /** The cleaned name; null for an empty one. */
    public static String clean(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        Matcher subgenus = SUBGENUS_NAME.matcher(name);
        if (subgenus.matches()) return subgenus.group(1);
        String s = name.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", "");
        s = CONNECTING.matcher(s).replaceAll(" ");
        s = s.trim().replaceAll("\\s+", " ");
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
