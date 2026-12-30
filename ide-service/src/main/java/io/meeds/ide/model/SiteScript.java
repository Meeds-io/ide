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
package io.meeds.ide.model;

/**
 * A JavaScript file loaded by the pages of a site, as its cookie consent lists it
 *
 * @param key       what the consent rules of the site know it by
 * @param name      its name
 * @param ofPage    whether it is a file of a page, rather than of a site
 * @param pageTitle the title of its page, null when it is a file of a site or
 *                  when the user may not view the page
 */
public record SiteScript(String key, String name, boolean ofPage, String pageTitle) {
}
