/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.ide.plugin.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.meeds.ide.model.Widget;
import io.meeds.ide.service.WidgetService;
import io.meeds.layout.model.PortletInstanceContext;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;

import io.meeds.layout.model.PortletInstancePreference;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(classes = { WidgetPortletInstancePreferencePlugin.class, })
@ExtendWith(MockitoExtension.class)
class WidgetPortletInstancePreferencePluginTest {

  private static final String                   DATA_PREF_NAME      = "data.init";

  private static final String                   WIDGET_ID_PREF_NAME = "widgetId";

  private static final String                   INSTANCE_PREF_NAME  = "portletInstanceId";

  private static final String                   SETTING_NAME        = "name";

  @MockitoBean
  private WidgetService                         widgetService;

  @Autowired
  private WidgetPortletInstancePreferencePlugin widgetPortletInstancePreferencePlugin;

  @Test
  void getPortletName() {
    assertEquals("WidgetPortlet", widgetPortletInstancePreferencePlugin.getPortletName());
  }

  @Test
  void generatePreferences() {
    Map<String, Preference> map = new HashMap<>();
    map.put(DATA_PREF_NAME, new Preference(SETTING_NAME, "value", false));
    map.remove(DATA_PREF_NAME);
    map.put(WIDGET_ID_PREF_NAME, new Preference(SETTING_NAME, "1", false));
    Widget widget = new Widget();
    widget.setJs("Js");
    widget.setHtml("Html");
    widget.setCss("Css");
    when(widgetService.getReadableWidget(1L, null)).thenReturn(widget);
    Portlet preferences = new Portlet(map);
    List<PortletInstancePreference> generatedPreferences =
                                                         widgetPortletInstancePreferencePlugin.generatePreferences(null,
                                                                                                                   preferences,
                                                                                                                   new PortletInstanceContext(false,
                                                                                                                                              null));
    assertNotNull(generatedPreferences);
    assertEquals(1, generatedPreferences.size());
    assertEquals("name", generatedPreferences.getFirst().getName());

    // Export
    generatedPreferences = widgetPortletInstancePreferencePlugin.generatePreferences(null,
                                                                                     preferences,
                                                                                     new PortletInstanceContext(true, null));
    assertNotNull(generatedPreferences);
    assertEquals(2, generatedPreferences.size());
    assertEquals(DATA_PREF_NAME, generatedPreferences.getFirst().getName());
  }

  @Test
  void anUnpublishedCopyAndAnUnknownIdAreExportedAsTheSameEmptyWidgetWithNoWidgetId() throws ObjectNotFoundException {
    Widget copy = new Widget();
    copy.setId(1L);
    copy.setHtml("Html");
    copy.setJs("Js");
    // the ungated read hands the copy over and refuses the unknown id apart; the export asks as a reader that is none
    when(widgetService.getWidget(1L)).thenReturn(copy);
    when(widgetService.isDraftCopy(copy)).thenReturn(true);
    when(widgetService.getWidget(2L)).thenThrow(new ObjectNotFoundException("Widget with id 2 doesn't exists"));
    when(widgetService.getReadableWidget(1L, null)).thenReturn(null);
    when(widgetService.getReadableWidget(2L, null)).thenReturn(null);

    List<PortletInstancePreference> exportedCopy = export("1");

    assertEquals(1, exportedCopy.size());
    assertEquals(DATA_PREF_NAME, exportedCopy.getFirst().getName());
    assertFalse(exportedCopy.getFirst().getValue().contains("Html"));
    assertFalse(exportedCopy.getFirst().getValue().contains("Js"));
    List<PortletInstancePreference> exportedUnknown = export("2");
    assertEquals(1, exportedUnknown.size());
    assertEquals(exportedCopy.getFirst().getName(), exportedUnknown.getFirst().getName());
    assertEquals(exportedCopy.getFirst().getValue(), exportedUnknown.getFirst().getValue());
  }

  @Test
  void aWindowWithoutAWholeNumberWidgetIdIsExportedAsAnEmptyWidget() {
    Map<String, Preference> map = new HashMap<>();
    map.put(SETTING_NAME, new Preference(SETTING_NAME, "value", false));
    List<PortletInstancePreference> withoutId =
                                              widgetPortletInstancePreferencePlugin.generatePreferences(null,
                                                                                                        new Portlet(map),
                                                                                                        new PortletInstanceContext(true,
                                                                                                                                   null));

    for (List<PortletInstancePreference> exported : List.of(withoutId, export("none"))) {
      assertEquals(1, exported.size());
      assertEquals(DATA_PREF_NAME, exported.getFirst().getName());
    }
  }

  @Test
  void aWindowWithOnlyItsCatalogInstanceIsExportedWithTheWidgetOfTheInstance() {
    Widget instanceWidget = new Widget();
    instanceWidget.setId(7L);
    instanceWidget.setHtml("Html");
    instanceWidget.setJs("Js");
    instanceWidget.setCss("Css");
    when(widgetService.getWidgetByPortletId(3L)).thenReturn(instanceWidget);
    Preference instanceId = new Preference(SETTING_NAME, "3", false);

    for (Map<String, Preference> map : List.of(Map.of(INSTANCE_PREF_NAME, instanceId),
                                               Map.of(INSTANCE_PREF_NAME,
                                                      instanceId,
                                                      WIDGET_ID_PREF_NAME,
                                                      new Preference(SETTING_NAME, "none", false)))) {
      List<PortletInstancePreference> exported = export(new HashMap<>(map));
      assertEquals(2, exported.size());
      assertTrue(exported.getFirst().getValue().contains("Html"));
      assertEquals(WIDGET_ID_PREF_NAME, exported.getLast().getName());
      assertEquals("7", exported.getLast().getValue());
    }
  }

  private List<PortletInstancePreference> export(String widgetId) {
    Map<String, Preference> map = new HashMap<>();
    map.put(WIDGET_ID_PREF_NAME, new Preference(SETTING_NAME, widgetId, false));
    return export(map);
  }

  private List<PortletInstancePreference> export(Map<String, Preference> map) {
    return widgetPortletInstancePreferencePlugin.generatePreferences(null,
                                                                     new Portlet(map),
                                                                     new PortletInstanceContext(true, null));
  }

}
