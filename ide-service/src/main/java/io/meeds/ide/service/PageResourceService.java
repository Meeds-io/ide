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

import static io.meeds.ide.service.StaticResourceService.ENABLED;
import static io.meeds.ide.service.StaticResourceService.END_OF_BODY;
import static io.meeds.ide.service.StaticResourceService.POSITION;
import static io.meeds.ide.service.StaticResourceService.RESOURCE_NAME;
import static io.meeds.ide.service.StaticResourceService.RESOURCE_NOT_FOUND;
import static io.meeds.ide.service.WidgetService.IDE_WIDGET_CREATED_EVENT;
import static io.meeds.ide.service.WidgetService.IDE_WIDGET_UPDATED_EVENT;
import static io.meeds.ide.service.WidgetService.NOT_ADMINISTRATOR_USER;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.model.PageResourceData;
import io.meeds.ide.model.PageResources;
import io.meeds.ide.model.PageResourcesUpdate;
import io.meeds.ide.model.Widget;
import io.meeds.ide.storage.PageResourceWriter;
import io.meeds.ide.storage.WidgetStorage;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.layout.service.LayoutDraftService;

/**
 * The CSS and JavaScript files of a page. A file is a widget that carries the
 * reference of its page, and no site name, so that it is never one of the
 * site's. The CSS ones are edited by whoever can edit the page, the JavaScript
 * ones by administrators only.
 */
@Service
public class PageResourceService {

  public static final String              PAGE_REF               = "pageRef";

  public static final String              ORDER                  = "order";

  public static final String              PAGE_NOT_FOUND         = "Page doesn't exist";

  public static final String              PAGE_NOT_EDITABLE      = "Page isn't editable for the user";

  public static final String              NAME_MANDATORY         = "pageResource.nameMandatory";

  public static final String              CONTENT_MANDATORY      = "pageResource.contentMandatory";

  public static final String              TYPE_NOT_ACCEPTED      = "pageResource.typeNotAccepted";

  public static final String              POSITION_NOT_ACCEPTED  = "pageResource.positionNotAccepted";

  private static final Set<String>        POSITIONS              = Set.of("",
                                                                          "START_OF_HEAD",
                                                                          "END_OF_HEAD",
                                                                          "START_OF_BODY",
                                                                          END_OF_BODY);

  private static final Comparator<Widget> LIST_ORDER             =
                                                     Comparator.comparing((Widget resource) -> resource.getType() == WidgetType.JS)
                                                               .thenComparingInt(PageResourceService::getOrder)
                                                               .thenComparing(Widget::getId);

  @Autowired
  private LayoutAclService                layoutAclService;

  @Autowired
  private LayoutService                   layoutService;

  @Autowired
  private IdentityManager                 identityManager;

  @Autowired
  private ListenerService                 listenerService;

  @Autowired
  private WidgetStorage                   widgetStorage;

  @Autowired
  private PageResourceWriter              pageResourceWriter;

  /**
   * @param  pageRef                 the page, or the user's draft of it, whose
   *                                   files are the page's
   * @param  username                the user who reads
   * @return                         the files the user can edit
   * @throws ObjectNotFoundException when the page doesn't exist or the user may
   *                                   not see it
   * @throws IllegalAccessException  when the user can't edit the page
   */
  public PageResources getPageResources(String pageRef, String username) throws ObjectNotFoundException,
                                                                         IllegalAccessException {
    PageKey pageKey = LayoutDraftService.livePageKey(PageKey.parse(pageRef), username);
    checkCanEditPage(pageKey, username);
    boolean canEditJs = layoutAclService.isAdministrator(username);
    return new PageResources(getResources(pageKey.format()).stream()
                                                              .filter(resource -> canEditJs || resource.getType() == WidgetType.CSS)
                                                              .toList(),
                             canEditJs);
  }

