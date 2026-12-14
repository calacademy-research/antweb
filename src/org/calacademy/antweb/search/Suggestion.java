package org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The specimen AntWeb suggests where no curator picked one (Brian Fisher, 2026-12-13 and 12-14; tools/imagepick: his
 * 1,340 picks): a full head, profile and dorsal set first (99% of picks), a non-type before a type (73%), then the pick
 * rate of the photographer (curators favour the AntWeb imaging lab), then the code. Used by Compare images and by
 * every page that shows one specimen for a species (species pages, image lists of a genus or a place).
 */
public final class Suggestion {

    private Suggestion() {}

    /** What the suggestion ranks a specimen by. */
    public static final class Key {
        public final boolean fullSet;
        public final boolean type;
        public final double rate;

        public Key(boolean fullSet, boolean type, double rate) {
            this.fullSet = fullSet;
            this.type = type;
            this.rate = rate;
        }
    }

    /** Best first: a full set, then a non-type, then the higher rate. A code without a key ranks last. */
    public static final Comparator<Key> BETTER = Comparator.comparingInt((Key k) -> k == null ? 2 : k.fullSet ? 0 : 1)
        .thenComparingInt(k -> k == null || k.type ? 1 : 0)
        .thenComparingDouble(k -> k == null ? 0.0 : -k.rate);

    /** The rows (code first) in suggestion order; rows that rank alike keep their order (by code, as read). */
    public static List<String[]> reorder(List<String[]> rows, Map<String, Key> keys) {
        List<String[]> out = new ArrayList<>(rows);
        if (keys != null) out.sort((a, b) -> BETTER.compare(keys.get(a[0]), keys.get(b[0])));
        return out;
    }

    private static final String PICK_PROPS = "('workerSpecimen', 'queenSpecimen', 'maleSpecimen')";
    private static volatile Map<Integer, Double> artistPickRate = null;
    private static volatile long artistPickRateAt = 0;

    /**
     * Of each photographer, how often curators picked one of their specimens when it was there to pick: picked
     * specimens over imaged specimens of the species that have a pick, smoothed so a photographer with few specimens
     * counts little ((picks + 1) / (specimens + 5)). Counted once a day from the head image of each specimen; a failed
     * count is not repeated for an hour.
     */
    public static Map<Integer, Double> artistPickRates(Connection connection) throws SQLException {
        Map<Integer, Double> rates = artistPickRate;
        long age = System.currentTimeMillis() - artistPickRateAt;
        // counted once a day; after a failure, not tried again for an hour (a slow database is not asked on every page)
        if (rates != null && age < (rates.isEmpty() ? 3600L : 24L * 3600) * 1000) return rates;
        artistPickRate = new HashMap<>();
        artistPickRateAt = System.currentTimeMillis();
        rates = new HashMap<>();
        // one pass: the head image (shot 1) of every specimen of a species with a pick, and whether it is picked
        String query = "select i.artist, count(distinct s.code), count(distinct tp.value)"
            + " from specimen s"
            + " join (select distinct taxon_name from taxon_prop where prop in " + PICK_PROPS + ") pt on pt.taxon_name = s.taxon_name"
            + " join image i on i.image_of_id = s.code and i.shot_type = 'h' and i.shot_number = 1"
            + " left join taxon_prop tp on tp.value = s.code and tp.prop in " + PICK_PROPS
            + " where i.artist is not null group by i.artist";
        try (PreparedStatement ps = connection.prepareStatement(query)) {
            ps.setQueryTimeout(20);
            try (ResultSet rset = ps.executeQuery()) {
                while (rset.next()) rates.put(rset.getInt(1), (rset.getInt(3) + 1.0) / (rset.getInt(2) + 5.0));
            }
        }
        artistPickRate = rates;
        return rates;
    }

    /** Of these codes, the pick rate of the photographer of each one's head image (else its first image). */
    public static Map<String, Double> photographerRates(Connection connection, Collection<String> codes) throws SQLException {
        Map<String, Double> out = new HashMap<>();
        if (codes.isEmpty()) return out;
        Map<Integer, Double> rates = artistPickRates(connection);
        for (List<String> chunk : chunks(codes)) {
            String query = "select image_of_id, artist from image where image_of_id in (" + marks(chunk.size()) + ") and artist is not null"
                + " order by image_of_id, (shot_type = 'h') desc, shot_number";
            try (PreparedStatement ps = connection.prepareStatement(query)) {
                int i = 0;
                for (String code : chunk) ps.setString(++i, code);
                try (ResultSet rset = ps.executeQuery()) {
                    while (rset.next()) {
                        String code = rset.getString(1);
                        if (!out.containsKey(code)) out.put(code, rates.getOrDefault(rset.getInt(2), 0.0));
                    }
                }
            }
        }
        return out;
    }

    /** The key of each of these codes: its views, its type status and its photographer's pick rate. */
    public static Map<String, Key> keys(Connection connection, Collection<String> codes) throws SQLException {
        Map<String, Key> keys = new HashMap<>();
        if (codes == null || codes.isEmpty()) return keys;
        Map<String, Double> rate;
        try {
            rate = photographerRates(connection, codes);
        } catch (SQLException e) {   // without rates the suggestion still prefers full sets and non-types
            rate = new HashMap<>();
        }
        for (List<String> chunk : chunks(codes)) {
            String query = "select s.code, s.type_status, max(i.shot_type = 'h'), max(i.shot_type = 'p'), max(i.shot_type = 'd')"
                + " from specimen s join image i on i.image_of_id = s.code"
                + " where s.code in (" + marks(chunk.size()) + ") group by s.code, s.type_status";
            try (PreparedStatement ps = connection.prepareStatement(query)) {
                int i = 0;
                for (String code : chunk) ps.setString(++i, code);
                try (ResultSet rset = ps.executeQuery()) {
                    while (rset.next()) {
                        String code = rset.getString(1);
                        boolean full = rset.getInt(3) == 1 && rset.getInt(4) == 1 && rset.getInt(5) == 1;
                        boolean type = CompareImages.typeRank(rset.getString(2)) != 9;
                        keys.put(code, new Key(full, type, rate.getOrDefault(code, 0.0)));
                    }
                }
            }
        }
        return keys;
    }

    private static final int CHUNK = 500;

    private static List<List<String>> chunks(Collection<String> codes) {
        List<List<String>> out = new ArrayList<>();
        List<String> all = new ArrayList<>(codes);
        for (int from = 0; from < all.size(); from += CHUNK) out.add(all.subList(from, Math.min(from + CHUNK, all.size())));
        return out;
    }

    private static String marks(int n) {
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < n; i++) in.append(i == 0 ? "?" : ", ?");
        return in.toString();
    }
}
