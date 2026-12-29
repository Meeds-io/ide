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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

function getLabelKey(script) {
  if (!script.ofPage) {
    return 'cookieConsent.item.siteScript';
  }
  // The title of a page the user may not view isn't given
  return script.pageTitle ? 'cookieConsent.item.pageScript' : 'cookieConsent.item.hiddenPageScript';
}

// The settings of a site's cookie consent list what its categories can cover:
// the JavaScript files of the site and of its pages, by their name
extensionRegistry.registerExtension('cookie-consent', 'items', {
  id: 'siteScripts',
  rank: 10,
  getItems: (siteType, siteName) => fetch(`/ide/rest/site/scripts?${new URLSearchParams({siteType, siteName}).toString()}`, {
    credentials: 'include',
    method: 'GET',
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error when retrieving the JavaScript files of the site');
    }
    return resp.json();
  }).then(scripts => scripts.map(script => ({
    key: script.key,
    name: script.name,
    pageTitle: script.pageTitle,
    labelKey: getLabelKey(script),
  }))),
});
