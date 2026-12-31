<%-- The images of a taxon's children on images.do (static include of imagePage-body.jsp): the imaged count header
     in the words of the status choice, the counts of the lower ranks, the images-from-anywhere note, the subgenus,
     status, view and caste choices, page tools, the names with no image (unImagedTaxa.jsp) and one cell per child
     (taxonChildImageSet.jsp), sorted by orderBy; on a species seen in a place the place's specimens come first.
     Reads the request attributes imagesPlaceCodes, imagesFromPhrase and imagesPlaceOnly (BrowseAction). Docs:
     docs/flows/taxon-pages.md, docs/numbers.md rows 54 to 57. Tests: tests/e2e/test_images_anywhere.py,
     test_numbers_images.py, test_status_choice.py. --%><!-- taxonChildImages.jsp -->

<%
	ArrayList<Taxon> childrenList = taxon.getChildren();

    //AntwebUtil.log(childrenList.toString());
    int totalImaged = taxon.getImagedChildrenCount();
    String optionalCaste = "";
    String tCaste = Caste.getDisplayCaste(request);
    if (!Caste.DEFAULT.equals(tCaste)) optionalCaste = " <font color=red>(" + Html.esc(Formatter.initCap(tCaste)) + " images)</font>";
    // Brian Fisher, 2026-10-30: the header names the status choice in the words of the list's header, as the images view
    // of a place's list (StatusSet.imagedHeading): "3 Valid species imaged (out of 5 valid species)", "4 Species imaged
    // (out of 6 valid species and morphospecies)"; until then "N Species Imaged (M total)". A species or subspecies lists
    // its specimens: no status words ("12 Specimens imaged (out of 20 specimens)"). data-imaged and data-total carry the
    // two numbers (as on taxonomicPage.do?images=true).
    int childTotal = taxon.getChildrenCount();
    String childChoice = taxon.isSpeciesOrSubspecies() ? null : taxon.getStatusSetStr();
    // All specimen names (27 Dec 2026): "Dolichoderus (indet)" was counted as a species ("192 Species imaged (out of 274
    // species)", 191 and 273 species): only species count (D-NUM-5), the other names are said after them, as on the list.
    String imagedAlsoListed = "";
    int headImaged = totalImaged, headTotal = childTotal;   // the header only: the pages of pictures keep every name
    boolean headSaysOtherNames = taxon.getChildren() != null && org.calacademy.antweb.home.PlaceNameGroups.headsAllNames(childChoice, taxon.getNextRank(), overview == null ? null : overview.getName());
    if (headSaysOtherNames) {
        ArrayList<Taxon> imagedNames = new ArrayList<Taxon>();
        for (Taxon c : new ArrayList<Taxon>(taxon.getChildren())) if (Taxon.isImagedChild(c)) imagedNames.add(c);
        org.calacademy.antweb.home.PlaceNameGroups.Tally listedNames = org.calacademy.antweb.home.PlaceNameGroups.tally(taxon.getChildren());
        org.calacademy.antweb.home.PlaceNameGroups.Tally imagedTally = org.calacademy.antweb.home.PlaceNameGroups.tally(imagedNames);
        headImaged = imagedTally.species;
        headTotal = listedNames.species;
        imagedAlsoListed = imagedTally.notSpeciesText();   // of the names with an image: those without are said by the line under it
    }
    String childImagedHeading = Html.esc(StatusSet.imagedHeading(childChoice, headImaged, headTotal, taxon.getNextRank(),
        Rank.getSingularRank(taxon.getNextRank()), overview == null ? null : overview.getName(), StatusSet.fossilSubfamilies(request)));
%>