  /**
   * Applies at once what a user changed on the files of a page: everything is
   * checked before the first write, and the writes are committed together
   *
   * @param  pageRef                  the page, or the user's draft of it, whose
   *                                    files are the page's
   * @param  update                   the files to write and the ones to delete
   * @param  username                 the user who writes
   * @return                          the files of the page, as
   *                                    {@link #getPageResources(String, String)}
   * @throws ObjectNotFoundException  when the page or one of the files doesn't
   *                                    exist on the page
   * @throws IllegalAccessException   when the user can't edit the page, or one
   *                                    of the files is a JavaScript one and the
   *                                    user isn't an administrator
   * @throws IllegalArgumentException when a file isn't valid, its message being
   *                                    the error code
   */
  public PageResources savePageResources(String pageRef,
                                         PageResourcesUpdate update,
                                         String username) throws ObjectNotFoundException, IllegalAccessException {
    PageKey pageKey = LayoutDraftService.livePageKey(PageKey.parse(pageRef), username);
    checkCanEditPage(pageKey, username);
    Map<Long, Widget> storedResources = getResources(pageKey.format()).stream()
                                                                      .collect(Collectors.toMap(Widget::getId,
                                                                                                Function.identity()));
    List<Widget> resources = CollectionUtils.isEmpty(update.resources()) ? List.of() : update.resources();
    List<Long> removedIds = CollectionUtils.isEmpty(update.removedIds()) ? List.of() : update.removedIds();
    boolean administrator = layoutAclService.isAdministrator(username);
    for (Long removedId : removedIds) {
      checkCanWrite(getStoredResource(storedResources, removedId).getType(), administrator);
    }
    for (Widget resource : resources) {
      checkResource(resource);
      checkCanWrite(resource.getType(), administrator);
      if (isStored(resource) && (getStoredResource(storedResources, resource.getId()).getType() != resource.getType()
                                 || removedIds.contains(resource.getId()))) {
        throw new IllegalArgumentException(TYPE_NOT_ACCEPTED);
      }
    }

    long userId = getUserId(username);
    write(events -> {
      removedIds.stream().distinct().forEach(this::delete);
      for (int i = 0; i < resources.size(); i++) {
        Widget resource = resources.get(i);
        if (isStored(resource)) {
          updateResource(storedResources.get(resource.getId()), resource, i, userId, events);
        } else {
          createResource(toWidget(pageKey, resource, i), userId, events);
        }
      }
    });
    return getPageResources(pageRef, username);
  }

  /**
   * The enabled files of a page to render at a position, in list order. A
   * user's draft of a page renders the files of the page drafted.
   *
   * @param  pageKey  the displayed page, null when there is none
   * @param  position the position in the HTML page
   * @param  username the user the page is displayed to, null when anonymous
   * @return          the files
   */
  public List<Widget> getEnabledResources(PageKey pageKey, String position, String username) {
    if (pageKey == null || position == null) {
      return List.of();
    }
    PageKey livePageKey = LayoutDraftService.livePageKey(pageKey, username);
    return getResources(livePageKey.format()).stream()
                                             .filter(resource -> Boolean.parseBoolean(getProperty(resource, ENABLED)))
                                             .filter(resource -> position.equals(getRenderPosition(resource)))
                                             .toList();
  }

  /**
   * @param  pageKey a page
   * @return         its files as a template or an archive holds them
   */
  public List<PageResourceData> exportPageResources(PageKey pageKey) {
    return getResources(pageKey.format()).stream().map(this::toData).toList();
  }

  /**
   * Replaces the files of a page by the ones of the page, the template or the
   * archive it is made from. The JavaScript files are left out unless the user
   * is an administrator.
   *
   * @param pageKey  the page made
   * @param data     the files
   * @param username the user who makes the page, null when unknown
   */
  public void importPageResources(PageKey pageKey, List<PageResourceData> data, String username) {
    boolean administrator = StringUtils.isNotBlank(username) && layoutAclService.isAdministrator(username);
    List<Widget> resources = data.stream()
                                 .filter(resource -> resource.type() == WidgetType.CSS
                                                     || (administrator && resource.type() == WidgetType.JS))
                                 .map(this::toWidget)
                                 .toList();
    resources.forEach(this::checkResource);
    List<Widget> replacedResources = getResources(pageKey.format());
    if (resources.isEmpty() && replacedResources.isEmpty()) {
      return;
    }
    long userId = getUserId(username);
    write(events -> {
      replacedResources.forEach(resource -> delete(resource.getId()));
      for (int i = 0; i < resources.size(); i++) {
        Widget resource = toWidget(pageKey, resources.get(i), i);
        copyConsentKey(resources.get(i), resource);
        createResource(resource, userId, events);
      }
    });
  }

