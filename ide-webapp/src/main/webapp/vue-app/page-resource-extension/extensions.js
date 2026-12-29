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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

const DRAWER_ID = 'page-resource-drawer';

// Several applications of a page display the menu of the site's pages, each
// loading this extension through its own module: it is registered once
const registered = (extensionRegistry.loadComponents('site-navigation') || [])
  .some(component => component.componentOptions?.id === DRAWER_ID);

if (!registered) {
  const lang = window.eXo?.env?.portal?.language || 'en';
  exoi18n.loadLanguageAsync(lang, `/ide/i18n/locale.portlet.SiteManagement?lang=${lang}`);

  extensionRegistry.registerExtension('site-navigation', 'page-action', {
    id: 'pageResources',
    labelKey: 'siteManagement.staticResource.label.addResource',
    icon: 'fas fa-code',
    rank: 50,
    action: (root, navigationNode, pageRef) => root.$emit('open-page-resource-drawer', navigationNode, pageRef),
  });

  extensionRegistry.registerComponent('site-navigation', 'site-navigation-drawers', {
    id: DRAWER_ID,
    vueComponent: Vue.options.components['page-resource-drawer'],
  });
}
