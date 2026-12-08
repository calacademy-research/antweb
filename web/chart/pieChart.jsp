<%-- A d3pie pie chart (div pieChart), statically included twice by overview-body.jsp (Species and Specimens per
     Subfamily) and by overviews-body.jsp. Uses the including page's title, subtitle, footer and jsonData (the
     slices); the including page loads d3 and d3pie.min.js. Docs: docs/numbers.md rows 34 and 35. --%>
<!-- Pie chart genererated by: http://d3pie.org/#generator -->
<div id="pieChart"></div>


<script>
// As wide as the page allows, at most 590 px: a fixed 590 made country, state, bioregion and museum pages scroll
// sideways on a phone (2026-12-08). Height and title size follow the width.
var pieBox = document.getElementById("pieChart");
var pieRoom = (pieBox && pieBox.parentNode && pieBox.parentNode.clientWidth) || 590;
// never wider than the window either: inside an inline element the box has no width to measure
pieRoom = Math.min(pieRoom, document.documentElement.clientWidth - 24);
var pieWidth = Math.max(260, Math.min(590, pieRoom));
var pieSmall = pieWidth < 480;
var pie = new d3pie("pieChart", {
	"header": {
		"title": {
			"text": "<%= title %>",
			"fontSize": pieSmall ? 16 : 22,
			"font": "verdana"
		},
		"subtitle": {
			"text": "<%= subtitle %>",
			"color": "#999999",
			"fontSize": 10,
			"font": "verdana"
		},
		"titleSubtitlePadding": 12
	},
	"footer": {
		"text": "<%= footer %>",
		"color": "#999999",
		"fontSize": 11,
		"font": "open sans",
		"location": "bottom-center"
	},
	"size": {
		"canvasHeight": Math.round(pieWidth * 400 / 590) + (pieSmall ? 40 : 0),
		"canvasWidth": pieWidth,
		"pieOuterRadius": pieSmall ? "70%" : "85%"
	},
	"data": {
		"smallSegmentGrouping": {
			"enabled": true
		},
		"content": [
<%= jsonData %>	
		]
	},
	"labels": {
		"outer": {
			"pieDistance": pieSmall ? 14 : 32
		},
		"inner": {
			"hideWhenLessThanPercentage": 4
		},
		"mainLabel": {
			"font": "verdana"
		},
		"percentage": {
			"color": "#e1e1e1",
			"font": "verdana",
			"decimalPlaces": 0
		},
		"value": {
			"color": "#e1e1e1",
			"font": "verdana"
		},
		"lines": {
			"enabled": true,
			"color": "#cccccc"
		},
		"truncation": {
			"enabled": true
		}
	},
	"effects": {
		"pullOutSegmentOnClick": {
			"effect": "linear",
			"speed": 400,
			"size": 8
		}
	},
	"misc": {
		"colors": {
			"background": "#ffffff"
		}
	}
});
</script>
