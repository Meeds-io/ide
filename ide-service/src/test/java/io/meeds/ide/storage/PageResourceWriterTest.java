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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.dao.WidgetDAO;
import io.meeds.ide.entity.WidgetEntity;
import io.meeds.ide.model.Widget;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * The files of a page are written together or not at all, on the embedded
 * database, through the transaction woven on {@link PageResourceWriter#write}.
 * The container only gives that transaction its entity manager. The failing
 * write's test fails once {@code atomic = true} is removed: the writes made
 * before the failure are then committed one by one.
 */
@DataJpaTest(showSql = false)
@EnableAutoConfiguration
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ PageResourceWriter.class, WidgetStorage.class })
@TestPropertySource(properties = { "spring.liquibase.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop" })
class PageResourceWriterTest {

  @Autowired
  private EntityManagerFactory entityManagerFactory;

  @Autowired
  private WidgetDAO            widgetDAO;

  @Autowired
  private WidgetStorage        widgetStorage;

  @Autowired
  private PageResourceWriter   pageResourceWriter;

  private EntityManager        entityManager;

  /** Held here: the context keeps a weak reference to it only */
  private PortalContainer      container;

  private ExoContainer         previousContainer;

  @Configuration
  @EntityScan(basePackageClasses = WidgetEntity.class)
  @EnableJpaRepositories(basePackageClasses = WidgetDAO.class)
  static class JpaSliceConfiguration {
  }

  @BeforeEach
  void setUp() {
    entityManager = entityManagerFactory.createEntityManager();
    EntityManagerService entityManagerService = mock(EntityManagerService.class);
    when(entityManagerService.getEntityManager()).thenReturn(entityManager);
    when(entityManagerService.getEntityManagerFactory()).thenReturn(entityManagerFactory);
    container = mock(PortalContainer.class);
    when(container.getComponentInstanceOfType(EntityManagerService.class)).thenReturn(entityManagerService);
    previousContainer = ExoContainerContext.getCurrentContainerIfPresent();
    ExoContainerContext.setCurrentContainer(container);
  }

  @AfterEach
  void tearDown() {
    ExoContainerContext.setCurrentContainer(previousContainer);
    entityManager.close();
    widgetDAO.deleteAll();
  }

  @Test
  void aFailingWriteLeavesTheFilesAsTheyWere() {
    Long id = widgetStorage.createWidget(file("stored")).getId();
    assertThrows(IllegalStateException.class, () -> pageResourceWriter.write(() -> {
      widgetStorage.createWidget(file("created"));
      delete(id);
      throw new IllegalStateException("failure after the writes");
    }));
    assertEquals(List.of("stored"), names());
  }

  @Test
  void theWritesAreCommittedTogether() {
    Long id = widgetStorage.createWidget(file("stored")).getId();
    pageResourceWriter.write(() -> {
      widgetStorage.createWidget(file("created"));
      delete(id);
    });
    assertEquals(List.of("created"), names());
  }

  private void delete(Long id) {
    try {
      widgetStorage.deleteWidgetById(id);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private List<String> names() {
    return widgetDAO.findAll().stream().map(widget -> widget.getProperties().get("resourceName")).toList();
  }

  private Widget file(String name) {
    Widget widget = new Widget();
    widget.setType(WidgetType.CSS);
    widget.setCss("a{}");
    widget.setProperties(Map.of("resourceName", name));
    return widget;
  }

}
