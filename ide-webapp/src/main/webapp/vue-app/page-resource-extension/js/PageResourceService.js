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

export function getPageResources(pageRef) {
  return fetch(`/ide/rest/page/resources?${new URLSearchParams({pageRef}).toString()}`, {
    credentials: 'include',
    method: 'GET',
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error when retrieving the files of the page');
    }
    return resp.json();
  });
}

export function savePageResources(pageRef, resources, removedIds) {
  return fetch(`/ide/rest/page/resources?${new URLSearchParams({pageRef}).toString()}`, {
    credentials: 'include',
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({resources, removedIds}),
  }).then(resp => {
    if (!resp?.ok) {
      return resp.json()
        .catch(() => null)
        .then(error => {
          // The code of what the server refused
          throw new Error(error?.message || 'Error when saving the files of the page');
        });
    }
    return resp.json();
  });
}
