<%-- The one-line citation of AntWeb (version AntwebProps.getAntwebVersion(), a span the page script fills with
     today's date), with the inventory of the page and the day of the last AntCat import (CitationView, D-732), jsp:included by common/copyright.jsp, common/siteNav.jsp (Cite this page), about-body.jsp and
     citing_antweb-body.jsp. --%><%@ page import="org.calacademy.antweb.util.AntwebProps" %><%@ page import="org.calacademy.antweb.util.CitationView" %><%@ page import="org.calacademy.antweb.util.Html" %><%
   String ctView = CitationView.inventory(request), ctAntcat = CitationView.antcatDay(application); %>

<b>Citation:</b> AntWeb. Version <%= AntwebProps.getAntwebVersion() %>.<% if (ctView != null) { %> <span class="cite_inventory"><%= Html.esc(ctView) %></span>.<% } %><% if (ctAntcat != null) { %> <span class="cite_antcat">Names from AntCat, imported <%= Html.esc(ctAntcat) %></span>.<% } %> California Academy of Sciences, online at <a href='https://www.antweb.org'>https://www.antweb.org</a>. Accessed <span class="today"></span>.
