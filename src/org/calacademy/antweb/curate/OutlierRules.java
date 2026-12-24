package org.calacademy.antweb.curate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Species distribution outliers: which records of one species lie far outside the species' other records (Brian
 * Fisher, proposal of 2026-12-11, https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F; rule of 2026-12-17). Pure rules,
 * no database: the caller gives the places of one species.
 *
 * The distance that counts as far is measured against the species' own range (Brian, 2026-12-17: "we need to figure
 * out the shape and place of the existing specimens"), because a fixed 1,000 km is too strict for a widespread species
 * and blind to a record 600 km outside a range 500 km long. The country plays no part.
 *
 *   Sites.     Places within SITE_KM (50 km) of each other, chained, are one collecting site.
 *   Width.     The width of the range is the third quartile of the distances between the sites.
 *   Far.       With at least MIN_SITES (5) sites, far is more than half the width, and never less than MIN_SCALED_KM
 *              (500 km; 300 km until 2026-12-17, raised to start with the extremes). With fewer sites the range is not known: far is more than the caller's fixed distance
 *              (1,000 km).
 *   Groups.    Places not far from each other, chained, are a group. The group with most specimens is the main
 *              population. With at least MIN_SITES sites, every place of another group that holds at most
 *              MAX_GROUP_SHARE (a fifth) of the species' places is an outlier: two wrong records next to each other
 *              do not excuse one another, and a second population is left alone. With fewer sites, a place is an
 *              outlier when its nearest other place is far and it holds fewer specimens than the species has
 *              elsewhere.
 *   Distance.  The outlier's km and nearest are the nearest place outside its group (with fewer sites: its nearest
 *              other place).
 *   Bioregion. With or without coordinates, a place that holds the species' only specimen of its bioregion while the
 *              species has at least minSpecimens elsewhere is an outlier.
 *   Introduced. A place in a country where the caller says the species is introduced is left out before anything is
 *              measured: it is no site, adds nothing to the width, the groups, the main population, the totals or
 *              the share of places, and is never an outlier. The range is the species' native places (review of
 *              2026-12-17: a large introduced population made the native records the outliers).
 *
 * Compared on AntWeb's records of 2026-12-17 (623,290 specimens of 12,983 species) with the fixed 1,000 km rule and
 * with CoordinateCleaner's cc_outl (Zizka et al. 2019; its distance method is the fixed rule): notes of 2026-12-17.
 * Country names are compared without regard to case. Tests: OutlierRulesTest.
 */
public final class OutlierRules {

    private OutlierRules() {}

    /** Reason: the nearest other record of the species is more than the set distance away. */
    public static final String FAR = "far";
    /** Reason: the species' only specimen of its bioregion. */
    public static final String ONLY_IN_BIOREGION = "only in bioregion";

    /** One place where the species was collected: a locality (key), where it is, and how many specimens. */
    public static final class Place {
        public final String key, country, bioregion;
        public final Double lat, lon;
        public final int specimens;

        public Place(String key, Double lat, Double lon, String country, String bioregion, int specimens) {
            this.key = key; this.lat = lat; this.lon = lon; this.country = country; this.bioregion = bioregion;
            this.specimens = specimens;
        }

        public boolean hasCoordinates() {
            return lat != null && lon != null;
        }
    }

    /** A place proposed for review: why, and for FAR the nearest other place and the distance to it. */
    public static final class Outlier {
        public final Place place, nearest;
        public final String reason;
        public final double km;

        Outlier(Place place, String reason, Place nearest, double km) {
            this.place = place; this.reason = reason; this.nearest = nearest; this.km = km;
        }
    }

    /** Great-circle distance in kilometres (haversine, mean earth radius 6,371 km). */
    public static double km(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean names(Set<String> countries, String country) {
        if (countries == null || country == null) return false;
        String c = lower(country);
        for (String known : countries) if (lower(known).equals(c)) return true;
        return false;
    }

    /** Places within this distance of each other, chained, are one collecting site. */
    public static final double SITE_KM = 50;
    /** With fewer sites the range is not known and the fixed distance decides. */
    public static final int MIN_SITES = 5;
    /** Far is more than this share of the width of the range. */
    public static final double WIDTH_SHARE = 0.5;
    /** No range is so narrow that less than this is far. */
    public static final double MIN_SCALED_KM = 500;
    /** A far group with more than this share of the species' places is a second population, not an outlier. */
    public static final double MAX_GROUP_SHARE = 0.2;

    /** The third quartile (linear interpolation between the two nearest values); 0 for no values. */
    public static double quartile3(double[] values) {
        if (values == null || values.length == 0) return 0;
        double[] v = values.clone();
        Arrays.sort(v);
        double at = 0.75 * (v.length - 1);
        int low = (int) Math.floor(at);
        int high = Math.min(low + 1, v.length - 1);
        return v[low] + (at - low) * (v[high] - v[low]);
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) { parent[i] = parent[parent[i]]; i = parent[i]; }
        return i;
    }

