package org.calacademy.antweb.home;

import java.util.*;
import java.sql.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.Countable;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.geolocale.*;


/**
 * Count crawls of the geolocale species lists (geolocale_taxon); the counting code is in CountDb.
 * childrenCountCrawl: a list's count columns set to 0, then specimens, species, genera and subfamilies of each
 * row (GeolocaleDb.updateCounts, nightly set 2). imageCountCrawl: images of the place's specimens per name
 * (ImageCountDb, set 4). countReport: the counts of one place for an admin (utilData.do?action=countReport).
 * Docs: docs/flows/nightly.md (sets 2 and 4), docs/numbers.md. Tests: TaxonTreeCountDbTest, RegionCountDbTest.
 */
public class GeolocaleTaxonCountDb extends CountDb {
    
    private static final Log s_log = LogFactory.getLog(GeolocaleTaxonCountDb.class);
        
    public GeolocaleTaxonCountDb(Connection connection) {
      super(connection);
    }

    /*
    public void countCrawls() throws SQLException {
      childrenCountCrawl();
      //imageCountCrawl();
    }

    public static boolean s_reported = false;
    public void countCrawls(int geolocaleId) throws SQLException {
      childrenCountCrawl(geolocaleId);

      if (true) { // !AntwebProps.isDevMode()) {
          imageCountCrawl(geolocaleId);
      } else {
          if (!s_reported) {
              s_reported = true;
              A.log("countCrawls() OPTIMIZATION. imageCountCrawl omit on dev.");
          }
      }
    }
*/

    // For debugging: http://localhost/antweb/utilData.do?action=countReport&num=768  (geolocaleId)
    public String countReport(int geolocaleId) throws SQLException {
        return childrenCountReport(geolocaleId);
        //imageCountCrawl(geolocaleId);
    }


    // ------------------------- Countable_ Child Count Crawl ----------------------------

     public void childrenCountCrawl() 
       throws SQLException {
         //s_log.warn("startChildrenCountCrawl()");
          ArrayList<Geolocale> geolocales = GeolocaleMgr.getLiveGeolocales();
          for (Geolocale geolocale : geolocales) {
            if (geolocale.isIsland()) s_log.debug("childrenCountCrawl() island geolocale:" + geolocale);
            if (geolocale.getIsValid()) {
              childrenCountCrawl(geolocale);
            }
          }
     }

     public void childrenCountCrawl(int geolocaleId) throws SQLException {
          //s_log.warn("startChildrenCountCrawl(" + geolocaleId + ")");
          Geolocale geolocale = GeolocaleMgr.getGeolocale(geolocaleId);
          if (geolocale == null) {
            s_log.warn("childrenCountCrawl() geolocaleId:" + geolocaleId + " is null. Failed to initialize?");
            return;
          }
          if (geolocale.getIsValid()) {
            childrenCountCrawl(geolocale);
          }
     }

    // For debugging: http://localhost/antweb/utilData.do?action=countReport&num=768  (geolocaleId)
    public String childrenCountReport(int geolocaleId) throws SQLException {
        //s_log.warn("startChildrenCountCrawl(" + geolocaleId + ")");
        Geolocale geolocale = GeolocaleMgr.getGeolocale(geolocaleId);
        if (geolocale == null) {
            String message = "childrenCountReport() geolocaleId:" + geolocaleId + " is null. Failed to initialize?";
            s_log.warn(message);
            return message;
        }
        if (geolocale.getIsValid()) {
            return childrenCountReport(geolocale);
        }
        return null;
    }
     
    /**
     * Before the specimens of a place's names are counted, the species and subspecies rows of its list
     * are set to 0 (2026-10-20): the count query only returns names that have specimens there, so a
     * name whose specimens are gone (or, on a region or subregion, a name with specimens elsewhere only)
     * kept its old number, and the place's Specimens total (the sum of these rows) with it.
     */
    @Override
    protected int countSpecimens(Countable countable) throws SQLException {
        if (countable instanceof Geolocale) resetSpecimenCounts(((Geolocale) countable).getId());
        return super.countSpecimens(countable);
    }

