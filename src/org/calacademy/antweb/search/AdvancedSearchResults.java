package org.calacademy.antweb.search;

import org.calacademy.antweb.*;

import java.io.*;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.Set;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.PlaceTotals;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;
    
/**
 * The results of an advanced search, kept in the visitor's session as advancedSearchResults (SearchAction): the
 * specimen rows (ResultItem), the "Images only" and "Types only" filters, the subfamily, genus and species lists of
 * a search by taxon (names not identified to genus left out of the species list, B54), sortBy for a session list
 * and specimenViewQuery for the "not identified to genus" link. Read by the results pages, Map, Compare, Field
 * Guide and the download (getSearchList.do); subclass Collection (collection pages). Docs: docs/flows/search.md.
 * Tests: test/org/calacademy/antweb/search/SearchSpeciesListTest.java, tests/e2e/test_numbers_search.py.
 */
public class AdvancedSearchResults extends GenericSearchResults
	implements Serializable {

    private static final Log s_log = LogFactory.getLog(AdvancedSearchResults.class);

	public void setResultsWithFilters(ArrayList<String> filters) {

		removeNullCodes();
		ArrayList<ResultItem> tempSet = rset;
        for (String filter : filters) {
			tempSet = filter(tempSet, filter);
        }
		rset = tempSet;
		removeNullCodes();
		setResults();
	}

	// The genera and subfamilies of the WHOLE search, when it has more specimens than these results hold
	// (SearchAction.getSpecimenSearchLimit; TaxonTable.Whole.taxa, 24 Dec 2026): the lists by genus and subfamily are
	// made of these and of the specimens held, so no genus of the search is missing. Never specimens: not in
	// getResults(), not counted.
	private java.util.List<ResultItem> taxaOfSearch = new ArrayList<>();

	public void setTaxaOfSearch(java.util.List<ResultItem> taxa) {
		taxaOfSearch = taxa == null ? new ArrayList<>() : new ArrayList<>(taxa);
		// the status a row shows: its genus row's (a subfamily that is listed is a valid one)
		for (ResultItem item : taxaOfSearch) {
			if (item == null || item.getStatus() != null) continue;
			boolean isGenus = item.getGenus() != null && !item.getGenus().trim().isEmpty();
			item.setStatus(isGenus ? genusStatusShown(item) : Status.VALID);
		}
	}

	/** The rows the lists by genus and subfamily are read from: the specimens held, then the taxa of the whole
	 *  search, so that each genus is shown by its own row (its name, its genus row's status). */
	private java.util.List<ResultItem> rowsForTaxa() {
		if (taxaOfSearch.isEmpty()) return getResults();
		java.util.List<ResultItem> rows = new ArrayList<>(getResults());
		rows.addAll(taxaOfSearch);
		return rows;
	}

	public ArrayList<ResultItem> getSubfamilyList() {
		
		ArrayList<ResultItem> subfamilyList = new ArrayList<>();
		HashMap<String, ResultItem> subfamilyHash = new HashMap<>();
		
        for (ResultItem thisItem : rowsForTaxa()) {
            String subfamily = thisItem.getSubfamily();
            if (Subfamily.isValidAntSubfamily(subfamily)) {
    			subfamilyHash.put(subfamily, thisItem);
	        }
		}
		Set<String> keys = subfamilyHash.keySet();
        for (String thisKey : keys) {
			ResultItem thisItem = subfamilyHash.get(thisKey);
			subfamilyList.add(thisItem);
		}
		subfamilyList.sort((o1, o2) -> o1.getFullName().compareToIgnoreCase(o2.getFullName()));
		return subfamilyList;
	}
	
	/**
	 * The status of a genus as AntWeb holds it (its genus row), for the list by genus of a search (Brian Fisher, 23
	 * Dec 2026, the audit rows, item 3: "count valid genera and morphogenera only. Unrecognized genera are shown
	 * apart, never hidden."). null: AntWeb has no genus of that name.
	 */
	public interface GenusStatus {
		String of(String subfamily, String genus);
	}

	/** From the names AntWeb keeps in memory (TaxonMgr): the genus row of the subfamily and genus, else the genus of
	 *  that name. While the names are not loaded (a server starting) every genus is taken as valid: nothing is set
	 *  apart on a guess. */
	static final GenusStatus GENUS_ROWS = (subfamily, genus) -> {
		if (!TaxonMgr.isPopulated()) return Status.VALID;
		String s = subfamily == null ? "" : subfamily.trim().toLowerCase(), g = genus == null ? "" : genus.trim().toLowerCase();
		Genus row = TaxonMgr.getGenus(s + g);
		if (row == null) row = TaxonMgr.getGenusFromName(g);
		return row == null ? null : row.getStatus();
	};

	private static GenusStatus genusStatus = GENUS_ROWS;

	/** Another source of genus statuses (tests); null: the names in memory. Returns the one in use before. */
	public static GenusStatus setGenusStatus(GenusStatus source) {
		GenusStatus before = genusStatus;
		genusStatus = source == null ? GENUS_ROWS : source;
		return before;
	}

	/**
	 * A genus that counts: its specimen is identified to genus by the one rule (IdentificationLevel: no placeholder,
	 * an ant) and its genus row is a valid genus or a morphogenus (definitions D-NAM-8, PlaceTotals.isCountedGenus:
	 * "Genera = valid genera + morphogenera").
	 */
	private static boolean countedGenus(ResultItem item) {
		String subfamily = item.getSubfamily() == null ? "" : item.getSubfamily().trim().toLowerCase();
		String genus = item.getGenus() == null ? "" : item.getGenus().trim().toLowerCase();
		return PlaceTotals.isCountedGenus(genusStatus.of(item.getSubfamily(), item.getGenus()), subfamily + genus, genus);
	}

	/** The genera of the search: valid genera and morphogenera only (the audit rows of 23 Dec 2026; it listed every
	 *  genus value, a name AntCat does not know too). The others are shown apart: getGenusListApart. */
	public ArrayList<ResultItem> getGenusList() {
		return genera(true);
	}

	/**
	 * The genus names of the search's ants that are not genera (AntCat does not know them, or calls them a synonym,
	 * unavailable ...), by name: shown apart under the genera, never hidden, never counted as genera. Not the
	 * placeholders ("(myrmicinae)": unidentified material) and not the genera of other families (not ants).
	 */
	public ArrayList<ResultItem> getGenusListApart() {
		return genera(false);
	}

	/** The status the page shows for a genus name shown apart: its genus row's, or "unrecognized" when AntWeb has
	 *  no genus of that name. */
	public String genusStatusShown(ResultItem item) {
		String status = genusStatus.of(item.getSubfamily(), item.getGenus());
		return status == null || status.trim().isEmpty() ? Status.UNRECOGNIZED : status;
	}

	/** The status of a subfamily as AntWeb holds it (its subfamily row); null: AntWeb has no such subfamily. While
	 *  the names are not loaded (a server starting) every subfamily is taken as valid. */
	static final java.util.function.Function<String, String> SUBFAMILY_ROWS = subfamily -> {
		if (!TaxonMgr.isPopulated()) return Status.VALID;
		Subfamily row = TaxonMgr.getSubfamily(subfamily == null ? "" : subfamily.trim().toLowerCase());
		return row == null ? null : row.getStatus();
	};

	private static java.util.function.Function<String, String> subfamilyStatus = SUBFAMILY_ROWS;

	/** Another source of subfamily statuses (tests); null: the names in memory. Returns the one in use before. */
	public static java.util.function.Function<String, String> setSubfamilyStatus(java.util.function.Function<String, String> source) {
		java.util.function.Function<String, String> before = subfamilyStatus;
		subfamilyStatus = source == null ? SUBFAMILY_ROWS : source;
		return before;
	}

	/**
	 * The status whose icon a row of the list shows (Brian Fisher, 24 Dec 2026; definitions D-NAM-1: a valid name is
	 * one AntCat calls valid, shown by every status icon). A row of a list by genus or by subfamily is one specimen
	 * of that genus or subfamily, and the icon showed that specimen's status: Camponotus with the red icon of an
	 * unrecognized species name, Tetramorium with the "M" of a morphospecies. By genus: the genus's own status; by
	 * subfamily: the subfamily's own; "unrecognized" when AntWeb has no such genus or subfamily. By species: the
	 * row's own.
	 */
	public String rowStatusShown(ResultItem item, String resultRank) {
		if (item == null) return null;
		if ("genus".equals(resultRank)) return genusStatusShown(item);
		if ("subfamily".equals(resultRank)) {
			String status = subfamilyStatus.apply(item.getSubfamily() == null ? "" : item.getSubfamily().trim().toLowerCase());
			return status == null || status.trim().isEmpty() ? Status.UNRECOGNIZED : status;
		}
		return item.getStatus();
	}

	/** Every genus name shown apart is unrecognized (the heading and the count line then say "unrecognized"). */
	public boolean allGeneraApartUnrecognized() {
		for (ResultItem item : getGenusListApart()) if (!Status.UNRECOGNIZED.equals(genusStatusShown(item))) return false;
		return true;
	}

	private ArrayList<ResultItem> genera(boolean counted) {
		
		ArrayList<ResultItem> genusList = new ArrayList<>();
		HashMap<String, ResultItem> genusHash = new HashMap<>();
		
		Iterator<ResultItem> resIter = rowsForTaxa().iterator();
		
		ResultItem thisItem;
		while (resIter.hasNext()) {
			thisItem = resIter.next();
			// "A placeholder such as "(myrmicinae)" in the genus field never counts as a genus." (23 Dec 2026)
			if (!IdentificationLevel.of(thisItem).countsAsGenus()) continue;
			if (countedGenus(thisItem) != counted) continue;
			genusHash.put(thisItem.getGenus(), thisItem);
		}
		Set<String> keys = genusHash.keySet();
		Iterator<String> keyIter = keys.iterator();
		String thisKey;
		while (keyIter.hasNext()) {
			thisKey = keyIter.next();
			thisItem = genusHash.get(thisKey);
			genusList.add(thisItem);
		}
		genusList.sort((o1, o2) -> o1.getFullName().compareToIgnoreCase(o2.getFullName()));
		return genusList;
	}
	 
	public ArrayList<ResultItem> getSpeciesList() {
		return names(true);
	}

	/**
	 * Every name of the search's specimens that is identified to genus, "(indet)" names and names AntCat calls
	 * unidentifiable or unrecognized included: the list as it was until 23 Dec 2026 (B54). Kept for the curators'
	 * Species List Tool (SpeciesListToolAction), which is not a result view of a search and was not changed with them.
	 */
	public ArrayList<ResultItem> getNameList() {
		return names(false);
	}

	private ArrayList<ResultItem> names(boolean speciesOnly) {
		
		ArrayList<ResultItem> specList = new ArrayList<>();
		HashMap<String, ResultItem> specHash = new HashMap<>();
		
		Iterator<ResultItem> resIter = results.iterator();
		
		// Go through all of the results (specimens) and put the species fullName/resultItem in specHash
		ResultItem thisItem;
		while (resIter.hasNext()) {
			thisItem = resIter.next();
            // B54 (Brian Fisher, 2026-10-22): a name not identified to genus is not a species; its specimens stay in
            // the search (and in its specimen total), they are counted by getSpecimensNotIdentifiedToGenus().
            if (speciesOnly ? !countsAsSpecies(thisItem) : thisItem == null || !PlaceTotals.isIdentifiedToGenus(thisItem.getGenus())) continue;
            String fullName = thisItem.getFullName();	
			specHash.put(fullName,thisItem);
		}

        // Add one resultItem per species fullName to the specList.
		Set<String> keys = specHash.keySet();
		Iterator<String> keyIter = keys.iterator();
		String thisKey;
		while (keyIter.hasNext()) {
			thisKey = keyIter.next();
			thisItem = specHash.get(thisKey);
			specList.add(thisItem);
		}
        // Sort it
		specList.sort((o1, o2) -> o1.getFullName().compareToIgnoreCase(o2.getFullName()));

        s_log.debug("getSpeciesList() specList.size():" + specList.size() + " from " + results.size());
		return specList;
	}


	/**
	 * B54, 2026-10-27: the species list of a search by species (and of its Compare, Map and field guide, which keep
	 * this list in the session as taxonList and choose from it by index) leaves out names not identified to genus,
	 * the rule of the place pages (PlaceTotals.isIdentifiedToGenus).
	 * Since 23 Dec 2026 (Brian Fisher, the general rule of taxonomic counts, site-wide): a species is a name
	 * identified to species, named or morphospecies (IdentificationLevel). "(indet)" names, names identified only to
	 * subfamily or family and names AntCat calls unidentifiable or unrecognized are not species: they are not in
	 * the list or its count, and are shown apart under it (SearchTally: Unidentified material).
	 */
	public static boolean countsAsSpecies(ResultItem item) {
		return item != null && IdentificationLevel.of(item).countsAsSpecies();
	}

	/** The specimens of the search whose name is not identified to genus (not counted as species, B54). */
	public int getSpecimensNotIdentifiedToGenus() {
		int count = 0;
		if (results == null) return 0;
		for (ResultItem item : results) {
			if (item != null && !countsAsSpecies(item)) ++count;
		}
		return count;
	}

	/**
	 * The query string of the same search listed by specimen (B54: the link of "N specimens not identified to genus").
	 * params: the request parameters of the search; the form tokens, resultRank, output and page are dropped.
	 */
	public static String specimenViewQuery(java.util.Map<String, String[]> params) {
		StringBuilder q = new StringBuilder();
		if (params != null) {
			java.util.TreeMap<String, String[]> sorted = new java.util.TreeMap<>(params);
			for (java.util.Map.Entry<String, String[]> e : sorted.entrySet()) {
				String key = e.getKey();
				if (key == null || key.isEmpty()) continue;
				if ("resultRank".equals(key) || "output".equals(key) || "page".equals(key)
					|| Csrf.PARAM.equals(key) || key.startsWith("org.apache.struts.")) continue;
				if (e.getValue() == null) continue;
				for (String v : e.getValue()) {
					if (q.length() > 0) q.append('&');
					q.append(java.net.URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8)).append('=')
					 .append(java.net.URLEncoder.encode(v == null ? "" : v, java.nio.charset.StandardCharsets.UTF_8));
				}
			}
		}
		if (q.length() > 0) q.append('&');
		q.append("resultRank=specimen");
		return q.toString();
	}

	public static int s_count = 0;
	public static String s_fieldName;
	public static String a1 = "";
	public static String a2 = "";

	// This is for debugging. Might as well just call CompareUtil.compareString();
	static Integer compareVals(String a1, String a2) {
		++s_count;

		int returnVal = CompareUtil.compareString(a1, a2);

		s_log.debug("compareVals() fieldname:" + s_fieldName + " returnVal:" + returnVal + " a1:" + a1 + " a2:" + a2 + " count:" + s_count);

		return returnVal;
	}

	public void sortBy(String fieldName) {
		sortBy(fieldName, "up");
	}

	public void sortBy(String fieldName, String sortOrder) {  // sortOrder is up or down.

      //if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace();

      s_count = 0;
      s_fieldName = fieldName;
      s_log.debug("sortBy() fieldName:" + fieldName + " sortOrder:" + sortOrder);

      try {
		  switch (fieldName) {
			  case "code":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  return CompareUtil.compareString(o1.getCode(), o2.getCode());
				  });
				  break;
			  case "country":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  return CompareUtil.compareString(o1.getCountry(), o2.getCountry());
				  });
				  break;
			  case "images":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  // 2nd one first because reverse order
					  return CompareUtil.compareIntNoZero(o2.getImageCount(), o1.getImageCount());
				  });
				  break;
			  case "location":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  return compareVals(o1.getLocalityString(), o2.getLocalityString());
				  });
				  break;
			  case "type":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  // 2nd one first because reverse order (local values: the static a1, a2 were shared by every request)
					  return compareVals(o2.getType(), o1.getType());
				  });

				  // caste atually sorts by caste+subcaste
				  break;
			  case "caste":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  ResultItem resultItemO1 = o1;
					  ResultItem resultItemO2 = o2;
					  String casteSubcasteO1 = resultItemO1.getCaste() + resultItemO1.getSubcaste();
					  String casteSubcasteO2 = resultItemO2.getCaste() + resultItemO2.getSubcaste();  // was O1's subcaste
					  // 2nd one first because reverse order
					  return CompareUtil.compareString(casteSubcasteO2, casteSubcasteO1);
				  });
				  break;
			  case "lifestage":
				  s_fieldName = "lifeStage";
				  results.sort((o1, o2) -> {
					  //A.log("compare(lifestage) o1:" + o1 + " o2:" + o2);
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  // 2nd one first because reverse order
					  return CompareUtil.compareString(o2.getLifeStage(), o1.getLifeStage());
				  });
				  break;
			  case "medium":
				  results.sort((o1, o2) -> {
					  if ("down".equals(sortOrder)) {
						  ResultItem t = o1;
						  o1 = o2;
						  o2 = t;
					  }
					  a1 = o1.getMedium();
					  a2 = o2.getMedium();

					  return compareVals(a1, a2);
				  });
				  break;
			  case "specimennotes":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareString(((ResultItem) o2).getSpecimenNotes(), ((ResultItem) o1).getSpecimenNotes());
					  }
				  });
				  break;
			  case "taxonname":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getFullName(), ((ResultItem) o2).getFullName());
					  }
				  });
				  break;
			  case "ownedby":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getOwnedBy(), ((ResultItem) o2).getOwnedBy());
					  }
				  });
				  break;
			  case "habitat":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareString(((ResultItem) o2).getHabitat(), ((ResultItem) o1).getHabitat());
					  }
				  });
				  break;
			  case "microhabitat":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareString(((ResultItem) o2).getMicrohabitat(), ((ResultItem) o1).getMicrohabitat());
					  }
				  });
				  break;
			  case "collectedby":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getCollectedBy(), ((ResultItem) o2).getCollectedBy());
					  }
				  });
				  break;
			  case "museumCode":
			  case "museum":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getMuseumCode(), ((ResultItem) o2).getMuseumCode());
					  }
				  });
				  break;
			  case "method":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getMethod(), ((ResultItem) o2).getMethod());
					  }
				  });
				  break;
			  case "dna":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareString(((ResultItem) o2).getDnaExtractionNotes(), ((ResultItem) o1).getDnaExtractionNotes());
					  }
				  });
				  break;
			  case "determinedby":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getDeterminedBy(), ((ResultItem) o2).getDeterminedBy());
					  }
				  });
				  break;
			  case "databy":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getGroupName(), ((ResultItem) o2).getGroupName());
					  }
				  });
				  break;
			  case "datecollected":    // These could be backwards to sort backwards
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareStringDesc(((ResultItem) o1).getDateCollectedStart(), ((ResultItem) o2).getDateCollectedStart());
					  }
				  });
				  break;
			  case "collection":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareString(((ResultItem) o1).getCollectionCode(), ((ResultItem) o2).getCollectionCode());
					  }
				  });
				  break;
			  case "elevation":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareIntString(((ResultItem) o2).getElevation(), ((ResultItem) o1).getElevation());
					  }
				  });
				  break;
			  case "latitude":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareFloat(((ResultItem) o2).getDecimalLatitude(), ((ResultItem) o1).getDecimalLatitude());
					  }
				  });
				  break;
			  case "longitude":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  // 2nd one first because reverse order.
						  return CompareUtil.compareFloat(((ResultItem) o2).getDecimalLongitude(), ((ResultItem) o1).getDecimalLongitude());
					  }
				  });
				  break;
			  case "created":    // These could be backwards to sort backwards
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareStringDesc(((ResultItem) o1).getCreated(), ((ResultItem) o2).getCreated());
					  }
				  });
				  break;
			  case "uploadid":
				  results.sort(new Comparator() {
					  public int compare(Object o1, Object o2) {
						  if ("down".equals(sortOrder)) {
							  Object t = o1;
							  o1 = o2;
							  o2 = t;
						  }
						  return CompareUtil.compareInt(((ResultItem) o1).getUploadId(), ((ResultItem) o2).getUploadId());
					  }
				  });
				  break;
		  }
	  } catch (IllegalArgumentException e) {
		  s_log.warn("sortBy() fieldName:" + s_fieldName + " count:" + s_count + " a1:" + a1 + " a2:" + a2 + " e:" + e);
		  s_count = 0;
	  }
	}
}