<div id="totals_and_tools_container">
    <div id="totals_and_tools" class="images_head">
        <h2 class="display_count" data-imaged="<%= headImaged %>" data-total="<%= headTotal %>"><%= childImagedHeading %><% if (!imagedAlsoListed.isEmpty()) { %> <span id="imaged_also_listed">&middot; also listed: <%= Html.esc(imagedAlsoListed) %></span><% } %><%= optionalCaste %></h2> 

        <span id="sub_taxon">
            <ul>
            <% TaxonSet taxonSet = taxon.getTaxonSet(); %>
                <% for (int subLevel = 2; subLevel <= 4; subLevel++) {   // no empty items: each took its gap (D-723)
                     String subText = taxonSet.getNextSubtaxon(subLevel);
                     if (subText != null && !subText.isBlank()) { %>
                <li><%= subText %></li>
                <%   }
                   } %>
                <% // 2026-12-21: these counts do not follow the view (TaxonPages.subCountsNote)
                   String subCountsNote = taxonSet.getSubtaxonCount(2) > 0 ? TaxonPages.subCountsNote(taxon.getRank()) : "";
                   if (!subCountsNote.isEmpty()) { %>
                <li id="sub_taxon_note" style="color:#555; font-weight:normal;"><%= subCountsNote %></li>
                <% } %>
                <%
                  // 2026-10-27 (Brian Fisher): a species' images come from anywhere in AntWeb; the place's specimens
                  // first. The old links to the global set (global=true) and back are replaced by
                  // placeOnly=true (BrowseAction, ImagesAnywhere).
                  Boolean imagesPlaceOnlyAttr = (Boolean) request.getAttribute("imagesPlaceOnly");
                  String imagesFrom = (String) request.getAttribute("imagesFromPhrase");
                  if (imagesPlaceOnlyAttr != null && imagesFrom != null) {
                     if (imagesPlaceOnlyAttr) { %>
                       <li><a class="images_anywhere" href="<%= org.calacademy.antweb.util.Html.escAttr(HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, ImagesAnywhere.PLACE_ONLY), "imgPage")) %>">All images of this <%= Html.esc(taxon.getRank()) %> in AntWeb</a></li>
                  <% } else { %>
                       <li><a class="images_place_only" href="<%= org.calacademy.antweb.util.Html.escAttr(HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, ImagesAnywhere.PLACE_ONLY), "imgPage") + "&" + ImagesAnywhere.PLACE_ONLY + "=true") %>">Only specimens <%= Html.esc(imagesFrom) %></a></li>
                <%   }
                  } %>

            </ul>
        </span>        
        
<%
		  if (true || !(taxon instanceof Subspecies) && !(taxon instanceof Species)) { 
		    // Mod Jan 17 2019. Don't know why we were omitting for species. See email thread: images not showing up on species page
              //A.log("taxonChildImages taxon:" + taxon.getClass()); 
              String statusSet = taxon.getStatusSetStr();
              String statusSetSize = taxon.getStatusSetSize();
              //A.log("taxonChildImages.jsp statusSetStr:" + statusSet + " statusSetSize:" + statusSetSize);            
              %>           

	          <%@ include file="/common/subgeneraDisplay.jsp" %>

	          <%@ include file="/common/statusesDisplay.jsp" %>
 	   <% }

          String browserParams = taxon.getBrowserParams();
          String imagesTrueStr = "";  %>
        <%@ include file="/common/imageViewsDisplay.jsp" %>

  	    <%@ include file="/common/casteViewsDisplay.jsp" %>
<%
          // Fourth image (Brian Fisher, 2026-12-26: the choice of place pages, D-524, on a taxon's Images tab too): Label,
          // Map of specimen, and Map of species (a genus page) or Map of genus (a subfamily page).
          String fourthRows = ImageRowMaps.rowsOf(taxon.getRank());
          if (fourthRows != null) {
            String fourthWhere = ImageRowMaps.placeCondition(overview == null ? null : overview.getSearchCriteria()) == null ? "in all of AntWeb" : "here";
            String fourthShown = request.getAttribute("rowMapsBusy") != null ? ImageRowMaps.LABEL : ImageRowMaps.shownOnTaxon(taxon.getRank(), thumb_choice, request.getParameter(ImageRowMaps.FOURTH)); %>
        <%@ include file="/common/fourthImageSwitch.jsp" %>
<%          // a museum's or project's page: its maps are not of the museum or project (no such field in the query)
            if (ImageRowMaps.MAP.equals(fourthShown) && request.getAttribute("rowMapsAnywhere") != null && overview != null && !Project.ALLANTWEBANTS.equals(overview.getName())) { %>
        <p id="row_maps_anywhere" style="clear:both; margin:4px 0; font-size:13px; color:#555;">The maps show every specimen in AntWeb, not only those of <%= Html.esc(overview.getTitle()) %>.</p>
<%          } %>
<%        } %>
        <%@ include file="/common/pickSwitch.jsp" %>
        
        <%@include file="/common/pageToolLinks.jsp" %>
        <%@ include file="/common/data_download_overlay.jsp" %>
        
        <!--/div the thumb_togle -->
        <div class="clear"></div>

<%

    //A.log("taxonChildImages");
	if (childrenList != null) { 
	
        String orderBy = request.getParameter("orderBy");
        Taxon.sortTaxa(orderBy, childrenList, overview);
        java.util.Set<String> ruleImaged = null;   // unImagedTaxa.jsp: the children shown without an image (no rule names here)
	
	%>	
	<% String unImagedChoice = childChoice; %>
	<%@ include file="/unImagedTaxa.jsp" %>       
 <% } %>

    </div>
