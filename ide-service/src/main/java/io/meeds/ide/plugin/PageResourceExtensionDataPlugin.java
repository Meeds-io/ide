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
package io.meeds.ide.plugin;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.mop.page.PageKey;

import com.fasterxml.jackson.core.type.TypeReference;

import io.meeds.ide.model.PageResourceData;
import io.meeds.ide.service.PageResourceService;
import io.meeds.layout.plugin.PageExtensionDataPlugin;
import io.meeds.layout.util.JsonUtils;

/**
 * Keeps the CSS and JavaScript files of a page in its templates and exports. A
 * Service, for the layout add-on to find it.
 */
@Service
public class PageResourceExtensionDataPlugin implements PageExtensionDataPlugin {

  public static final String  NAME = "pageResources";

  @Autowired
  private PageResourceService pageResourceService;

  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String exportData(PageKey pageKey) {
    List<PageResourceData> resources = pageResourceService.exportPageResources(pageKey);
    return resources.isEmpty() ? null : JsonUtils.toJsonString(resources);
  }

  @Override
  public void importData(PageKey pageKey, String data, String username) {
    List<PageResourceData> resources = data == null ? List.of() : JsonUtils.fromJsonString(data, new TypeReference<>() {
    });
    pageResourceService.importPageResources(pageKey, resources, username);
  }

}
