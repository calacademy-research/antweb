// Helpers of the search forms (2026-12-21): the All filters page (search/filters-body.jsp) and the smart search box
// (search/smartBox.js). Plain functions first (tested in node: tests/unit/test_search_form_lists.py), then the list of
// stored values under a text field (suggest.do?type=collectedBy|method|habitat|ownedBy). No library needed.
(function (root) {
    "use strict";

    // A specimen code: one word, a letter first, a digit in it (as SmartSuggest.looksLikeCode).
    var CODE = /^[A-Za-z][A-Za-z_\-.]*\d[A-Za-z0-9_\-.]*$/;

    function parts(text, separators) {
        return String(text == null ? "" : text).split(separators).map(function (p) { return p.trim(); }).filter(Boolean);
    }

    // The codes of a text that is a list of specimen codes: two or more words separated by commas, semicolons, spaces
    // or line breaks, every one of which looks like a code. Otherwise null ("Mystrium Madagascar", one code alone).
    function codeList(text) {
        var words = parts(text, /[\s,;]+/);
        if (words.length < 2) return null;
        for (var i = 0; i < words.length; i++) if (!CODE.test(words[i])) return null;
        return words;
    }

    // The search a pasted code list opens: what the forms send for the Specimen codes box, as View images.
    function codeListUrl(text, app) {
        var codes = codeList(text);
        if (!codes) return null;
        return (app || "") + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals"
            + "&resultRank=specimen&specimenCodeSearchType=equals&specimenCode=" + encodeURIComponent(codes.join("\n"))
            + "&output=viewImages";
    }

    // How many entries a list box holds, counted as the search reads them (GenericSearch.searchEntries): codes are
    // separated by line breaks, tabs, spaces or commas; names by line breaks or commas (a year left over from
    // "Mystrium rogeri Forel, 1899" is not a name).
    function listCount(text, unit) {
        if (unit === "names") {
            var names = parts(text, /[\r\n,]+/);
            if (names.length > 1) names = names.filter(function (n) { return !/^\(?\d{4}[a-z]?\)?$/.test(n); });
            return names.length;
        }
        return parts(text, /[\s,]+/).length;
    }

    var YEAR_MESSAGE = "Give a full date, yyyy-mm-dd, or use on or after / on or before with a year";

    // A date field's value as the search needs it: a year alone becomes its first day with "on or after" and its last
    // day with "on or before". With "on": a field whose search reads a year as the whole year (wholeYearOk: Date
    // collected, SearchHints.yearCondition) keeps the year as typed; for another field there is no single day to
    // search, so the message is returned instead.
    function expandYear(searchType, value, wholeYearOk) {
        var v = String(value == null ? "" : value).trim();
        if (!/^\d{4}$/.test(v)) return {value: v};
        if (searchType === "greaterThanOrEqual") return {value: v + "-01-01"};
        if (searchType === "lessThanOrEqual") return {value: v + "-12-31"};
        if (wholeYearOk) return {value: v};
        return {value: v, error: YEAR_MESSAGE};
    }

    // A date box (2026-12-21: 2020-02-31 was sent and found nothing without a reason): empty, a year alone or a real
    // day written year-month-day passes (null); otherwise the reason. SearchHints.dateProblem says the same on the
    // no-results page.
    var MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
    function dateError(value) {
        var v = String(value == null ? "" : value).trim();
        if (!v || /^\d{4}$/.test(v)) return null;
        var m = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(v);
        if (!m) return "Dates are written year-month-day, for example 2007-05-21; a year alone (2007) also works.";
        var year = Number(m[1]), month = Number(m[2]), day = Number(m[3]);
        if (month < 1 || month > 12) return v + " is not a date: a year has 12 months. Dates are written year-month-day, for example 2007-05-21.";
        var days = new Date(year, month, 0).getDate();
        if (day < 1 || day > days) return v + " is not a date: " + MONTHS[month - 1] + " " + year + " has " + days + " days.";
        return null;
    }

    // The elevation box: a whole number of metres ("1,200" is read as 1200, AdvancedSearch.elevationValue).
    function elevationError(value) {
        var v = String(value == null ? "" : value).replace(/[,\s]/g, "");
        return !v || /^-?\d{1,6}$/.test(v) ? null : "Elevation is a number of metres, for example 1200.";
    }

    // A text box takes several entries separated by commas: the one being typed is the last.
    function lastEntry(text) {
        var t = String(text == null ? "" : text), i = t.lastIndexOf(",");
        return {before: i < 0 ? "" : t.substring(0, i + 1) + " ", entry: t.substring(i + 1).trim()};
    }

    // The box's text after a stored value was chosen for its last entry; a value with a comma goes in double quotes,
    // which the search reads as one entry.
    function withChosen(text, value) {
        var v = String(value);
        return lastEntry(text).before + (v.indexOf(",") >= 0 ? '"' + v.replace(/"/g, "") + '"' : v);
    }

    function formatCount(n) { return Number(n).toLocaleString("en-US"); }

    // The family the form will search (its Family box; empty: every family), so that the number beside a suggestion
    // is the number of results of the search a click starts (Brian Fisher, 23 Dec 2026). No Family box: nothing is
    // sent and the server counts the form's default, ants.
    function familyParam(input) {
        var box = input && input.form && input.form.elements ? input.form.elements["family"] : null;
        return box && typeof box.value === "string" ? "&family=" + encodeURIComponent(familyValue(box.value)) : "";
    }

    // The Family box as the search reads it (search.OtherFamilies.family): "Formicidae (ants)", "formicidae" and
    // "ants" are formicidae; any other text is the family typed; empty is every family.
    var FAMILY_SHOWN = "Formicidae (ants)";
    function familyValue(text) {
        var v = String(text == null ? "" : text).trim(), low = v.toLowerCase().replace(/\s+/g, " ");
        return low === "formicidae" || low === "ants" || low === "formicidae (ants)" ? "formicidae" : v;
    }
    // What the box shows for a family of an address: the default in its words, any other as it is.
    function familyShown(value) {
        return familyValue(value) === "formicidae" ? FAMILY_SHOWN : String(value == null ? "" : value).trim();
    }

    // The stored values that contain what is typed, most frequent first, under a text field of the All filters page.
    function attachValueSuggest(input, type, app) {
        if (!input || input.getAttribute("data-suggest-ready")) return;
        input.setAttribute("data-suggest-ready", "1");
        input.setAttribute("autocomplete", "off");
        var list = document.createElement("div");
        list.className = "af_suggest";
        list.id = input.id + "_suggest";
        list.setAttribute("role", "listbox");
        list.hidden = true;
        input.parentNode.appendChild(list);
        var values = [], active = -1, timer = null, seq = 0;

        function close() { list.hidden = true; active = -1; }
        function mark(i) {
            active = i;
            var opts = list.querySelectorAll("[role=option]");
            for (var k = 0; k < opts.length; k++) opts[k].setAttribute("aria-selected", k === i ? "true" : "false");
        }
        function choose(i) {
            input.value = withChosen(input.value, values[i].value);
            close();
            input.focus();
        }
        function render(data) {
            list.innerHTML = "";
            values = data.values || [];
            values.forEach(function (v, i) {
                var o = document.createElement("div");
                o.setAttribute("role", "option");
                o.className = "af_suggest_item";
                var name = document.createElement("span");
                name.textContent = v.value;
                var count = document.createElement("span");
                count.className = "af_suggest_count";
                count.textContent = formatCount(v.count) + (v.count === 1 ? " specimen" : " specimens");
                o.appendChild(name);
                o.appendChild(count);
                o.addEventListener("mousedown", function (e) { e.preventDefault(); choose(i); });
                list.appendChild(o);
            });
            if (values.length) { list.hidden = false; mark(-1); } else close();
        }
        input.addEventListener("input", function () {
            var q = lastEntry(input.value).entry;
            clearTimeout(timer);
            if (q.length < 2) { seq++; close(); return; }
            timer = setTimeout(function () {
                var mine = ++seq;
                fetch((app || "") + "/suggest.do?type=" + encodeURIComponent(type) + "&q=" + encodeURIComponent(q) + familyParam(input), {headers: {Accept: "application/json"}})
                    .then(function (r) { return r.ok ? r.json() : {values: []}; })
                    .then(function (d) { if (mine === seq) render(d); })
                    .catch(function () {});
            }, 150);
        });
        input.addEventListener("keydown", function (e) {
            if (list.hidden || !values.length) return;
            if (e.key === "ArrowDown") { e.preventDefault(); mark((active + 1) % values.length); }
            else if (e.key === "ArrowUp") { e.preventDefault(); mark(active <= 0 ? values.length - 1 : active - 1); }
            else if (e.key === "Enter" && active >= 0) { e.preventDefault(); choose(active); }
            else if (e.key === "Escape") close();
        });
        input.addEventListener("blur", function () { setTimeout(close, 150); });
    }

    var api = {codeList: codeList, codeListUrl: codeListUrl, listCount: listCount, expandYear: expandYear,
               dateError: dateError, elevationError: elevationError,
               YEAR_MESSAGE: YEAR_MESSAGE,
               lastEntry: lastEntry, withChosen: withChosen, attachValueSuggest: attachValueSuggest, familyParam: familyParam,
               familyValue: familyValue, familyShown: familyShown, FAMILY_SHOWN: FAMILY_SHOWN};
    if (typeof module !== "undefined" && module.exports) module.exports = api; else root.AntwebSearchForm = api;
})(typeof window !== "undefined" ? window : this);
