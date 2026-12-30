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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.SiteKey;

import io.meeds.ide.model.SiteScript;
import io.meeds.ide.service.SiteConsentService;
import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;

import jakarta.servlet.Filter;

@SpringBootTest(classes = { SiteConsentRest.class, PortalAuthenticationManager.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@ExtendWith(MockitoExtension.class)
class SiteConsentRestTest {

  private static final String REST_PATH     = "/site/scripts"; // NOSONAR

  private static final String SIMPLE_USER   = "simple";

  private static final String TEST_PASSWORD = "testPassword";

  @MockitoBean
  private SiteConsentService siteConsentService;

  @Autowired
  private SecurityFilterChain   filterChain;

  @Autowired
  private WebApplicationContext context;

  private MockMvc               mockMvc;

  @BeforeEach
  void setup() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filterChain.getFilters().toArray(new Filter[0])).build();
  }

  RequestPostProcessor testSimpleUser() {
    return user(SIMPLE_USER).password(TEST_PASSWORD).authorities(new SimpleGrantedAuthority("users"));
  }

  @Test
  void anAnonymousUserIsRefused() throws Exception {
    mockMvc.perform(read("portal")).andExpect(status().isForbidden());
    verifyNoInteractions(siteConsentService);
  }

  @Test
  void listsTheScriptsAsTheRequestUser() throws Exception {
    when(siteConsentService.getSiteScripts(SiteKey.portal("site"),
                                           SIMPLE_USER)).thenReturn(List.of(new SiteScript("js-1-2", "analytics", false, null)));
    mockMvc.perform(read("portal").with(testSimpleUser()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[0].key").value("js-1-2"))
           .andExpect(jsonPath("$[0].name").value("analytics"));
  }

  @Test
  void answersTheStatusOfWhatIsRefused() throws Exception {
    mockMvc.perform(read("unknown").with(testSimpleUser())).andExpect(status().isBadRequest());
    when(siteConsentService.getSiteScripts(any(), any())).thenThrow(new ObjectNotFoundException("none"));
    mockMvc.perform(read("portal").with(testSimpleUser())).andExpect(status().isNotFound());
    reset(siteConsentService);
    when(siteConsentService.getSiteScripts(any(), any())).thenThrow(new IllegalAccessException());
    mockMvc.perform(read("portal").with(testSimpleUser())).andExpect(status().isForbidden());
  }

  private MockHttpServletRequestBuilder read(String siteType) {
    return get(REST_PATH).param("siteType", siteType).param("siteName", "site");
  }

}
