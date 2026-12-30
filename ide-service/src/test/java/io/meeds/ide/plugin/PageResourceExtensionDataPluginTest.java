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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.mop.page.PageKey;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.model.PageResourceData;
import io.meeds.ide.service.PageResourceService;

@ExtendWith(MockitoExtension.class)
class PageResourceExtensionDataPluginTest {

  private static final PageKey            PAGE = PageKey.parse("portal::site::home");

  @Mock
  private PageResourceService             pageResourceService;

  @InjectMocks
  private PageResourceExtensionDataPlugin plugin;

  @Test
  void importsWhatItExported() {
    assertNull(plugin.exportData(PAGE));

    List<PageResourceData> files = List.of(new PageResourceData(WidgetType.CSS, "a", "a{}", "", true, null),
                                           new PageResourceData(WidgetType.JS, "b", "run()", "END_OF_HEAD", false, null));
    when(pageResourceService.exportPageResources(PAGE)).thenReturn(files);
    String data = plugin.exportData(PAGE);
    plugin.importData(PAGE, data, "john");
    verify(pageResourceService).importPageResources(PAGE, files, "john");
    // Made from a page without files, the page keeps none
    plugin.importData(PAGE, null, "john");
    verify(pageResourceService).importPageResources(PAGE, List.of(), "john");
  }

  /** The bridge shows another add-on the beans annotated with Service only */
  @Test
  void isVisibleToTheLayoutAddOn() {
    assertEquals("pageResources", plugin.getName());
    assertTrue(PageResourceExtensionDataPlugin.class.isAnnotationPresent(Service.class));
  }

}
