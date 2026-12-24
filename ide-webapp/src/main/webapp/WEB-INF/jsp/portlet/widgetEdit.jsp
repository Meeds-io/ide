<%@page import="io.meeds.ide.portlet.WidgetPortlet"%>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<%
  Long widgetId = WidgetPortlet.toId((String[]) request.getAttribute("widgetId"));
  Long portletInstanceId = WidgetPortlet.toId((String[]) request.getAttribute("portletInstanceId"));
  if (widgetId != null) {
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light"
    id="WidgetEditor">
    <script type="text/javascript">
      require(['SHARED/WidgetEditor'], app => app.init(<%=widgetId%>, <%=portletInstanceId%>));
    </script>
  </div>
</div>
<% } %>
