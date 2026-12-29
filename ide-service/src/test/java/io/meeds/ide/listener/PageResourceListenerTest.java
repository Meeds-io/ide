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
package io.meeds.ide.listener;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.ide.service.PageResourceService;

import jakarta.annotation.PostConstruct;

@ExtendWith(MockitoExtension.class)
class PageResourceListenerTest {

  private static final SiteKey SOURCE = SiteKey.portal("source");

  private static final SiteKey TARGET = SiteKey.portal("target");

  @Mock
  private ListenerService      listenerService;

  @Mock
  private PageResourceService  pageResourceService;

  @InjectMocks
  private PageResourceListener listener;

  @AfterEach
  void tearDown() {
    ConversationState.setCurrent(null);
  }

  /** The annotation is checked too: without it, nothing calls the method */
  @Test
  void listensToTheSiteCopiesAndThePageDeletions() throws NoSuchMethodException {
    listener.init();
    verify(listenerService).addListener(UserPortalConfigService.SITE_TEMPLATE_INSTANTIATED, listener);
    verify(listenerService).addListener(LayoutService.PAGE_REMOVED, listener);
    assertTrue(PageResourceListener.class.getMethod("init").isAnnotationPresent(PostConstruct.class));
  }

  @Test
  void copiesTheFilesOfTheSitePagesForTheCurrentUser() {
    listener.onEvent(new Event<>(UserPortalConfigService.SITE_TEMPLATE_INSTANTIATED, SOURCE, TARGET));
    verify(pageResourceService).copySitePageResources(SOURCE, TARGET, null);

    ConversationState.setCurrent(new ConversationState(new Identity("john")));
    listener.onEvent(new Event<>(UserPortalConfigService.SITE_TEMPLATE_INSTANTIATED, SOURCE, TARGET));
    verify(pageResourceService).copySitePageResources(SOURCE, TARGET, "john");
  }

  @Test
  void aSiteDraftGetsNoFiles() {
    listener.onEvent(new Event<>(UserPortalConfigService.SITE_TEMPLATE_INSTANTIATED, SOURCE, SiteKey.draft("target")));
    verifyNoInteractions(pageResourceService);
  }

  @Test
  void deletesTheFilesOfADeletedPageAndAFailureIsNotPropagated() {
    Page page = new Page("portal", "source", "home");
    doThrow(new IllegalStateException("failure")).when(pageResourceService).deletePageResources(any());
    assertDoesNotThrow(() -> listener.onEvent(new Event<>(LayoutService.PAGE_REMOVED, this, page)));
    verify(pageResourceService).deletePageResources(PageKey.parse("portal::source::home"));
  }

}
