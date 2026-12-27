package org.calacademy.antweb.search;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import java.sql.*;
import java.util.*;

import org.calacademy.antweb.Map;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.search.FieldGuide;
import org.calacademy.antweb.*;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;


/**
 * /fieldGuideResults.do: a field guide (search/fieldGuide.jsp) of the rows chosen on a search's results
 * (common/specimen_list.js), logged-in users only (Check.loginForFeature). Chosen specimens give their species;
 * chosen taxa (the session's taxonList) give those species, genera or subfamilies; each with a map and the images
 * of one caste (fieldGuideCaste: the request's, else the search's, session attribute searchCaste, else worker;
 * decided 2026-10-27). Tables taxon, specimen, image. Docs: docs/flows/search.md. Tests:
 * test/org/calacademy/antweb/search/SearchRulesTest.java, tests/e2e/test_login_needed.py.
 */
public final class FieldGuideResultsAction extends ResultsAction {

    private static final Log s_log = LogFactory.getLog(FieldGuideResultsAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        ActionForward loginNeeded = org.calacademy.antweb.util.Check.loginForFeature(request); if (loginNeeded != null) return loginNeeded;

        Locale locale = getLocale(request);
        HttpSession session = request.getSession();
        ActionForward forward = null;
        TaxaFromSearchForm taxaForm = (TaxaFromSearchForm) form;

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        LocalityOverview localityOverview = (LocalityOverview) overview;

        if (taxaForm.getTaxa() != null || taxaForm.getChosen() != null) {

			String title = null;
			Taxon taxon = null;

			String[] chosen = taxaForm.getChosen();
			ArrayList<String> chosenList = new ArrayList<>(Arrays.asList(chosen));
			ArrayList<ResultItem> chosenResults = null;
			ArrayList<Taxon> chosenTaxa = null;

            String resultRank = taxaForm.getResultRank();
			if (resultRank == null) resultRank = ResultRank.SPECIMEN;
			
			// The caste chosen in the search; worker when none was chosen (decided 2026-10-27; was always queen).
			String caste = fieldGuideCaste(taxaForm.getCaste(), searchCaste(session.getAttribute(SEARCH_CASTE), session.getAttribute("advancedSearchResults")));
            s_log.debug("FieldGuideResultsAction.execute() caste:" + caste);
		
			AdvancedSearchResults searchResults = (AdvancedSearchResults) session.getAttribute("advancedSearchResults");      
			if (searchResults == null) {
	          s_log.warn("execute() WST. searchResults is null. Sending to login.");
			  return mapping.findForward("goToLogin");
			}

            if (ResultRank.SPECIMEN.equals(resultRank)) {
				chosenResults = getChosenResultsFromResults(chosenList, searchResults.getResults());
				forward = mapping.findForward("fieldGuideByTaxon");
				title = "Species Field Guide";  
				s_log.debug("execute() chosenResults (specimens) count:" + chosenResults.size());
			} else if (ResultRank.isTaxonRank(resultRank)) {
			    // The taxaList is the list of taxons for which we want to see specimens.
				// The chosenList is the selected values from the taxaList
				// The searchResults are the specimen level data. 
				ArrayList<ResultItem> taxonList = (ArrayList) session.getAttribute("taxonList");
				if (searchResults == null) return mapping.findForward("sessionExpired");
				
				chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				
				//if (ResultRank.SPECIES.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				//if (ResultRank.GENUS.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				//if (ResultRank.SUBFAMILY.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				forward = mapping.findForward("fieldGuideByTaxon");
				title = new Formatter().capitalizeFirstLetter(resultRank) + " Field Guide";
				s_log.debug("execute() chosenResults (taxon) count:" + chosenResults.size());   // For Bay Area ants Marin: 383
			} else {
			    String message = "Unsupported Result Rank for Field Guide:" + Html.esc(resultRank);
			    s_log.error("execute() " + message);
			    request.setAttribute("message", message);
			    return mapping.findForward("message");
            }
            FieldGuide fieldGuide = new FieldGuide();
            Connection connection = null;
            String dbMethodName = DBUtil.getDbMethodName("FieldGuideResultsAction.execute()");
            try {
              DataSource dataSource = getDataSource(request, "conPool");
              connection = DBUtil.getConnection(dataSource, dbMethodName);
    		  fieldGuide.setOverview(localityOverview);
    		  String fgRank = "species"; if (ResultRank.SPECIES.equals(resultRank)) fgRank = "genus";
			  fieldGuide.setRank(fgRank);

              if (localityOverview.getExtent() == null) s_log.warn("execute() localityOverview:" + localityOverview + " has empty blank extent");
			  
			  fieldGuide.setExtent(localityOverview.getExtent());
              chosenTaxa = getChosenTaxa(request, chosenResults, resultRank, caste, localityOverview, connection);    
              s_log.debug("execute() (chosenTaxa) count:" + chosenTaxa.size());    // For Bay Area ants Marin: 81
			  fieldGuide.setTaxa(chosenTaxa);			  
		  	  fieldGuide.setTitle((String) session.getAttribute("searchTitle"));	
            } catch (SQLException | AntwebException e) {
                s_log.error("execute() e:" + e + " caught on request:" + AntwebUtil.getRequestInfo(request));
                s_log.info(AntwebUtil.getStackTrace(e));
            } finally {
               DBUtil.close(connection, this, dbMethodName);
            }
            s_log.debug("chosenTaxa count:" + chosenTaxa.size() + " chosenTaxa field guide taxa count:" + fieldGuide.getTaxa().size());

            // The heading says "selected results" only where rows were ticked (fieldGuide-body.jsp, 2026-12-21).
            ArrayList<ResultItem> listedTaxa = (ArrayList) session.getAttribute("taxonList");
            int listedRows = ResultRank.SPECIMEN.equals(resultRank) || listedTaxa == null ? searchResults.getResults().size() : listedTaxa.size();
            request.setAttribute("fieldGuideOfSelection", MapResultsAction.isSelection(request, chosen, listedRows));

            request.setAttribute("fieldGuide", fieldGuide);
            request.setAttribute("title", title);                
            request.setAttribute("chosenTaxa", chosenTaxa);
        } else {
            String message = "No taxa chosen/found for target:" + Html.esc(HttpUtil.getTarget(request));
            s_log.warn(message);
            request.setAttribute("message", message);
            return mapping.findForward("message");
        }

        saveToken(request);
        return forward;
    }

