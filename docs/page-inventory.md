# Page inventory

Every page address of AntWeb, by family, with the shared tools it has. Asked for by Brian Fisher on 29 December 2026, so that a
change to a shared tool reaches every family and no family is found later by chance.

**The rule.** A pull request that changes a shared tool, the Edit page switch or a count line names every family below that shows it.

**This page is generated**: `python3 tools/catalog/page_inventory.py`. The families are written by hand in
[catalog/page-families.csv](catalog/page-families.csv); the tools are read from the code. "yes" means that the page holds the tool, not
that every visitor sees it on every example: a tool can depend on the rank, the login or the number of rows. An address whose pages
differ (a place and the list of places, a search and its views) has a line for each. "Parts for curators": the page holds parts, or
sentences, for curators or administrators only; "no switch" means that it has no Edit page button, "page has the switch" does not say
that each of those parts obeys it. What each address does and who may use it: [catalog/actions.md](catalog/actions.md).

## Taxon pages

Overview, list, Images and Map of a subfamily, genus or species.

| Address | Page | Access | Tool buttons | Names | Fourth image | Shot, Caste | Edit page | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|---|---|---|---|---|
| `/browse.do` | `showBrowse.jsp` | partial | yes | yes |  |  |  | yes | yes | yes | no switch |
| `/browse.do` | `specimen.jsp` | partial |  |  |  |  | yes | yes | yes | yes | page has the switch |
| `/description.do` | `taxonPage.jsp` | partial | yes |  |  |  | yes | yes | yes | yes | page has the switch |
| `/description.do` | `homonymPage.jsp` | partial |  |  |  |  |  | yes | yes | yes | no switch |
| `/images.do` |  | partial | yes | yes | yes | yes |  | yes | yes | yes | no switch |

## Old taxon tools

Older views of the images and maps of a taxon.

| Address | Page | Access | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|
| `/compareResults.do` |  | logged-in |  |  |  |  |
| `/getComparison.do` | `comparison.jsp` | partial |  |  |  |  |
| `/getComparison.do` | `oneView.jsp` | partial | yes | yes | yes |  |
| `/mapComparison.do` |  | partial | yes | yes | yes |  |
| `/mapcomparison.do` |  | partial | yes | yes | yes |  |
| `/mapResults.do` |  | logged-in | yes | yes | yes | no switch |
| `/prepareCompareResults.do` | `search/advancedSearchResults.jsp`, `collection.jsp` | logged-in | yes | yes | yes | no switch |
| `/prepareCompareResults.do` | `search/advancedSearchResultsByTaxon.jsp` | logged-in | yes | yes | yes |  |
| `/prepareCompareResults.do` | `search/results.jsp` | logged-in |  |  |  |  |
| `/prepareCompareResults.do` | `search/bayAreaSearchResults.jsp` | logged-in | yes |  |  |  |
| `/prepareMapResults.do` | `search/advancedSearchResults.jsp` | logged-in | yes | yes | yes | no switch |
| `/prepareMapResults.do` | `search/advancedSearchResultsByTaxon.jsp` | logged-in | yes | yes | yes |  |
| `/prepareMapResults.do` | `search/results.jsp` | logged-in |  |  |  |  |
| `/prepareMapResults.do` | `search/bayAreaSearchResults.jsp` | logged-in | yes |  |  |  |

No page of this family has: Tool buttons; Names; Fourth image; Shot, Caste; Edit page.

## Places, museums and projects

Overview, lists and images of a place, museum, project or bioregion, and the lists of them.

| Address | Page | Access | Names | Fourth image | Shot, Caste | Edit page | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|---|---|---|---|
| `/adm1.do` | `adm1.jsp`, `country.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/adm1.do` | `adm1s.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/adm1s.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/basel.do` |  | public |  |  |  |  |  |  |  |  |
| `/berlin.do` |  | public |  |  |  |  |  |  |  |  |
| `/bioregion.do` | `bioregion.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/bioregion.do` | `bioregions.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/bioregionCountryList.do` |  | public |  |  |  |  | yes | yes | yes |  |
| `/bioregions.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/copenhagen.do` |  | public |  |  |  |  |  |  |  |  |
| `/countries.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/country.do` | `country.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/country.do` | `countries.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/countryAdm1List.do` | `reports/countryAdm1List.jsp` | public |  |  |  |  | yes | yes | yes |  |
| `/countryAdm1List.do` | `reports/countryAdm1Data.jsp` | public |  |  |  |  |  |  |  |  |
| `/endemic.do` |  | public |  |  |  |  | yes | yes | yes |  |
| `/geneva.do` |  | public |  |  |  |  |  |  |  |  |
| `/genoa.do` |  | public |  |  |  |  |  |  |  |  |
| `/geolocale.do` |  | partial |  |  |  |  |  |  |  |  |
| `/introduced.do` |  | public |  |  |  |  | yes | yes | yes |  |
| `/island.do` | `country.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/island.do` | `countries.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/museum.do` | `museum.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/museum.do` | `museums.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/museums.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/oxford.do` |  | public |  |  |  |  |  |  |  |  |
| `/place.do` |  | public |  |  |  |  |  |  |  |  |
| `/project.do` | `project.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/project.do` | `projects.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/projects.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/region.do` | `region.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/region.do` | `regions.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/regions.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/subregion.do` | `subregion.jsp` | partial |  |  |  | yes | yes | yes | yes | page has the switch |
| `/subregion.do` | `subregions.jsp` | partial |  |  |  |  | yes | yes | yes | no switch |
| `/subregions.do` |  | partial |  |  |  |  | yes | yes | yes | no switch |
| `/taxonomicPage.do` |  | partial | yes | yes | yes |  | yes | yes | yes | no switch |
| `/worldants.do` |  | public |  |  |  |  |  |  |  |  |

