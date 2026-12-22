package com.quizer.backend.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Adds what a real admin-ui request carries: Basic credentials and the CSRF header. */
public final class AdminRequests {

  public static final String USERNAME = "admin";
  public static final String PASSWORD = "secret";

  private AdminRequests() {}

  public static RequestPostProcessor asAdmin() {
    return request -> {
      request.addHeader("X-Requested-With", "XMLHttpRequest");
      return httpBasic(USERNAME, PASSWORD).postProcessRequest(request);
    };
  }
}