    /** Session attribute: the caste chosen in the last advanced search (SearchAction). */
    public static final String SEARCH_CASTE = "searchCaste";

    /**
     * The caste chosen in the last search (male, queen, worker, other), or null: none chosen, or the session's
     * results are a collection page's specimens (CollectionAction), not that search's.
     */
    public static String searchCaste(Object attribute, Object currentResults) {
        if (currentResults instanceof org.calacademy.antweb.Collection) return null;
        return attribute instanceof String ? (String) attribute : null;
    }

    /**
     * The caste of the field guide's images: a caste given with the request, else the caste chosen in the search,
     * else worker (decided by Brian Fisher 2026-10-27; before, field guides from a search always showed queens).
     */
    public static String fieldGuideCaste(String requestCaste, String searchCaste) {
        if (isCaste(requestCaste)) return requestCaste;
        if (isCaste(searchCaste)) return searchCaste;
        return Caste.WORKER;
    }

    private static boolean isCaste(String caste) {
        return Caste.MALE.equals(caste) || Caste.QUEEN.equals(caste) || Caste.WORKER.equals(caste) || Caste.OTHER.equals(caste);
    }

    /**
     * The field guide's pages for a list of species, {subfamily, genus, species} each (the field guide of a search,
     * SearchAction.doFieldGuide, 2026-12-21): the species' taxon with its map and the images of the caste, as
     * getChosenTaxa makes them for chosen rows. A name without a taxon is left out.
     * With casteNotes (2026-12-22, the field guide's Caste switch) a species without an image of the caste
     * shows the picture of any caste (the species page's choice: curator pick, else AntWeb's suggestion, minor worker
     * first), and casteNotes gets, by taxon name, the words that name the caste shown (FieldGuideOptions.casteNote).
     * The castes of those specimens are read in one query for the page (castesOf).
     */
    public static ArrayList<Taxon> speciesTaxa(List<String[]> species, String caste, LocalityOverview overview, Connection connection,
            java.util.Map<String, String> casteNotes) throws SQLException, AntwebException {
        ArrayList<Taxon> taxa = new ArrayList<>();
        TaxonDb taxonDb = new TaxonDb(connection);
        for (String[] row : species) {
            // A species name of the specimens without one taxon row (none, or one in two subfamilies: getFullTaxon
            // throws for both) is left out; it failed the whole guide (2026-12-21, Genus is Camponotus).
            Taxon taxon = null;
            try {
                taxon = taxonDb.getFullTaxon(Family.FORMICIDAE, row[0], row[1], row[2], null, Rank.SPECIES);
            } catch (AntwebException e) {
                s_log.warn("speciesTaxa() left out " + row[0] + " " + row[1] + " " + row[2] + ": " + e);
                continue;
            }
            if (taxon == null) continue;
            taxon.setMap(new Map(taxon, overview, connection));
            taxon.setImages(connection, overview, caste);
            if (casteNotes != null && !hasPhotograph(taxon)) taxon.setImages(connection, overview, Caste.DEFAULT);
            taxa.add(taxon);
        }
        // The caste pictured (a visitor, 22 Dec 2026: "Mystrium (indet)" with a worker and a male imaged said "No
        // image of a worker: a male is shown." and "No image of a male: a worker is shown."). The caste of every
        // specimen shown is read (one query); for the names whose picture is of another caste than asked for, or
        // without a picture, the imaged specimens of the name are read (one query for the page): a specimen of the
        // caste asked for is pictured when the name has one, else the note names the caste of the specimen pictured
        // (FieldGuideOptions.pictured).
        if (casteNotes != null && !taxa.isEmpty()) {
            java.util.Map<String, String> shownCodes = new java.util.LinkedHashMap<>();   // taxon name -> the specimen shown
            for (Taxon taxon : taxa) {
                String code = shownSpecimen(taxon);
                if (code != null) shownCodes.put(taxon.getTaxonName(), code);
            }
            java.util.Map<String, String[]> castes = castesOf(connection, shownCodes.values());
            String want = CompareImages.casteKey(caste, null);
            List<String> toCheck = new ArrayList<>();
            for (Taxon taxon : taxa) {
                String code = shownCodes.get(taxon.getTaxonName());
                String[] c = code == null ? null : castes.get(code.toLowerCase());
                if (c == null || !want.equals(CompareImages.casteKey(c[0], c[1]))) toCheck.add(taxon.getTaxonName());
            }
            java.util.Map<String, List<String[]>> imaged = imagedSpecimens(connection, toCheck);
            ImageDb imageDb = new ImageDb(connection);
            for (Taxon taxon : taxa) {
                String name = taxon.getTaxonName();
                if (!toCheck.contains(name)) continue;
                String shown = shownCodes.get(name);
                List<String[]> rows = new ArrayList<>(imaged.getOrDefault(name, new ArrayList<>()));
                // a specimen shown that is filed under another name (a subspecies): its caste is known too
                String[] c = shown == null ? null : castes.get(shown.toLowerCase());
                boolean listed = false;
                for (String[] row : rows) if (shown != null && shown.equalsIgnoreCase(row[0])) listed = true;
                if (shown != null && !listed && c != null) rows.add(new String[] {shown, c[0], c[1]});
                String[] pictured = FieldGuideOptions.pictured(caste, shown, rows);
                if (pictured[0] != null && (shown == null || !pictured[0].equalsIgnoreCase(shown))) {
                    java.util.Hashtable<String, SpecimenImage> images = new java.util.Hashtable<>();
                    for (SpecimenImage image : imageDb.getSpecimenImages(pictured[0])) images.put(image.getShotType(), image);
                    if (!images.isEmpty()) taxon.setImages(images);
                }
                if (pictured[1] != null && hasPhotograph(taxon)) casteNotes.put(name, pictured[1]);
            }
        }
        Collections.sort(taxa);
        return taxa;
    }

