package org.calacademy.antweb;

import java.util.*;
import java.io.Serializable;
import java.sql.*;
import java.util.stream.Collectors;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.home.*;

/** Class Genus keeps track of the information about a specific taxon */
public class Genus extends Subfamily implements Serializable {

    private static final Log s_log = LogFactory.getLog(Genus.class);
    
    public String getNextRank() {
        return "Species";
    }
    
    public static boolean isIndet(String genusName) {
      if (genusName != null) {
        if ("(indet)".equals(genusName)) return true;
        if (genusName.contains("(") && genusName.contains(")")) {
            //A.log("isIndet() true genusName:" + genusName);
            return Subfamily.isValidAntSubfamily(genusName);
        }
      }
      return false;
    }

    public void filterChildren(String[] goodList) {
        if (children != null) {
            Taxon thisChild;
            List<String> goodArrayList = Arrays.asList(goodList);
            ArrayList<Taxon> newChildren = new ArrayList<>();
            for (Taxon child : children) {
                thisChild = child;
                if (goodArrayList.contains(thisChild.getFullName())) {
                    newChildren.add(thisChild);
                }
            }
            this.children = newChildren;
        }
    }

    public String getName() { 
        return getGenus(); 
    }

    protected String getThisWhereClause() {
      return getThisWhereClause("");
    }
    protected String getThisWhereClause(String table) {    
        if (!"".equals(table)) table = table + ".";
        String clause = " and " + table + "genus = '" + AntFormatter.escapeQuotes(genus) + "'"; //specimen.
        return clause;    
    }    

