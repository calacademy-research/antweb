package org.calacademy.antweb.home;

import java.sql.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;

/**
 * Nightly set 4 (imageCountCrawls): the image counts of the taxon tree, then of every species list. Sets
 * specimen.image_count from the image table, each taxon's from the specimens filed under its name (red-flagged
 * specimens left out, Brian Fisher 2026-11-09; StatisticsDb.NOT_RED_FLAGGED_IMAGE), adds
 * subspecies to species, species to genera and so up to the family (by parent_taxon_name), then runs the image
 * crawls of the project, geolocale, bioregion and museum lists. Tables image, specimen, taxon and the four list
 * tables. Docs: docs/flows/nightly.md (set 4), docs/numbers.md. Tests: PlaceTotalsDbTest.
 */
public class ImageCountDb extends AntwebDb {

    private static final Log s_log = LogFactory.getLog(ImageCountDb.class);

    public ImageCountDb(Connection connection) {
      super(connection);
    }

    // ------------------------- Image Count Crawl ----------------------------

     // These methods to count taxon and images are completely project independent
     public void imageCountCrawls() throws SQLException {

         s_log.info("imageCountCrawl()");
         // The time of each part, on the "completed" line (2026-11-10, Brian Fisher: a faster daily update; production
         // 11-10: about 8 minutes, and the line said only that it was done).
         StringBuilder times = new StringBuilder();
         long t = System.currentTimeMillis();
         countSpecimenImages();
         t = lap(times, "specimens", t);
         s_log.info("done countSpecimenImages()");
         countSpeciesImages();
         t = lap(times, "taxa", t);
         s_log.info("done countSpeciesImages()");
         rollUpTaxonImageCounts();
         t = lap(times, "roll-up", t);
         s_log.info("done rollUpTaxonImageCounts()");

         // Each list kind's time with its parts (2026-11-29, daily update stage two): "geolocale lists 191 s (taxon tree 2 s,
         // queries 150 s, roll-up 8 s, writes 30 s, 182963 updates)", so the next morning's log shows where the minutes went.
         GeolocaleTaxonCountDb geo = new GeolocaleTaxonCountDb(getConnection());
         geo.imageCountCrawl();
         t = lap(times, "geolocale lists", t, geo);
         ProjTaxonCountDb proj = new ProjTaxonCountDb(getConnection());
         proj.imageCountCrawl();
         t = lap(times, "project lists", t, proj);
         BioregionTaxonCountDb bio = new BioregionTaxonCountDb(getConnection());
         bio.imageCountCrawl();
         t = lap(times, "bioregion lists", t, bio);
         MuseumTaxonCountDb museum = new MuseumTaxonCountDb(getConnection());
         museum.imageCountCrawl();
         lap(times, "museum lists", t, museum);

  	      LogMgr.appendLog("compute.log", "  Image Count Crawl completed (" + times + ")", true);
     }

     /** Adds "name N s" to times; returns now. */
     public static long lap(StringBuilder times, String name, long since) {
         long now = System.currentTimeMillis();
         if (times.length() > 0) times.append(", ");
         times.append(name).append(" ").append((now - since) / 1000).append(" s");
         return now;
     }

     /** As lap, with the list crawl's parts in parentheses (CountDb.imageCrawlTimes). */
     public static long lap(StringBuilder times, String name, long since, CountDb crawl) {
         long now = lap(times, name, since);
         times.append(" (").append(crawl.imageCrawlTimes()).append(")");
         return now;
     }