    /** The field guide's pages without the picture of another caste and its note (as before 2026-12-22). */
    public static ArrayList<Taxon> speciesTaxa(List<String[]> species, String caste, LocalityOverview overview, Connection connection)
            throws SQLException, AntwebException {
        return speciesTaxa(species, caste, overview, connection, null);
    }

    /** The shots a field guide entry shows: head and profile; dorsal or ventral only when it has neither. */
    public static List<String> shotsShown(Taxon taxon) {
        List<String> shots = new ArrayList<>();
        java.util.Hashtable images = taxon == null ? null : taxon.getImages();
        if (images == null) return shots;
        if (images.get("h") != null) shots.add("h");
        if (images.get("p") != null) shots.add("p");
        if (shots.isEmpty()) {
            if (images.get("d") != null) shots.add("d");
            else if (images.get("v") != null) shots.add("v");
        }
        return shots;
    }

    /** The entry of this taxon has a photograph. */
    public static boolean hasPhotograph(Taxon taxon) {
        return !shotsShown(taxon).isEmpty();
    }

    private static String shownSpecimen(Taxon taxon) {
        List<String> shots = shotsShown(taxon);
        if (shots.isEmpty()) return null;
        return ((SpecimenImage) taxon.getImages().get(shots.get(0))).getCode();
    }

