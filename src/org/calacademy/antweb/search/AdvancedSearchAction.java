package org.calacademy.antweb.search;

import org.calacademy.antweb.*;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.Date;

import org.calacademy.antweb.util.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * Helper of the advanced search, not a Struts action (no mapping in struts-config.xml): buildSearch turns
 * SearchParameters into an AdvancedSearch query on table specimen, getSearchResults runs it (mediumConPool pool)
 * and getSearchTitle writes the search's description ("Genus is ..., Country is ..."). Used by SearchAction
 * (advancedSearch.do) and SearchListAction (getSearchList.do); getGoogleMap builds the locality maps of countries,
 * adm1s, museums and groups for the nightly object maps (ObjectMapDb) and utilData.do?action=genGoogleMapFunction.
 * Docs: docs/flows/search.md. Tests: tests/e2e/test_search_pages.py, test_download_guards.py.
 */
public class AdvancedSearchAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(AdvancedSearchAction.class);

	/** Between two criteria: ", " in the title; " \u00b7 " in the line under a result view's heading (getSearchLine). */
	private String separator = ", ";
	private boolean line = false;

	/**
	 * What was searched, in one line for the result views (2026-12-21, Brian Fisher: "Genus is Tapinoma \u00b7 Country
	 * is Madagascar"): the title's wording (getSearchTitle, as the Compare chooser showed it) with a middle dot between
	 * the criteria, plain labels, and without what every search has (family Formicidae, every status).
	 */
	public static String getSearchLine(SearchParameters searchParameters) {
		AdvancedSearchAction action = new AdvancedSearchAction();
		action.separator = " \u00b7 ";
		action.line = true;
		return action.getSearchTitle(searchParameters);
	}

	/**
	 * The line of a view narrowed by ticks (address parameter ticked=1; one top part for all result views, Brian
	 * Fisher, 22 Dec 2026): the search AS TYPED, not changed by ticking. The view's own name criterion is the ticked
	 * names; the line shows the name criterion of the whole search instead (allName, allSearchType: what the tool
	 * bar's script kept in the address, and what "Show all species of the search" returns to), or none when the
	 * search had none. The ticked names are said by the notice under the line (ResultCounts.notice). Before, the line
	 * read "3 ticked names: A, B, C".
	 */
	public static String getSearchLineOfAll(SearchParameters searchParameters, String allName, String allSearchType) {
		AdvancedSearchAction action = new AdvancedSearchAction();
		action.separator = " \u00b7 ";
		action.line = true;
		action.wholeSearch = true;
		action.allName = allName;
		action.allSearchType = allSearchType == null || allSearchType.trim().isEmpty() ? "contains" : allSearchType.trim();
		return action.getSearchTitle(searchParameters);
	}

	/**
	 * The line as HTML, its names and places linked to their pages (Brian Fisher, 25 Dec 2026, D-699: from the images of
	 * a species "it is hard to get back there but if the header of view images allowed you to click you could then
	 * navigate easily back to the species page"). Text = getSearchLine (or OfAll with allName), escaped; linked: a
	 * subfamily, genus, species or subspecies searched as exactly that name, one whole name, a country, its adm1, a
	 * biogeographic region, a region or a subregion. "Species contains cap", a list and "is not" have no one page: plain.
	 */
	public static String getSearchLineHtml(SearchParameters searchParameters, boolean ofAll, String allName, String allSearchType, String domainApp) {
		AdvancedSearchAction action = new AdvancedSearchAction();
		action.separator = " \u00b7 ";
		action.line = true;
		action.links = new java.util.ArrayList<>();
		action.searched = searchParameters;
		if (ofAll) {
			action.wholeSearch = true;
			action.allName = allName;
			action.allSearchType = allSearchType == null || allSearchType.trim().isEmpty() ? "contains" : allSearchType.trim();
		}
		String text = action.getSearchTitle(searchParameters);
		StringBuilder html = new StringBuilder();
		int at = 0;
		for (Object[] link : action.links) {
			int from = (Integer) link[0], to = (Integer) link[1];
			html.append(Html.esc(text.substring(at, from))).append("<a href=\"").append(Html.escAttr(domainApp + "/" + link[2])).append("\">");
			// a name of genus rank or below in italics (Brian Fisher, 26 Dec 2026, D-710)
			String part = Html.esc(text.substring(from, to)), page = String.valueOf(link[2]);
			html.append(page.startsWith("description.do?genus=") || page.startsWith("description.do?taxonName=") && !part.matches("(?i)[a-z]+(inae|idae)") ? "<i>" + part + "</i>" : part).append("</a>");
			at = to;
		}
		String whole = html.append(Html.esc(text.substring(at))).toString(), types = TypeOf.line(searchParameters.getTypeOf());
		return types == null ? whole : whole.replace(Html.esc(types), TypeOf.lineHtml(searchParameters.getTypeOf()));
	}

	private java.util.List<Object[]> links = null;   // {from, to, page}: the parts of the line that open a page
	private SearchParameters searched = null;

	private static final java.util.regex.Pattern ONE_NAME = java.util.regex.Pattern.compile("[A-Za-z][A-Za-z-]*");

	private static final java.util.regex.Pattern WHOLE_NAME = java.util.regex.Pattern.compile("[A-Za-z][A-Za-z-]*( [a-z][a-z-]*){0,2}");

	// The one name a search field asks for exactly, in lower case, or null.
	private static String exactName(String field, String value, String searchType) {
		if (isEmptyChoice(field, value) || !"is".equals(verb(searchType))) return null;
		String v = value.trim();
		return ONE_NAME.matcher(v).matches() ? v.toLowerCase(java.util.Locale.ROOT) : null;
	}

	/** The page of one criterion of a search (no slash before it), or null when it has none. */
	static String pageOf(SearchParameters p, String field, String value, String searchType) {
		if (p == null || value == null || value.trim().isEmpty()) return null;
		String subfamily = exactName("subfamily", p.getSubfamily(), p.getSubfamilySearchType());
		String genus = exactName("genus", p.getGenus(), p.getGenusSearchType());
		String species = exactName("species", p.getSpecies(), p.getSpeciesSearchType());
		String subspecies = exactName("subspecies", p.getSubspecies(), p.getSubspeciesSearchType());
		String v = Html.url(value.trim());
		switch (field) {
			// one whole name, "Mystrium rogeri": its page, found as the search box finds it (an old name leads to the current one)
			case "name": return "is".equals(verb(searchType)) && WHOLE_NAME.matcher(value.trim()).matches() ? "description.do?taxonName=" + v : null;
			case "subfamily": return subfamily == null ? null : "description.do?subfamily=" + subfamily + "&rank=subfamily";
			case "genus": return genus == null ? null : "description.do?genus=" + genus + "&rank=genus";
			case "species": return genus == null || species == null ? null : "description.do?genus=" + genus + "&species=" + species + "&rank=species";
			case "subspecies": return genus == null || species == null || subspecies == null ? null
				: "description.do?genus=" + genus + "&species=" + species + "&subspecies=" + subspecies + "&rank=subspecies";
			case "country": return "country.do?name=" + v;
			case "adm1": return Utility.isBlank(p.getCountry()) ? null : "adm1.do?name=" + v + "&country=" + Html.url(p.getCountry().trim());
			case "biogeographic region": return "bioregion.do?name=" + v;
			case "region": return "region.do?name=" + v;
			case "subregion": return "subregion.do?name=" + v;
			default: return null;
		}
	}

	private boolean wholeSearch = false;
	private String allName = null;
	private String allSearchType = null;

	private static final java.util.Map<String, String> LINE_LABELS = java.util.Map.ofEntries(
		java.util.Map.entry("lifeStage", "life stage"), java.util.Map.entry("specimennotes", "specimen notes"),
		java.util.Map.entry("dnaExtractionNotes", "DNA notes"), java.util.Map.entry("dateCollected", "date collected"),
		java.util.Map.entry("validNames", "valid names"), java.util.Map.entry("statusSet", "status"),
		java.util.Map.entry("redFlagOption", "red flag"), java.util.Map.entry("types", "type specimens"),
		java.util.Map.entry("images", "specimens with images"), java.util.Map.entry("type", "type status"));

	public String getSearchTitle(SearchParameters searchParameters) {

		StringBuffer sb = new StringBuffer();
		Formatter format = new Formatter();

		addToSearch(sb, "genus", searchParameters.getGenus(), searchParameters.getGenusSearchType());
		addToSearch(sb, "family", searchParameters.getFamily(), searchParameters.getFamilySearchType());
		// the Family box cleared (sent empty): every family is searched, and the line says so (23 Dec 2026)
		if (line && searchParameters.isFamilyCleared() && (searchParameters.getFamily() == null || searchParameters.getFamily().trim().isEmpty())) {
			if (sb.length() > 0) sb.append(separator);
			sb.append("Any family");
		}
		addToSearch(sb, "subfamily", searchParameters.getSubfamily(), searchParameters.getSubfamilySearchType());
		if (!wholeSearch) addNames(sb, searchParameters.getName(), searchParameters.getSearchType());
		else if (!Utility.isBlank(allName)) addNames(sb, allName, allSearchType);   // a view of ticked names: the whole search's names
		addToSearch(sb, "species", searchParameters.getSpecies(), searchParameters.getSpeciesSearchType());
		addToSearch(sb, "subspecies", searchParameters.getSubspecies(), searchParameters.getSubspeciesSearchType());
		addToSearch(sb, "locality name", searchParameters.getLocalityName(), searchParameters.getLocalityNameSearchType());
		addToSearch(sb, "adm2", searchParameters.getAdm2(), searchParameters.getAdm2SearchType());
		// the box of place names (2026-12-11; worded so since 2026-12-22): "3 places: Marin, Sonoma, Napa"
		java.util.List<String> placeList = new java.util.ArrayList<>();
		for (String place : AdvancedSearch.placeNames(searchParameters.getPlaces())) placeList.add(AdvancedSearch.placeLabel(place));   // "country:Georgia" reads "Georgia (country)"
		if (!placeList.isEmpty()) {
			if (sb.length() > 0) sb.append(separator);
			sb.append(placeList.size() == 1 ? "Place is " + placeList.get(0)
				: placeList.size() + " places: " + String.join(", ", placeList));
		}

		// a list of codes is matched exactly whatever was chosen (GenericSearch.codeSearchType, 2026-11-17): the title says so
		addCodes(sb, "locality code", "sp.localitycode", searchParameters.getLocalityCode(), searchParameters.getLocalityCodeSearchType());
		addCodes(sb, "collection code", "sp.collectioncode", searchParameters.getCollectionCode(), searchParameters.getCollectionCodeSearchType());
		addCodes(sb, "specimen code", "sp.code", searchParameters.getSpecimenCode(), searchParameters.getSpecimenCodeSearchType());
		addToSearch(sb, "collected by", searchParameters.getCollectedBy(), searchParameters.getCollectedBySearchType());
		addToSearch(sb, "museum code", searchParameters.getMuseumCode(), searchParameters.getMuseumCodeSearchType());		
		addToSearch(sb, "method", searchParameters.getMethod(), searchParameters.getMethodSearchType());
		addToSearch(sb, "microhabitat", searchParameters.getMicrohabitat(), searchParameters.getMicrohabitatSearchType());
		addToSearch(sb, "habitat", searchParameters.getHabitat(), searchParameters.getHabitatSearchType());
		addToSearch(sb, "caste", searchParameters.getCaste(), searchParameters.getCasteSearchType());
		addToSearch(sb, "subcaste", searchParameters.getSubcaste(), searchParameters.getSubcasteSearchType());
		addToSearch(sb, "lifeStage", searchParameters.getLifeStage(), searchParameters.getLifeStageSearchType());
		addToSearch(sb, "medium", searchParameters.getMedium(), searchParameters.getMediumSearchType());
		addToSearch(sb, "specimennotes", searchParameters.getSpecimenNotes(), searchParameters.getSpecimenNotesSearchType());
		addToSearch(sb, "dnaExtractionNotes", searchParameters.getDnaExtractionNotes(), searchParameters.getDnaExtractionNotesSearchType());		
		addToSearch(sb, "images", searchParameters.getImagesOnly(), "boolean");
		addToSearch(sb, "types", searchParameters.getTypes(), "boolean");
		addToSearch(sb, "country", searchParameters.getCountry(), null);
		addToSearch(sb, "biogeographic region", searchParameters.getBioregion(), null);
		// a region's, subregion's or project's page (2026-12-21)
		if (Utility.isBlank(searchParameters.getCountry())) {
			if (!Utility.isBlank(searchParameters.getSubregion())) addToSearch(sb, "subregion", searchParameters.getSubregion(), null);
			else addToSearch(sb, "region", searchParameters.getRegion(), null);
		}
		if (AdvancedSearch.projectCondition(searchParameters.getProject()) != null) {
			Project listProject = ProjectMgr.getProject(searchParameters.getProject().trim().toLowerCase());
			String listTitle = listProject == null || Utility.isBlank(listProject.getTitle()) ? searchParameters.getProject() : listProject.getTitle();
			addToSearch(sb, "species list", listTitle, null);
		}
		addToSearch(sb, "adm1", searchParameters.getAdm1(), null);
		// "Type of Cataulacus regularis" (2026-12-21), then the type status if one was given
		String typeOfLine = TypeOf.line(searchParameters.getTypeOf());
		if (typeOfLine != null) {
			if (sb.length() > 0) sb.append(separator);
			sb.append(typeOfLine);
		}
		addToSearch(sb, "type", searchParameters.getTypeDesignation(), null);
		String typeCategoryLine = org.calacademy.antweb.TypeStatus.categoryLine(searchParameters.getTypeCategory());
		if (typeCategoryLine != null) {
			if (sb.length() > 0) sb.append(separator);
			sb.append(typeCategoryLine);
		}
		addToSearch(sb, "owned by", searchParameters.getOwnedBy(), null);
		addToSearch(sb, "located at", searchParameters.getLocatedAt(), null);

        addToSearch(sb, "elevation", searchParameters.getElevation(), searchParameters.getElevationSearchType());
        addToSearch(sb, "dateCollected", searchParameters.getDateCollected(), searchParameters.getDateCollectedSearchType());

       // A.log("getSearchTitle() dateCollected:" + searchParameters.getDateCollected() + " searchType:" + searchParameters.getDateCollectedSearchType());
                
        addToSearch(sb, "validNames", searchParameters.getValidNames(), "boolean");
        //A.log("getSearchTitle() validNames:" + searchParameters.getValidNames());

        // a type search does not filter by status (TypeOf), so it does not say it does
        if (!TypeOf.isTypeSearch(org.calacademy.antweb.TypeStatus.typesOrCategory(searchParameters.getTypes(), searchParameters.getTypeCategory()), searchParameters.getTypeDesignation(), searchParameters.getTypeOf()))
            addToSearch(sb, "statusSet", searchParameters.getStatusSet(), null);

		if (AdvancedSearch.isWithoutCoordinates(searchParameters.getCoordinates())) {
			if (sb.length() > 0) sb.append(separator);
			sb.append("Only specimens without coordinates");
		}
		// Red-flagged specimens (Brian Fisher, 23 Dec 2026): nothing when they are left out (the default); when a
		// search shows them it says so in these words (it read "Red flag is include", "Red flag is only")
		String redFlag = searchParameters.getRedFlagOption() == null ? "" : searchParameters.getRedFlagOption().trim();
		String redFlagWords = org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE.equals(redFlag) ? "Red-flagged specimens shown"
			: org.calacademy.antweb.home.SpecimenDb.FLAG_ONLY.equals(redFlag) ? "Only red-flagged specimens" : null;
		if (redFlagWords != null) {
			if (sb.length() > 0) sb.append(separator);
			sb.append(redFlagWords);
		} else addToSearch(sb, "redFlagOption", searchParameters.getRedFlagOption(), null);
 		
		String prefix = ""; //"Results from Searching AntWeb where: ";
		return prefix + sb;
	}
	
	/** How a search type reads in the title: "Genus contains myr", "Specimen Code is casent0001" (review of #376: the
	 *  title said "is" for every type, so a Contains search read like an exact one). */
	static String verb(String searchType) {
		if (searchType == null) return "is";
		switch (searchType) {
			case "contains": return "contains";
			case "begins": return "begins with";
			case "ends": return "ends with";
			case "notEquals": case "notEqual": return "is not";
			case "greaterThanOrEqual": return "is at least";
			case "lessThanOrEqual": return "is at most";
			default: return "is";
		}
	}

	/** A code box: one code reads like any field; a list (two or more) is matched exactly, so the title says
	 *  "Specimen Code is one of 275 codes (CASENT4042552, CASENT4042553, CASENT4042554, ...)" instead of the whole list. */
	private void addCodes(StringBuffer sb, String field, String property, String value, String searchType) {
		java.util.List<String> entries = GenericSearch.searchEntries(property, value);
		if (entries.size() < 2) {
			addToSearch(sb, field, value, searchType);
			return;
		}
		if (sb.length() > 0) sb.append(separator);
		sb.append(codeListTitle(field, entries, GenericSearch.isNegative(searchType)));
	}

	/** The taxon name box: one name reads like any field; a list (2026-12-09) reads "40 names: Camponotus hova,
	 *  Mystrium rogeri, Mystrium mysticum, ..." instead of the whole list (2026-12-22, Brian Fisher: "Name is one of
	 *  3 names (...)" was not understood). A view of ticked names shows the names of the whole search (getSearchLineOfAll). */
	private void addNames(StringBuffer sb, String value, String searchType) {
		java.util.List<String> entries = GenericSearch.searchEntries("sp.taxon_name", value);
		if (entries.size() == 1 && GenericSearch.isNameList(value) && ("equals".equals(searchType) || "contains".equals(searchType))) {   // one name with its author: searched as that name
			addToSearch(sb, "name", String.join(" ", GenericSearch.nameWords(entries.get(0))), "equals");
			return;
		}
		if (entries.size() < 2 || value.trim().startsWith("(")) {
			addToSearch(sb, "name", value, searchType);
			return;
		}
		StringBuilder shown = new StringBuilder();
		for (int i = 0; i < entries.size() && i < 3; i++) shown.append(i > 0 ? ", " : "").append(entries.get(i));
		if (entries.size() > 3) shown.append(", ...");
		if (sb.length() > 0) sb.append(separator);
		// A pasted list with "Contains": names of two or three words are those names, a one-word entry (a genus
		// alone) is part of a name, so a list with both is not "is one of" (review of #459, 2026-12-14).
		boolean contains = "contains".equals(searchType);
		boolean oneWordEntry = false;
		for (String entry : entries) if (GenericSearch.nameWords(entry).length == 1) oneWordEntry = true;
		String count = entries.size() + " names";
		String how = contains && !GenericSearch.isNameList(value) ? count + " (contains): "
			: contains && oneWordEntry ? count + " (is or contains): "
			// every entry a name of two or three words: each finds that name only, although the form said
			// "Contains" (the rule of 10 and 16 Dec 2026), and the line says so (final review, 24 Dec 2026)
			: contains ? count + " (whole names): "
			: GenericSearch.isNegative(searchType) ? "None of " + count + ": " : count + ": ";
		sb.append(how + shown);
	}

	static String codeListTitle(String field, java.util.List<String> entries, boolean negative) {
		StringBuilder shown = new StringBuilder();
		for (int i = 0; i < entries.size() && i < 3; i++) shown.append(i > 0 ? ", " : "").append(entries.get(i).toUpperCase());
		if (entries.size() > 3) shown.append(", ...");
		return new Formatter().capitalizeEachWord(field) + (negative ? " is none of " : " is one of ") + entries.size() + " codes (" + shown + ")";
	}

	/**
	 * The classic form (search/advancedSearch-body.jsp) sends its empty choices with every search: genus=none and
	 * subfamily=none (the first, blank option of each list; AdvancedSearch leaves them out of the query) and
	 * redFlagOption=exclude (the default, what every search does). They are not criteria the person set, so neither
	 * the Searched line nor the title says them (a tester, 23 Dec 2026: "Genus is None · Subfamily is None · ...
	 * · Red flag is exclude"). The whole value is compared, whatever its case: a genus such as Nothomyrmecia is
	 * said as ever. The other lists of the form (bioregion, caste, museum, uploaded by) have "" as their empty choice,
	 * which was never said.
	 */
	public static boolean isEmptyChoice(String field, String value) {
		if (value == null) return true;
		String v = value.trim();
		if (v.isEmpty()) return true;
		if ("genus".equals(field) || "subfamily".equals(field)) return AdvancedSearch.isNoChoice(v);
		if ("redFlagOption".equals(field)) return org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE.equalsIgnoreCase(v);
		return false;
	}

	private void addToSearch(StringBuffer sb, String field, String value, String searchModifier) {
        //s_log.warn("addToSearch()");		
	
		Formatter format = new Formatter();
		if (isEmptyChoice(field, value) && value != null && value.length() > 0) return;   // a choice of the form that sets nothing
		if (value != null && value.length() > 0) {
			if (line) {   // the line of a result view: plain labels; what every search has is not said
				if ("family".equals(field) && "formicidae".equalsIgnoreCase(value.trim())) return;
				if ("statusSet".equals(field) && "all".equalsIgnoreCase(value.trim())) return;
				if ("boolean".equals(searchModifier)) {
					if (!"on".equals(value)) return;
					if (sb.length() > 0) sb.append(separator);
					sb.append("Only " + LINE_LABELS.getOrDefault(field, field));
					return;
				}
				String label = format.capitalizeFirstLetter(LINE_LABELS.getOrDefault(field, field));
				if (sb.length() > 0) sb.append(separator);
				// a date that is only a year: the line says how it was read ("is in 2007", "is on or after 1 January 2007")
				String yearWords = "dateCollected".equals(field) ? SearchHints.yearWords(searchModifier, value) : null;
				if (yearWords != null) { sb.append(label + " " + yearWords); return; }
				// The value as typed (2026-12-21: "Malaise, sifted litter" read "Malaise, Sifted Litter"); a subfamily
				// or genus with its capital, as AntWeb writes the name whatever the case of a link.
				boolean higherName = "family".equals(field) || "subfamily".equals(field) || "genus".equals(field);
				sb.append(label + " " + verb(searchModifier) + " ");
				int from = sb.length();
				sb.append(higherName ? format.capitalizeFirstLetter(value.trim()) : value.trim());
				String page = links == null ? null : pageOf(searched, field, value, searchModifier);
				if (page != null) links.add(new Object[] {from, sb.length(), page});
				return;
			}

			if (searchModifier == null) {
				if (sb.length() > 0) {
					sb.append(separator);
				}
				sb.append(format.capitalizeFirstLetter(field) + " is " + format.capitalizeFirstLetter(value));
			} else if (searchModifier.equals("boolean") && value.equals("on")) {
				// no need to list images being on, since only things with images are shown
				if (!field.equals("images")) {
					if (sb.length() > 0) {
						sb.append(separator);
					}
					sb.append("only " + format.capitalizeFirstLetter(field));
				}
			} else if (value != null && value.length() > 0) {
				if (sb.length() > 0) {
					sb.append(separator);
				}
				sb.append(format.capitalizeEachWord(field) + " " + verb(searchModifier) + " " + format.capitalizeEachWord(value));
			}
		}	
	}

    // This is a method called by ObjectMapDb. Used on geolocale pages.
    public Map getGoogleMap(String country, String adm1, String resultRank, String output, Connection connection) throws SQLException {
        //A.log("getGoogleMapFunction() country:" + country + " adm1:" + adm1 + " resultRank:" + resultRank + " output:" + output);
        SearchParameters searchParameters = new SearchParameters();
        searchParameters.setFamily(Family.FORMICIDAE);
        searchParameters.setCountry(country);
        if (!Utility.isBlank(adm1)) searchParameters.setAdm1(adm1);     
        //searchParameters.setSearchMethod("advancedSearch");
        searchParameters.setResultRank(resultRank);
        searchParameters.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);   // the numbers over the map: never red-flagged (D-NUM-6); withMarks marks them
        
        String title = "Map of ";
        if (adm1 != null) title += adm1;
        else title += country;
        
        //http://localhost/antweb/advancedSearch.do?searchMethod=advancedSearch&advanced=true&collGroupOpen=none&specGroupOpen=none&geoGroupOpen=&typeGroupOpen=none&searchType=contains&name=&subfamilySearchType=contains&subfamily=&genusSearchType=contains&genus=&speciesSearchType=contains&species=&subspeciesSearchType=contains&subspecies=&bioregion=&country=&adm1=Ohio&adm2SearchType=contains&adm2=&localityNameSearchType=contains&localityName=&localityCodeSearchType=contains&localityCode=&habitatSearchType=contains&habitat=&elevationSearchType=greaterThanOrEqual&elevation=&methodSearchType=contains&method=&microhabitatSearchType=equals&microhabitat=&collectedBySearchType=equals&collectedBy=&collectionCodeSearchType=contains&collectionCode=&dateCollectedSearchType=greaterThanOrEqual&dateCollected=&specimenCodeSearchType=contains&specimenCode=&locatedAtSearchType=contains&locatedAt=&lifeStageSearchType=contains&lifeStage=&casteSearchType=contains&caste=&mediumSearchType=contains&medium=&specimenNotesSearchType=contains&specimenNotes=&dnaExtractionNotesSearchType=contains&dnaExtractionNotes=&ownedBySearchType=contains&ownedBy=&createdSearchType=equals&created=&groupName=&uploadId=0&type=&types=off&statusSet=all&images=off&resultRank=specimen&x=49&y=22      

        ArrayList<ResultItem> searchResults = null;
        try {
          searchResults = getSearchResults(connection, searchParameters);
          //if (searchResults != null) A.log("getGoogleMapFunction() searchResults:" + searchResults.size());
        } catch (IOException e) {
            s_log.error("getGoogleMap() 1a e:" + e);                
        } catch (ServletException e) {
            s_log.error("getGoogleMap() 2a e:" + e);        
        } catch (SearchException e) {
            s_log.error("getGoogleMap() 3a e:" + e);        
        }
  
        return withMarks(getGoogleMap(searchResults, resultRank, output, title, connection), searchParameters, connection);
    }

    // This is a method called by ObjectMapDb. Used on museum pages.
    public Map getGoogleMap(Museum museum, String resultRank, String output, Connection connection) throws SQLException {
        String museumCode = museum.getCode();
        //A.log("getGoogleMapFunction() country:" + country + " adm1:" + adm1 + " resultRank:" + resultRank + " output:" + output);
        SearchParameters searchParameters = new SearchParameters();
        searchParameters.setFamily(Family.FORMICIDAE);
        searchParameters.setMuseumCode(museumCode);   
        //searchParameters.setSearchMethod("advancedSearch");
        searchParameters.setResultRank(resultRank);
        searchParameters.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);   // the numbers over the map: never red-flagged (D-NUM-6); withMarks marks them
        
        String title = "Map of ";
        if (museum != null) title += museum.toString();
        else title += museumCode;
        
        //http://localhost/antweb/advancedSearch.do?searchMethod=advancedSearch&advanced=true&collGroupOpen=none&specGroupOpen=none&geoGroupOpen=&typeGroupOpen=none&searchType=contains&name=&subfamilySearchType=contains&subfamily=&genusSearchType=contains&genus=&speciesSearchType=contains&species=&subspeciesSearchType=contains&subspecies=&bioregion=&country=&adm1=Ohio&adm2SearchType=contains&adm2=&localityNameSearchType=contains&localityName=&localityCodeSearchType=contains&localityCode=&habitatSearchType=contains&habitat=&elevationSearchType=greaterThanOrEqual&elevation=&methodSearchType=contains&method=&microhabitatSearchType=equals&microhabitat=&collectedBySearchType=equals&collectedBy=&collectionCodeSearchType=contains&collectionCode=&dateCollectedSearchType=greaterThanOrEqual&dateCollected=&specimenCodeSearchType=contains&specimenCode=&locatedAtSearchType=contains&locatedAt=&lifeStageSearchType=contains&lifeStage=&casteSearchType=contains&caste=&mediumSearchType=contains&medium=&specimenNotesSearchType=contains&specimenNotes=&dnaExtractionNotesSearchType=contains&dnaExtractionNotes=&ownedBySearchType=contains&ownedBy=&createdSearchType=equals&created=&groupName=&uploadId=0&type=&types=off&statusSet=all&images=off&resultRank=specimen&x=49&y=22      

        ArrayList<ResultItem> searchResults = null;
        try {
          searchResults = getSearchResults(connection, searchParameters);
          if (searchResults != null) s_log.debug("getGoogleMap() searchResults:" + searchResults.size());
        } catch (IOException e) {
            s_log.error("getGoogleMap() 1b e:" + e);                
        } catch (ServletException e) {
            s_log.error("getGoogleMap() 2b e:" + e);        
        } catch (SearchException e) {
            s_log.error("getGoogleMap() 3b e:" + e);        
        }
  
        return withMarks(getGoogleMap(searchResults, resultRank, output, title, connection), searchParameters, connection);
    }
    
    // This is a method called by ObjectMapDb. Used on group pages.
    public Map getGoogleMap(Group group, String resultRank, String output, Connection connection) throws SQLException {
        int groupId = group.getId();
        //A.log("getGoogleMap() groupId:" + groupId + " resultRank:" + resultRank + " output:" + output);
        SearchParameters searchParameters = new SearchParameters();
        searchParameters.setFamily(Family.FORMICIDAE);
        searchParameters.setGroupName(group.getName());
        //searchParameters.setGroupId(group.getId());
        searchParameters.setResultRank(resultRank);
        searchParameters.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);   // the numbers over the map: never red-flagged (D-NUM-6); withMarks marks them
        
        String title = "Map of ";
        if (group != null) title += group;

        ArrayList<ResultItem> searchResults = null;
        try {
          searchResults = getSearchResults(connection, searchParameters);
          //if (searchResults != null) A.log("getGoogleMap() searchResults:" + searchResults.size());
        } catch (IOException e) {
            s_log.error("getGoogleMap() 1c e:" + e);                
        } catch (ServletException e) {
            s_log.error("getGoogleMap() 2c e:" + e);        
        } catch (SearchException e) {
            s_log.error("getGoogleMap() 3c e:" + e);        
        }
  
        return withMarks(getGoogleMap(searchResults, resultRank, output, title, connection), searchParameters, connection);
    }
    
    /** The map of a place, museum or group with its red-flagged specimens and possible outliers marked (D-718). */
    private Map withMarks(Map map, SearchParameters searchParameters, Connection connection) {
        if (map == null) return null;
        try {
            map.addMarks(buildSearch(connection, searchParameters).mapMarks());
        } catch (Exception e) {   // the map stays, without marks
            s_log.error("withMarks() e:" + e);
        }
        return map;
    }

    private Map getGoogleMap(ArrayList<ResultItem> searchResults, String resultRank, String output, String title, Connection connection) {
        if (searchResults == null) {
          s_log.warn("getGoogleMap() null searchResults()");
          return null;
        }

		Map map = new MapResultsAction().getMap(searchResults, null, null, resultRank, output, title, connection);
		//if (title.contains("AFRC")) s_log.warn("getGoogleMap() title:" + title + " map.points.size:" + map.getPoints().size());
        return map;
    }
    
	public ArrayList<ResultItem> getSearchResults(HttpServletRequest request,
		SearchParameters searchParameters) throws SQLException, IOException, ServletException, SearchException {

		ArrayList<ResultItem> searchResults = null;

		Connection connection = null;
		String dbMethodName = DBUtil.getDbMethodName("AdvancedSearchAction.getSearchResults()");
		try {
			DataSource dataSource = getDataSource(request, "mediumConPool");
			connection = DBUtil.getConnection(dataSource, dbMethodName);

            searchResults = getSearchResults(connection, searchParameters);
            
        //} catch (SearchException e) {
		//	s_log.error("getSearchResults() 1 e:" + e);
		} catch (SQLException e) {
			s_log.error("getSearchResults() 2 e:" + e);
			throw e;
		} finally {
			DBUtil.close(connection, this, dbMethodName);
		}

		return searchResults;
    }

    /**
     * The rows of a search restricted to a choice of the switch Names (AdvancedSearch.restrictToNames: the Species
     * list and the Map of a search); namesCounts receives the numbers of the switch, which are of the whole search.
     * With a choice the names are counted first and the rows read are those of the choice. Without one the rows are
     * read as before and the names are counted afterwards, and only when the result is not cut at the limit of rows
     * (a search that large gets no switch until a choice is in its address: its count would slow every such page).
     * If the names cannot be counted the search is read whole, as before, and namesCounts stays empty: no switch.
     */
	public ArrayList<ResultItem> getSearchResults(HttpServletRequest request, SearchParameters searchParameters, String namesChoice,
		java.util.Map<String, Integer> namesCounts) throws SQLException, IOException, ServletException, SearchException {
		Connection connection = null;
		String dbMethodName = DBUtil.getDbMethodName("AdvancedSearchAction.getSearchResults() names");
		try {
			connection = DBUtil.getConnection(getDataSource(request, "mediumConPool"), dbMethodName);
			Date startTime = new Date();
			AdvancedSearch search = buildSearch(connection, searchParameters);
			String choice = CompareImages.namesChoice(namesChoice);
			if (choice != null) {
				try {
					namesCounts.putAll(search.restrictToNames(choice));
				} catch (SQLException e) {
					s_log.warn("getSearchResults() the names of the search are not counted, the search is read whole e:" + e);
					namesCounts.clear();
					search = buildSearch(connection, searchParameters);
				}
			}
			ArrayList<ResultItem> searchResults = search.getResults();
			if (choice == null && searchResults != null && !searchResults.isEmpty() && searchResults.size() < Math.min(SearchAction.NAMES_COUNT_MAX, SearchAction.getSpecimenSearchLimit())) {
				try {   // a search of its own: reading rows changed a criterion of the one above (AdvancedSearch.pagedWhere)
					namesCounts.putAll(buildSearch(connection, searchParameters).restrictToNames(null));
				} catch (SQLException | SearchException e) {
					s_log.warn("getSearchResults() the names of the search are not counted: no switch e:" + e);
					namesCounts.clear();
				}
			}
			QueryProfiler.profile("advSearch", startTime);
			return searchResults;
		} finally {
			DBUtil.close(connection, this, dbMethodName);
		}
	}

    // This version is used internally, for instance to create the geolocale maps. (Object_Maps table)
	public ArrayList<ResultItem> getSearchResults(Connection connection, SearchParameters searchParameters) 
		throws IOException, ServletException, SearchException, SQLException {
        // s_log.warn("getSearchResults()");		

        Date startTime = new Date();
		AdvancedSearch search = buildSearch(connection, searchParameters);
		ArrayList<ResultItem> searchResults = search.getResults();
		QueryProfiler.profile("advSearch", startTime);	 
		return searchResults;
	}

	/** The notes of a search's pasted lists (AdvancedSearch.listsNotFound); a failure here never fails the search. */
	public java.util.List<String> listsNotFound(AdvancedSearch search) {
		try {
			return search.listsNotFound();
		} catch (Exception e) {
			s_log.warn("listsNotFound() e:" + e);
			return new ArrayList<>();
		}
	}

	/** The same for a search that is not paged (results by species, genus, ...): its own short connection, and only
	 *  when a box holds a list (a line break or a comma), so other searches are not slowed. */
	public java.util.List<String> listsNotFound(HttpServletRequest request, SearchParameters searchParameters) {
		// a name list has a comma or a line break (one name has a space); a code list any separator
		String codes = searchParameters.getSpecimenCode() + "\u0000" + searchParameters.getCollectionCode() + "\u0000" + searchParameters.getLocalityCode();
		String name = searchParameters.getName();
		if (!(name != null && (name.matches("(?s).*[,\\r\\n].*") || GenericSearch.isNameList(name))) && !codes.trim().matches("(?s).*[,\\s].*")
			&& FormerPlaces.notes(AdvancedSearch.placeNames(searchParameters.getPlaces())).isEmpty()) return new ArrayList<>();   // a former place is named on the page (2026-12-14)
		Connection connection = null;
		String dbMethodName = DBUtil.getDbMethodName("AdvancedSearchAction.listsNotFound()");
		try {
			DataSource dataSource = getDataSource(request, "mediumConPool");
			connection = DBUtil.getConnection(dataSource, dbMethodName);
			return listsNotFound(tickedView(buildSearch(connection, searchParameters), request));
		} catch (Exception e) {
			s_log.warn("listsNotFound() e:" + e);
			return new ArrayList<>();
		} finally {
			DBUtil.close(connection, this, dbMethodName);
		}
	}

	/**
	 * The red-flagged specimens the search of a request leaves out, for the line "12 red-flagged specimens not shown:
	 * show them." of its result views (ResultCounts.redFlaggedNotShown, search/resultTop.jsp; Brian Fisher, 23 Dec
	 * 2026): AdvancedSearch.countRedFlaggedNotShown on its own short connection, one count with the search's own
	 * criteria. 0, without a connection, for a search that leaves none out (they are shown, a list of specimen codes,
	 * a link without the option); 0 when the count fails: the page then has no line, never an error.
	 */
	public int redFlaggedNotShown(HttpServletRequest request, SearchParameters searchParameters) {
		if (!org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE.equals(AdvancedSearch.redFlagOptionUsed(searchParameters.getRedFlagOption(),
			searchParameters.getSpecimenCode(), searchParameters.getSpecimenCodeSearchType()))) return 0;
		Connection connection = null;
		String dbMethodName = DBUtil.getDbMethodName("AdvancedSearchAction.redFlaggedNotShown()");
		try {
			DataSource dataSource = getDataSource(request, "mediumConPool");
			connection = DBUtil.getConnection(dataSource, dbMethodName);
			return tickedView(buildSearch(connection, searchParameters), request).countRedFlaggedNotShown();
		} catch (Exception e) {
			s_log.warn("redFlaggedNotShown() e:" + e);
			return 0;
		} finally {
			DBUtil.close(connection, this, dbMethodName);
		}
	}

	/**
	 * A view narrowed by ticks on the Species list (address parameter ticked=1, with the name criterion the search
	 * had before in allName and allSearchType): the search is told, so that a pasted list of codes reports as "not
	 * found" only what the whole search does not find (22 Dec 2026). From the request's own parameters.
	 */
	public static AdvancedSearch tickedView(AdvancedSearch search, HttpServletRequest request) {
		if ("1".equals(request.getParameter("ticked"))) search.setTickedView(request.getParameter("allName"), request.getParameter("allSearchType"));
		return search;
	}

	/** The search of the form's parameters, on this connection (also used by the paged specimen list). */
	public AdvancedSearch buildSearch(Connection connection, SearchParameters searchParameters) {
		AdvancedSearch search = new AdvancedSearch();
	    search.setFamily(searchParameters.getFamily().trim());
		search.setSubfamily(searchParameters.getSubfamily().trim());
		search.setName(searchParameters.getName().trim());
		search.setGenus(searchParameters.getGenus().trim());
		String hybrid = org.calacademy.antweb.util.HybridName.epithet(searchParameters.getSpecies());   // "invicta x richteri" (D-700)
		search.setSpecies(hybrid != null ? hybrid : searchParameters.getSpecies().trim());
		search.setSubspecies(searchParameters.getSubspecies().trim());
		search.setSpeciesSearchType(searchParameters.getSpeciesSearchType());
		search.setSubspeciesSearchType(searchParameters.getSubspeciesSearchType());
		search.setSearchType(searchParameters.getSearchType());
		search.setFamilySearchType(searchParameters.getFamilySearchType());
		search.setSubfamilySearchType(searchParameters.getSubfamilySearchType());
		search.setGenusSearchType(searchParameters.getGenusSearchType());
		search.setMethodSearchType(searchParameters.getMethodSearchType());
		search.setMicrohabitatSearchType(searchParameters.getMicrohabitatSearchType());
		search.setHabitatSearchType(searchParameters.getHabitatSearchType());
		search.setLocalityNameSearchType(searchParameters.getLocalityNameSearchType());
		search.setAdm2SearchType(searchParameters.getAdm2SearchType());
		search.setLocalityCodeSearchType(searchParameters.getLocalityCodeSearchType());
		search.setLocatedAtSearchType(searchParameters.getLocatedAtSearchType());
		search.setCollectionCodeSearchType(searchParameters.getCollectionCodeSearchType());
		search.setSpecimenCodeSearchType(searchParameters.getSpecimenCodeSearchType());
		search.setCollectedBySearchType(searchParameters.getCollectedBySearchType());
		search.setMuseumCodeSearchType(searchParameters.getMuseumCodeSearchType());
		search.setOwnedBySearchType(searchParameters.getOwnedBySearchType());
		search.setCasteSearchType(searchParameters.getCasteSearchType());
		search.setSubcasteSearchType(searchParameters.getSubcasteSearchType());			
		search.setLifeStageSearchType(searchParameters.getLifeStageSearchType());
		search.setMediumSearchType(searchParameters.getMediumSearchType());
		search.setSpecimenNotesSearchType(searchParameters.getSpecimenNotesSearchType());
		search.setDnaExtractionNotesSearchType(searchParameters.getDnaExtractionNotesSearchType());
		search.setConnection(connection);
		
		//A.log("getSearchResults imagesOnly:" + searchParameters.getImagesOnly());
		search.setImagesOnly(searchParameters.getImagesOnly());
		search.setRedFlagOption(searchParameters.getRedFlagOption());
		search.setCoordinates(searchParameters.getCoordinates());

		search.setTypes(searchParameters.getTypes());
		// A project's page links here with project= (the specimens of its species list, AdvancedSearch.projectCondition;
		// until 2026-12-21 the parameter was ignored and the link listed all of AntWeb). Only the request's own value.
		search.setListProject(searchParameters.getProject());
		search.setRegion(searchParameters.getRegion());
		search.setSubregion(searchParameters.getSubregion());

		//s_log.warn("getSearchResults() adm2:" + search.getAdm2());
		search.setCountry(searchParameters.getCountry());
		search.setBioregion(searchParameters.getBioregion());
		search.setAdm1(searchParameters.getAdm1());
		if (searchParameters.getAdm2() != null) {
			search.setAdm2(searchParameters.getAdm2().trim());
		} else {
			search.setAdm2("");
		}
		search.setLocatedAt(searchParameters.getLocatedAt());
		search.setTypeDesignation(searchParameters.getTypeDesignation());
		search.setTypeOf(searchParameters.getTypeOf());
		search.setTypeCategory(searchParameters.getTypeCategory());
		if (searchParameters.getLocalityName() != null) {
		  search.setLocalityName(searchParameters.getLocalityName().trim());
		} else { 
		  search.setLocalityName(""); 
		}
		search.setPlaces(searchParameters.getPlaces());
		if (searchParameters.getLocalityCode() != null) {
		  search.setLocalityCode(searchParameters.getLocalityCode().trim());
		} else { search.setLocalityCode(""); }
		if (searchParameters.getCollectionCode() != null) {
		  search.setCollectionCode(searchParameters.getCollectionCode().trim());
		} else { search.setCollectionCode(""); }
		if (searchParameters.getSpecimenCode() != null) {
		  search.setSpecimenCode(searchParameters.getSpecimenCode().trim());
		} else { search.setSpecimenCode(""); }
		search.setHabitat(searchParameters.getHabitat());
		search.setMicrohabitat(searchParameters.getMicrohabitat());
		search.setMethod(searchParameters.getMethod());
		search.setOwnedBy(searchParameters.getOwnedBy());
		if (searchParameters.getCollectedBy() != null) {
		  search.setCollectedBy(searchParameters.getCollectedBy().trim());
		} else { search.setCollectedBy(""); }
		search.setMuseumCode(searchParameters.getMuseumCode());
		search.setCaste(searchParameters.getCaste());
		search.setSubcaste(searchParameters.getSubcaste());
		//s_log.warn("getSubcaste() caste:" + searchParameters.getCaste() + " subcaste:" + searchParameters.getSubcaste());
		search.setLifeStage(searchParameters.getLifeStage());
		search.setMedium(searchParameters.getMedium());
		search.setSpecimenNotes(searchParameters.getSpecimenNotes());
		search.setDnaExtractionNotes(searchParameters.getDnaExtractionNotes());
		//s_log.warn("getSearchResults() elevationSearchType:" + searchParameters.getElevationSearchType());
		
		search.setElevation(searchParameters.getElevation());
		search.setElevationSearchType(searchParameters.getElevationSearchType());
		search.setDateCollected(searchParameters.getDateCollected());

		//A.log("getSearchResults() dateCollected:" + searchParameters.getDateCollected() + " searchType:" + searchParameters.getDateCollectedSearchType());

		search.setDateCollectedSearchType(searchParameters.getDateCollectedSearchType());

		search.setValidNames(searchParameters.getValidNames());
		search.setStatusSet(searchParameters.getStatusSet());

		search.setCreated(searchParameters.getCreated());
		search.setCreatedSearchType(searchParameters.getCreatedSearchType());

		search.setGroupName(searchParameters.getGroupName());
		//A.log("getSearchResults() groupName:" + searchParameters.getGroupName());
		
		search.setUploadId(searchParameters.getUploadId());
        search.setIsIgnoreInsufficientCriteria(searchParameters.isIgnoreInsufficientCriteria());
		//A.log("getSearchResults() ignore:" + search.isIgnoreInsufficientCriteria() + " paramIgnore:" + searchParameters.isIgnoreInsufficientCriteria());

		return search;
	}
}