  /**
   * Gives the pages of a site the files of the pages they were copied from
   *
   * @param sourceSiteKey the site copied
   * @param targetSiteKey the site made from it
   * @param username      the user who makes the site, null when unknown
   */
  public void copySitePageResources(SiteKey sourceSiteKey, SiteKey targetSiteKey, String username) {
    List<PageKey> pageKeys = widgetStorage.getWidgetsWithProperty(PAGE_REF)
                                          .stream()
                                          .map(resource -> PageKey.parse(getProperty(resource, PAGE_REF)))
                                          .filter(pageKey -> sourceSiteKey.equals(pageKey.getSite()))
                                          .distinct()
                                          .toList();
    pageKeys.forEach(pageKey -> importPageResources(new PageKey(targetSiteKey, pageKey.getName()),
                                                    exportPageResources(pageKey),
                                                    username));
  }

  /**
   * @param  siteKey a site
   * @return         the JavaScript files of its pages, in list order
   */
  List<Widget> getSitePagesJsFiles(SiteKey siteKey) {
    return widgetStorage.getWidgetsWithProperty(PAGE_REF)
                        .stream()
                        .filter(resource -> resource.getType() == WidgetType.JS)
                        .filter(resource -> siteKey.equals(PageKey.parse(getProperty(resource, PAGE_REF)).getSite()))
                        .sorted(Comparator.comparing((Widget resource) -> getProperty(resource, PAGE_REF)).thenComparing(LIST_ORDER))
                        .toList();
  }

  /**
   * @param pageKey the page deleted, whose files are deleted too; those of the
   *          page drafted are kept when it is a draft
   */
  public void deletePageResources(PageKey pageKey) {
    List<Widget> resources = getResources(pageKey.format());
    if (!resources.isEmpty()) {
      write(events -> resources.forEach(resource -> delete(resource.getId())));
    }
  }

  private void checkCanEditPage(PageKey pageKey, String username) throws ObjectNotFoundException, IllegalAccessException {
    if (layoutService.getPage(pageKey) == null || !layoutAclService.canViewPage(pageKey, username)) {
      throw new ObjectNotFoundException(PAGE_NOT_FOUND);
    } else if (!layoutAclService.canEditPage(pageKey, username)) {
      throw new IllegalAccessException(PAGE_NOT_EDITABLE);
    }
  }

  private void checkCanWrite(WidgetType type, boolean administrator) throws IllegalAccessException {
    if (type != WidgetType.CSS && !administrator) {
      throw new IllegalAccessException(NOT_ADMINISTRATOR_USER);
    }
  }

  private void checkResource(Widget resource) {
    if (resource.getType() != WidgetType.CSS && resource.getType() != WidgetType.JS) {
      throw new IllegalArgumentException(TYPE_NOT_ACCEPTED);
    } else if (StringUtils.isBlank(getProperty(resource, RESOURCE_NAME))) {
      throw new IllegalArgumentException(NAME_MANDATORY);
    } else if (StringUtils.isBlank(getContent(resource))) {
      throw new IllegalArgumentException(CONTENT_MANDATORY);
    } else if (!POSITIONS.contains(StringUtils.defaultString(getProperty(resource, POSITION)))) {
      throw new IllegalArgumentException(POSITION_NOT_ACCEPTED);
    }
  }

  private Widget getStoredResource(Map<Long, Widget> storedResources, Long id) throws ObjectNotFoundException {
    Widget resource = storedResources.get(id);
    if (resource == null) {
      throw new ObjectNotFoundException(RESOURCE_NOT_FOUND);
    }
    return resource;
  }

  /**
   * Commits the writes together, then empties the cache the widgets are read
   * from, for a read made meanwhile not to keep the previous files there, and
   * only then broadcasts the events the writes added: none when they failed
   */
  private void write(Consumer<List<Runnable>> writes) {
    List<Runnable> events = new ArrayList<>();
    try {
      pageResourceWriter.write(() -> writes.accept(events));
    } finally {
      widgetStorage.clearCache();
    }
    events.forEach(Runnable::run);
  }

  private void createResource(Widget resource, long userId, List<Runnable> events) {
    resource.setCreatorId(userId);
    resource.setModifierId(userId);
    resource.setCreatedDate(LocalDateTime.now());
    resource.setModifiedDate(LocalDateTime.now());
    Widget createdResource = widgetStorage.createWidget(resource);
    events.add(() -> listenerService.broadcast(IDE_WIDGET_CREATED_EVENT, null, createdResource));
  }