No page of this family has: Tool buttons.

## Specimen pages

One specimen, its images, one image.

| Address | Page | Access | Edit page | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|---|
| `/bigPicture.do` |  | no check found |  | yes | yes | yes | no switch |
| `/bigpicture.do` |  | no check found |  | yes | yes | yes | no switch |
| `/pictureLike.do` |  | logged-in |  | yes | yes | yes | no switch |
| `/specimen.do` |  | partial | yes | yes | yes | yes | page has the switch |
| `/specimenImages.do` |  | partial |  | yes | yes | yes | no switch |
| `/specimenimages.do` |  | partial |  | yes | yes | yes | no switch |

No page of this family has: Tool buttons; Names; Fourth image; Shot, Caste.

## Localities and collections

One locality or one collection.

| Address | Page | Access | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|
| `/collection.do` |  | public | yes | yes | yes | no switch |
| `/locality.do` |  | public | yes | yes | yes |  |

No page of this family has: Tool buttons; Names; Fourth image; Shot, Caste; Edit page.

## Search

The search forms and every view of the results.

| Address | Page | Access | Names | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|---|
| `/advancedSearch.do` | `search/advancedSearchResultsByTaxon.jsp`, `search/placeRows.jsp` | partial |  | yes | yes | yes |  |
| `/advancedSearch.do` | `search/advancedSearchResults.jsp`, `dynamicMap.jsp` | partial |  | yes | yes | yes | no switch |
| `/advancedSearch.do` | `search/compareImages.jsp`, `search/fieldGuide.jsp` | partial | yes | yes | yes | yes |  |
| `/advancedSearchResults.do` |  | public |  | yes | yes | yes | no switch |
| `/advSearch.do` |  | public |  |  | yes |  | no switch |
| `/bigMap.do` |  | public |  | yes | yes | yes | no switch |
| `/bigmap.do` |  | public |  | yes | yes | yes | no switch |
| `/fieldGuide.do` |  | no check found | yes | yes | yes | yes |  |
| `/fieldguide.do` |  | no check found | yes | yes | yes | yes |  |
| `/fieldGuideResults.do` |  | logged-in | yes | yes | yes | yes |  |
| `/filters.do` |  | public |  |  | yes |  |  |
| `/notFound.do` |  | public |  |  |  |  |  |
| `/recentSearchResults.do` |  | partial |  | yes | yes | yes | no switch |
| `/search.do` |  | public |  |  |  |  |  |

No page of this family has: Tool buttons; Fourth image; Shot, Caste; Edit page.

## People and groups

Artists, curators, upload groups.

| Address | Page | Access | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|
| `/artist.do` |  | partial | yes | yes | yes | no switch |
| `/artists.do` |  | partial | yes | yes | yes | no switch |
| `/curation.do` |  | public | yes |  |  |  |
| `/curator.do` |  | public | yes | yes | yes | no switch |
| `/curators.do` |  | public |  | yes | yes |  |
| `/group.do` |  | public | yes | yes | yes | no switch |
| `/groups.do` |  | public | yes | yes | yes |  |
| `/staff.do` |  | public |  |  |  |  |

No page of this family has: Tool buttons; Names; Fourth image; Shot, Caste; Edit page.

## Text and numbers

Home, About, Statistics, documentation.

| Address | Page | Access | Cite this page | Feedback | See something amiss | Parts for curators |
|---|---|---|---|---|---|---|
| `/` |  | public |  |  |  |  |
| `/about.do` |  | public | yes |  |  |  |
| `/api.do` |  | public |  |  |  | no switch |
| `/apiV3.1.do` |  | public |  |  |  | no switch |
| `/casteDisplayPage.do` |  | public |  |  |  |  |
| `/contact.do` |  | public |  |  |  |  |
| `/documentation.do` |  | public |  |  |  |  |
| `/favs.do` | `util/list.jsp` | public | yes | yes | yes |  |
| `/favs.do` | `util/listTable.jsp`, `util/listOfLists.jsp` | public | yes |  |  |  |
| `/favs.do` | `imageLikes.jsp` | public |  | yes | yes | no switch |
| `/howAntWebCounts.do` |  | public | yes | yes | yes |  |
| `/imagingProgress.do` |  | public | yes | yes | yes |  |
| `/index.do` |  | public |  |  |  |  |
| `/list.do` | `util/list.jsp` | public | yes | yes | yes |  |
| `/list.do` | `util/listTable.jsp`, `util/listOfLists.jsp` | public | yes |  |  |  |
| `/list.do` | `imageLikes.jsp` | public |  | yes | yes | no switch |
| `/mapCounts.do` |  | public | yes | yes | yes |  |
| `/page.do` |  | public |  |  |  |  |
| `/press.do` |  | public |  |  |  |  |
| `/recentDescEdits.do` |  | public |  |  |  |  |
| `/statistics.do` |  | logged-in |  |  |  |  |
| `/statsPage.do` |  | public | yes | yes | yes |  |
| `/statusDisplayPage.do` |  | public |  |  |  |  |
| `/taxaList.do` |  | public | yes | yes | yes |  |
| `/tech.do` |  | public |  |  |  |  |
| `/tools.do` |  | public |  |  |  |  |

