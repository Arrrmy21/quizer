package com.quizer.backend.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

  private final MockMvc mockMvc =
      MockMvcBuilders.standaloneSetup(new FailingController())
          .setControllerAdvice(new GlobalExceptionHandler())
          .build();

  @Test
  void notFoundBecomes404Problem() throws Exception {
    mockMvc
        .perform(get("/not-found"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.detail").value("Topic 1 not found"));
  }

  @Test
  void conflictBecomes409Problem() throws Exception {
    mockMvc
        .perform(get("/conflict"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("Topic is not empty"));
  }

  @Test
  void optimisticLockFailureBecomes409Problem() throws Exception {
    mockMvc
        .perform(get("/stale"))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void integrityViolationBecomes409Problem() throws Exception {
    mockMvc
        .perform(get("/integrity"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void domainViolationBecomes400WithFieldErrors() throws Exception {
    mockMvc
        .perform(get("/invalid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("options"))
        .andExpect(jsonPath("$.errors[0].message").value("exactly one option must be correct"));
  }

  @Test
  void beanValidationBecomes400WithFieldErrors() throws Exception {
    mockMvc
        .perform(
            post("/validated").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.errors[0].field").value("name"));
  }

  @Test
  void malformedJsonBecomes400Problem() throws Exception {
    mockMvc
        .perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
  }

  @RestController
  static class FailingController {

    @GetMapping("/not-found")
    void notFound() {
      throw new NotFoundException("Topic 1 not found");
    }

    @GetMapping("/conflict")
    void conflict() {
      throw new ConflictException("Topic is not empty");
    }

    @GetMapping("/stale")
    void stale() {
      throw new ObjectOptimisticLockingFailureException("Question", 1L);
    }

    @GetMapping("/integrity")
    void integrity() {
      throw new DataIntegrityViolationException("fk_question_topic");
    }

    @GetMapping("/invalid")
    void invalid() {
      throw new InvalidRequestException("options", "exactly one option must be correct");
    }

    @PostMapping("/validated")
    void validated(@Valid @RequestBody NameRequest request) {}
  }

  record NameRequest(@NotBlank String name) {}
}
