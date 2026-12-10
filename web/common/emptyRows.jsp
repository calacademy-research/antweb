<%-- Rows without a value (a label and nothing after it) are hidden; a link at the end of the data block shows
     them again (Brian 2026-12-09: 15 of 40 rows were empty on CASENT0102117). Included at the end of the specimen,
     collection and locality pages. Without JavaScript every row shows, as before. --%>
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
  for (var k = 0; k < rows.length; k++) rows[k].classList.add("empty_row");
  var word = rows.length === 1 ? " empty field" : " empty fields";
  var p = document.createElement("p");
  p.id = "empty_rows_toggle";
  var a = document.createElement("a");
  a.href = "#";
  a.textContent = "Show " + rows.length + word;
  a.onclick = function () {
    var showing = block.classList.toggle("show_empty_rows");
    a.textContent = (showing ? "Hide " : "Show ") + rows.length + word;
    return false;
  };
  p.appendChild(a);
  block.appendChild(p);
})();
</script>
