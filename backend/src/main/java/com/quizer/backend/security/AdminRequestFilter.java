package com.quizer.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * CSRF protection for the admin API (ADR-0006). The browser caches Basic credentials, so a
 * malicious page could otherwise send authenticated requests. A cross-site page cannot set a custom
 * header or a JSON content type without a CORS preflight, which this backend never allows.
 */
public class AdminRequestFilter extends OncePerRequestFilter {

  static final String REQUIRED_HEADER = "X-Requested-With";
  static final String REQUIRED_HEADER_VALUE = "XMLHttpRequest";
  private static final Set<String> METHODS_WITH_BODY = Set.of("POST", "PUT", "PATCH");

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!REQUIRED_HEADER_VALUE.equals(request.getHeader(REQUIRED_HEADER))) {
      writeProblem(
          response,
          HttpStatus.FORBIDDEN,
          "Header " + REQUIRED_HEADER + ": " + REQUIRED_HEADER_VALUE + " is required");
      return;
    }
    if (METHODS_WITH_BODY.contains(request.getMethod()) && !isJson(request.getContentType())) {
      writeProblem(
          response, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content-Type must be application/json");
      return;
    }
    chain.doFilter(request, response);
  }

  private static boolean isJson(String contentType) {
    if (contentType == null) {
      return false;
    }
    try {
      return MediaType.APPLICATION_JSON.isCompatibleWith(MediaType.parseMediaType(contentType));
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static void writeProblem(HttpServletResponse response, HttpStatus status, String detail)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response
        .getWriter()
        .write(
            "{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"}"
                .formatted(status.getReasonPhrase(), status.value(), detail));
  }
}
