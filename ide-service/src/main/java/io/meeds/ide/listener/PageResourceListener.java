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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.ListenerBase;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;

import io.meeds.ide.service.PageResourceService;

import jakarta.annotation.PostConstruct;

/**
 * Copies the files of the pages of a site to the site made from it, and deletes
 * the files of a deleted page. The draft of a site gets none: it is the site's
 * layout that is drafted, and its pages are never published. A failure is
 * logged and doesn't stop the site's creation nor the page's deletion.
 */
@Component
public class PageResourceListener implements ListenerBase<Object, Object> {

  private static final Log    LOG = ExoLogger.getLogger(PageResourceListener.class);

  @Autowired
  private ListenerService     listenerService;

  @Autowired
  private PageResourceService pageResourceService;

  @PostConstruct
  public void init() {
    listenerService.addListener(UserPortalConfigService.SITE_TEMPLATE_INSTANTIATED, this);
    listenerService.addListener(LayoutService.PAGE_REMOVED, this);
  }

  @Override
  public void onEvent(Event<Object, Object> event) {
    try {
      if (event.getData() instanceof Page page) {
        pageResourceService.deletePageResources(page.getPageKey());
      } else if (event.getSource() instanceof SiteKey sourceSiteKey
                 && event.getData() instanceof SiteKey targetSiteKey
                 && targetSiteKey.getType() != SiteType.DRAFT) {
        pageResourceService.copySitePageResources(sourceSiteKey, targetSiteKey, getCurrentUsername());
      }
    } catch (Exception e) {
      LOG.warn("Files of the pages of {} could not be handled on event {}", event.getData(), event.getEventName(), e);
    }
  }

  private String getCurrentUsername() {
    ConversationState state = ConversationState.getCurrent();
    return state == null || state.getIdentity() == null ? null : state.getIdentity().getUserId();
  }

}
