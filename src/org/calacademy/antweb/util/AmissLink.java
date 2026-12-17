package org.calacademy.antweb.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The link "See something amiss? Send us an email." on specimen, specimen image, collection and locality pages. It
 * opens the visitor's own mail program (a mailto link): AntWeb sends nothing and keeps no record of it.
 *
 * To: the address of the upload group's curator (Group.getAdminEmail); when the group has none, antweb@antweb.org
 * (until 2026-12-17 such a link had no address at all).
 * Subject: "AntWeb: " and what the page is about. Text: the address of the page on its first line, so the reader
 * opens the record with one click (Brian Fisher, 2026-12-17: it was in the subject, where it is not a link).
 * Everything is percent-encoded, so nothing in a name or an address can end the link or add a header.
 * Tests: AmissLinkTest.
 */
public final class AmissLink {

    private AmissLink() {}

    public static final String FALLBACK = "antweb@antweb.org";

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("[\\r\\n\\t]+", " ").trim();
    }

    /** An address and nothing else: letters, digits and . _ % + - before one @, a host with a dot after it. */
    static boolean isAddress(String email) {
        return email != null && email.trim().matches("[A-Za-z0-9._%-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    }

    /**
     * @param groupEmail the curator's address of the upload group; may be null or empty
     * @param what what the page is about, for the subject ("specimen CASENT0203170, Strumigenys arrogantia")
     * @param pageUrl the address of the page
     */
    public static String href(String groupEmail, String what, String pageUrl) {
        String to = isAddress(groupEmail) ? groupEmail.trim() : FALLBACK;
        String about = oneLine(what);
        String page = oneLine(pageUrl);
        return "mailto:" + to + "?subject=" + enc("AntWeb: " + (about.isEmpty() ? "something amiss" : about))
            + "&body=" + enc((page.isEmpty() ? "" : "Page: " + page + "\n\n") + "What is amiss:\n");
    }
}
