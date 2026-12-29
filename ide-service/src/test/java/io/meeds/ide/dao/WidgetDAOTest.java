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
package io.meeds.ide.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.TestPropertySource;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.dao.query.WidgetQueryBuilder;
import io.meeds.ide.entity.WidgetEntity;

/**
 * Runs the widget specifications through Hibernate over the embedded HSQLDB
 * database. Index usage and the other dialects are not covered here.
 */
@DataJpaTest(showSql = false)
@EnableAutoConfiguration
@TestPropertySource(properties = { "spring.liquibase.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.session_factory.statement_inspector=io.meeds.ide.dao.WidgetDAOTest$SqlRecorder" })
class WidgetDAOTest {

  @Autowired
  private TestEntityManager entityManager;

  @Autowired
  private WidgetDAO         widgetDAO;

  @Configuration
  @EntityScan(basePackageClasses = WidgetEntity.class)
  @EnableJpaRepositories(basePackageClasses = WidgetDAO.class)
  static class JpaSliceConfiguration {
  }

  /**
   * Records every SQL statement Hibernate emits
   */
  public static class SqlRecorder implements StatementInspector {
    static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

    @Override
    public String inspect(String sql) {
      STATEMENTS.add(sql);
      return sql;
    }
  }

  @BeforeEach
  void saveWidgets() {
    persist(WidgetType.CSS, Map.of("siteName", "dw", "position", "", "enabled", "true"));
    persist(WidgetType.JS, Map.of("siteName", "/spaces/a_space", "position", "END_OF_BODY", "enabled", "false"));
    persist(WidgetType.APP, Map.of("ownerLayout", "page_1", "draftCopy", "true"));
    persist(WidgetType.APP, Map.of());
    entityManager.flush();
    entityManager.clear();
    SqlRecorder.STATEMENTS.clear();
  }

  @Test
  void hasPropertySelectsTheWidgetsCarryingTheNamedPropertyWithTheirPropertiesInOneQuery() {
    List<WidgetEntity> widgets = widgetDAO.findAll(WidgetQueryBuilder.hasProperty("siteName"));

    assertEquals(List.of("/spaces/a_space", "dw"),
                 widgets.stream().map(widget -> widget.getProperties().get("siteName")).sorted().toList());
    assertEquals(Map.of("siteName", "dw", "position", "", "enabled", "true"),
                 widgets.stream()
                        .filter(widget -> widget.getType() == WidgetType.CSS)
                        .findFirst()
                        .orElseThrow()
                        .getProperties());
    assertEquals(1, SqlRecorder.STATEMENTS.size(), String.join("\n", SqlRecorder.STATEMENTS));
  }

  @Test
  void aPropertyAndItsValueSelectTheWidgetsWithAllTheirPropertiesInOneQuery() {
    List<WidgetEntity> widgets = widgetDAO.findAll(WidgetQueryBuilder.hasProperty("siteName")
                                                                     .and(WidgetQueryBuilder.hasProperties(Map.of("siteName",
                                                                                                                  "dw"))));
    assertEquals(1, widgets.size());
    assertEquals(Map.of("siteName", "dw", "position", "", "enabled", "true"), widgets.get(0).getProperties());
    assertEquals(1, SqlRecorder.STATEMENTS.size(), String.join("\n", SqlRecorder.STATEMENTS));
  }

  @Test
  void hasPropertySelectsNothingForAPropertyNoWidgetCarries() {
    assertEquals(List.of(), widgetDAO.findAll(WidgetQueryBuilder.hasProperty("unknown")));
    assertEquals(1, widgetDAO.findAll(WidgetQueryBuilder.hasProperty("ownerLayout")).size());
  }

  @Test
  void hasPropertiesStillMatchesNameAndValue() {
    Map<String, String> properties = new HashMap<>();
    properties.put("siteName", "dw");
    properties.put("enabled", "true");
    assertEquals(1, widgetDAO.findAll(WidgetQueryBuilder.hasProperties(properties)).size());
    properties.put("enabled", "false");
    assertEquals(List.of(), widgetDAO.findAll(WidgetQueryBuilder.hasProperties(properties)));
  }

  private void persist(WidgetType type, Map<String, String> properties) {
    WidgetEntity entity = new WidgetEntity();
    entity.setType(type);
    entity.setProperties(new HashMap<>(properties));
    entityManager.persist(entity);
  }
}
