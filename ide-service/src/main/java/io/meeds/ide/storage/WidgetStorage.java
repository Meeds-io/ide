/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io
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
package io.meeds.ide.storage;

import io.meeds.ide.dao.query.WidgetQueryBuilder;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Component;

import io.meeds.ide.dao.WidgetDAO;
import io.meeds.ide.entity.WidgetEntity;
import io.meeds.ide.model.Widget;
import io.meeds.ide.utils.Utils;

import java.util.List;
import java.util.Map;

@Component
public class WidgetStorage {

  private static final String CACHE_NAME               = "ide.widget";

  private static final String WITH_PROPERTY_CACHE_NAME = "ide.widgetsWithProperty";

  private static final String WITH_VALUE_CACHE_NAME    = "ide.widgetsWithPropertyValue";

  @Autowired
  private WidgetDAO           widgetDAO;

  @Cacheable(CACHE_NAME)
  public Widget getWidget(Long id) {
    return widgetDAO.findById(id)
                    .map(Utils::fromEntity)
                    .orElse(null);
  }

  @Caching(evict = {
      @CacheEvict(value = CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_PROPERTY_CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_VALUE_CACHE_NAME, allEntries = true),
  })
  public Widget createWidget(Widget widget) {
    widget.setId(null);
    WidgetEntity widgetEntity = Utils.toEntity(widget);
    widgetEntity = widgetDAO.save(widgetEntity);
    return Utils.fromEntity(widgetEntity);
  }

  @Caching(evict = {
      @CacheEvict(value = CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_PROPERTY_CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_VALUE_CACHE_NAME, allEntries = true),
  })
  public Widget updateWidget(Widget widget) {
    WidgetEntity widgetEntity = Utils.toEntity(widget);
    widgetEntity = widgetDAO.save(widgetEntity);
    return Utils.fromEntity(widgetEntity);
  }

  @Caching(evict = {
      @CacheEvict(value = CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_PROPERTY_CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_VALUE_CACHE_NAME, allEntries = true),
  })
  public void deleteWidgetById(long widgetId) throws ObjectNotFoundException {
    if (!widgetDAO.existsById(widgetId)) {
      throw new ObjectNotFoundException(String.format("Widget with id %s doesn't exist", widgetId));
    }
    widgetDAO.deleteById(widgetId);
  }

  @Caching(evict = {
      @CacheEvict(value = CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_PROPERTY_CACHE_NAME, allEntries = true),
      @CacheEvict(value = WITH_VALUE_CACHE_NAME, allEntries = true),
  })
  public void clearCache() {
    // The annotations empty the caches
  }

  public List<Widget> getWidgetsByProperties(Map<String, String> properties) {
    return widgetDAO.findAll(WidgetQueryBuilder.hasProperties(properties)).stream().map(Utils::fromEntity).toList();
  }

  /**
   * Retrieves the widgets that carry a property of this name, whatever its
   * value, loaded in one query and cached as one entry per property name until
   * any widget is created, updated or deleted
   *
   * @param propertyName the property's name
   * @return the widgets, unmodifiable
   */
  @Cacheable(value = WITH_PROPERTY_CACHE_NAME, sync = true)
  public List<Widget> getWidgetsWithProperty(String propertyName) {
    return widgetDAO.findAll(WidgetQueryBuilder.hasProperty(propertyName)).stream().map(Utils::fromEntity).toList();
  }

  /**
   * Retrieves the widgets that carry a property of this name and value, loaded
   * in one query and cached as one entry per name and value until any widget is
   * created, updated or deleted
   *
   * @param propertyName the property's name
   * @param value the property's value
   * @return the widgets, unmodifiable
   */
  @Cacheable(value = WITH_VALUE_CACHE_NAME, key = "#p0 + '=' + #p1", sync = true)
  public List<Widget> getWidgetsWithPropertyValue(String propertyName, String value) {
    return widgetDAO.findAll(WidgetQueryBuilder.hasProperty(propertyName)
                                               .and(WidgetQueryBuilder.hasProperties(Map.of(propertyName, value))))
                    .stream()
                    .map(Utils::fromEntity)
                    .toList();
  }

  public Widget getWidgetByPortletId(long portletInstanceId) {
    WidgetEntity widgetEntity = widgetDAO.findByPortletId(portletInstanceId);
    return widgetEntity == null ? null : Utils.fromEntity(widgetEntity);
  }

  public boolean existsByPortletInstanceId(Long portletInstanceId) {
    return widgetDAO.existsByPortletId(portletInstanceId);
  }

}
