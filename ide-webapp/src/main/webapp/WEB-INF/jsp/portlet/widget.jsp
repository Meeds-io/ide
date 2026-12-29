<%@page import="org.exoplatform.portal.application.PortalRequestContext"%>
<%@page import="io.meeds.ide.model.Widget"%>
<%@page import="java.time.ZoneOffset"%>
<%@page import="io.meeds.ide.service.WidgetService"%>
<%@page import="org.exoplatform.container.ExoContainerContext"%>
<%@page import="io.meeds.ide.portlet.WidgetPortlet"%>
<%@taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet"%>
<portlet:defineObjects />
<%
  Long widgetId = WidgetPortlet.toId((String[]) request.getAttribute("widgetId"));
  Widget widget = widgetId == null ? null : ExoContainerContext.getService(WidgetService.class)
      .getReadableWidget(widgetId, request.getRemoteUser());
  if (widget != null) {
    long widgetLastModified = widget.getModifiedDate()
       .toEpochSecond(ZoneOffset.UTC);
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light"
    id="WidgetPortlet<%=renderRequest.getWindowID()%>">
    <link href="/ide/rest/widgets/<%=widgetId%>/css?v=<%=widgetLastModified%>"  type="text/css" rel="stylesheet">
    <script src="/ide/rest/widgets/<%=widgetId%>/js?v=<%=widgetLastModified%>" type="text/javascript"></script>
    <div class="application-body full-width">
      <%= widget.getHtml() == null ? "" : widget.getHtml() %>
    </div>
  </div>
</div>
<% } %>