</div> <!-- totals_and_tools_container -->

<%-- The comparison form is closed at once; its fields point to it with form="getComparison".
     It must not wrap the images: the Pick and Unpick buttons are small POST forms of their own,
     and a form inside a form is dropped by the browser, so the first button submitted this form. --%>
<form id="getComparison" action="<%= AntwebProps.getDomainApp() %>/getComparison.do"></form>

<div id="page_data">
    <div id="domain" style="display:none;"><%= AntwebProps.getDomainApp() %></div>
<% if (request.getAttribute("rowMapsBusy") != null) {   // BrowseAction.setRowMaps: too many such maps at once %>
<p id="row_maps_busy" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;">The maps cannot be made at the moment, so the labels are shown. Please reload the page in a minute.</p>
<% } %>
<% if (request.getAttribute("rowMapsJson") != null) { %>
<p id="row_maps_notice" style="display:none; clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"></p>
<% } %>
<%  // The Fossil view above species rank (2026-12-21): the names are those with fossil species, but each picture is the
    // name's usual one (the family's Images tab in the Fossil view showed living ants without a word).
    if (!taxon.isSpeciesOrSubspecies() && !Rank.GENUS.equals(taxon.getRank()) && StatusSet.LIST_FOSSIL.equals(taxon.getStatusSetStr())) { %>
    <p id="fossil_view_note" style="margin:6px 0; color:#555;">Fossil view: the names listed are those with fossil species. Each picture is the name's usual picture in AntWeb and may show a living ant.</p>
<%  } %>
<%
    // 2026-10-27 (images from anywhere): say where the images come from.
    java.util.Set<String> imagesPlaceCodes = (java.util.Set<String>) request.getAttribute("imagesPlaceCodes");
    Boolean imagesPlaceOnlyNote = (Boolean) request.getAttribute("imagesPlaceOnly");
    String imagesFromNote = (String) request.getAttribute("imagesFromPhrase");
    if (imagesPlaceOnlyNote != null && imagesFromNote != null) {
      if (imagesPlaceOnlyNote) { %>
    <p class="images_place_note" data-place-only="true">Only specimens <%= Html.esc(imagesFromNote) %> are shown.</p>
   <% } else if (imagesPlaceCodes != null) {
        // Imaged = an image of the ant (ImageCounts; labels apart, as in every count). 2026-11-14 (Brian Fisher): a
        // specimen of the place with label images only is shown too, after the imaged ones, and said here.
        int placeImaged = 0;
        int placeLabelOnly = 0;
        if (childrenList != null) {
          for (Taxon c : childrenList) {
            if (!(c instanceof Specimen) || !ImagesAnywhere.isFromPlace(((Specimen) c).getCode(), imagesPlaceCodes)) continue;
            if (ImagesAnywhere.hasAntImage(c)) ++placeImaged;
            else if (ImagesAnywhere.isLabelOnly(c)) ++placeLabelOnly;
          }
        }
        String labelOnlyNote = placeLabelOnly == 0 ? "" : " " + (placeLabelOnly == 1 ? "1 specimen" : placeLabelOnly + " specimens")
            + " " + Html.esc(imagesFromNote) + " with label images only " + (placeImaged == 0 ? (placeLabelOnly == 1 ? "comes first" : "come first") : (placeLabelOnly == 1 ? "follows" : "follow"))
            + ", marked \"Label only\".";
        if (placeImaged == 0) { %>
    <p class="images_place_note" data-place-imaged="0" data-place-label-only="<%= placeLabelOnly %>"><b>No specimens <%= Html.esc(imagesFromNote) %> are imaged yet.</b><%= labelOnlyNote %> The <%= placeLabelOnly > 0 ? "other " : "" %>images below are of specimens collected elsewhere, to help identification.</p>
     <% } else { %>
    <p class="images_place_note" data-place-imaged="<%= placeImaged %>" data-place-label-only="<%= placeLabelOnly %>">Images of this <%= Html.esc(taxon.getRank()) %> from anywhere in AntWeb, to help identification. The <%= placeImaged %> imaged specimen<%= placeImaged == 1 ? "" : "s" %> <%= Html.esc(imagesFromNote) %> come first, marked "<%= Html.esc(imagesFromNote) %>".<%= labelOnlyNote %></p>
     <% }
      }
    }


   // The shot view of the address (imgView=), else the last choice, else Head (D-702).
   String use_thumb = HttpUtil.shotView(request);
	String choice_is = use_thumb;
	String profile = "p";
	String dorsal = "d";
	String label = "l";
	String ventral = "v";

	boolean useShot = true;
	if (use_thumb.equals(profile)) {
		choice_is = "Profile";
	} else if (use_thumb.equals(dorsal)) {
		choice_is = "Dorsal";
	} else if (use_thumb.equals(ventral)) {
		choice_is = "Ventral";
	} else if (use_thumb.equals(label)) {
		choice_is = "Label";
	} else if (use_thumb.equals("a")) {
		useShot = false;
	} else {
		choice_is = "Head";
	}

    if (AntwebDebug.isDebugTaxon(taxon.getTaxonName())) {
      // This reallyCookie business is strange.
      useShot = true;
      use_thumb = "d";
      choice_is="Dorsal";
      //A.log("taxonChildImages.jsp useShot:" + useShot + " use_thumb:" + use_thumb + " choice_is:" + choice_is + " reallyCookie:" + cookieStr + " totalImaged:" + totalImaged);
    }

