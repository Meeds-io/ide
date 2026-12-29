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
package io.meeds.ide.rest;

import java.util.List;

import org.apache.commons.lang3.EnumUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;

import io.meeds.ide.model.SiteScript;
import io.meeds.ide.service.SiteConsentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/site/scripts")
@Tag(name = "/ide/rest/site/scripts", description = "Listing the JavaScript files a cookie consent can cover")
public class SiteConsentRest {

  @Autowired
  private SiteConsentService siteConsentService;

  @GetMapping
  @Secured("users")
  @Operation(summary = "List the JavaScript files of a site and of its pages", method = "GET", description = "List the names of the JavaScript files the pages of a site load, for a user who can edit the site")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid site type"),
    @ApiResponse(responseCode = "403", description = "Forbidden"),
    @ApiResponse(responseCode = "404", description = "Site not found"),
  })
  public List<SiteScript> getSiteScripts(HttpServletRequest request,
                                         @Parameter(description = "Site type", required = true)
                                         @RequestParam("siteType")
                                         String siteType,
                                         @Parameter(description = "Site name", required = true)
                                         @RequestParam("siteName")
                                         String siteName) {
    SiteType type = EnumUtils.getEnumIgnoreCase(SiteType.class, siteType);
    if (type == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "siteScripts.siteTypeNotAccepted");
    }
    try {
      return siteConsentService.getSiteScripts(new SiteKey(type, siteName), request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    }
  }

}
