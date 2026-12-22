// The filter box and letter index above a long list of names (browse.do: the species of a genus, the genera of a
// subfamily; taxonReportBody.jsp, 2026-12-21). Typing narrows the rows to the names that hold what was typed; a
// letter jumps to the first name starting with it. Nothing is sent to the server. The three pure functions are
// tested by tests/unit/test_taxon_pages_review.py.
(function (global) {
  "use strict";

  function clean(name) {
    return String(name == null ? "" : name).replace(/\u2020/g, "").replace(/\s+/g, " ").trim();
  }

  // True when the row's name holds what was typed (case does not matter; nothing typed keeps every row).
  function matches(name, typed) {
    var q = clean(typed).toLowerCase();
    return !q || clean(name).toLowerCase().indexOf(q) >= 0;
  }

  // The word of a name the list goes by: the species name when every row is of one genus ("Camponotus maculatus"),
  // else the first word.
  function keyWords(names) {
    var cleaned = names.map(clean);
    var first = cleaned.map(function (n) { return n.split(" ")[0]; });
    var oneGenus = cleaned.length > 1 && first.every(function (w) { return w === first[0]; })
        && cleaned.every(function (n) { return n.indexOf(" ") > 0; });
    return cleaned.map(function (n) { return oneGenus ? n.split(" ")[1] : n.split(" ")[0]; });
  }

  // The first letters (A to Z) of the names, each once, in alphabetical order.
  function letters(names) {
    var seen = {};
    keyWords(names).forEach(function (w) {
      var c = (w || "").charAt(0).toUpperCase();
      if (c >= "A" && c <= "Z") seen[c] = true;
    });
    return Object.keys(seen).sort();
  }

  function withCommas(n) {
    return String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  }

  // "12 of 1,600 shown"; nothing when every row is shown.
  function countText(shown, total) {
    return shown === total ? "" : withCommas(shown) + " of " + withCommas(total) + " shown";
  }

  global.antwebListFilter = { matches: matches, letters: letters, countText: countText };

  function start() {
    var box = document.getElementById("list_filter_box");
    if (!box) return;
    var rows = Array.prototype.slice.call(document.querySelectorAll(".aw-list .specimen_layout"));
    var nameOf = function (row) {
      var a = row.querySelector(".sd_name a[href*='description.do']") || row.querySelector(".sd_name");
      return a ? a.textContent : "";
    };
    var names = rows.map(nameOf);
    var count = document.getElementById("list_filter_count");
    box.addEventListener("input", function () {
      var shown = 0;
      rows.forEach(function (row, i) {
        var keep = matches(names[i], box.value);
        row.style.display = keep ? "" : "none";
        if (keep) shown++;
      });
      if (count) count.textContent = countText(shown, rows.length);
    });
    var holder = document.getElementById("list_letters");
    var min = holder ? parseInt(holder.getAttribute("data-min-rows"), 10) || 0 : 0;
    if (!holder || rows.length <= min) return;
    var keys = keyWords(names);
    holder.appendChild(document.createTextNode("Jump to: "));
    letters(names).forEach(function (letter) {
      var a = document.createElement("a");
      a.href = "#";
      a.textContent = letter;
      a.style.margin = "0 3px";
      a.addEventListener("click", function (event) {
        event.preventDefault();
        if (box.value) { box.value = ""; box.dispatchEvent(new Event("input")); }
        for (var i = 0; i < rows.length; i++) {
          if ((keys[i] || "").charAt(0).toUpperCase() === letter) { rows[i].scrollIntoView({ block: "center" }); break; }
        }
      });
      holder.appendChild(a);
    });
  }

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", start);
  else start();
})(window);