%>
<input form="getComparison" type="hidden" name="name" value="<bean:write name="showTaxon" property="name"/>">
<input form="getComparison" type="hidden" name="rank" value="<bean:write name="showTaxon" property="rank"/>">
<% if (Rank.SPECIES.equals(taxon.getRank())) { %>
<input form="getComparison" type="hidden" name="genus" value="<%= org.calacademy.antweb.util.Html.escAttr(taxon.getGenus()) %>">
<% } %>
<input form="getComparison" type="hidden" name="overview" value="<%= org.calacademy.antweb.util.Html.escAttr(overview.getName()) %>">
<%-- The place of this page goes with the form (2026-12-21): the comparison took the place of the session. --%>
<%= PageScope.hiddenFields(overview.getParams(), "getComparison") %>

 <%
    if (useShot) { %>
 <input form="getComparison" id="thumb_choice" type="hidden" name="shot" value="<%= choice_is %>" checked>
 <% }
    // 2026-11-14 (Brian Fisher): a species' specimens with label images only are shown too, so the cells are drawn
    // when any specimen has an image (totalImaged counts images of the ant only).
    boolean anyChildImage = totalImaged > 0;
    if (!anyChildImage && taxon.isSpeciesOrSubspecies() && taxon.getChildren() != null) {
        for (Taxon c : taxon.getChildren()) if (ImagesAnywhere.isLabelOnly(c)) { anyChildImage = true; break; }
    }
    if (anyChildImage) {
        ArrayList<Taxon> theChildren = taxon.getChildren();

        //AntwebUtil.log("taxonChildImages.jsp total:" + totalImaged + " list:" + childrenList.toString());

        if (theChildren != null) {
			// if children are specimen, re-order by caste.

          //A.log("taxonChildImages.jsp size:" + theChildren.size());

			if (taxon.isSpeciesOrSubspecies()) {
              theChildren = Caste.sortSpecimenByCasteSubcaste(theChildren);
              if (imagesPlaceCodes != null) {
                // The place's specimens first, then the representatives (picked defaults, the specimen shown for
                // the name), then the others; each group by caste.
                java.util.List<String> representatives = new java.util.ArrayList<>();
                for (String rc : new String[] {Caste.WORKER, Caste.QUEEN, Caste.MALE}) {
                  if (taxon.getDefaultSpecimen(rc) != null) representatives.add(taxon.getDefaultSpecimen(rc));
                }
                if (taxon.getImages() != null && !taxon.getImages().isEmpty()) {
                  String shownCode = ((SpecimenImage) taxon.getImages().elements().nextElement()).getCode();
                  if (shownCode != null) representatives.add(shownCode);
                }
                theChildren = ImagesAnywhere.placeFirstSpecimens(theChildren, imagesPlaceCodes, representatives);
              }
              // labels only after the imaged specimens, within the place's and within the others
              theChildren = ImagesAnywhere.labelOnlyLastSpecimens(theChildren, imagesPlaceCodes);
			}

          //A.log("taxonChildImages.jsp size:" + theChildren.size());

			// Paging (2026-12-21): the Images tab of a genus or subfamily shows 100 children with images a page (Camponotus
			// with all shots was one page of 5,198 images), Previous and Next at the top and bottom, and a letter index
			// when there are more than 200. A species' specimens are not paged. imgPage=all shows every child at once.
			String imagesPagerTop = "";
			String imagesPagerBottom = "";
			if (!taxon.isSpeciesOrSubspecies()) {
			  ArrayList<Taxon> drawnChildren = new ArrayList<Taxon>();
			  ArrayList<String> drawnNames = new ArrayList<String>();
			  for (Taxon pagedChild : theChildren) {
			    if (pagedChild.getImages() != null && !pagedChild.getImages().isEmpty()) drawnChildren.add(pagedChild);
			  }
			  // With a letter index the names are in the order of the alphabet (2026-12-21: the list is by subgenus,
			  // then name, so the letters came A F K C E M N and a letter's names were spread over the pages).
			  boolean imagesLetterIndex = drawnChildren.size() > TaxonPages.LETTER_INDEX_MIN && Utility.isBlank(request.getParameter("orderBy"));
			  if (imagesLetterIndex) TaxonPages.sortByName(drawnChildren);
			  for (Taxon pagedChild : drawnChildren) drawnNames.add(pagedChild.getName());
			  int imagesPages = TaxonPages.pageCount(drawnChildren.size(), TaxonPages.IMAGES_PAGE_SIZE);
			  int imagesPage = TaxonPages.pageNumber(request.getParameter("imgPage"), imagesPages);
			  if (imagesPage > 0 && imagesPages > 1) {
			    java.util.Map<String, Integer> imagesLetters = null;
			    java.util.Set<String> imagesLettersHere = null;   // the letters of the names on this page: bold in the index
			    if (imagesLetterIndex) {
			      imagesLetters = TaxonPages.letterPages(drawnNames, TaxonPages.IMAGES_PAGE_SIZE);
			      imagesLettersHere = TaxonPages.lettersOnPage(drawnNames, TaxonPages.IMAGES_PAGE_SIZE, imagesPage);
			    }
			    String imagesPagerBase = HttpUtil.getTargetMinusParam(request, "imgPage");
			    imagesPagerTop = TaxonPages.pagerHtml(imagesPagerBase, imagesPage, imagesPages, imagesLetters, imagesLettersHere, "top");
			    imagesPagerBottom = TaxonPages.pagerHtml(imagesPagerBase, imagesPage, imagesPages, imagesLetters, imagesLettersHere, "bottom");
			    theChildren = new ArrayList<Taxon>(drawnChildren.subList(TaxonPages.pageFrom(imagesPage, TaxonPages.IMAGES_PAGE_SIZE),
			        TaxonPages.pageTo(imagesPage, TaxonPages.IMAGES_PAGE_SIZE, drawnChildren.size())));
			  }
			}
%>
<%= imagesPagerTop %>
<%
			int childCount = 0;
			int rows = theChildren.size() / 4 + 1;
			int index = 0;
			int position = 0;
			int imgCount = 0;
			int first = 1;
			int fourth = 4;
			int loop = 0;
			int total = totalImaged;
			while (loop < rows) {
				int count = 1;
				int innerLoop = 0;
				boolean hasNext = childCount < theChildren.size();

   	  	  	    //AntwebUtil.log("taxonChildImages loop:" + loop + " rows:" + rows + " innerLoop:" + innerLoop);

				while ((innerLoop < 4) && (hasNext)) {
				   if (hasNext) {
					 try {
					   Taxon thisChild = theChildren.get(childCount);
					   ++childCount;
					   hasNext = childCount < theChildren.size();

					   String maleSpecimen = taxon.getDefaultSpecimen(Caste.MALE);                    
					   String workerSpecimen = taxon.getDefaultSpecimen(Caste.WORKER);                    
					   String queenSpecimen = taxon.getDefaultSpecimen(Caste.QUEEN);     

					   //A.log("taxonChildImages m:" + maleSpecimen + " w:" + workerSpecimen + " q:" + queenSpecimen);
%>
						<%@include file="/taxonChildImageSet.jsp" %>
<%
					  } catch (IndexOutOfBoundsException e) {
						AntwebUtil.log("taxonChildImages.jsp Investigate.  trapped:" + e 
						  + " taxon:" + taxon.getTaxonName() 
						  + " browserParams:" + taxon.getBrowserParams());
					  }
				  } // end if iterator has next  
				  innerLoop++; 
				} // end while innerLoop 
				loop++; 
			} //  end outer while loop < rows 
%>
<div class="clear"></div>
<%= imagesPagerBottom %>
<%
		}
    } // totalImaged > 0   
%>
<div class="clear"></div>
<jsp:include page="/common/rowMaps.jsp" />
<%@ include file="/common/imagesDefinition.jsp" %>
</div>
