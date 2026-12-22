<%-- Tiles page of the global forward unboldMessage (used by util.QueryAction): like common/message.jsp, title from
     the request attribute header, body common/unboldMessage-body.jsp. --%><%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/> 
<%
        session.removeAttribute("taxon");
%>

<%@include file="/common/antweb-defs.jsp" %>

<% 
    String header = (String) request.getAttribute("header"); 
    // No title from the action: "AntWeb" (was "message..."). The body then carries the mark id="aw-message-page",
    // by which the tests know a plain message page (tests/e2e/antweb.py classify).
    if (header == null) {
        header = "AntWeb";
        request.setAttribute("awMessagePage", Boolean.TRUE);
    }
%>    
    
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= header %>" />
	<tiles:put name="body-content" value="/common/unboldMessage-body.jsp" />	
</tiles:insert>
