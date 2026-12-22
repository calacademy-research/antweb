// Smart search box (search/smartBox.jsp): grouped suggestions from /suggest.do, keyboard and mouse choice.
// Every box on the page (header and home page) is set up; no library needed.
// Enter (reviewers 2026-12-21): opens a suggestion only when it is highlighted (arrow keys or mouse) or is exactly
// what was typed (any case, spaces around ignored). Otherwise the form goes to the server (description.do?taxonName=),
// which opens an exact match or lists what matches (search/smartResults.jsp). Before, Enter opened the first
// suggestion: "campon" the genus Camponotus, a partial specimen code the first specimen that starts with it.
// Names (a user, 2026-12-21): when more match than are shown, the last line of the names says how many more and
// opens the page that lists them all (an item with more: true; never taken for what was typed).
// Test: tests/unit/test_smart_box_enter.py (runs this file in node).
(function () {
    "use strict";
    var HEADINGS = {combo: "Search", name: "Names", place: "Places", code: "Specimens", example: "Try"};
    // Shown when the box is empty and gets the focus (Brian 2026-12-20: examples show how to enter a search).
    var EXAMPLES = {groups: [{kind: "example", items: [
        {label: "Camponotus", fill: "Camponotus"},
        {label: "Madagascar", fill: "Madagascar"},
        {label: "Mystrium Madagascar (a name in a place)", fill: "Mystrium Madagascar"},
        {label: "CASENT0103190 (a specimen code)", fill: "CASENT0103190"}]}]};
    var uid = 0;

    function setUp(form) {
        if (form.getAttribute("data-smart-ready")) return;
        form.setAttribute("data-smart-ready", "1");
        var app = form.getAttribute("data-app") || "";
        var input = form.querySelector(".smart_box_input");
        var list = form.querySelector(".smart_box_list");
        var listId = "smart_box_list_" + (++uid);
        list.id = listId;
        input.setAttribute("aria-controls", listId);
        var items = [], active = -1, byMouse = false, timer = null, lastQ = null, seq = 0;

        function url(u) { return /^https?:/.test(u) ? u : app + "/" + u; }

        function close() {
            list.hidden = true;
            input.setAttribute("aria-expanded", "false");
            input.removeAttribute("aria-activedescendant");
            active = -1;
            byMouse = false;
        }

        function mark(i, mouse) {
            byMouse = !!mouse && i >= 0;
            var opts = list.querySelectorAll("[role=option]");
            for (var k = 0; k < opts.length; k++) opts[k].setAttribute("aria-selected", k === i ? "true" : "false");
            active = i;
            if (i >= 0 && opts[i]) {
                input.setAttribute("aria-activedescendant", opts[i].id);
                if (!mouse) opts[i].scrollIntoView({block: "nearest"});
            } else {
                input.removeAttribute("aria-activedescendant");
            }
        }

        function render(data) {
            list.innerHTML = "";
            items = [];
            (data.groups || []).forEach(function (g) {
                if (!g.items || !g.items.length) return;
                var h = document.createElement("div");
                h.className = "smart_box_group";
                h.textContent = HEADINGS[g.kind] || g.kind;
                list.appendChild(h);
                g.items.forEach(function (it) {
                    var o = document.createElement("a");
                    o.setAttribute("role", "option");
                    o.id = listId + "_" + items.length;
                    // "1,234 more names: show all" (it.more): the last line of the names, opens the list of them all
                    o.className = "smart_box_item " + (it.more ? "smart_box_more" : "smart_box_" + g.kind);
                    if (it.fill) {
                        o.href = "#";
                        o.setAttribute("data-fill", it.fill);
                        o.addEventListener("click", function (e) {
                            e.preventDefault();
                            input.value = this.getAttribute("data-fill");
                            input.dispatchEvent(new Event("input"));
                            input.focus();
                        });
                    } else {
                        o.href = url(it.url);
                    }
                    o.textContent = it.label;
                    o.addEventListener("mousedown", function (e) { e.preventDefault(); });
                    // The mouse highlights as the arrow keys do, so Enter opens what is under it. mousemove, not
                    // mouseenter: a list that opens under a resting pointer highlights nothing.
                    var index = items.length;
                    o.addEventListener("mousemove", function () { if (active !== index) mark(index, true); });
                    list.appendChild(o);
                    items.push({label: it.label, url: o.href, fill: it.fill, kind: g.kind, more: !!it.more, name: it.name});
                });
            });
            if (items.length) {
                list.hidden = false;
                input.setAttribute("aria-expanded", "true");
                mark(-1);
            } else {
                close();
            }
        }

        function fetchSuggest(q) {
            var mine = ++seq;
            return fetch(app + "/suggest.do?q=" + encodeURIComponent(q), {headers: {Accept: "application/json"}})
                .then(function (r) { return r.ok ? r.json() : {groups: []}; })
                .then(function (d) { if (mine === seq) { lastQ = q; render(d); } return d; });
        }

        input.addEventListener("input", function () {
            var q = input.value.trim();
            clearTimeout(timer);
            if (q.length < 2) { seq++; lastQ = null; items = []; close(); return; }
            timer = setTimeout(function () { fetchSuggest(q).catch(function () {}); }, 150);
        });

        input.addEventListener("keydown", function (e) {
            if (e.key === "ArrowDown" && items.length) {
                e.preventDefault();
                if (list.hidden) { list.hidden = false; input.setAttribute("aria-expanded", "true"); }
                mark((active + 1) % items.length);
            } else if (e.key === "ArrowUp" && items.length) {
                e.preventDefault();
                mark(active <= 0 ? items.length - 1 : active - 1);
            } else if (e.key === "Escape") {
                close();
            }
        });

        list.addEventListener("mouseleave", function () { if (byMouse) mark(-1); });
        input.addEventListener("blur", function () { setTimeout(close, 150); });
        input.addEventListener("focus", function () { if (!input.value.trim()) { lastQ = null; render(EXAMPLES); } });

        // Enter: the highlighted choice; else the suggestion that is exactly what was typed (any case, spaces around
        // ignored); else nothing here: the form goes to the server, which lists the matches. Never the first suggestion.
        function pick() {
            if (active >= 0 && items[active]) return items[active];
            // A specimen code also without the spaces it was typed with ("CASENT 0005966", as printed on labels).
            var q = input.value.trim().toLowerCase().replace(/\s+/g, " "), code = q.replace(/ /g, "");
            for (var i = 0; i < items.length; i++) {
                // an old name is shown as "<name>: now <current valid name>"; what may be typed is its name
                var label = (items[i].name || items[i].label).toLowerCase();
                if (!items[i].fill && !items[i].more && (label === q || (items[i].kind === "code" && label === code))) return items[i];
            }
            return null;
        }

        form.addEventListener("submit", function (e) {
            if (active >= 0 && items[active] && items[active].fill) {
                e.preventDefault();
                input.value = items[active].fill;
                input.dispatchEvent(new Event("input"));
                return;
            }
            var q = input.value.trim();
            if (!q) { e.preventDefault(); return; }
            // Several specimen codes pasted (2026-12-21): a code-list search, as View images (search/searchForm.js).
            var codeList = window.AntwebSearchForm && window.AntwebSearchForm.codeListUrl(q, app);
            if (codeList && active < 0) { e.preventDefault(); window.location.href = codeList; return; }
            // Suggestions of an older text count only when one of them is highlighted.
            var it = (lastQ === q || active >= 0) ? pick() : null;
            if (it) { e.preventDefault(); window.location.href = it.url; return; }
            clearTimeout(timer);
            // Not prevented: the form goes to description.do?taxonName=<typed>; the server opens an exact match
            // (a taxon, a place, a specimen code) or lists what matches.
        });
    }

    function all() {
        var forms = document.querySelectorAll(".smart_box form");
        for (var i = 0; i < forms.length; i++) setUp(forms[i]);
    }
    if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", all); else all();
})();
