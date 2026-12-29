/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.dao.WidgetDAO;
import io.meeds.ide.entity.WidgetEntity;
import io.meeds.ide.model.Widget;

/**
 * Runs {@link WidgetStorage} through Spring's caching proxy over a
 * {@link ConcurrentMapCacheManager}, so that a cache name or key that drifts
 * between a read and its eviction fails here. The production cache manager
 * (portal's KernelCacheManagerAdapter), its sizes and its cluster mode are not
 * covered.
 */
@SpringBootTest(classes = { WidgetStorage.class, WidgetStorageCacheTest.CacheConfiguration.class })
class WidgetStorageCacheTest {

  @MockitoBean
  private WidgetDAO     widgetDAO;

  @Autowired
  private WidgetStorage widgetStorage;

  @Autowired
  private CacheManager  cacheManager;

  @TestConfiguration
  @EnableCaching
  static class CacheConfiguration {
    @Bean
    CacheManager cacheManager() {
      return new ConcurrentMapCacheManager();
    }
  }

  @BeforeEach
  void clearCaches() {
    cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    when(widgetDAO.findAll(any(Specification.class))).thenReturn(List.of(entity(1L)));
    when(widgetDAO.findById(1L)).thenReturn(Optional.of(entity(1L)));
    when(widgetDAO.save(any(WidgetEntity.class))).thenReturn(entity(1L));
    when(widgetDAO.existsById(1L)).thenReturn(true);
  }

  @Test
  void widgetsWithAPropertyAreLoadedOnceAndCachedApartFromWidgetsById() {
    for (int i = 0; i < 3; i++) {
      assertEquals(1, widgetStorage.getWidgetsWithProperty("siteName").size());
      widgetStorage.getWidget(1L);
    }
    verify(widgetDAO, times(1)).findAll(any(Specification.class));
    verify(widgetDAO, times(1)).findById(1L);
    assertEquals(1, ((List<?>) cacheManager.getCache("ide.widgetsWithProperty").get("siteName").get()).size());
    assertEquals(1L, ((Widget) cacheManager.getCache("ide.widget").get(1L).get()).getId());
  }

  @Test
  void widgetsWithAPropertyAreReloadedAfterAnyWidgetWrite() throws Exception {
    widgetStorage.getWidgetsWithProperty("siteName");

    widgetStorage.createWidget(widget());
    widgetStorage.getWidgetsWithProperty("siteName");
    verify(widgetDAO, times(2)).findAll(any(Specification.class));

    widgetStorage.updateWidget(widget());
    widgetStorage.getWidgetsWithProperty("siteName");
    verify(widgetDAO, times(3)).findAll(any(Specification.class));

    widgetStorage.deleteWidgetById(1L);
    widgetStorage.getWidgetsWithProperty("siteName");
    verify(widgetDAO, times(4)).findAll(any(Specification.class));

    widgetStorage.clearCache();
    widgetStorage.getWidgetsWithProperty("siteName");
    verify(widgetDAO, times(5)).findAll(any(Specification.class));
  }

  @Test
  void widgetsWithAPropertyValueAreCachedByValueUntilAnyWidgetWrite() {
    List<Runnable> writes = List.of(() -> widgetStorage.createWidget(widget()),
                                    () -> widgetStorage.updateWidget(widget()),
                                    this::deleteWidget,
                                    widgetStorage::clearCache);
    int reads = 0;
    for (Runnable write : writes) {
      for (int i = 0; i < 2; i++) {
        widgetStorage.getWidgetsWithPropertyValue("pageRef", "portal::site::home");
        widgetStorage.getWidgetsWithPropertyValue("pageRef", "portal::site::other");
      }
      reads += 2;
      verify(widgetDAO, times(reads)).findAll(any(Specification.class));
      write.run();
    }
  }

  private void deleteWidget() {
    try {
      widgetStorage.deleteWidgetById(1L);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  @Test
  void widgetsByPropertiesAreNotCached() {
    Map<String, String> properties = new HashMap<>();
    properties.put("ownerLayout", "page_1");
    widgetStorage.getWidgetsByProperties(properties);
    widgetStorage.getWidgetsByProperties(properties);
    verify(widgetDAO, times(2)).findAll(any(Specification.class));
  }

  private Widget widget() {
    Widget widget = new Widget();
    widget.setId(1L);
    widget.setType(WidgetType.JS);
    widget.setProperties(new HashMap<>(Map.of("siteName", "dw")));
    return widget;
  }

  private WidgetEntity entity(long id) {
    WidgetEntity entity = new WidgetEntity();
    entity.setId(id);
    entity.setType(WidgetType.JS);
    entity.setProperties(new HashMap<>(Map.of("siteName", "dw")));
    return entity;
  }
}
