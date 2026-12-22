package com.quizer.backend.question;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static com.quizer.backend.support.QuestionApi.createQuestion;
import static com.quizer.backend.support.QuestionApi.questionJson;
import static com.quizer.backend.support.QuestionApi.threeOptions;
import static com.quizer.backend.support.TopicApi.createTopic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizer.backend.support.DatabaseCleaner;
import com.quizer.backend.support.IntegrationTest;
import com.quizer.backend.support.QuestionApi.Opt;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class QuestionControllerTest {

  private static final String QUESTIONS = "/api/admin/questions";

  @Autowired MockMvc mockMvc;
  @Autowired DatabaseCleaner cleaner;

  private long topicId;

  @BeforeEach
  void setUp() throws Exception {
    cleaner.clean();
    topicId = createTopic(mockMvc, "Java", null);
  }

  @Test
  void createReturnsQuestionWithOrderedOptions() throws Exception {
    postQuestion(
            questionJson(
                topicId,
                "  What is a record?  ",
                "A **transparent** carrier.",
                List.of(
                    new Opt("A class", false),
                    new Opt("A data carrier", true),
                    new Opt("An enum", false),
                    new Opt("An interface", false))))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.text").value("What is a record?"))
        .andExpect(jsonPath("$.explanation").value("A **transparent** carrier."))
        .andExpect(jsonPath("$.version").value(0))
        .andExpect(jsonPath("$.options.length()").value(4))
        .andExpect(jsonPath("$.options[1].position").value(1))
        .andExpect(jsonPath("$.options[1].text").value("A data carrier"))
        .andExpect(jsonPath("$.options[1].correct").value(true));
  }

  @Test
  void twoOptionsAreRejected() throws Exception {
    postQuestion(questionJson(topicId, "Q", "E", List.of(new Opt("A", true), new Opt("B", false))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("options"));
  }

  @Test
  void fiveOptionsAreRejected() throws Exception {
    postQuestion(
            questionJson(
                topicId,
                "Q",
                "E",
                List.of(
                    new Opt("A", true),
                    new Opt("B", false),
                    new Opt("C", false),
                    new Opt("D", false),
                    new Opt("E", false))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void noCorrectOptionIsRejected() throws Exception {
    postQuestion(
            questionJson(
                topicId,
                "Q",
                "E",
                List.of(new Opt("A", false), new Opt("B", false), new Opt("C", false))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].message").value("exactly one option must be correct"));
  }

  @Test
  void twoCorrectOptionsAreRejected() throws Exception {
    postQuestion(
            questionJson(
                topicId,
                "Q",
                "E",
                List.of(new Opt("A", true), new Opt("B", true), new Opt("C", false))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void blankTextIsRejected() throws Exception {
    postQuestion(questionJson(topicId, " ", "E", threeOptions()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("text"));
  }

  @Test
  void blankOptionTextIsRejected() throws Exception {
    postQuestion(
            questionJson(
                topicId,
                "Q",
                "E",
                List.of(new Opt(" ", true), new Opt("B", false), new Opt("C", false))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("options[0].text"));
  }

  @Test
  void unknownTopicIsRejected() throws Exception {
    postQuestion(questionJson(999L, "Q", "E", threeOptions()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("topicId"));
  }

  @Test
  void getReturnsQuestion() throws Exception {
    long id = createQuestion(mockMvc, topicId, "What is JVM?");

    mockMvc
        .perform(get(QUESTIONS + "/" + id).with(asAdmin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.text").value("What is JVM?"))
        .andExpect(jsonPath("$.topicId").value(topicId));
  }

  @Test
  void getMissingIs404() throws Exception {
    mockMvc.perform(get(QUESTIONS + "/999").with(asAdmin())).andExpect(status().isNotFound());
  }

  @Test
  void updateReplacesOptionsAndIncrementsVersion() throws Exception {
    long id = createQuestion(mockMvc, topicId, "Old");
    long other = createTopic(mockMvc, "Patterns", null);

    putQuestion(
            id,
            questionJson(
                other,
                "New",
                "New explanation",
                List.of(
                    new Opt("X", false),
                    new Opt("Y", false),
                    new Opt("Z", false),
                    new Opt("W", true))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.text").value("New"))
        .andExpect(jsonPath("$.topicId").value(other))
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.options.length()").value(4))
        .andExpect(jsonPath("$.options[3].text").value("W"))
        .andExpect(jsonPath("$.options[3].correct").value(true));

    putQuestion(id, questionJson(other, "Newer", "E", threeOptions()))
        .andExpect(jsonPath("$.version").value(2))
        .andExpect(jsonPath("$.options.length()").value(3));
  }

  @Test
  void updateMissingIs404() throws Exception {
    putQuestion(999L, questionJson(topicId, "Q", "E", threeOptions()))
        .andExpect(status().isNotFound());
  }

  @Test
  void deleteRemovesQuestion() throws Exception {
    long id = createQuestion(mockMvc, topicId, "Q");

    mockMvc.perform(delete(QUESTIONS + "/" + id).with(asAdmin())).andExpect(status().isNoContent());
    mockMvc.perform(get(QUESTIONS + "/" + id).with(asAdmin())).andExpect(status().isNotFound());
  }

  @Test
  void listIsPagedNewestFirst() throws Exception {
    createQuestion(mockMvc, topicId, "Q1");
    createQuestion(mockMvc, topicId, "Q2");
    createQuestion(mockMvc, topicId, "Q3");

    mockMvc
        .perform(get(QUESTIONS).param("size", "2").with(asAdmin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].text").value("Q3"))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2));
    mockMvc
        .perform(get(QUESTIONS).param("size", "2").param("page", "1").with(asAdmin()))
        .andExpect(jsonPath("$.content[0].text").value("Q1"));
  }

  @Test
  void listFiltersByTopicWithOrWithoutDescendants() throws Exception {
    long concurrency = createTopic(mockMvc, "Concurrency", topicId);
    long executors = createTopic(mockMvc, "Executors", concurrency);
    createQuestion(mockMvc, topicId, "Root question");
    createQuestion(mockMvc, executors, "Deep question");

    mockMvc
        .perform(get(QUESTIONS).param("topicId", String.valueOf(topicId)).with(asAdmin()))
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(
            get(QUESTIONS)
                .param("topicId", String.valueOf(topicId))
                .param("includeDescendants", "true")
                .with(asAdmin()))
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  @Test
  void listSearchesTextCaseInsensitivelyAndLiterally() throws Exception {
    createQuestion(mockMvc, topicId, "What is HashMap?");
    createQuestion(mockMvc, topicId, "100% coverage?");
    createQuestion(mockMvc, topicId, "Other");

    mockMvc
        .perform(get(QUESTIONS).param("q", "hashmap").with(asAdmin()))
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(get(QUESTIONS).param("q", "%").with(asAdmin()))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  void invalidPageSizeIsRejected() throws Exception {
    mockMvc
        .perform(get(QUESTIONS).param("size", "500").with(asAdmin()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void topicTreeCountsQuestionsIncludingDescendants() throws Exception {
    long concurrency = createTopic(mockMvc, "Concurrency", topicId);
    createQuestion(mockMvc, topicId, "Q1");
    createQuestion(mockMvc, concurrency, "Q2");
    createQuestion(mockMvc, concurrency, "Q3");

    mockMvc
        .perform(get("/api/admin/topics").with(asAdmin()))
        .andExpect(jsonPath("$[0].questionCount").value(3))
        .andExpect(jsonPath("$[0].children[0].questionCount").value(2));
  }

  @Test
  void deletingTopicWithQuestionsIsConflict() throws Exception {
    createQuestion(mockMvc, topicId, "Q1");

    mockMvc
        .perform(delete("/api/admin/topics/" + topicId).with(asAdmin()))
        .andExpect(status().isConflict());
  }

  private ResultActions postQuestion(String json) throws Exception {
    return mockMvc.perform(
        post(QUESTIONS).with(asAdmin()).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions putQuestion(long id, String json) throws Exception {
    return mockMvc.perform(
        put(QUESTIONS + "/" + id)
            .with(asAdmin())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json));
  }
}
