/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.ide.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.model.SiteScript;
import io.meeds.ide.model.Widget;
import io.meeds.layout.service.LayoutAclService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SiteConsentServiceTest {

  private static final SiteKey SITE  = SiteKey.portal("site");

  private static final String  RULES = """
      {"hash":"h","months":6,"block":"b","categories":[
        {"id":"necessary","necessary":true,"items":["js-3"]},
        {"id":"audience","items":["js-1","js-copied"]},
        {"id":"empty"}]}
      """;

  @Mock
  private LayoutService         layoutService;

  @Mock
  private LayoutAclService      layoutAclService;

  @Mock
  private StaticResourceService staticResourceService;

  @Mock
  private PageResourceService   pageResourceService;

  @InjectMocks
  private SiteConsentService    service;

  private PortalConfig          site;

  @BeforeEach
  void setUp() {
    site = new PortalConfig("portal", "site");
    when(layoutService.getPortalConfig(SITE)).thenReturn(site);
  }

  @Test
  void onlyACoveredScriptWaitsForItsCategory() {
    assertNull(service.getAwaitedCategory(js(1, Map.of()), SITE), "no consent on the site");

    site.setProperty(SiteConsentService.SITE_CONSENT_PROPERTY, RULES);

    assertEquals("audience", service.getAwaitedCategory(js(1, Map.of()), SITE));
    assertEquals("audience", service.getAwaitedCategory(js(7, Map.of(SiteConsentService.CONSENT_KEY, "js-copied")), SITE));
    assertNull(service.getAwaitedCategory(js(2, Map.of()), SITE), "in no category");
    assertNull(service.getAwaitedCategory(js(3, Map.of()), SITE), "necessary");
    assertNull(service.getAwaitedCategory(js(1, Map.of()), SiteKey.portal("other")), "another site");
    assertNull(service.getAwaitedCategory(js(1, Map.of()), null));
    Widget css = js(1, Map.of());
    css.setType(WidgetType.CSS);
    assertNull(service.getAwaitedCategory(css, SITE));
  }

  @Test
  void unreadableRulesLetNoScriptLoad() {
    site.setProperty(SiteConsentService.SITE_CONSENT_PROPERTY, "{");
    assertEquals("", service.getAwaitedCategory(js(1, Map.of()), SITE), "waits for a category no site has");
    site.setProperty(SiteConsentService.SITE_CONSENT_PROPERTY, "{}");
    assertNull(service.getAwaitedCategory(js(1, Map.of()), SITE));
  }

  @Test
  void aFileWithoutPropertiesIsKnownByItsId() {
    Widget resource = js(4, Map.of());
    resource.setProperties(null);
    assertEquals("js-4", SiteConsentService.getConsentKey(resource));
  }

  @Test
  void listsTheScriptsOfTheSiteThenOfItsPages() throws Exception {
    when(layoutAclService.canViewSite(SITE, "editor")).thenReturn(true);
    when(layoutAclService.canEditSite(SITE, "editor")).thenReturn(true);
    Page pricing = new Page();
    pricing.setTitle("Pricing");
    when(layoutService.getPage(PageKey.parse("portal::site::pricing"))).thenReturn(pricing);
    when(layoutAclService.canViewPage(PageKey.parse("portal::site::pricing"), "editor")).thenReturn(true);
    when(staticResourceService.getDisplayedSiteJsFiles("site")).thenReturn(List.of(js(1, Map.of())));
    when(pageResourceService.getSitePagesJsFiles(SITE)).thenReturn(List.of(js(2, Map.of("pageRef", "portal::site::pricing")),
                                                                             js(3, Map.of("pageRef", "portal::site::gone")),
                                                                             js(4, Map.of("pageRef", "portal::site::secret"))));

    assertEquals(List.of(new SiteScript("js-1", "file1", false, null),
                         new SiteScript("js-2", "file2", true, "Pricing"),
                         // A page the editor may not view, as one that is gone: listed without its title
                         new SiteScript("js-3", "file3", true, null),
                         new SiteScript("js-4", "file4", true, null)),
                 service.getSiteScripts(SITE, "editor"));
  }

  @Test
  void onlyAnEditorOfTheSiteListsItsScripts() {
    SiteKey unknownSite = SiteKey.portal("unknown");
    when(layoutAclService.canViewSite(SITE, "viewer")).thenReturn(true);
    assertThrows(ObjectNotFoundException.class, () -> service.getSiteScripts(unknownSite, "viewer"));
    assertThrows(ObjectNotFoundException.class, () -> service.getSiteScripts(SITE, "stranger"));
    assertThrows(IllegalAccessException.class, () -> service.getSiteScripts(SITE, "viewer"));
  }

  private Widget js(long id, Map<String, String> properties) {
    Widget widget = new Widget();
    widget.setId(id);
    widget.setType(WidgetType.JS);
    widget.setProperties(new HashMap<>(properties));
    widget.getProperties().put(StaticResourceService.RESOURCE_NAME, "file" + id);
    return widget;
  }

}
