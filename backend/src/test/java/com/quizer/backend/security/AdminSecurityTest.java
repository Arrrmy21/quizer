package com.quizer.backend.security;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizer.backend.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class AdminSecurityTest {

  private static final String PING = "/api/admin/ping";

  @Autowired MockMvc mockMvc;

  @Test
  void authenticatedRequestWithHeaderSucceeds() throws Exception {
    mockMvc.perform(get(PING).with(asAdmin())).andExpect(status().isOk());
  }

  @Test
  void missingCredentialsReturns401WithBasicChallenge() throws Exception {
    mockMvc
        .perform(get(PING).header("X-Requested-With", "XMLHttpRequest"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Basic")));
  }

  @Test
  void wrongPasswordReturns401() throws Exception {
    mockMvc
        .perform(
            get(PING)
                .header("X-Requested-With", "XMLHttpRequest")
                .with(httpBasic("admin", "wrong")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void missingCsrfHeaderReturns403() throws Exception {
    mockMvc
        .perform(get(PING).with(httpBasic("admin", "secret")))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(403));
  }

  @Test
  void nonJsonBodyReturns415() throws Exception {
    mockMvc
        .perform(post(PING).with(asAdmin()).contentType(MediaType.TEXT_PLAIN).content("x"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.status").value(415));
  }

  @Test
  void formPostReturns415() throws Exception {
    mockMvc
        .perform(
            post(PING)
                .with(asAdmin())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("a=b"))
        .andExpect(status().isUnsupportedMediaType());
  }

  @Test
  void healthIsOpen() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  @Test
  void internalPathsDoNotRequireAuth() throws Exception {
    // No internal endpoint exists yet; 404 (not 401/403) proves security lets it through.
    mockMvc.perform(get("/internal/does-not-exist")).andExpect(status().isNotFound());
  }
}
