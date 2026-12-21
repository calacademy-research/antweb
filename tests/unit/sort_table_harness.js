// Runs web/common/sortTable.js (the sortable, filterable tables of the collection and locality pages) outside a
// browser: node sort_table_harness.js <path to sortTable.js>. Prints one JSON object for
// tests/unit/test_collection_locality_pages.py.
const path = require("path");
const lib = require(path.resolve(process.argv[2]));
const codes = ["BLF1862(01)-11", "BLF1862(01)-2", "BLF1862(01)-1", "BLF1862(02)-1", "BLF01862", "blf1862(01)-10", "ANTC2113", "ANTC999"];
const out = {
  sorted: codes.slice().sort(lib.naturalCompare),
  equal: lib.naturalCompare("blf1862", "BLF1862"),
  numbersBeforeLonger: lib.naturalCompare("casent0000009", "casent0000010") < 0,
  emptyLast: ["b", "", "a"].sort(lib.naturalCompare),
  numeric: ["10", "9", "100", "0"].sort(lib.numericCompare),
  matches: [lib.rowMatches("CASENT0103190 Polyrhachis amana worker", "amana"), lib.rowMatches("CASENT0103190 Polyrhachis amana worker", "POLY  work"),
            lib.rowMatches("CASENT0103190 Polyrhachis amana worker", "queen"), lib.rowMatches("anything", "  ")],
};
console.log(JSON.stringify(out));
