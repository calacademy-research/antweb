/* Sortable, filterable tables (collection and locality pages, 2026-12-21).
   A table with class "aw-sortable": a click (or Enter) on a column heading sorts by that column, a second click
   reverses. th data-sort="natural" (default: text with numbers in it, so BLF1862(01)-2 comes before
   BLF1862(01)-11), "number" (the cell's data-v, else its text) or "none". Rows without a value sort last.
   An input with data-filter-for="<table id>" shows only the rows that contain every word typed; an element with
   data-filter-count="<table id>" then says how many rows show. Without JavaScript the table keeps the order the
   page gave it. Tests: tests/unit/test_collection_locality_pages.py (node), tests/e2e/test_browser.py. */
(function (root) {
  "use strict";

  function chunks(text) {
    var parts = String(text == null ? "" : text).toLowerCase().split(/(\d+)/), out = [];
    for (var i = 0; i < parts.length; i++) {
      if (parts[i] === "") continue;
      out.push(/^\d+$/.test(parts[i]) ? parseInt(parts[i], 10) : parts[i]);
    }
    return out;
  }

  /* Text with numbers in it, the numbers compared as numbers; no value last. */
  function naturalCompare(a, b) {
    var x = chunks(a), y = chunks(b);
    if (!x.length || !y.length) return x.length ? -1 : y.length ? 1 : 0;
    for (var i = 0; i < x.length && i < y.length; i++) {
      if (x[i] === y[i]) continue;
      if (typeof x[i] === "number" && typeof y[i] === "number") return x[i] - y[i];
      return String(x[i]) < String(y[i]) ? -1 : 1;
    }
    return x.length - y.length;
  }

  function numericCompare(a, b) {
    var x = parseFloat(String(a).replace(/,/g, "")), y = parseFloat(String(b).replace(/,/g, ""));
    if (isNaN(x) || isNaN(y)) return isNaN(x) ? (isNaN(y) ? 0 : 1) : -1;
    return x - y;
  }

  /* True when the row's text holds every word of the filter (capitals aside); an empty filter shows every row. */
  function rowMatches(rowText, filter) {
    var words = String(filter == null ? "" : filter).toLowerCase().split(/\s+/), text = String(rowText).toLowerCase();
    for (var i = 0; i < words.length; i++) if (words[i] && text.indexOf(words[i]) < 0) return false;
    return true;
  }

  function cellValue(cell) {
    if (!cell) return "";
    var v = cell.getAttribute("data-v");
    return v != null ? v : cell.textContent.replace(/\s+/g, " ").trim();
  }

  function makeSortable(table) {
    if (!table.tHead || !table.tBodies.length) return;
    var heads = table.tHead.rows[0].cells;
    Array.prototype.forEach.call(heads, function (th, col) {
      var kind = th.getAttribute("data-sort") || "natural";
      if (kind === "none") return;
      th.setAttribute("tabindex", "0");
      th.setAttribute("role", "columnheader");
      th.title = th.title || "Sort by this column";
      var sort = function () {
        var asc = th.getAttribute("aria-sort") !== "ascending";
        Array.prototype.forEach.call(heads, function (h) { h.removeAttribute("aria-sort"); });
        th.setAttribute("aria-sort", asc ? "ascending" : "descending");
        var body = table.tBodies[0];
        var rows = Array.prototype.slice.call(body.rows);
        var compare = kind === "number" ? numericCompare : naturalCompare;
        var keyed = rows.map(function (r, i) { return {row: r, key: cellValue(r.cells[col]), at: i}; });
        keyed.sort(function (a, b) {
          var empty = (a.key === "" ? 1 : 0) - (b.key === "" ? 1 : 0);   // no value: last, whichever the direction
          if (empty) return empty;
          var r = compare(a.key, b.key);
          return r ? (asc ? r : -r) : a.at - b.at;
        });
        keyed.forEach(function (k) { body.appendChild(k.row); });
      };
      th.addEventListener("click", sort);
      th.addEventListener("keydown", function (e) { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); sort(); } });
    });
  }

  function makeFilter(input) {
    var table = document.getElementById(input.getAttribute("data-filter-for"));
    if (!table || !table.tBodies.length) return;
    var count = document.querySelector('[data-filter-count="' + table.id + '"]');
    var apply = function () {
      var rows = table.tBodies[0].rows, shown = 0;
      for (var i = 0; i < rows.length; i++) {
        var match = rowMatches(rows[i].textContent, input.value);
        rows[i].style.display = match ? "" : "none";
        if (match) shown++;
      }
      if (count) count.textContent = input.value.trim() ? shown.toLocaleString("en-US") + " of " + rows.length.toLocaleString("en-US") + " shown" : "";
    };
    input.addEventListener("input", apply);
    input.addEventListener("search", apply);
    if (input.value) apply();
  }

  function init() {
    Array.prototype.forEach.call(document.querySelectorAll("table.aw-sortable"), makeSortable);
    Array.prototype.forEach.call(document.querySelectorAll("input[data-filter-for]"), makeFilter);
  }

  if (typeof module !== "undefined" && module.exports) {
    module.exports = {naturalCompare: naturalCompare, numericCompare: numericCompare, rowMatches: rowMatches};
  } else if (root.document) {
    if (root.document.readyState === "loading") root.document.addEventListener("DOMContentLoaded", init);
    else init();
  }
})(typeof window !== "undefined" ? window : this);
