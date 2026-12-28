/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.ide.portlet;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.webui.Utils;

import io.meeds.ide.model.Widget;
import io.meeds.ide.service.WidgetService;

class WidgetPortletTest {

  /**
   * Layout reads the init-param from the deployed {@code portlet.xml}, and no
   * Java code of this repo does, so the descriptor itself is what names the
   * preferences an administrator alone writes through the layout API.
   */
  @Test
  void widgetPortletNamesItsFirstContentAsAnAdministratorPreference() throws Exception {
    assertEquals(List.of(WidgetService.DATA_INIT_PREFERENCE),
                 initParameterNames("WidgetPortlet", "layout-administrator-preferences"));
  }

  @Test
  void toIdReadsAWholeNumberAboveZeroAndNothingElse() {
    assertEquals(Long.valueOf(12), WidgetPortlet.toId(new String[] { "12" }));
    assertNull(WidgetPortlet.toId(null));
    assertNull(WidgetPortlet.toId(new String[0]));
    for (String value : Arrays.asList(null, "", " ", "1.5", "12 ", "12abc", "0x1", "99999999999999999999", "0", "-5")) {
      assertNull(WidgetPortlet.toId(new String[] { value }), value);
    }
  }

  @Test
  void aWindowWithoutAWholeNumberIdIsLeftAsItIs() throws Exception {
    RenderRequest request = mock(RenderRequest.class);
    PortletPreferences preferences = mock(PortletPreferences.class);
    when(request.getPreferences()).thenReturn(preferences);
    when(preferences.getValue("portletInstanceId", null)).thenReturn("none");

    assertDoesNotThrow(() -> new WidgetPortlet().checkPreferences(request));

    verify(preferences, never()).setValue(anyString(), any());
  }

  @Test
  @SuppressWarnings("unchecked")
  void aWindowWithACatalogInstanceAndNoWholeNumberWidgetIdTakesTheWidgetOfTheInstance() throws Exception {
    RenderRequest request = mock(RenderRequest.class);
    PortletPreferences preferences = mock(PortletPreferences.class);
    when(request.getPreferences()).thenReturn(preferences);
    when(preferences.getValue("portletInstanceId", null)).thenReturn("3");
    when(preferences.getValue("widgetId", null)).thenReturn("none");
    Widget widget = new Widget();
    widget.setId(9L);
    WidgetService widgetService = mock(WidgetService.class);
    when(widgetService.getWidgetByPortletId(3L)).thenReturn(widget);
    LayoutService layoutService = mock(LayoutService.class);
    Application application = mock(Application.class);
    ApplicationState state = mock(ApplicationState.class);
    Portlet windowPreferences = new Portlet();
    when(application.getState()).thenReturn(state);
    when(layoutService.getApplicationModel("window")).thenReturn(application);
    when(layoutService.load(state)).thenReturn(windowPreferences);
    UIPortlet uiPortlet = mock(UIPortlet.class);
    when(uiPortlet.getStorageId()).thenReturn("window");

    try (MockedStatic<ExoContainerContext> container = mockStatic(ExoContainerContext.class);
         MockedStatic<Utils> utils = mockStatic(Utils.class);
         MockedStatic<UIPortlet> portlets = mockStatic(UIPortlet.class)) {
      container.when(() -> ExoContainerContext.getService(WidgetService.class)).thenReturn(widgetService);
      container.when(() -> ExoContainerContext.getService(LayoutService.class)).thenReturn(layoutService);
      utils.when(Utils::getViewerIdentity).thenReturn(mock(Identity.class));
      portlets.when(UIPortlet::getCurrentUIPortlet).thenReturn(uiPortlet);

      new WidgetPortlet().checkPreferences(request);
    }

    verify(preferences).setValue("widgetId", "9");
    verify(layoutService).save(state, windowPreferences);
    assertEquals("9", windowPreferences.getValue("widgetId"));
  }

  private List<String> initParameterNames(String portletName, String parameter) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    Document descriptor = factory.newDocumentBuilder().parse(new File("src/main/webapp/WEB-INF/portlet.xml"));
    NodeList portlets = descriptor.getElementsByTagName("portlet");
    List<String> names = new ArrayList<>();
    for (int i = 0; i < portlets.getLength(); i++) {
      Element portlet = (Element) portlets.item(i);
      if (portletName.equals(text(portlet, "portlet-name"))) {
        NodeList initParams = portlet.getElementsByTagName("init-param");
        for (int j = 0; j < initParams.getLength(); j++) {
          Element initParam = (Element) initParams.item(j);
          if (parameter.equals(text(initParam, "name"))) {
            names.addAll(Arrays.asList(text(initParam, "value").split(",")));
          }
        }
      }
    }
    return names;
  }

  private String text(Element element, String tag) {
    return element.getElementsByTagName(tag).item(0).getTextContent().trim();
  }

}
