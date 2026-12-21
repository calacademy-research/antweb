<%-- Rows without a value (a label and nothing after it) are hidden; a link at the end of the data block shows
     them again (Brian 2026-12-09: 15 of 40 rows were empty on CASENT0102117); on the specimen page the link sits
     under Specimen Information (the element with id empty_rows_here). Included at the end of the specimen,
     collection and locality pages. Without JavaScript every row shows, as before. A section heading with only
     hidden rows under it is hidden too; the link carries role and aria-expanded for screen readers. --%>
<script>
(function () {
  var block = document.getElementById("overview_data");
  if (!block) return;
  var rows = [];
  // only the data rows, which are direct children of the block: never a list inside curator notes, the name
  // history or another include
  var lists = [];
  for (var u = block.firstElementChild; u; u = u.nextElementSibling) if (u.tagName === "UL") lists.push(u);
  for (var i = 0; i < lists.length; i++) {
    var items = [];
    for (var c = lists[i].firstElementChild; c; c = c.nextElementSibling) if (c.tagName === "LI") items.push(c);
    // the label is the first item (bold on the specimen page, plain on the collection and locality pages)
    if (!items.length || !items[0].textContent.trim()) continue;
    if (items.length === 1 && !items[0].querySelector("b")) continue;   // a one-item list that is not a label
    var hasValue = false;
    for (var j = 1; j < items.length; j++) {
      if (items[j].textContent.trim() || items[j].querySelector("img, a, input, select, textarea, button, form")) { hasValue = true; break; }
    }
    if (!hasValue) rows.push(lists[i]);
  }
  if (!rows.length) return;
  if (document.getElementById("empty_rows_toggle")) return;   // the script is included once per page
  for (var k = 0; k < rows.length; k++) rows[k].classList.add("empty_row");
  // a section heading with hidden rows under it and nothing else a reader sees is hidden with them
  for (var h = block.firstElementChild; h; h = h.nextElementSibling) {
    if (h.tagName !== "H3") continue;
    var hidden = 0, other = false;
    for (var n = h.nextSibling; n && !(n.nodeType === 1 && n.tagName === "H3"); n = n.nextSibling) {
      if (n.nodeType === 3) { if (n.textContent.trim()) other = true; continue; }
      if (n.nodeType !== 1 || n.tagName === "SCRIPT") continue;
      if (n.tagName === "UL" && n.classList.contains("empty_row")) { hidden++; continue; }
      if (n.textContent.trim() || n.querySelector("img, a, input, select, textarea, button, form")) other = true;
    }
    if (hidden && !other) h.classList.add("empty_section");
  }
  var word = rows.length === 1 ? " empty field" : " empty fields";
  var p = document.createElement("p");
  p.id = "empty_rows_toggle";
  var a = document.createElement("a");
  a.href = "#";
  a.setAttribute("role", "button");
  a.setAttribute("aria-expanded", "false");
  a.textContent = "Show " + rows.length + word;
  a.onclick = function () {
    var showing = block.classList.toggle("show_empty_rows");
    a.textContent = (showing ? "Hide " : "Show ") + rows.length + word;
    a.setAttribute("aria-expanded", showing ? "true" : "false");
    return false;
  };
  p.appendChild(a);
  // the specimen page marks the place: directly under Specimen Information (2026-12-21; it was the last line of
  // the page, below the curator and admin blocks). Elsewhere: the end of the data block.
  var here = document.getElementById("empty_rows_here");
  if (here && here.parentNode === block) block.insertBefore(p, here);
  else block.appendChild(p);
})();
</script>
