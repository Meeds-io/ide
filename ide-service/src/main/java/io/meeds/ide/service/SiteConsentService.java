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
package io.meeds.ide.service;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.model.SiteScript;
import io.meeds.ide.model.Widget;
import io.meeds.layout.service.LayoutAclService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The JavaScript files of a site and of its pages that wait for the visitor's
 * consent: the site property holds the cookie categories of the site and what
 * each one covers, and a covered file is known there by its key.
 */
@Service
public class SiteConsentService {

  /** The site property holding the consent rules in force */
  public static final String        SITE_CONSENT_PROPERTY = "consent";

  /** Property of a file made from another one: the key of the first one */
  public static final String        CONSENT_KEY           = "consentKey";

  public static final String        SITE_NOT_FOUND        = "Site doesn't exist";

  public static final String        SITE_NOT_EDITABLE     = "Site isn't editable for the user";

  private static final String       KEY_PREFIX            = "js-";

  /** No category has this id: what waits for it is never loaded */
  private static final String       UNKNOWN_CATEGORY      = "";

  private static final Log          LOG                   = ExoLogger.getLogger(SiteConsentService.class);

  // A category that doesn't say it is necessary isn't
  private static final ObjectMapper MAPPER                =
                                           JsonMapper.builder()
                                                     .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                                                     .build();

  @Autowired
  private LayoutService             layoutService;

  @Autowired
  private LayoutAclService          layoutAclService;

  @Autowired
  private StaticResourceService     staticResourceService;

  @Autowired
  private PageResourceService       pageResourceService;

  /**
   * @param  resource a CSS or JavaScript file of a site or of a page
   * @return          its key: the one of the file it is a copy of, else its own.
   *                  A file imported from another server may share the key of an
   *                  unrelated one: it is then blocked with it, never loaded
   *                  without the consent asked for it
   */
  public static String getConsentKey(Widget resource) {
    String consentKey = resource.getProperties() == null ? null : resource.getProperties().get(CONSENT_KEY);
    if (StringUtils.isNotBlank(consentKey)) {
      return consentKey;
    }
    return KEY_PREFIX + resource.getId();
  }

  /**
   * @param  resource the widget displayed
   * @param  siteKey  the site it is displayed on
   * @return          the id of the category whose acceptance its script waits
   *                  for, null when it is loaded at once
   */
  public String getAwaitedCategory(Widget resource, SiteKey siteKey) {
    if (resource.getType() != WidgetType.JS || siteKey == null) {
      return null;
    }
    PortalConfig site = layoutService.getPortalConfig(siteKey);
    String rules = site == null ? null : site.getProperty(SITE_CONSENT_PROPERTY);
    if (StringUtils.isBlank(rules)) {
      return null;
    }
    String key = getConsentKey(resource);
    try {
      return MAPPER.readValue(rules, ConsentRules.class)
                   .categories()
                   .stream()
                   .filter(category -> !category.necessary() && category.items() != null && category.items().contains(key))
                   .map(ConsentCategory::id)
                   .findFirst()
                   .orElse(null);
    } catch (JacksonException e) {
      LOG.warn("The consent rules of site {} can't be read, its JavaScript files are not loaded", siteKey, e);
      return UNKNOWN_CATEGORY;
    }
  }

  /**
   * @param  siteKey                 a site
   * @param  username                the user who reads
   * @return                         the JavaScript files its pages load, the
   *                                 site's then its pages'
   * @throws ObjectNotFoundException when the site doesn't exist
   * @throws IllegalAccessException  when the user can't edit the site
   */
  public List<SiteScript> getSiteScripts(SiteKey siteKey, String username) throws ObjectNotFoundException,
                                                                            IllegalAccessException {
    if (layoutService.getPortalConfig(siteKey) == null || !layoutAclService.canViewSite(siteKey, username)) {
      throw new ObjectNotFoundException(SITE_NOT_FOUND);
    } else if (!layoutAclService.canEditSite(siteKey, username)) {
      throw new IllegalAccessException(SITE_NOT_EDITABLE);
    }
    List<SiteScript> scripts = new ArrayList<>();
    staticResourceService.getDisplayedSiteJsFiles(siteKey.getName())
                         .forEach(resource -> scripts.add(toSiteScript(resource, false, null)));
    pageResourceService.getSitePagesJsFiles(siteKey)
                       .forEach(resource -> scripts.add(toSiteScript(resource, true, getPageTitle(resource, username))));
    return scripts;
  }

  private SiteScript toSiteScript(Widget resource, boolean ofPage, String pageTitle) {
    return new SiteScript(getConsentKey(resource),
                          resource.getProperties().get(StaticResourceService.RESOURCE_NAME),
                          ofPage,
                          pageTitle);
  }

  /**
   * @return the title of the page of the file, null when the user may not view the
   *         page: the file is listed all the same, for a category to cover it
   */
  private String getPageTitle(Widget resource, String username) {
    PageKey pageKey = PageKey.parse(resource.getProperties().get(PageResourceService.PAGE_REF));
    if (!layoutAclService.canViewPage(pageKey, username)) {
      return null;
    }
    Page page = layoutService.getPage(pageKey);
    return StringUtils.isBlank(page.getTitle()) ? pageKey.getName() : page.getTitle();
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ConsentRules(List<ConsentCategory> categories) {
    private ConsentRules {
      categories = categories == null ? List.of() : categories;
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ConsentCategory(String id, boolean necessary, List<String> items) {
  }

}