    /** Sets the image count for each specimen
     * <br>
     * Count is determined by counting rows in image table with matching specimen code
     *
     * @throws SQLException
     */
    private void countSpecimenImages()
            throws SQLException {

        String query = "update specimen " +
                "set image_count = " +
                "(select count(id) " +
                "from image " +
                "where image.image_of_id = specimen.code)";

        Statement stmt = null;

        try {
            stmt = DBUtil.getStatement(getConnection(), "countSpecimenImages()");
            stmt.executeUpdate(query);

            //if (AntwebProps.isDevMode()) s_log.info("countSpecimen() count:" + count);
            stmt.close();

        } catch (SQLException e) {
            s_log.warn("countSpecimenImages() query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, this, "countSpecimenImages()");
        }
    }

    /** Update the number of images for each species using the specimen table
     * <p>Count is determined by summing the image counts of all specimens with matching taxon_name, red-flagged
     * specimens left out (Brian Fisher, 2026-11-09: their images are not counted anywhere; the specimen's own
     * image_count, countSpecimenImages, stays: it is still imaged)</p>
     * @throws SQLException
     */
    private void countSpeciesImages() throws SQLException {
        String query = SPECIES_IMAGES_SQL;

        Statement stmt = null;

        try {
            stmt = DBUtil.getStatement(getConnection(), "countSpeciesImages()");

            stmt.executeUpdate(query);

        } catch (SQLException e) {
            s_log.warn("countSpeciesImages() query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, this, "countSpeciesImages()");
        }
    }


    /** countSpeciesImages: each taxon's image_count = the images of the specimens filed under its name, not red-flagged. */
    public static final String SPECIES_IMAGES_SQL = "update taxon set image_count ="
        + " (select coalesce(sum(specimen.image_count), 0) from specimen"   // the connection's own database (was ant.specimen)
        + " where taxon.taxon_name = specimen.taxon_name and " + SpecimenDb.notRedFlagged("specimen") + ")";

    /**
     * Ranks whose taxon.image_count is added to their parent's, in this order (2026-10-21). countSpeciesImages()
     * first sets every taxon to the images of the specimens filed under its own name; then subspecies are added
     * to their species, species to their genus, genera to their subfamily, subfamilies to the family. So the
     * image_count of a taxon = images of the specimens of the taxon and of every taxon under it. Before, the
     * species were never added to their genus (a genus counted only the specimens filed under the genus name),
     * and each step replaced the parent's own images instead of adding to them. Checked by CountInvariants.
     */
    public static final String[] ROLL_UP_RANKS = {"subspecies", "species", "genus", "subfamily"};

    public void rollUpTaxonImageCounts() throws SQLException {
        for (String rank : ROLL_UP_RANKS) countTaxonImages(rank);
    }

     private void countTaxonImages(String rank)
       throws SQLException {
       String query = "select sum(image_count) count, parent_taxon_name from taxon "
           + " where taxarank = '" + rank + "' and parent_taxon_name is not null"
           + " group by parent_taxon_name";
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "countTaxonImages()");
            rset = stmt.executeQuery(query);
         int count = -1;
         String parentTaxonName = null;
         while (rset.next()) {
           count = rset.getInt("count");
           parentTaxonName = rset.getString("parent_taxon_name");
           updateTaxonImageCount(parentTaxonName, count);
         }
         //if (AntwebProps.isDevMode()) s_log.info("countSpecimen() count:" + count);
       } catch (SQLException e) {
         s_log.warn("countTaxonImages() query:" + query + " e:" + e);
         throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "countTaxonImages()");
        }
     }

    public void updateTaxonImageCount(String taxonName, int count)
       throws SQLException {
        Statement stmt = null;
        try {
          stmt = getConnection().createStatement();
          //String taxonName = getTaxonName(taxonId);

          // Added to the parent's own images (rollUpTaxonImageCounts).
          String updateSql = "update taxon set image_count = coalesce(image_count, 0) + " + count
            + " where taxon_name = " + DBUtil.sqlLiteral(taxonName);   // quotes and backslashes

          //s_log.info("updateImageCount() update:" + updateSql);
          int taxonUpdateCount = stmt.executeUpdate(updateSql);
        } finally {
          DBUtil.close(stmt, null, this, "updateTaxonImageCount()");
        }
     }
}