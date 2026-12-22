package org.calacademy.antweb;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.calacademy.antweb.util.Html;

/**
 * The shots of a specimen's images, for the large image page (bigPicture-body.jsp) and the specimen Images tab
 * (specimenImages-body.jsp), 2026-12-21. An image is known by its key, the shot letter and its number: "h1", "p2".
 * Shots: h head, p profile, d dorsal, v ventral, l label, f field.
 *
 * Here: the names shown under thumbnails, the order of a specimen's images (head, profile, dorsal, ventral, label,
 * field of number 1, then of number 2, ...: the order of the thumbnails) for the Previous and Next links, the upload
 * day without its time, the alt text of the image and the label of the original file. No database, no request.
 * Tests: test/org/calacademy/antweb/ImageShotsTest.java, tests/unit/test_image_page.py.
 */
public final class ImageShots {

    private ImageShots() {
    }

    /** The shot letters in the order they are shown. */
    public static final String ORDER = "hpdvlf";

    /** "h" gives "Head"; an unknown shot gives "". */
    public static String name(String shot) {
        if (shot == null) return "";
        switch (shot.toLowerCase(Locale.ROOT)) {
            case "h": return "Head";
            case "p": return "Profile";
            case "d": return "Dorsal";
            case "v": return "Ventral";
            case "l": return "Label";
            case "f": return "Field";
            default: return "";
        }
    }

    /** "h", 2 gives "h2". */
    public static String key(String shot, int number) {
        return (shot == null ? "" : shot.toLowerCase(Locale.ROOT)) + number;
    }

    private static String shotOf(String key) {
        return key == null || key.isEmpty() ? "" : key.substring(0, 1).toLowerCase(Locale.ROOT);
    }

    /** The number of a key ("p10" gives 10); 0 when it has none. */
    private static int numberOf(String key) {
        if (key == null || key.length() < 2) return 0;
        try {
            return Math.max(0, Integer.parseInt(key.substring(1)));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The name under a thumbnail: "Head"; a further image of the same shot: "Head 2". */
    public static String label(String key) {
        String name = name(shotOf(key));
        int number = numberOf(key);
        return number > 1 && !name.isEmpty() ? name + " " + number : name;
    }

    /**
     * The keys of a specimen's images in the order shown: by number, and within a number head, profile, dorsal,
     * ventral, label, field. Keys that are not a shot letter and a number are left out.
     */
    public static List<String> ordered(Collection<?> keys) {
        List<String> out = new ArrayList<>();
        if (keys == null) return out;
        for (Object o : keys) {
            String key = o == null ? "" : o.toString().toLowerCase(Locale.ROOT);
            if (numberOf(key) > 0 && ORDER.indexOf(shotOf(key)) >= 0 && !out.contains(key)) out.add(key);
        }
        out.sort((a, b) -> {
            int byNumber = Integer.compare(numberOf(a), numberOf(b));
            return byNumber != 0 ? byNumber : Integer.compare(ORDER.indexOf(shotOf(a)), ORDER.indexOf(shotOf(b)));
        });
        return out;
    }

    /** The place of a key in the ordered keys, from 1; 0 when it is not among them. */
    public static int position(List<String> ordered, String key) {
        return ordered == null || key == null ? 0 : ordered.indexOf(key.toLowerCase(Locale.ROOT)) + 1;
    }

    /** The key before this one, or null (the first image, or an image not among the keys). */
    public static String previous(List<String> ordered, String key) {
        int p = position(ordered, key);
        return p > 1 ? ordered.get(p - 2) : null;
    }

    /** The key after this one, or null (the last image, or an image not among the keys). */
    public static String next(List<String> ordered, String key) {
        int p = position(ordered, key);
        return p > 0 && p < ordered.size() ? ordered.get(p) : null;
    }

    /** The image page of a specimen's image, relative: "bigPicture.do?name=casent0106322&shot=p&number=2". Not HTML-escaped. */
    public static String url(String code, String key) {
        return "bigPicture.do?name=" + Html.url(code == null ? "" : code.toLowerCase(Locale.ROOT))
            + "&shot=" + Html.url(shotOf(key)) + "&number=" + numberOf(key);
    }

    /**
     * The day an image was uploaded, without the time: "2011-06-13 13:45:02.0" gives "2011-06-13". "" for no date
     * (null, empty, "null", a zero date): the page then shows no Date Uploaded line.
     */
    public static String uploadDay(String date) {
        if (date == null) return "";
        String d = date.trim();
        if (d.isEmpty() || "null".equalsIgnoreCase(d) || d.startsWith("0000")) return "";
        int end = 0;
        while (end < d.length() && d.charAt(end) != ' ' && d.charAt(end) != 'T') end++;
        return d.substring(0, end);
    }

    /**
     * The alt text of the image: "Head view of Camponotus hagensii, specimen CASENT0106322"; a label image: "Label of
     * specimen CASENT0106322". Not HTML-escaped.
     */
    public static String alt(String shot, int number, String taxonName, String code) {
        String specimen = "specimen " + (code == null ? "" : code.toUpperCase(Locale.ROOT));
        String name = name(shot);
        if (name.isEmpty()) return "Image of " + specimen;
        if ("Label".equals(name)) return "Label" + (number > 1 ? " (number " + number + ")" : "") + " of " + specimen;
        String view = name + " view" + (number > 1 ? " (number " + number + ")" : "");
        return view + " of " + (taxonName == null || taxonName.isEmpty() ? "" : taxonName + ", ") + specimen;
    }

    /** The words of the link to the original file: a TIFF is not shown by browsers, it downloads. */
    public static String originalLabel(String url) {
        String u = url == null ? "" : url.toLowerCase(Locale.ROOT);
        if (u.endsWith(".tif") || u.endsWith(".tiff")) return "Original file (TIFF, downloads)";
        if (u.endsWith(".jpg") || u.endsWith(".jpeg")) return "Original file (JPEG)";
        return "Original file";
    }
}