    /**
     * Sets the count columns of every row of one geolocale's list to 0 (2026-10-21; before: only specimen_count
     * of the species and subspecies rows, so a genus or subfamily row whose children were gone kept its old
     * Species, Genera and Specimens numbers). The crawl then writes every row that has children or specimens.
     */
    public int resetSpecimenCounts(int geolocaleId) throws SQLException {
        String dml = "update geolocale_taxon set specimen_count = 0, species_count = 0, genus_count = 0, subfamily_count = 0"
            + " where geolocale_id = ? and (specimen_count <> 0 or species_count <> 0 or genus_count <> 0 or subfamily_count <> 0)";
        try (PreparedStatement stmt = getConnection().prepareStatement(dml)) {
            stmt.setInt(1, geolocaleId);
            return stmt.executeUpdate();
        }
    }

    // ------------------------- Countable_Taxon Image Count Crawl ----------------------------

     // These methods populate Geolocale_taxons (just for subregions!).
     // Get all of the species for a project, and use the species image counts to pupulate
     // the various ranks with summarized image counts
     
     public void imageCountCrawl() 
       throws SQLException {
          //s_log.info("startImageCountCrawl()");
          // Since 2026-10-20 a taxon's count is of the images of this place's specimens only: names
          // with none here get no row from the query, so every count starts at 0.
          resetImageCounts("geolocale_taxon");

          ArrayList<Geolocale> geolocales = GeolocaleMgr.getGeolocales();
          // Daily update stage two (2026-11-30, Brian Fisher): one query for every place of a kind instead of one per
          // place (staging 11-29: 154 s of queries, thousands of them; every adm1 at once took 3 s). After the reset a
          // name with no image here needs no row, so these read only the imaged specimens; the numbers are those of
          // each place's own query (getTaxonImageCountQuery). A place of no grouped kind keeps its own query.
          Map<String, List<Integer>> kinds = new LinkedHashMap<>();
          for (Geolocale g : geolocales) {
             String kind = imageKind(g);
             if (kind != null) kinds.computeIfAbsent(kind, k -> new ArrayList<>()).add(g.getId());
          }
          readTaxonTree();
          Map<Integer, List<String[]>> rows = new HashMap<>();
          Map<Integer, List<Integer>> sums = new HashMap<>();
          for (Map.Entry<String, List<Integer>> e : kinds.entrySet()) {
             readGroupedImageRows(groupedImageQuery(e.getKey(), e.getValue()), rows, sums);
          }
          for (Geolocale geolocale : geolocales) {
             if (imageKind(geolocale) == null) {
                imageCountCrawl(geolocale);
             } else if (rows.containsKey(geolocale.getId())) {
                writeImageRows(geolocale, rows.get(geolocale.getId()), sums.get(geolocale.getId()));
             }
          }
     }

     /**
      * The kind of a place for the grouped image query, as Geolocale.getSpecimenPlaceCriteria and getSpecimenPlaceJoin
      * read its specimens: island (specimen.island_country), adm1 (its country and name), country (specimen.country),
      * region (a region or subregion: the specimens of its countries). Null: the place's own query.
      */
     public static String imageKind(Geolocale g) {
          if (g == null || g.getName() == null) return null;
          if (g.isIsland()) return "island";
          if (Georank.ADM1.equals(g.getGeorank())) return "adm1";
          if (Georank.COUNTRY.equals(g.getGeorank())) return "country";
          if (g.isCountedFromCountries()) return "region";
          return null;
     }

     /**
      * The imaged specimens (an image of the ant, not red-flagged: the image join of ANT_IMAGES_OF_SPECIMEN) with the
      * columns regionSpecimensSql reads, so the regions query collects about 67,000 specimens instead of every specimen of
      * every region's countries (staging 11-30: 125 s for the regions alone). A specimen without such an image adds 0.
      */
     static final String IMAGED = "(select distinct sp.code, sp.taxon_name, sp.country, sp.island_country, sp.status from specimen sp"
         + " join image i on i.image_of_id = sp.code and " + StatisticsDb.ANT_IMAGE + " and " + SpecimenDb.notRedFlagged("sp") + ")";

