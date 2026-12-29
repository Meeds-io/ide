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
package io.meeds.ide.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import io.meeds.ide.service.PageResourceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;


import io.meeds.ide.model.PageResources;
import io.meeds.ide.model.PageResourcesUpdate;
import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;

import jakarta.servlet.Filter;

@SpringBootTest(classes = { PageResourceRest.class, PortalAuthenticationManager.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@ExtendWith(MockitoExtension.class)
class PageResourceRestTest {

  private static final String REST_PATH     = "/page/resources"; // NOSONAR

  private static final String PAGE_REF      = "portal::site::home";

  private static final String SIMPLE_USER   = "simple";

  private static final String TEST_PASSWORD = "testPassword";

  @MockitoBean
  private PageResourceService pageResourceService;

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
    mockMvc.perform(read()).andExpect(status().isForbidden());
    mockMvc.perform(write()).andExpect(status().isForbidden());
    verifyNoInteractions(pageResourceService);
  }

  @Test
  void readsTheFilesOfThePageAsTheRequestUser() throws Exception {
    when(pageResourceService.getPageResources(PAGE_REF, SIMPLE_USER)).thenReturn(new PageResources(List.of(), true));
    mockMvc.perform(read().with(testSimpleUser()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.canEditJs").value(true))
           .andExpect(jsonPath("$.resources").isEmpty());
  }

  @Test
  void writesTheOrderedFilesAsTheRequestUser() throws Exception {
    mockMvc.perform(write().with(testSimpleUser())).andExpect(status().isOk());
    verify(pageResourceService).savePageResources(eq(PAGE_REF),
                                                  argThat((PageResourcesUpdate update) -> update.resources().size() == 1
                                                                                          && "a{}".equals(update.resources()
                                                                                                                .get(0)
                                                                                                                .getCss())
                                                                                          && update.removedIds().equals(List.of(3L))),
                                                  eq(SIMPLE_USER));
  }

  @Test
  void aRefusalHasItsStatus() throws Exception {
    when(pageResourceService.getPageResources(any(), any())).thenThrow(new IllegalArgumentException("x"))
                                                            .thenThrow(new IllegalAccessException("x"))
                                                            .thenThrow(new ObjectNotFoundException("x"));
    when(pageResourceService.savePageResources(any(), any(), any())).thenThrow(new IllegalArgumentException("x"))
                                                                    .thenThrow(new IllegalAccessException("x"))
                                                                    .thenThrow(new ObjectNotFoundException("x"));
    for (int expectedStatus : new int[] { 400, 403, 404 }) {
      mockMvc.perform(read().with(testSimpleUser())).andExpect(status().is(expectedStatus));
      mockMvc.perform(write().with(testSimpleUser())).andExpect(status().is(expectedStatus));
    }
  }

  private MockHttpServletRequestBuilder read() {
    return get(REST_PATH).param("pageRef", PAGE_REF);
  }

  private MockHttpServletRequestBuilder write() {
    return put(REST_PATH).param("pageRef", PAGE_REF).contentType(MediaType.APPLICATION_JSON).content("""
        {"resources":[{"type":"CSS","css":"a{}","properties":{"resourceName":"a","enabled":"true"}}],"removedIds":[3]}
        """);
  }

}
