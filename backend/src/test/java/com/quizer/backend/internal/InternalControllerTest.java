package com.quizer.backend.internal;

import static com.quizer.backend.support.QuestionApi.createQuestion;
import static com.quizer.backend.support.TopicApi.createTopic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.quizer.backend.support.DatabaseCleaner;
import com.quizer.backend.support.IntegrationTest;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class InternalControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired DatabaseCleaner cleaner;

  private long java;
  private long concurrency;

  @BeforeEach
  void setUp() throws Exception {
    cleaner.clean();
    java = createTopic(mockMvc, "Java", null);
    concurrency = createTopic(mockMvc, "Concurrency", java);
  }

  @Test
  void topicsTreeNeedsNoAuth() throws Exception {
    mockMvc
        .perform(get("/internal/topics"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Java"))
        .andExpect(jsonPath("$[0].children[0].name").value("Concurrency"));
  }

  @Test
  void randomIncludesSubtree() throws Exception {
    long id = createQuestion(mockMvc, concurrency, "Deep");

    mockMvc
        .perform(get("/internal/questions/random").param("topicIds", String.valueOf(java)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.version").value(0))
        .andExpect(jsonPath("$.explanation").value("Because."))
        .andExpect(jsonPath("$.options.length()").value(3))
        .andExpect(jsonPath("$.options[0].position").value(0))
        .andExpect(jsonPath("$.options[0].correct").value(true));
  }

  @Test
  void randomIgnoresUnknownTopicIds() throws Exception {
    createQuestion(mockMvc, java, "Q");

    mockMvc
        .perform(get("/internal/questions/random").param("topicIds", "999," + java))
        .andExpect(status().isOk());
  }

  @Test
  void randomWithoutQuestionsIs404() throws Exception {
    createQuestion(mockMvc, java, "Not in Patterns");
    long patterns = createTopic(mockMvc, "Patterns", null);

    mockMvc
        .perform(get("/internal/questions/random").param("topicIds", String.valueOf(patterns)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/internal/questions/random").param("topicIds", "999"))
        .andExpect(status().isNotFound());
  }

  @Test
  void randomPicksDifferentQuestions() throws Exception {
    long q1 = createQuestion(mockMvc, java, "Q1");
    long q2 = createQuestion(mockMvc, concurrency, "Q2");

    Set<Long> seen = new HashSet<>();
    for (int i = 0; i < 30 && seen.size() < 2; i++) {
      String body =
          mockMvc
              .perform(get("/internal/questions/random").param("topicIds", String.valueOf(java)))
              .andReturn()
              .getResponse()
              .getContentAsString();
      seen.add(((Number) JsonPath.read(body, "$.id")).longValue());
    }
    assertThat(seen).containsExactlyInAnyOrder(q1, q2);
  }

  @Test
  void questionById() throws Exception {
    long id = createQuestion(mockMvc, java, "By id");

    mockMvc
        .perform(get("/internal/questions/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.text").value("By id"))
        .andExpect(jsonPath("$.options[1].correct").value(false));
  }

  @Test
  void questionByIdMissingIs404() throws Exception {
    mockMvc.perform(get("/internal/questions/999")).andExpect(status().isNotFound());
  }
}
