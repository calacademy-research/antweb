package org.calacademy.antweb.util;

/**
 * Small sums for pages: the pages of a long list (the Favorite images page, favs.do: Previous and Next) and the
 * ends of a chart axis (the Imaging progress trend). Plain values in, numbers or escaped HTML out; no database, no
 * request. Tests: test/org/calacademy/antweb/util/PageMathTest.java.
 */
public final class PageMath {

    private PageMath() {}

    /** The number of pages of total items, perPage a page; at least 1. */
    public static int pageCount(int total, int perPage) {
        if (total <= 0 || perPage <= 0) return 1;
        return (total + perPage - 1) / perPage;
    }

    /** The page asked for in the address (page=), between 1 and pages; 1 for anything that is not such a number. */
    public static int pageNumber(String param, int pages) {
        int page = 1;
        try {
            if (param != null) page = Integer.parseInt(param.trim());
        } catch (NumberFormatException e) {
            page = 1;
        }
        if (page < 1) return 1;
        return Math.min(page, Math.max(1, pages));
    }

    /** The index of the first item of a page (from 0). */
    public static int from(int page, int perPage) {
        return Math.max(0, (page - 1) * perPage);
    }

    /** The index after the last item of a page. */
    public static int to(int page, int perPage, int total) {
        return Math.max(0, Math.min(total, page * perPage));
    }

    /**
     * "Page 2 of 8 (421 images)" with Previous and Next links where there is such a page; href is the page's
     * address without page= (and without other parameters).
     */
    public static String pager(String id, String href, int page, int pages, int total, String what) {
        StringBuilder b = new StringBuilder("<p class=\"aw-pager\" id=\"").append(Html.escAttr(id)).append("\">");
        if (page > 1) {
            b.append("<a class=\"pager_previous\" href=\"").append(Html.escAttr(href)).append("?page=").append(page - 1).append("\">Previous</a> ");
        }
        b.append("<span class=\"pager_at\">Page ").append(A.commaFormat(page)).append(" of ").append(A.commaFormat(pages))
            .append(" (").append(A.commaFormat(total)).append(' ').append(Html.esc(what)).append(")</span>");
        if (page < pages) {
            b.append(" <a class=\"pager_next\" href=\"").append(Html.escAttr(href)).append("?page=").append(page + 1).append("\">Next</a>");
        }
        return b.append("</p>").toString();
    }

    /**
     * Where a chart axis starts for values from min up: the largest round number (1, 2 or 5 times a power of ten
     * as step) that is at most min and at most 5% below it. An axis from the smallest value itself makes a small
     * dip look like a collapse; an axis from 0 hides every change. 13,778 gives 13,500.
     */
    public static long axisFloor(long min) {
        if (min <= 0) return 0;
        long step = 1;
        while (step <= min / 10) step *= 10;
        long[] factors = {10, 5, 2, 1};
        for (; step >= 1; step /= 10) {
            for (long factor : factors) {
                long s = step * factor;
                long floor = min / s * s;
                if (floor > 0 && floor >= Math.ceil(min * 0.95)) return floor;
            }
        }
        return min;
    }

    /**
     * Where the axis ends: a round number at or above max, close to it (a multiple of the largest 1, 2 or 5 times a
     * power of ten that fits the distance from the start); when every value is the start itself, one step above it.
     */
    public static long axisCeil(long max, long floor) {
        if (max <= floor) return floor + axisStep(floor);
        long range = max - floor;
        long step = 1;
        for (long power = 1; power <= range; power *= 10) {
            for (long factor : new long[] {1, 2, 5}) {
                if (power * factor <= range) step = power * factor;
            }
        }
        return (max + step - 1) / step * step;
    }

    /** The step of an axis start: the largest of 1, 2, 5 times a power of ten that divides it (1 for 0). */
    static long axisStep(long floor) {
        if (floor <= 0) return 1;
        long best = 1;
        for (long step = 1; step <= floor; step *= 10) {
            for (long factor : new long[] {1, 2, 5}) {
                long s = step * factor;
                if (s <= floor && floor % s == 0) best = Math.max(best, s);
            }
        }
        return best;
    }
}