     /**
      * The place's name compared under the specimen columns' rule (utf8mb3_general_ci: accents and capitals do not count),
      * as each place's own query compares a literal with specimen.adm1 or country. geolocale.name is utf8mb3_bin: compared
      * as it is, Atlántico missed specimens filed as Atlantico (staging 11-30: 35 adm1s, 1,720 images).
      */
     static final String NAME = "g.name collate utf8mb3_general_ci";

     /**
      * The image join of ANT_IMAGES_OF_SPECIMEN as an inner join: only the imaged specimens. Checked when the class loads,
      * so a change to that constant's text fails at once instead of quietly reading every specimen again (review of #424).
      */
     static final String IMAGES_ONLY = imagesOnly(StatisticsDb.ANT_IMAGES_OF_SPECIMEN);

     public static String imagesOnly(String leftJoin) {
          if (!leftJoin.startsWith(" left join image i on ")) {
             throw new IllegalStateException("StatisticsDb.ANT_IMAGES_OF_SPECIMEN no longer starts with its left join: " + leftJoin);
          }
          return " join" + leftJoin.substring(" left join".length());
     }

     /**
      * Every place of a kind at once: columns placeId, taxonName, family, subfamily, genus, species, imageSum, the rows
      * of each place's getTaxonImageCountQuery that have an image (the left join there gives the others imageSum 0).
      */
     public static String groupedImageQuery(String kind, List<Integer> ids) {
          StringBuilder in = new StringBuilder();
          for (Integer id : ids) in.append(in.length() == 0 ? "" : ",").append(id);
          String place;
          switch (kind) {
             case "island": place = " join specimen s on s.island_country = " + NAME; break;
             case "adm1": place = " join specimen s on s.country = g.parent and s.adm1 = " + NAME; break;
             case "country": place = " join specimen s on s.country = " + NAME; break;
             case "region": place = " join (select distinct rs.k, rs.code from (" + Geolocale.regionSpecimensSql("", IMAGED, IMAGED) + ") rs) rsc"
                 + " on rsc.k = g.id join specimen s on s.code = rsc.code"; break;
             default: throw new IllegalArgumentException(kind);
          }
          return "select g.id placeId, s.taxon_name taxonName, s.family family, s.subfamily subfamily, s.genus genus,"
             + " s.species species, count(i.id) imageSum"
             + " from geolocale g" + place
             + IMAGES_ONLY
             + " join geolocale_taxon gt on gt.geolocale_id = g.id and gt.taxon_name = s.taxon_name"
             + " where g.id in (" + in + ")"
             + " and s.status in " + org.calacademy.antweb.StatusSet.getCountables()
             + " group by g.id, s.taxon_name, s.family, s.subfamily, s.genus, s.species";
     }

     private void readGroupedImageRows(String query, Map<Integer, List<String[]>> rows, Map<Integer, List<Integer>> sums) throws SQLException {
          long start = System.currentTimeMillis();
          try (Statement stmt = DBUtil.getStatement(getConnection(), "imageCountCrawl() grouped");
               ResultSet rset = stmt.executeQuery(query)) {
             while (rset.next()) {
                String taxonName = rset.getString("taxonName");
                if (taxonName == null) continue;
                int id = rset.getInt("placeId");
                rows.computeIfAbsent(id, k -> new ArrayList<>()).add(new String[] {taxonName, rset.getString("family"), rset.getString("subfamily"), rset.getString("genus")});
                sums.computeIfAbsent(id, k -> new ArrayList<>()).add(rset.getInt("imageSum"));
             }
          } catch (SQLException e) {
             s_log.warn("imageCountCrawl() grouped query:" + query + " e:" + e);
             throw e;
          }
          imageQueryMs += System.currentTimeMillis() - start;
     }
     
     public void imageCountCrawl(int geolocaleId) 
       throws SQLException {
          //s_log.warn("imageCountCrawl(" + geolocaleId + ")");
                
        // *** does this need DB refressing?  If not, could fix MuseumCountDb:77                
          Geolocale geolocale = GeolocaleMgr.getGeolocale(geolocaleId);
          imageCountCrawl(geolocale);
     }

}    