package org.calacademy.antweb.curate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Species distribution outliers: which records of one species lie far outside the species' other records (Brian
 * Fisher, proposal of 2026-12-11, https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F; start at 1,000 km and 10
 * specimens, lower them if little is found). Pure rules, no database: the caller gives the places of one species.
 *
 * A place of the species is an outlier when all three hold:
 *   1. Far from the rest. With coordinates: its nearest other place of the species is more than minKm away and it
 *      holds fewer specimens than the species has elsewhere (of two places far apart, the smaller is the outlier).
 *      Or, with or without coordinates: it holds the species' only specimen of its bioregion while the species has
 *      at least minSpecimens elsewhere.
 *   2. Not explained by the known distribution: its country is not one the caller names as known for the species
 *      (AntCat's distribution and type locality). A known country does not explain a place with coordinates whose
 *      nearest other place is in that same country and still more than minKm away: the country holds both the range
 *      and the outlier (2026-12-16: the fixed example, Aphaenogaster occidentalis from Florida, described from the
 *      United States, must be found).
 *   3. Not an introduced species there: its country is not one where the caller says the species is introduced.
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

    /**
     * The outliers among the places of one species, in the order of the places.
     * @param places every place of the species (not red-flagged specimens), one entry for each locality
     * @param knownCountries countries of the species' known distribution (AntCat); may be empty
     * @param introducedCountries countries where the species is listed as introduced; may be empty
     */
    public static List<Outlier> find(List<Place> places, Set<String> knownCountries, Set<String> introducedCountries,
                                     double minKm, int minSpecimens) {
        List<Outlier> found = new ArrayList<>();
        if (places == null || places.size() < 2) return found;
        int total = 0;
        Map<String, Integer> perBioregion = new HashMap<>();
        for (Place p : places) {
            total += p.specimens;
            perBioregion.merge(lower(p.bioregion), p.specimens, Integer::sum);
        }
        for (Place p : places) {
            if (names(introducedCountries, p.country)) continue;
            boolean known = names(knownCountries, p.country);
            int elsewhere = total - p.specimens;
            Outlier far = null;
            if (p.hasCoordinates() && p.specimens < elsewhere) {
                Place nearest = null;
                double best = Double.MAX_VALUE;
                for (Place q : places) {
                    if (q == p || !q.hasCoordinates()) continue;
                    double d = km(p.lat, p.lon, q.lat, q.lon);
                    if (d < best) { best = d; nearest = q; }
                }
                boolean explained = known && !lower(p.country).equals(lower(nearest == null ? null : nearest.country));
                if (nearest != null && best > minKm && !explained) far = new Outlier(p, FAR, nearest, best);
            }
            if (far != null) { found.add(far); continue; }
            if (known) continue;
            String bioregion = lower(p.bioregion);
            if (!bioregion.isEmpty() && p.specimens == 1 && perBioregion.get(bioregion) == 1 && elsewhere >= minSpecimens)
                found.add(new Outlier(p, ONLY_IN_BIOREGION, null, 0));
        }
        return found;
    }
}
