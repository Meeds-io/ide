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

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import org.apache.commons.lang3.math.NumberUtils;
import io.meeds.ide.model.Widget;
import io.meeds.ide.service.WidgetService;
import io.meeds.layout.model.PortletInstanceContext;
import io.meeds.social.util.JsonUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.pom.spi.portlet.Preference;

import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.plugin.PortletInstancePreferencePlugin;

@Service
public class WidgetPortletInstancePreferencePlugin implements PortletInstancePreferencePlugin {

  private static final String WIDGET_ID_PARAM           = "widgetId";

  private static final String PORTLET_INSTANCE_ID_PARAM = "portletInstanceId";

  private static final String DATA_INIT_PREFERENCE_NAME = "data.init";

  private final WidgetService widgetService;

  public WidgetPortletInstancePreferencePlugin(WidgetService widgetService) {
    this.widgetService = widgetService;
  }

  @Override
  public String getPortletName() {
    return "WidgetPortlet";
  }

  @Override
  public List<PortletInstancePreference> generatePreferences(Application application,
                                                             Portlet preferences,
                                                             PortletInstanceContext portletInstanceContext) {
    if (portletInstanceContext != null && portletInstanceContext.isExport()) {
      if (preferences != null && preferences.getPreference(DATA_INIT_PREFERENCE_NAME) != null
          && preferences.getPreference(DATA_INIT_PREFERENCE_NAME).getValue() != null) {
        return Collections.singletonList(new PortletInstancePreference(DATA_INIT_PREFERENCE_NAME,
                                                                       preferences.getPreference(DATA_INIT_PREFERENCE_NAME)
                                                                                  .getValue()));
      } else {
        long widgetId = readId(preferences, WIDGET_ID_PARAM);
        // an export has no reader: an unpublished copy, like an id no widget has, reads as no widget;
        // a window with no widget id renders the widget of its catalog instance
        Widget widget = widgetId > 0 ? widgetService.getReadableWidget(widgetId, null) : getInstanceWidget(preferences);
        Map<String, String> content = new HashMap<>();
        if (widget == null) {
          // the template starts from an empty widget
          content.put("html", null);
          content.put("js", null);
          content.put("css", null);
          return List.of(new PortletInstancePreference(DATA_INIT_PREFERENCE_NAME, JsonUtils.toJsonString(content)));
        }
        content.put("html", widget.getHtml());
        content.put("js", widget.getJs());
        content.put("css", widget.getCss());
        return List.of(new PortletInstancePreference(DATA_INIT_PREFERENCE_NAME, JsonUtils.toJsonString(content)),
                       new PortletInstancePreference(WIDGET_ID_PARAM, String.valueOf(widget.getId())));
      }
    } else {
      return StreamSupport.stream(preferences.spliterator(), false)
                          .map(p -> new PortletInstancePreference(p.getName(), p.getValue()))
                          .toList();
    }
  }

  private Widget getInstanceWidget(Portlet preferences) {
    long portletInstanceId = readId(preferences, PORTLET_INSTANCE_ID_PARAM);
    return portletInstanceId > 0 ? widgetService.getWidgetByPortletId(portletInstanceId) : null;
  }

  // no value, or one that isn't a whole number, reads as 0, an id no widget has
  private static long readId(Portlet preferences, String name) {
    Preference preference = preferences == null ? null : preferences.getPreference(name);
    return preference == null ? 0L : NumberUtils.toLong(preference.getValue());
  }
}