    /**
     * For the field guide's options (2026-12-22): of the species taxa of these genera, the keys
     * (FieldGuideOptions.key) of the valid ones into valid and, when withImages, of those with a photograph into
     * imaged: a specimen filed under the species has an image of the ant, any image that is not a label (the one rule,
     * ImageCounts.antImageSql; 23 Dec 2026: a first head, profile, dorsal or ventral image was asked for, which dropped
     * a species with only a field image); which picture an entry shows is another matter, as setImages
     * finds one. ONE query for the page, whatever the number of species; nothing is asked per species.
     */
    public static void speciesInfo(Connection connection, java.util.Collection<String> genera, boolean withImages,
            Set<String> valid, Set<String> imaged) throws SQLException {
        if (genera == null || genera.isEmpty()) return;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < genera.size(); i++) in.append(i == 0 ? "?" : ", ?");
        String hasImage = !withImages ? "0" : "(t.status in ('valid', 'morphotaxon', 'indetermined') and exists (select 1 from specimen s, image i"
            + " where s.taxon_name = t.taxon_name and i.image_of_id = s.code and " + org.calacademy.antweb.ImageCounts.antImageSql("i") + "))";
        String query = "select t.genus, t.species, t.status, " + hasImage + " as imaged, t.fossil from taxon t"
            + " where t.taxarank = 'species' and t.genus in (" + in + ")";
        try (PreparedStatement ps = connection.prepareStatement(query)) {
            int i = 0;
            for (String genus : genera) ps.setString(++i, genus);
            java.util.Date startTime = new java.util.Date();
            try (ResultSet rset = ps.executeQuery()) {
                DBUtil.profileQuery("FieldGuideResultsAction.speciesInfo", startTime, query);
                while (rset.next()) {
                    String key = FieldGuideOptions.key(rset.getString(1), rset.getString(2));
                    if (Status.VALID.equals(rset.getString(3)) && rset.getInt(5) != 1) valid.add(key);   // living species, as every list's Valid (D-LST-1)
                    if (rset.getBoolean(4)) imaged.add(key);
                }
            }
        }
    }

    /**
     * The imaged specimens of these names (taxon_name), by name: {code, caste, subcaste} each, those with a head image
     * first, then by code. An image is a first head, profile, dorsal or ventral shot, as the entry shows. One query.
     */
    public static java.util.Map<String, List<String[]>> imagedSpecimens(Connection connection, java.util.Collection<String> taxonNames) throws SQLException {
        java.util.Map<String, List<String[]>> imaged = new java.util.HashMap<>();
        if (taxonNames == null || taxonNames.isEmpty()) return imaged;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < taxonNames.size(); i++) in.append(i == 0 ? "?" : ", ?");
        String query = "select s.taxon_name, s.code, s.caste, s.subcaste, max(i.shot_type = 'h') as head from specimen s"
            + " join image i on i.image_of_id = s.code and i.shot_number = 1 and i.shot_type in ('h', 'p', 'd', 'v')"
            + " where s.taxon_name in (" + in + ") group by s.taxon_name, s.code, s.caste, s.subcaste order by s.taxon_name, head desc, s.code";
        try (PreparedStatement ps = connection.prepareStatement(query)) {
            int i = 0;
            for (String name : taxonNames) ps.setString(++i, name);
            java.util.Date startTime = new java.util.Date();
            try (ResultSet rset = ps.executeQuery()) {
                DBUtil.profileQuery("FieldGuideResultsAction.imagedSpecimens", startTime, query);
                while (rset.next())
                    imaged.computeIfAbsent(rset.getString(1), k -> new ArrayList<>()).add(new String[] {rset.getString(2), rset.getString(3), rset.getString(4)});
            }
        }
        return imaged;
    }

    /** The caste and subcaste of these specimens, by code in lower case: one query. */
    public static java.util.Map<String, String[]> castesOf(Connection connection, java.util.Collection<String> codes) throws SQLException {
        java.util.Map<String, String[]> castes = new java.util.HashMap<>();
        if (codes == null || codes.isEmpty()) return castes;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) in.append(i == 0 ? "?" : ", ?");
        try (PreparedStatement ps = connection.prepareStatement("select code, caste, subcaste from specimen where code in (" + in + ")")) {
            int i = 0;
            for (String code : codes) ps.setString(++i, code);
            try (ResultSet rset = ps.executeQuery()) {
                while (rset.next()) castes.put(rset.getString(1).toLowerCase(), new String[] {rset.getString(2), rset.getString(3)});
            }
        }
        return castes;
    }

    // If we want all specimens for a taxa instead of all qualifiying specimens of a taxa:
    private ArrayList<Taxon> getChosenTaxa(HttpServletRequest request, ArrayList<ResultItem> chosenResults
            , String resultRank, String caste, Overview overview, Connection connection) throws SQLException, AntwebException {
        ArrayList<Taxon> chosenTaxa = new ArrayList<>();

        s_log.debug("getChosenTaxa() chosenResults:" + chosenResults.size() + " resultRank:" + resultRank + " overview:" + overview);
        String distinctTaxonName = "";
        Collections.sort(chosenResults);  // Must be sorted here in order to remove duplicates
        for (ResultItem resultItem : chosenResults) {
            if (resultItem.getTaxonName().equals(distinctTaxonName)) continue;
            distinctTaxonName = resultItem.getTaxonName();
            if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);
                Taxon taxon = null;
				if (ResultRank.SPECIES.equals(resultRank) || ResultRank.SPECIMEN.equals(resultRank)) {
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getGenus(), resultItem.getSpecies(), null, Rank.SPECIES);
                    if (taxon == null) {
                      s_log.error("getChoseTaxa() subfamily:" + resultItem.getSubfamily() + " species:" + resultItem.getSpecies() + " genus:" + resultItem.getGenus());
                      // Last time this happened (in dev env) it was a data problem, remedied by a production database reload.
                      continue;
                    }
             	// taxon.setChildrenLocalized(project);
			} else {
  				 if (ResultRank.GENUS.equals(resultRank)) {
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getGenus(), null, null, resultRank);
                } else if (ResultRank.SUBFAMILY.equals(resultRank)) {
                    //taxon = Taxon.getInstance(connection, Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getSubfamily(), null, null, resultRank);  // Subfamily mentionned twice was a bug?
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), null, null, null, resultRank);
                }                  
	   		      //taxon.setChildren(project);
			}
            Map map = new Map(taxon, (LocalityOverview) overview, connection);
            taxon.setMap(map);	  			  

            //taxon.setImages(overview, false);                 
            taxon.setImages(connection, overview, caste);
            chosenTaxa.add(taxon);
        }
        Collections.sort(chosenTaxa);
        return chosenTaxa;
    }

    protected ArrayList<ResultItem> getSpecimensForTaxaFromResults(ArrayList<String> chosenList
            , ArrayList<ResultItem> theTaxa, ArrayList<ResultItem> searchResults) {
        ArrayList<ResultItem> theSpecimens = new ArrayList<>();
        ResultItem thisItem;
        int thisChosen = 0;
  
        for (String chosenListNext : chosenList) {
            thisChosen = Integer.parseInt(chosenListNext);
            thisItem = theTaxa.get(thisChosen);
            for (ResultItem resultItem : searchResults) {
                if (java.util.Objects.equals(thisItem.getSpecies(), resultItem.getSpecies())   // null-safe (2026-10-28)
                  && java.util.Objects.equals(thisItem.getGenus(), resultItem.getGenus())
                   ) {
                   //s_log.info("getSpecimensForTaxaFromResults() added - thisItem.species:" + resultItem.getCode());
                    theSpecimens.add(resultItem);
                }
            }    
        }   
        s_log.debug("getSpecimensForTaxaFromResults() chosenList:" + chosenList.size()
            + " theTaxa:" + theTaxa.size()
            + " searchResults:" + searchResults.size()
            + " theSpecimens:" + theSpecimens.size());
          // for Bay Area Ants Marin: chosenList:63 theTaxa:63 searchResults:333 theSpecimens:383
        return theSpecimens;
    }

