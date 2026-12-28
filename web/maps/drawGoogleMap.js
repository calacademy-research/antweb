// /web/maps/drawGoogleMap.js (Leaflet adapter)
(function (global) {
    var calls = global.calls || (global.calls = []);
    document.addEventListener("DOMContentLoaded", function () {
        try { runThese(); } catch (e) { console.error("runThese() failed:", e); }
    });

    function runThese() {
        for (var i = 0; i < calls.length; i++) {
            try { /* eslint no-eval:0 */ eval(calls[i]); }
            catch (e) { console.error("Error in calls["+i+"]: ", calls[i], e); }
        }
    }

    function toArray(x) { return Array.isArray(x) ? x : [x]; }
    function toNumArray(a) { return toArray(a).map(function (v) { return parseFloat(v); }); }
    function need(fnName) {
        if (typeof global[fnName] !== "function") {
            console.error(fnName+" not available. Did /sdk/drawMap.js load from the microservice?");
            return false;
        }
        return true;
    }

    // A small map among many on one page (map comparison, field guide; maps/googleMapInclude.jsp): draw() runs when
    // the map's box comes within 300 px of the window, once. Without IntersectionObserver, at page load as before.
    global.antwebLazyMap = function (divId, draw) {
        var done = false;
        var run = function () { if (done) return; done = true; try { draw(); } catch (e) { console.error("Map init failed:", e); } };
        var start = function () {
            var el = document.getElementById(divId);
            if (!el || typeof global.IntersectionObserver !== "function") { setTimeout(run, 400); return; }
            var observer = new global.IntersectionObserver(function (entries) {
                for (var i = 0; i < entries.length; i++) {
                    if (entries[i].isIntersecting) { observer.disconnect(); run(); return; }
                }
            }, { rootMargin: "300px" });
            observer.observe(el);
        };
        if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", start);
        else start();
    };

    // Simple coordinate arrays
    global.drawGoogleMap = function (mapType, divName, latArray, lonArray) {
        var lats = toNumArray(latArray), lons = toNumArray(lonArray);
        if (!lats.length || !lons.length) return;
        if (!need("drawMap")) return;
        global.drawMap(divName, lats, lons);
    };

    // Localities (name + code)
    // (Map.java also passes the site address as a last argument; it is not needed here.)
    // The map of a search's localities also passes, after the site address, the specimens and the species of the
    // search at each locality (2026-12-21); maps stored before then do not.
    global.drawGoogleMapLocalities = function (mapType, divName, latArray, lonArray, nameArray, codeArray, app, specimenCounts, speciesCounts) {
        var lats = toNumArray(latArray), lons = toNumArray(lonArray);
        var names = toArray(nameArray||[]), codes = toArray(codeArray||[]);
        var counts = specimenCounts == null ? null : { specimens: toArray(specimenCounts), species: toArray(speciesCounts||[]) };
        if (need("drawMapLocalities")) global.drawMapLocalities(divName, lats, lons, names, codes, "locality", counts);
        else if (need("drawMap"))      global.drawMap(divName, lats, lons);
    };

    // Locality (singular)
    global.drawGoogleMapLocality = function (mapType, divName, latArray, lonArray, nameArray, codeArray) {
        global.drawGoogleMapLocalities(mapType, divName, latArray, lonArray, nameArray, codeArray);
    };

    // Specimens (name + code + optional image)
    // A taxon's map (Map.java, 2026-12-21) also sends, after the site address, one line of detail for each popup
    // (locality, country, date collected) and what the legend lists: "genus" on a subfamily's map, else "species".
    // and (23 Dec 2026) the localities of each name of the legend: the names and their numbers (Map.LegendCounts).
    // otherCount (23 Dec 2026): the localities of the legend's grey line "other species (N)", each place once
    // (Map.LegendCounts.otherLocalities); -1 or nothing: no such number.
    // dotPerName (24 Dec 2026): true on the enlarged map of a genus, which has a dot per species at each locality.
    global.drawGoogleMapSpecimens = function (mapType, divName, latArray, lonArray, nameArray, codeArray, imageArray, domain, detailArray, legendBy, countNames, countValues, otherCount, dotPerName) {
        var lats = toNumArray(latArray), lons = toNumArray(lonArray);
        var names = toArray(nameArray||[]), codes = toArray(codeArray||[]), imgs = toArray(imageArray||[]);
        var details = toArray(detailArray||[]);
        if (need("drawMapSpecimens"))       global.drawMapSpecimens(divName, lats, lons, names, codes, imgs, details, legendBy,
                                                                    countNames ? toArray(countNames) : null, countValues ? toArray(countValues) : null, otherCount, dotPerName);
        else if (need("drawMapLocalities")) global.drawMapLocalities(divName, lats, lons, names, codes);
        else if (need("drawMap"))           global.drawMap(divName, lats, lons);
    };

    // Collections (codes only): the popup links the collection page, not locality.do (a collection
    // code is not a locality code).
    global.drawGoogleMapCollection = function (mapType, divName, latArray, lonArray, codeArray) {
        var lats = toNumArray(latArray), lons = toNumArray(lonArray), codes = toArray(codeArray||[]);
        if (need("drawMapLocalities")) global.drawMapLocalities(divName, lats, lons, codes, codes, "collection");
        else if (need("drawMap"))      global.drawMap(divName, lats, lons);
    };

    // Single point
    global.drawGoogleMapSinglePoint = function (mapType, divName, lat, lon, nameArray, codeArray, imageArray) {
        var name = Array.isArray(nameArray)? nameArray[0] : nameArray;
        var code = Array.isArray(codeArray)? codeArray[0] : codeArray;
        var img  = Array.isArray(imageArray)? imageArray[0] : imageArray;
        var latNum = parseFloat(lat), lonNum = parseFloat(lon);
        if (isNaN(latNum)||isNaN(lonNum)) return;

        if (need("drawMapSinglePoint")) global.drawMapSinglePoint(divName, latNum, lonNum, name||"", code||"", img||"");
        else if (need("drawMap"))       global.drawMap(divName, [latNum], [lonNum]);
    };
})(window);
