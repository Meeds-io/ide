/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2027 Meeds Association contact@meeds.io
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
package io.meeds.ide.mcp;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.meeds.layout.service.LayoutAclService;

/**
 * A change of a site's style or script is refused before its user is asked to
 * approve it, unless they are an administrator (EXO-98516).
 */
@ExtendWith(MockitoExtension.class)
class StaticResourceRightsPrecheckTest {

  private static final String          TOOL = "set_site_static_resource";

  @Mock
  private LayoutAclService             layoutAclService;

  @InjectMocks
  private StaticResourceRightsPrecheck precheck;

  /** Mutants: the right inverted; the reading tool checked. */
  @Test
  void onlyAnAdministratorMay() {
    assertTrue(precheck.supports(TOOL));
    assertTrue(precheck.checksRights(TOOL));
    assertFalse(precheck.supports("get_site_static_resources"));
    Map<String, Object> arguments = Map.of("siteId", 5);
    String refusal = assertThrows(IllegalArgumentException.class, () -> precheck.check(TOOL, arguments, "samuel")).getMessage();
    assertTrue(refusal.contains("the style or the script of a site. An administrator can."), refusal);
    when(layoutAclService.isAdministrator("samuel")).thenReturn(true);
    assertDoesNotThrow(() -> precheck.check(TOOL, arguments, "samuel"));
  }

}
