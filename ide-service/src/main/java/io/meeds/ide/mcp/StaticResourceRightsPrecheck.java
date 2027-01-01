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

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import io.meeds.layout.service.LayoutAclService;
import io.meeds.mcp.server.plugin.McpToolCallPrecheck;
import io.meeds.mcp.server.util.McpToolRights;

/**
 * Refuses a change of a site's style or script before its user is asked to
 * approve it, when they are no administrator (EXO-98516). It changes nothing
 * and replaces no check: {@link StaticResourceMcpTool} reads the right again
 * when the call runs.
 */
@Service(StaticResourceRightsPrecheck.BEAN_NAME)
@Profile("mcp-server")
public class StaticResourceRightsPrecheck implements McpToolCallPrecheck {

  /** The bean's name, unique across the add-ons' prechecks. */
  public static final String     BEAN_NAME = "staticResourceRightsPrecheck";

  private static final String    TOOL      = "set_site_static_resource";

  private final LayoutAclService layoutAclService;

  /**
   * @param layoutAclService tells who is an administrator
   */
  @Autowired
  public StaticResourceRightsPrecheck(LayoutAclService layoutAclService) {
    this.layoutAclService = layoutAclService;
  }

  /**
   * @param toolName the MCP tool name
   * @return true for {@value #TOOL} only
   */
  @Override
  public boolean supports(String toolName) {
    return TOOL.equals(toolName);
  }

  /**
   * @param toolName the MCP tool name
   * @return true for the tool this precheck supports
   */
  @Override
  public boolean checksRights(String toolName) {
    return supports(toolName);
  }

  /**
   * @param toolName the MCP tool name
   * @param arguments the call arguments, camel-case keys
   * @param username the user the call runs as
   * @throws IllegalArgumentException with a text written for the assistant when
   *           the user is no administrator
   */
  @Override
  public void check(String toolName, Map<String, Object> arguments, String username) {
    if (!layoutAclService.isAdministrator(username)) {
      throw McpToolRights.notAllowed("change the style or the script of a site", McpToolRights.ADMINISTRATOR);
    }
  }

}
