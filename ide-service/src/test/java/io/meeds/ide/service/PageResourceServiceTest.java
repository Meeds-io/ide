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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.ide.constant.WidgetType;
import io.meeds.ide.model.PageResourceData;
import io.meeds.ide.model.PageResources;
import io.meeds.ide.model.PageResourcesUpdate;
import io.meeds.ide.model.Widget;
import io.meeds.ide.storage.PageResourceWriter;
import io.meeds.ide.storage.WidgetStorage;
import io.meeds.layout.service.LayoutAclService;

import lombok.SneakyThrows;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PageResourceServiceTest {

  private static final PageKey PAGE    = PageKey.parse("portal::site::home");

  private static final PageKey OTHER   = PageKey.parse("portal::site::other");

  private static final String  ADMIN   = "admin";

  private static final String  EDITOR  = "editor";

  private static final String  VIEWER  = "viewer";

  @Mock
  private LayoutAclService     layoutAclService;

  @Mock
  private LayoutService        layoutService;

  @Mock
  private IdentityManager      identityManager;

  @Mock
  private ListenerService      listenerService;

  @Mock
  private WidgetStorage        widgetStorage;

  @Mock
  private PageResourceWriter   pageResourceWriter;

  @InjectMocks
  private PageResourceService  service;

  /** The stored files, which the mocked storage reads and writes */
  private final List<Widget>   stored  = new ArrayList<>();

  private long                 lastId  = 100;

  @BeforeEach
  @SneakyThrows
  void setUp() {
    when(widgetStorage.getWidgetsWithProperty(PageResourceService.PAGE_REF)).thenAnswer(invocation -> List.copyOf(stored));
    when(widgetStorage.getWidgetsWithPropertyValue(eq(PageResourceService.PAGE_REF),
                                                   anyString())).thenAnswer(invocation -> stored.stream()
                                                                                                .filter(resource -> invocation.getArgument(1)
                                                                                                                              .equals(resource.getProperties()
                                                                                                                                              .get(PageResourceService.PAGE_REF)))
                                                                                                .toList());
    when(widgetStorage.createWidget(any())).thenAnswer(invocation -> {
      Widget widget = invocation.getArgument(0);
      widget.setId(++lastId);
      stored.add(widget);
      return widget;
    });
    when(widgetStorage.updateWidget(any())).thenAnswer(invocation -> {
      Widget widget = invocation.getArgument(0);
      stored.removeIf(resource -> resource.getId().equals(widget.getId()));
      stored.add(widget);
      return widget;
    });
    doAnswer(invocation -> stored.removeIf(resource -> resource.getId().equals(invocation.getArgument(0))))
                                                                                                        .when(widgetStorage)
                                                                                                        .deleteWidgetById(anyLong());
    doAnswer(invocation -> {
      invocation.<Runnable> getArgument(0).run();
      return null;
    }).when(pageResourceWriter).write(any());
    Identity identity = new Identity("5");
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(identity);
    when(layoutService.getPage(any(PageKey.class))).thenReturn(new Page());
    when(layoutAclService.isAdministrator(ADMIN)).thenReturn(true);
    for (String username : List.of(ADMIN, EDITOR)) {
      when(layoutAclService.canViewPage(any(), eq(username))).thenReturn(true);
      when(layoutAclService.canEditPage(any(), eq(username))).thenReturn(true);
    }
    when(layoutAclService.canViewPage(any(), eq(VIEWER))).thenReturn(true);
  }

  @Test
  @SneakyThrows
  void onlyThePageEditorsReadItsFilesAndTheJavaScriptOnesAreForAdministrators() {
    store(1, PAGE, WidgetType.CSS, "a", 0);
    store(2, PAGE, WidgetType.JS, "b", 1);
    store(3, OTHER, WidgetType.CSS, "c", 0);
    String pageRef = PAGE.format();

    assertThrows(IllegalAccessException.class, () -> service.getPageResources(pageRef, VIEWER));
    assertThrows(ObjectNotFoundException.class, () -> service.getPageResources(pageRef, "stranger"));
    assertThrows(IllegalArgumentException.class, () -> service.getPageResources("page", ADMIN));

    PageResources ofEditor = service.getPageResources(pageRef, EDITOR);
    assertEquals(List.of("a"), names(ofEditor.resources()));
    assertFalse(ofEditor.canEditJs());
    PageResources ofAdmin = service.getPageResources(pageRef, ADMIN);
    assertEquals(List.of("a", "b"), names(ofAdmin.resources()));
    assertTrue(ofAdmin.canEditJs());

    when(layoutService.getPage(PAGE)).thenReturn(null);
    assertThrows(ObjectNotFoundException.class, () -> service.getPageResources(pageRef, ADMIN));
  }

  @Test
  @SneakyThrows
  void appliesTheListInItsOrder() {
    store(1, PAGE, WidgetType.CSS, "first", 0);
    store(2, PAGE, WidgetType.CSS, "second", 1);
    store(3, PAGE, WidgetType.CSS, "removed", 2);
    PageResources saved = service.savePageResources(PAGE.format(),
                                                    update(List.of(file(2L, WidgetType.CSS, "second"),
                                                                   file(null, WidgetType.CSS, "new"),
                                                                   file(1L, WidgetType.CSS, "first")),
                                                           3L),
                                                    EDITOR);
    assertEquals(List.of("second", "new", "first"), names(saved.resources()));
    assertEquals(List.of("second", "new", "first"), names(service.getEnabledResources(PAGE, "END_OF_BODY", "john")));
    verify(pageResourceWriter, times(1)).write(any());
    verify(widgetStorage).clearCache();
    Widget created = saved.resources().get(1);
    assertEquals(PAGE.format(), created.getProperties().get(PageResourceService.PAGE_REF));
    assertEquals(5L, created.getCreatorId());
  }

  @Test
  @SneakyThrows
  void keepsTheFilesTheUpdateDoesNotName() {
    store(1, PAGE, WidgetType.CSS, "css", 0);
    store(2, PAGE, WidgetType.JS, "js", 1);
    service.savePageResources(PAGE.format(), update(List.of(file(1L, WidgetType.CSS, "renamed"))), EDITOR);
    assertEquals(List.of("renamed", "js"), names(service.getPageResources(PAGE.format(), ADMIN).resources()));
  }

  @Test
  @SneakyThrows
  void anUnchangedFileIsNotWritten() {
    service.savePageResources(PAGE.format(), update(List.of(file(null, WidgetType.CSS, "a"))), EDITOR);
    long id = stored.get(0).getId();
    service.savePageResources(PAGE.format(), update(List.of(file(id, WidgetType.CSS, "a"))), EDITOR);
    verify(widgetStorage, never()).updateWidget(any());
  }

  @Test
  void onlyAnAdministratorWritesJavaScript() {
    store(2, PAGE, WidgetType.JS, "js", 0);
    refused(IllegalAccessException.class, EDITOR, update(List.of(file(null, WidgetType.JS, "new"))));
    refused(IllegalAccessException.class, EDITOR, update(List.of(file(2L, WidgetType.JS, "js"))));
    refused(IllegalAccessException.class, EDITOR, update(List.of(), 2L));
    // The type of a stored file can't be changed to get round the check
    refused(IllegalArgumentException.class, EDITOR, update(List.of(file(2L, WidgetType.CSS, "js"))));
    refused(IllegalAccessException.class, VIEWER, update(List.of(file(null, WidgetType.CSS, "new"))));
  }

  @Test
  void refusesTheFilesOfAnotherPageAndTheInvalidOnesBeforeAnyWrite() {
    store(1, PAGE, WidgetType.CSS, "css", 0);
    store(3, OTHER, WidgetType.CSS, "other", 0);
    refused(ObjectNotFoundException.class, ADMIN, update(List.of(file(3L, WidgetType.CSS, "x"))));
    refused(ObjectNotFoundException.class, ADMIN, update(List.of(), 3L));
    refused(IllegalArgumentException.class, ADMIN, update(List.of(file(null, WidgetType.APP, "app"))));
    refused(IllegalArgumentException.class, ADMIN, update(List.of(file(null, WidgetType.CSS, " "))));
    refused(IllegalArgumentException.class, ADMIN, update(List.of(file(1L, WidgetType.CSS, "css")), 1L));
    Widget badPosition = file(null, WidgetType.CSS, "x");
    badPosition.getProperties().put(StaticResourceService.POSITION, "ELSEWHERE");
    refused(IllegalArgumentException.class, ADMIN, update(List.of(file(null, WidgetType.CSS, "valid"), badPosition)));
    Widget empty = file(null, WidgetType.CSS, "x");
    empty.setCss("");
    refused(IllegalArgumentException.class, ADMIN, update(List.of(empty)));
  }

  @Test
  @SneakyThrows
  void theEventsFollowTheCommitAndTheCacheEviction() {
    store(1, PAGE, WidgetType.CSS, "stored", 0);
    String pageRef = PAGE.format();
    PageResourcesUpdate update = update(List.of(file(1L, WidgetType.CSS, "renamed"), file(null, WidgetType.CSS, "new")));
    service.savePageResources(pageRef, update, EDITOR);
    InOrder inOrder = inOrder(pageResourceWriter, widgetStorage, listenerService);
    inOrder.verify(pageResourceWriter).write(any());
    inOrder.verify(widgetStorage).clearCache();
    inOrder.verify(listenerService).broadcast(eq(WidgetService.IDE_WIDGET_UPDATED_EVENT), any(), any());
    inOrder.verify(listenerService).broadcast(eq(WidgetService.IDE_WIDGET_CREATED_EVENT), any(), any());

    clearInvocations(listenerService, widgetStorage);
    doThrow(new IllegalStateException("failure")).when(widgetStorage).createWidget(any());
    PageResourcesUpdate failing = update(List.of(file(1L, WidgetType.CSS, "again"), file(null, WidgetType.CSS, "failing")));
    assertThrows(IllegalStateException.class, () -> service.savePageResources(pageRef, failing, EDITOR));
    verify(widgetStorage).clearCache();
    verifyNoInteractions(listenerService);
  }

  @Test
  @SneakyThrows
  void aFileCarriesNoSiteName() {
    Widget file = file(null, WidgetType.CSS, "a");
    file.getProperties().put(StaticResourceService.SITE_NAME, "site");
    file.getProperties().put(PageResourceService.PAGE_REF, OTHER.format());
    file.setJs("alert(1)");
    service.savePageResources(PAGE.format(), update(List.of(file)), EDITOR);
    Widget created = stored.get(0);
    assertFalse(created.getProperties().containsKey(StaticResourceService.SITE_NAME));
    assertEquals(PAGE.format(), created.getProperties().get(PageResourceService.PAGE_REF));
    assertNull(created.getJs());
  }

  @Test
  void rendersTheEnabledFilesOfTheDisplayedPageOnly() {
    store(1, PAGE, WidgetType.CSS, "default position", 0);
    store(2, PAGE, WidgetType.JS, "head", 1).getProperties().put(StaticResourceService.POSITION, "START_OF_HEAD");
    store(3, PAGE, WidgetType.CSS, "off", 2).getProperties().put(StaticResourceService.ENABLED, "false");
    store(4, OTHER, WidgetType.CSS, "other", 0);
    assertEquals(List.of("default position"), names(service.getEnabledResources(PAGE, "END_OF_BODY", "john")));
    assertEquals(List.of("head"), names(service.getEnabledResources(PAGE, "START_OF_HEAD", "john")));
    assertEquals(List.of(), service.getEnabledResources(PAGE, "END_OF_HEAD", "john"));
    assertEquals(List.of(), service.getEnabledResources(null, "END_OF_BODY", "john"));
    // A page view reads the files of its page only, never those of all pages
    verify(widgetStorage, never()).getWidgetsWithProperty(any());
    assertEquals(List.of("default position"),
                 names(service.getEnabledResources(PageKey.parse("portal::site::home_draft_john"), "END_OF_BODY", "john")));
  }

  /** A page whose name carries the draft marker keeps its own files */
  @Test
  @SneakyThrows
  void onlyTheUsersOwnDraftUsesTheFilesOfThePageDrafted() {
    store(1, PAGE, WidgetType.CSS, "home", 0);
    PageKey notADraft = PageKey.parse("portal::site::home_draft_2027_5f1c");
    service.savePageResources(notADraft.format(), update(List.of(file(null, WidgetType.CSS, "own"))), EDITOR);
    assertEquals(List.of("own"), names(service.getEnabledResources(notADraft, "END_OF_BODY", EDITOR)));

    String draftRef = PAGE.format() + "_draft_" + EDITOR;
    assertEquals(List.of("home"), names(service.getPageResources(draftRef, EDITOR).resources()));
    service.savePageResources(draftRef, update(List.of(file(1L, WidgetType.CSS, "renamed"))), EDITOR);
    assertEquals(List.of("renamed"), exportedNames(PAGE.format()));
    assertEquals(List.of(), exportedNames(draftRef));
  }

  @Test
  @SneakyThrows
  void aCopyKeepsTheKeyOfTheFirstFileAcrossCopiesAndUpdates() {
    store(1, PAGE, WidgetType.JS, "js", 0);
    String key = SiteConsentService.getConsentKey(stored.get(0));

    service.copySitePageResources(PAGE.getSite(), SiteKey.portal("copy"), ADMIN);
    service.copySitePageResources(SiteKey.portal("copy"), SiteKey.portal("copyOfCopy"), ADMIN);

    Widget copy = service.getSitePagesJsFiles(SiteKey.portal("copyOfCopy")).get(0);
    assertEquals(key, SiteConsentService.getConsentKey(copy));

    Widget update = new Widget();
    update.setId(copy.getId());
    update.setType(WidgetType.JS);
    update.setJs("changed()");
    update.setProperties(Map.of("resourceName", "renamed", SiteConsentService.CONSENT_KEY, "js-forged"));
    service.savePageResources("portal::copyOfCopy::home", new PageResourcesUpdate(List.of(update), List.of()), ADMIN);

    copy = service.getSitePagesJsFiles(SiteKey.portal("copyOfCopy")).get(0);
    assertEquals("changed()", copy.getJs());
    assertEquals(key, SiteConsentService.getConsentKey(copy));
  }

  @Test
  void listsTheJavaScriptFilesOfTheSitePagesOnly() {
    store(1, PAGE, WidgetType.CSS, "css", 0);
    store(2, PAGE, WidgetType.JS, "second", 2);
    store(3, PAGE, WidgetType.JS, "first", 1);
    store(4, PageKey.parse("portal::elsewhere::home"), WidgetType.JS, "elsewhere", 0);

    assertEquals(List.of(3l, 2l), service.getSitePagesJsFiles(PAGE.getSite()).stream().map(Widget::getId).toList());
  }

  @Test
  void copiesTheFilesOfASitePagesAndTheJavaScriptOnesForAnAdministratorOnly() {
    store(1, PAGE, WidgetType.CSS, "css", 0);
    store(2, PAGE, WidgetType.JS, "js", 1);
    store(3, OTHER, WidgetType.CSS, "other", 0);
    store(4, PageKey.parse("portal::elsewhere::home"), WidgetType.CSS, "elsewhere", 0);
    SiteKey site = PAGE.getSite();

    service.copySitePageResources(site, SiteKey.portal("byAdmin"), ADMIN);
    service.copySitePageResources(site, SiteKey.portal("byEditor"), EDITOR);
    service.copySitePageResources(site, SiteKey.portal("byNobody"), null);

    assertEquals(List.of("css", "js"), exportedNames("portal::byAdmin::home"));
    assertEquals(List.of("other"), exportedNames("portal::byAdmin::other"));
    assertEquals(List.of("css"), exportedNames("portal::byEditor::home"));
    assertEquals(List.of("css"), exportedNames("portal::byNobody::home"));
    assertEquals(List.of("css", "js"), exportedNames(PAGE.format()));
  }

  @Test
  void anImportReplacesTheFilesOfThePageAndKeepsTheirSettings() {
    store(1, PAGE, WidgetType.CSS, "previous", 0);
    PageResourceData data = new PageResourceData(WidgetType.CSS, "imported", "a{}", "START_OF_HEAD", false, "js-9-9");
    service.importPageResources(PAGE, List.of(data), EDITOR);
    assertEquals(List.of(data), service.exportPageResources(PAGE));

    clearInvocations(pageResourceWriter);
    service.importPageResources(OTHER, List.of(), EDITOR);
    verify(pageResourceWriter, never()).write(any());
  }

  @Test
  void aPageImportedWithoutFilesLosesThoseItHas() {
    store(1, PAGE, WidgetType.CSS, "previous", 0);
    store(2, OTHER, WidgetType.CSS, "other", 0);
    service.importPageResources(PAGE, List.of(), EDITOR);
    assertEquals(List.of("other"), names(stored));
  }

  @Test
  void deletesTheFilesOfADeletedPageButNotThoseOfThePageDrafted() {
    store(1, PAGE, WidgetType.CSS, "css", 0);
    store(2, OTHER, WidgetType.CSS, "other", 0);
    service.deletePageResources(PageKey.parse("portal::site::home_draft_john"));
    assertEquals(2, stored.size());
    service.deletePageResources(PAGE);
    assertEquals(List.of("other"), names(stored));
  }

  private void refused(Class<? extends Exception> exception, String username, PageResourcesUpdate update) {
    String pageRef = PAGE.format();
    assertThrows(exception, () -> service.savePageResources(pageRef, update, username));
    verify(pageResourceWriter, never()).write(any());
  }

  private List<String> exportedNames(String pageRef) {
    return service.exportPageResources(PageKey.parse(pageRef)).stream().map(PageResourceData::name).toList();
  }

  private List<String> names(List<Widget> resources) {
    return resources.stream().map(resource -> resource.getProperties().get(StaticResourceService.RESOURCE_NAME)).toList();
  }

  private PageResourcesUpdate update(List<Widget> resources, Long... removedIds) {
    return new PageResourcesUpdate(resources, List.of(removedIds));
  }

  private Widget store(long id, PageKey pageKey, WidgetType type, String name, int order) {
    Widget widget = file(id, type, name);
    widget.getProperties().put(PageResourceService.PAGE_REF, pageKey.format());
    widget.getProperties().put(PageResourceService.ORDER, String.valueOf(order));
    stored.add(widget);
    return widget;
  }

  private Widget file(Long id, WidgetType type, String name) {
    Widget widget = new Widget();
    widget.setId(id);
    widget.setType(type);
    widget.setCss(type == WidgetType.JS ? null : "a{}");
    widget.setJs(type == WidgetType.JS ? "run()" : null);
    widget.setProperties(new HashMap<>(Map.of(StaticResourceService.RESOURCE_NAME,
                                              name,
                                              StaticResourceService.ENABLED,
                                              "true",
                                              StaticResourceService.POSITION,
                                              "")));
    return widget;
  }

}