/*
    // If we only wanted qualifying specimens on the map, as opposed to all for the taxon, this...
    private ArrayList<Taxon> getChosenTaxa(HttpServletRequest request, ArrayList<ResultItem> chosenResults
            , String resultRank, String project, Connection connection) {
        
        ArrayList<Taxon> chosenTaxa = new ArrayList();

        //s_log.warn("getChosenTaxa() chosenResults:" + chosenResults.size() + " resultRank:" + resultRank + " project:" + project);            
        
        String distinctTaxonName = "";
        Taxon taxon = null;
        ArrayList specimenList = new ArrayList();
        for (ResultItem resultItem : chosenResults) {
          if (!resultItem.getTaxonName().equals(distinctTaxonName)) {  // new taxon set in specimen list

            if (taxon != null) {  // finish and add the last one
              taxon.setMap(new Map(specimenList, connection));
              chosenTaxa.add(taxon);         
              specimenList = new ArrayList();
            }
            distinctTaxonName = resultItem.getTaxonName();

                if ((project == null) || ("".equals(project))) project = "allantwebants";

				if ((resultRank.equals("species") || (resultRank.equals("specimen")))) {
                  taxon = Taxon.getInstance(connection, resultItem.getSpecies(), resultItem.getGenus(), "species");
	//  			  taxon.setChildrenLocalized(project);
				} else {
  				  if (resultRank.equals("genus")) {
                    taxon = Taxon.getInstance(connection, resultItem.getGenus(), null, resultRank);
                  } else if (resultRank.equals("subfamily")) {
                    taxon = Taxon.getInstance(connection, resultItem.getSubfamily(), null, resultRank);                
                  }                  
	   		      //taxon.setChildren(project);
				}
				
				// Only if we want all specimens for the taxon.  If we want result set specimens...
                //org.calacademy.antweb.Map map = new org.calacademy.antweb.Map(taxon, project, connection);
                //taxon.setMap(map);	  			  

                taxon.setImages(project, false);                 
           
          } // end if new taxon

          specimenList.add(resultItem.getCode());

        } // end for loop
        if (taxon != null) {  // finish and add the last one
        s_log.warn("getChosenTaxa add taxon:" + taxon + " with specimenList:" + specimenList);
          taxon.setMap(new Map(specimenList, connection));
          chosenTaxa.add(taxon);         
        }                 
                 
        return chosenTaxa;
    }

*/
}