No page of this family has: Tool buttons; Names; Fourth image; Shot, Caste; Edit page.

## Account

Login, password, API key.

| Address | Page | Access |
|---|---|---|
| `/apiKey.do` |  | public |
| `/apiKeyConfirm.do` |  | public |
| `/editLogin.do` |  | logged-in |
| `/forgotPassword.do` |  | public |
| `/login.do` |  | no check found |
| `/logout.do` |  | public |
| `/resetPassword.do` |  | public |
| `/saveLogin.do` |  | logged-in |
| `/viewLogin.do` |  | logged-in |

## Curator tools

Pages for curators.

| Address | Page | Access |
|---|---|---|
| `/adm1Mgr.do` |  | curator |
| `/bioregionMapMgr.do` |  | curator |
| `/curate.do` |  | curator |
| `/curatorFiles.do` |  | curator |
| `/disputeMgr.do` |  | curator |
| `/editGeolocale.do` |  | curator |
| `/fieldHistory.do` |  | curator |
| `/geolocaleMgr.do` |  | curator |
| `/imageUploader.do` |  | curator |
| `/imageUploadReport.do` |  | curator |
| `/jobStatus.do` |  | curator |
| `/listImageUploads.do` |  | curator |
| `/listSpecimenUploads.do` |  | curator |
| `/listUploads.do` |  | curator |
| `/nameUpdates.do` |  | curator |
| `/possibleOutliers.do` |  | curator |
| `/redFlags.do` |  | curator |
| `/speciesListHistory.do` |  | curator |
| `/speciesListTool.do` |  | curator |
| `/speciesListToolSearch.do` |  | curator |
| `/specimenListLookup.do` |  | curator |
| `/upload.do` |  | curator |
| `/validateSpeciesList.do` |  | curator |

## Administrator tools

Pages for administrators.

| Address | Page | Access |
|---|---|---|
| `/addUploader.do` |  | admin |
| `/adminAlert.do` |  | admin |
| `/apiKeys.do` |  | admin |
| `/countCheck.do` |  | admin |
| `/countryDoc.do` |  | admin |
| `/dailyUpdate.do` |  | admin |
| `/dataExtract.do` |  | admin |
| `/dbStatus.do` |  | admin |
| `/distributionOutliers.do` |  | admin |
| `/editProject.do` |  | admin |
| `/feedback.do` |  | admin |
| `/genusConceptRules.do` |  | admin |
| `/inactiveAccounts.do` |  | admin |
| `/introducedMapMgr.do` |  | admin |
| `/loginAs.do` |  | admin |
| `/logMgr.do` |  | admin |
| `/manageMuseum.do` |  | admin |
| `/newGroup.do` |  | admin |
| `/newLogin.do` |  | admin |
| `/orphanedImages.do` |  | admin |
| `/pageTracker.do` |  | admin |
| `/passwordResetCampaign.do` |  | admin |
| `/projectMgr.do` |  | admin |
| `/query.do` |  | admin |
| `/sanitizeDescriptions.do` |  | admin |
| `/saveGroup.do` |  | admin |
| `/saveMuseum.do` |  | admin |
| `/schedule.do` |  | admin |
| `/serverDebug.do` |  | admin |
| `/serverStatus.do` |  | admin |
| `/sessionProps.do` |  | admin |
| `/technical.do` |  | admin |
| `/toolUse.do` |  | admin |
| `/viewGroup.do` |  | admin |
| `/viewGroups.do` |  | admin |
| `/viewLogins.do` |  | admin |
| `/viewMuseum.do` |  | admin |

## No page of its own

Downloads, saves and answers for programs.

| Address | Page | Access |
|---|---|---|
| `/dataExtractFile.do` |  | admin |
| `/defaultSpecimen.do` |  | curator |
| `/deleteImages.do` |  | curator |
| `/descEditImageUpload.do` |  | curator |
| `/editSession.do` |  | no check found |
| `/getSearchList.do` |  | logged-in |
| `/getSpecimenList.do` |  | logged-in |
| `/imageUploadBatch.do` |  | curator |
| `/speciesListDownload.do` |  | logged-in |
| `/suggest.do` |  | public |
| `/uploadFile.do` |  | curator |
| `/uploadReport.do` |  | public |
| `/uptime.do` |  | public |
| `/util.do` |  | partial |
| `/utilData.do` |  | admin or system |