  private void updateResource(Widget storedResource, Widget resource, int order, long userId, List<Runnable> events) {
    Widget updatedResource = toWidget(PageKey.parse(getProperty(storedResource, PAGE_REF)), resource, order);
    copyConsentKey(storedResource, updatedResource);
    if (Objects.equals(getContent(updatedResource), getContent(storedResource))
        && updatedResource.getProperties().equals(storedResource.getProperties())) {
      return;
    }
    updatedResource.setId(storedResource.getId());
    updatedResource.setCreatorId(storedResource.getCreatorId());
    updatedResource.setCreatedDate(storedResource.getCreatedDate());
    updatedResource.setModifierId(userId);
    updatedResource.setModifiedDate(LocalDateTime.now());
    Widget writtenResource = widgetStorage.updateWidget(updatedResource);
    events.add(() -> listenerService.broadcast(IDE_WIDGET_UPDATED_EVENT, null, writtenResource));
  }

  private void delete(Long id) {
    try {
      widgetStorage.deleteWidgetById(id);
    } catch (ObjectNotFoundException e) {
      // Deleted meanwhile
    }
  }

  private List<Widget> getResources(String pageRef) {
    return widgetStorage.getWidgetsWithPropertyValue(PAGE_REF, pageRef).stream().sorted(LIST_ORDER).toList();
  }

  private long getUserId(String username) {
    return StringUtils.isBlank(username) ? 0 : Long.parseLong(identityManager.getOrCreateUserIdentity(username).getId());
  }

  private boolean isStored(Widget resource) {
    return resource.getId() != null && resource.getId() > 0;
  }

  /**
   * The widget to store for a file: of what the caller sent, only the type, the
   * code of that type, the name, the position and the switch are kept
   */
  private Widget toWidget(PageKey pageKey, Widget resource, int order) {
    Map<String, String> properties = new HashMap<>();
    properties.put(PAGE_REF, pageKey.format());
    properties.put(ORDER, String.valueOf(order));
    properties.put(RESOURCE_NAME, getProperty(resource, RESOURCE_NAME));
    properties.put(POSITION, StringUtils.defaultString(getProperty(resource, POSITION)));
    properties.put(ENABLED, String.valueOf(Boolean.parseBoolean(getProperty(resource, ENABLED))));
    Widget widget = new Widget();
    widget.setType(resource.getType());
    widget.setCss(resource.getType() == WidgetType.CSS ? resource.getCss() : null);
    widget.setJs(resource.getType() == WidgetType.JS ? resource.getJs() : null);
    widget.setProperties(properties);
    return widget;
  }

  private Widget toWidget(PageResourceData data) {
    Map<String, String> properties = new HashMap<>();
    properties.put(RESOURCE_NAME, data.name());
    properties.put(POSITION, data.position());
    properties.put(ENABLED, String.valueOf(data.enabled()));
    if (StringUtils.isNotBlank(data.consentKey())) {
      properties.put(SiteConsentService.CONSENT_KEY, data.consentKey());
    }
    Widget widget = new Widget();
    widget.setType(data.type());
    widget.setCss(data.type() == WidgetType.CSS ? data.content() : null);
    widget.setJs(data.type() == WidgetType.JS ? data.content() : null);
    widget.setProperties(properties);
    return widget;
  }

  private PageResourceData toData(Widget resource) {
    return new PageResourceData(resource.getType(),
                                getProperty(resource, RESOURCE_NAME),
                                getContent(resource),
                                getProperty(resource, POSITION),
                                Boolean.parseBoolean(getProperty(resource, ENABLED)),
                                SiteConsentService.getConsentKey(resource));
  }

  private void copyConsentKey(Widget source, Widget target) {
    String consentKey = getProperty(source, SiteConsentService.CONSENT_KEY);
    if (consentKey != null) {
      target.getProperties().put(SiteConsentService.CONSENT_KEY, consentKey);
    }
  }

  private static String getRenderPosition(Widget resource) {
    return StringUtils.defaultIfEmpty(getProperty(resource, POSITION), END_OF_BODY);
  }

  private static String getContent(Widget resource) {
    return resource.getType() == WidgetType.JS ? resource.getJs() : resource.getCss();
  }

  private static int getOrder(Widget resource) {
    return NumberUtils.toInt(getProperty(resource, ORDER));
  }

  private static String getProperty(Widget resource, String name) {
    return resource.getProperties() == null ? null : resource.getProperties().get(name);
  }

}
