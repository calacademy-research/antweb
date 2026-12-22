// "< Back to the search results" on a specimen's pages (common/backToSearch.jsp; specimen.do, specimenImages.do).
// A specimen opened from a search result had no way back but the browser's Back button (reviews, 21 and 22 Dec 2026).
// Nothing is sent to the server and no result view takes part: the page reads where the visitor came from
// (document.referrer). From a result of the search the link goes back to that address, and the tab remembers it
// (sessionStorage, which each tab has of its own) so that it is still there after the specimen's own pages
// (Overview, Images, Map, a large image). Reached from anywhere else, the link is not shown and what was
// remembered is dropped.
// decide() is the whole rule, without the page: tests/unit/test_back_to_search.py runs it under Node.
var AntwebBackToSearch = (function () {
  var KEY = 'antweb.backToSearch';
  // results of the search that a link can open again (mapResults.do and compareResults.do are posted forms)
  var RESULTS = { 'advancedSearch.do': true, 'advancedSearchResults.do': true };
  // the specimen's own pages, and the parameters that carry its code
  var OWN = { 'specimen.do': true, 'specimenImages.do': true, 'bigPicture.do': true, 'bigMap.do': true };
  var CODE_PARAMS = ['code', 'name', 'specimen'];
  var BACK = '\u2039 Back to ';
  var VIEWS = { viewImages: 'View images', compareImages: 'Compare images', mapSpecimen: 'the map',
    mapLocality: 'the map', fieldGuide: 'the field guide' };
  var LISTS = { species: 'the species list', genus: 'the genus list', subfamily: 'the subfamily list',
    specimen: 'the specimens of the search' };

  // { page: 'advancedSearch.do', params: URLSearchParams } of an address of this site; null for any other address
  function parse(address, site) {
    if (!address || !site) return null;
    var u, s;
    try { u = new URL(address); s = new URL(site); } catch (e) { return null; }
    if (u.origin !== s.origin || (u.protocol !== 'https:' && u.protocol !== 'http:')) return null;
    return { page: u.pathname.substring(u.pathname.lastIndexOf('/') + 1), params: u.searchParams, query: u.search };
  }

  // a result of the search with its criteria in the address (advancedSearchResults.do shows the last one again)
  function searchResult(address, site) {
    var a = parse(address, site);
    if (!a || !RESULTS[a.page]) return null;
    if (a.page === 'advancedSearch.do' && a.query.length < 2) return null;
    return a;
  }

  function label(a) {
    if (a.page !== 'advancedSearch.do') return BACK + 'the search results';
    var output = a.params.get('output') || '';
    if (VIEWS[output]) return BACK + VIEWS[output];
    if (output !== '' && output !== 'list') return BACK + 'the search results';
    return BACK + (LISTS[a.params.get('resultRank') || 'specimen'] || 'the search results');
  }

  function ownPage(address, site, code) {
    var a = parse(address, site);
    if (!a || !OWN[a.page]) return false;
    for (var i = 0; i < CODE_PARAMS.length; i++) {
      var v = a.params.get(CODE_PARAMS[i]);
      if (v && v.trim().toLowerCase() === code) return true;
    }
    return false;
  }

  // referrer: where the visitor came from; site: this page's address; code: the specimen; stored: what the tab
  // remembered ({code, href, label}) or null. Answer: show the link or not, its address and words, and what the tab
  // remembers from now on (null: nothing).
  function decide(referrer, site, code, stored) {
    var none = { show: false, href: null, label: null, store: null };
    code = String(code || '').trim().toLowerCase();
    if (!code) return none;
    var from = searchResult(referrer, site);
    if (from) {
      var text = label(from);
      return { show: true, href: referrer, label: text, store: { code: code, href: referrer, label: text } };
    }
    if (stored && stored.code === code && ownPage(referrer, site, code)) {
      var was = searchResult(stored.href, site);   // never an address that is not a search of this site
      if (was) {
        var words = label(was);
        return { show: true, href: stored.href, label: words, store: { code: code, href: stored.href, label: words } };
      }
    }
    return none;
  }

  function recall() {
    try { return JSON.parse(window.sessionStorage.getItem(KEY)); } catch (e) { return null; }
  }

  function remember(value) {
    try {
      if (value) window.sessionStorage.setItem(KEY, JSON.stringify(value));
      else window.sessionStorage.removeItem(KEY);
    } catch (e) { /* storage switched off: the link still works when coming straight from the search */ }
  }

  // lineId: the hidden line of the page, with one link in it
  function init(lineId, code) {
    var line = document.getElementById(lineId);
    if (!line) return;
    var d = decide(document.referrer, window.location.href, code, recall());
    remember(d.store);
    var link = line.getElementsByTagName('a')[0];
    if (!d.show || !link) return;
    link.href = d.href;
    link.textContent = d.label;
    line.style.display = '';
  }

  return { decide: decide, init: init };
})();
if (typeof module !== 'undefined' && module.exports) module.exports = AntwebBackToSearch;
