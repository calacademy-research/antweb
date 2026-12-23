<%-- Tiles wrapper of imageLikes-body.jsp, the curators' favourite images (title "Favorite images"): forward likes of /list.do?action=likes (ListAction; also /favs.do). --%>
<%@include file="common/antweb-defs.jsp" %>

<%
  String titleString =  "Favorite images - AntWeb";
%>  
  
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%=titleString%>" />
	<tiles:put name="body-content" value="/imageLikes-body.jsp" />	
</tiles:insert>