    public void setChildren(Connection connection, Overview overview, StatusSet statusSet, boolean getChildImages, boolean getChildMaps, String caste, boolean global, String subgenus)
            throws SQLException, AntwebException {
    
        // global is not used. Currently only in Species.java.
        String fetchChildrenClause = " where 1 = 1";
        //if (!global) overviewCriteria = overview.getOverviewCriteria();
        if (!global) fetchChildrenClause = overview.getFetchChildrenClause();

        String subgenusClause = "";
        if (subgenus == null || "all".equals(subgenus)) {
            // Do nothing. Default.
        } else if ("none".equals(subgenus)) {
            subgenusClause = " and subgenus is null ";
        } else {
            subgenusClause = " and subgenus = " + DBUtil.sqlLiteral(subgenus) + " ";  // request value: quoted and escaped
        }
        //A.log("subgenus clause added:" + subgenusClause);

        long now = new GregorianCalendar().getTimeInMillis();
        
        ArrayList<Taxon> theseChildren = new ArrayList<>();

        Statement stmt = null;
        ResultSet rset = null;
        String query = null;
        try {

            query = "select distinct taxon.species, taxon.subgenus, taxon.speciesgroup, taxon.subspecies " //, taxon.fossil " 
                    + ", taxon.taxarank "
                    + "from taxon"
                    + fetchChildrenClause
                    + " and taxon.subfamily = '" + AntFormatter.escapeQuotes(getSubfamily()) + "'"
                    + " and taxon.genus = '" + AntFormatter.escapeQuotes(genus) + "'"
                    + " and taxon.species != '' "
                    + " and (taxarank = 'species' || taxarank = 'subspecies')"
                    + subgenusClause
                    + statusSet.getAndCriteria("taxon", "species")   // 2026-10-30: Valid choices, identified to genus
                    // 2026-10-28: species of a genus are valid names and morphospecies (as the list row's Species, TaxaPage)
                    + (TaxaPage.hidesNonSpecies(statusSet) ? " and " + org.calacademy.antweb.home.PlaceTotals.speciesStatusCondition("taxon") : "")
            ;
            // 2026-11-02 (views): on a country, adm1, region or subregion, Curated and All specimen names add the names of
            // the genus's specimens collected there (curated morphospecies; every counted name), as the species list does
            // (TaxaPage.specimenNamesWhere).
            String specimenWhere = global ? null : TaxaPage.specimenNamesWhere(overview, "species", true, statusSet);
            if (specimenWhere != null) {
                query += " union select distinct taxon.species, taxon.subgenus, taxon.speciesgroup, taxon.subspecies, taxon.taxarank"
                    + specimenWhere
                    + " and taxon.subfamily = '" + AntFormatter.escapeQuotes(getSubfamily()) + "'"
                    + " and taxon.genus = '" + AntFormatter.escapeQuotes(genus) + "'"
                    + " and taxon.species != '' "
                    + subgenusClause;
            }
//            if (!"default".equals(project))                        
//              query += " and proj_taxon.project_name = '" + project + "'";

            s_log.debug("setChildren(8) overview:" + overview + " query:" + query);

            //s_log.info("setChildren() getChildMaps:" + getChildMaps + " query:" + query);

            //s_log.info("in genus set children query is : " + theQuery);
            //s_log.info("setChildren() initial query time:" + (((new GregorianCalendar()).getTimeInMillis()) - now));
            now = new GregorianCalendar().getTimeInMillis();

            stmt = connection.createStatement();
            rset = stmt.executeQuery(query);

            //boolean isFossil = false;
            Taxon child = null;
            String theParams = null;
            long mapTime = 0;
            long imageTime = 0;
            long browserTime = 0;
            long setupTime = 0;
            int i = 0;
            TaxonDb taxonDb = new TaxonDb(connection);
            // Where the time of a long list goes (2026-11-18: images.do of Camponotus in all of AntWeb takes about 7 s on
            // production, 5,178 images): reading each child, its images, its counts. One WARN line when over 2 s.
            long loopStart = System.nanoTime(), readNanos = 0, imageNanos = 0, setNanos = 0, t0;
            TaxonDb.GenusSpecies genusSpecies = null;
            long[] imageParts = Taxon.IMAGE_NANOS.get();
            imageParts[0] = 0;
            imageParts[1] = 0;
            // images.do speed (2026-12-10): the children are read first, the specimen of each child without a picked
            // default is chosen for all of them at once (Taxon.unpickedDefaults), then each child is set up as before
            ArrayList<Taxon> readChildren = new ArrayList<>();
            while (rset.next()) {
                String rank = rset.getString("taxarank");

                t0 = System.nanoTime();
                // read at once for the genus (TaxonDb.speciesOfGenus, 2026-11-18); a name it cannot settle as getSpecies
                // would is asked of getSpecies, which answers or throws as before
                if (genusSpecies == null) genusSpecies = taxonDb.speciesOfGenus(subfamily, genus);
                child = Rank.SPECIES.equals(rank) || Rank.SUBSPECIES.equals(rank)
                    ? genusSpecies.get(rank, rset.getString("species"), Rank.SPECIES.equals(rank) ? null : rset.getString("subspecies")) : null;
                if (child == null) {
                    if (Rank.SPECIES.equals(rank)) {
                        child = taxonDb.getSpecies(subfamily, genus, rset.getString("species"));
                    } else {
                        child = taxonDb.getSubspecies(subfamily, genus, rset.getString("species"), rset.getString("subspecies"));
                    }
                }
                readNanos += System.nanoTime() - t0;
                readChildren.add(child);
            }
            if (getChildImages && !readChildren.isEmpty()) {
                t0 = System.nanoTime();
                ArrayList<String> names = new ArrayList<>();
                for (Taxon c : readChildren) names.add(c.getTaxonName());
                Taxon.UNPICKED.set(Taxon.unpickedDefaults(connection, overview, caste, names));
                imageParts[0] += System.nanoTime() - t0;
            }
            try {
            for (Taxon readChild : readChildren) {
                ++i;
                child = readChild;

                // setupTime += (((new GregorianCalendar()).getTimeInMillis()) - now);
                //  s_log.info("setChildren setup time:" + setupTime);
                //  now = (new GregorianCalendar()).getTimeInMillis();

                if (getChildMaps && i < Taxon.getMaxSafeChildrenCount() && overview instanceof LocalityOverview) {
                    child.setMap(new Map(child, (LocalityOverview) overview, connection));
                    if (i + 1 == Taxon.getMaxSafeChildrenCount()) {
                        s_log.warn("setChildren taxon:" + getGenus() + " has over " + Taxon.getMaxSafeChildrenCount() + " maps");
                    }
                }

                //  mapTime += (((new GregorianCalendar()).getTimeInMillis()) - now);
                //  now = (new GregorianCalendar()).getTimeInMillis();                
                browserTime += new GregorianCalendar().getTimeInMillis() - now;
                // now = (new GregorianCalendar()).getTimeInMillis();

                //A.log("setChildren() getChildImages:" + getChildImages);
                if (getChildImages) {
                    if (i > Taxon.getMaxSafeChildrenCount()) {
                        // Do something?  or now, allow.
                    }
                    t0 = System.nanoTime();
                    child.setImages(connection, overview, caste);
                    imageNanos += System.nanoTime() - t0;
                }

/*
??? Child initTaxonSet below should get the image count.  Why fetch it separately above? Have yet to test...
On a page like: http://localhost/antweb/taxonomicPage.do?rank=genus&bioregionName=Afrotropical
We get both... that can't be right.
 2016-07-01 20:01:19,194 WARN http-bio-80-exec-8 org.calacademy.antweb.Taxon - setHasImages() XXX imageCount:52 overview:Afrotropical query: select image_count from bioregion_taxon  where taxon_name = "myrmicinaetemnothorax"  and bioregion_name ='Afrotropical'
 2016-07-01 20:01:19,194 WARN http-bio-80-exec-8 org.calacademy.antweb.geolocale.OverviewTaxon - OverviewTaxon.init query:select subfamily_count, genus_count, species_count, specimen_count, image_count  from bioregion_taxon where  bioregion_name = 'Afrotropical'   and taxon_name = 'myrmicinaetemnothorax'
*/

                if (getTaxonName().contains("acanthobius"))
                    s_log.debug("setChildren() getChildImages:" + getChildImages + " images:" + child.getHasImagesCount() + " imagess:" + child.getImages());

                t0 = System.nanoTime();
                child.initTaxonSet(connection, overview);
                setNanos += System.nanoTime() - t0;

                child.generateBrowserParams(overview);

                //A.log("setChildren() project:" + project + " child:" + child.getTaxonName() + " + this:" + this);                                
                theseChildren.add(child);
            }
            } finally {
                Taxon.UNPICKED.remove();
            }
            //s_log.info("mt" + mapTime + ", it: " + imageTime + ", bt: " + browserTime + " , st" + setupTime);
            setChildrenCount(theseChildren.size());
            long loopMs = (System.nanoTime() - loopStart) / 1000000;
            if (loopMs > 2000) {
                s_log.warn("setChildren() " + getTaxonName() + " in " + overview + ": " + theseChildren.size() + " children in "
                    + loopMs + " ms (reading the names " + readNanos / 1000000 + " ms, images " + imageNanos / 1000000
                    + " ms of which choosing a specimen " + imageParts[0] / 1000000 + " ms and reading its images "
                    + imageParts[1] / 1000000 + " ms, counts " + setNanos / 1000000 + " ms; caste " + caste + ")");
            }
            //s_log.info("setChildren() total time:" + (((new GregorianCalendar()).getTimeInMillis()) - now));
            now = new GregorianCalendar().getTimeInMillis();
        } catch (SQLException e) {
            s_log.info("setChildren() query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "setChildren()");
        }
        s_log.debug("setChildren() size:" + theseChildren.size());
        //if (AntwebProps.isDevMode()) AntwebUtil.logShortStackTrace();
        this.children = theseChildren;
    }
 
    public String getTaxonomicBrowserParams() {
        String theParams = "subfamily=" + this.getSubfamily() + "&genus=" + this.getGenus() + "&rank=genus";
        return theParams;
    }
}