    /** The places chained at the distance: the number of the group of each place (the smallest index in it). */
    private static int[] groups(List<Place> c, double km) {
        int n = c.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int i = 0; i < n; i++) {
            Place a = c.get(i);
            for (int j = i + 1; j < n; j++) {
                int ri = root(parent, i), rj = root(parent, j);
                if (ri == rj) continue;
                Place b = c.get(j);
                if (km(a.lat, a.lon, b.lat, b.lon) <= km) {
                    if (ri < rj) parent[rj] = ri; else parent[ri] = rj;
                }
            }
        }
        int[] group = new int[n];
        for (int i = 0; i < n; i++) group[i] = root(parent, i);
        return group;
    }

    /**
     * The outliers among the places of one species, in the order of the places.
     * @param all every place of the species (not red-flagged specimens), one entry for each locality
     * @param introducedCountries countries where the species is listed as introduced; may be empty. Their places
     *        are left out before anything is measured
     * @param fixedKm what is far for a species with fewer than MIN_SITES sites
     * @param minSpecimens for the only specimen of a bioregion: how many the species must have elsewhere
     */
    public static List<Outlier> find(List<Place> all, Set<String> introducedCountries, double fixedKm, int minSpecimens) {
        List<Outlier> found = new ArrayList<>();
        if (all == null) return found;
        List<Place> places = new ArrayList<>();      // the places where the species is not introduced
        for (Place p : all) if (!names(introducedCountries, p.country)) places.add(p);
        if (places.size() < 2) return found;
        int total = 0;
        Map<String, Integer> perBioregion = new HashMap<>();
        List<Place> c = new ArrayList<>();           // the places with coordinates
        for (Place p : places) {
            total += p.specimens;
            perBioregion.merge(lower(p.bioregion), p.specimens, Integer::sum);
            if (p.hasCoordinates()) c.add(p);
        }
        int n = c.size();
        Map<Place, Outlier> far = new HashMap<>();
        if (n >= 2) {
            int[] site = groups(c, SITE_KM);
            List<Integer> firstOfSite = new ArrayList<>();
            for (int i = 0; i < n; i++) if (site[i] == i) firstOfSite.add(i);
            int sites = firstOfSite.size();
            if (sites >= MIN_SITES) {
                double[] between = new double[sites * (sites - 1) / 2];
                int k = 0;
                for (int a = 0; a < sites; a++) for (int b = a + 1; b < sites; b++) {
                    Place pa = c.get(firstOfSite.get(a)), pb = c.get(firstOfSite.get(b));
                    between[k++] = km(pa.lat, pa.lon, pb.lat, pb.lon);
                }
                double farKm = Math.max(MIN_SCALED_KM, WIDTH_SHARE * quartile3(between));
                int[] group = groups(c, farKm);
                Map<Integer, Integer> specimensOf = new HashMap<>(), placesOf = new HashMap<>();
                for (int i = 0; i < n; i++) {
                    specimensOf.merge(group[i], c.get(i).specimens, Integer::sum);
                    placesOf.merge(group[i], 1, Integer::sum);
                }
                int main = -1;
                for (int i = 0; i < n; i++)          // the first group with most specimens
                    if (group[i] == i && (main < 0 || specimensOf.get(i) > specimensOf.get(main))) main = i;
                for (int i = 0; i < n; i++) {
                    if (group[i] == main || placesOf.get(group[i]) > MAX_GROUP_SHARE * n) continue;
                    Place p = c.get(i), nearest = null;
                    double best = Double.MAX_VALUE;
                    for (int j = 0; j < n; j++) {
                        if (group[j] == group[i]) continue;
                        double d = km(p.lat, p.lon, c.get(j).lat, c.get(j).lon);
                        if (d < best) { best = d; nearest = c.get(j); }
                    }
                    if (nearest != null) far.put(p, new Outlier(p, FAR, nearest, best));
                }
            } else {
                for (int i = 0; i < n; i++) {
                    Place p = c.get(i), nearest = null;
                    if (p.specimens >= total - p.specimens) continue;
                    double best = Double.MAX_VALUE;
                    for (int j = 0; j < n; j++) {
                        if (j == i) continue;
                        double d = km(p.lat, p.lon, c.get(j).lat, c.get(j).lon);
                        if (d < best) { best = d; nearest = c.get(j); }
                    }
                    if (nearest != null && best > fixedKm) far.put(p, new Outlier(p, FAR, nearest, best));
                }
            }
        }
        for (Place p : places) {
            Outlier o = far.get(p);
            if (o != null) { found.add(o); continue; }
            String bioregion = lower(p.bioregion);
            if (!bioregion.isEmpty() && p.specimens == 1 && perBioregion.get(bioregion) == 1 && total - p.specimens >= minSpecimens)
                found.add(new Outlier(p, ONLY_IN_BIOREGION, null, 0));
        }
        return found;
    }
}
