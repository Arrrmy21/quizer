package com.quizer.backend.question;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static com.quizer.backend.support.TopicApi.createTopic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizer.backend.support.DatabaseCleaner;
import com.quizer.backend.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class QuestionImportTest {

  private static final String OPTIONS =
      """
      [{"text":"Right","correct":true},{"text":"Wrong 1","correct":false},\
      {"text":"Wrong 2","correct":false}]\
      """;

  @Autowired MockMvc mockMvc;
  @Autowired DatabaseCleaner cleaner;

  @BeforeEach
  void clean() {
    cleaner.clean();
  }

  @Test
  void createsQuestionsAndMissingTopics() throws Exception {
    importJson("[" + item("Java/Concurrency", "Q1") + "," + item("Java/Collections", "Q2") + "]")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.created").value(2))
        .andExpect(jsonPath("$.skipped").value(0))
        .andExpect(jsonPath("$.errors").isEmpty());

    mockMvc
        .perform(get("/api/admin/topics").with(asAdmin()))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].name").value("Java"))
        .andExpect(jsonPath("$[0].questionCount").value(2))
        .andExpect(jsonPath("$[0].children.length()").value(2));
  }

  @Test
  void reusesExistingTopicsWithTrimmedExactMatch() throws Exception {
    long java = createTopic(mockMvc, "Java", null);

    importJson("[" + item(" Java / Streams ", "Q1") + "," + item("java", "Q2") + "]")
        .andExpect(jsonPath("$.created").value(2));

    mockMvc
        .perform(get("/api/admin/topics").with(asAdmin()))
        .andExpect(jsonPath("$[0].name").value("Java"))
        .andExpect(jsonPath("$[0].id").value(java))
        .andExpect(jsonPath("$[0].children[0].name").value("Streams"))
        .andExpect(jsonPath("$[1].name").value("java"));
  }

  @Test
  void rerunningTheSameImportSkipsEverything() throws Exception {
    String body = "[" + item("Java", "Q1") + "," + item("Java", "Q2") + "]";
    importJson(body).andExpect(jsonPath("$.created").value(2));

    importJson(body)
        .andExpect(jsonPath("$.created").value(0))
        .andExpect(jsonPath("$.skipped").value(2));

    mockMvc
        .perform(get("/api/admin/questions").with(asAdmin()))
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  @Test
  void duplicateDetectionTrimsText() throws Exception {
    importJson("[" + item("Java", "Q1") + "," + item("Java", "  Q1  ") + "]")
        .andExpect(jsonPath("$.created").value(1))
        .andExpect(jsonPath("$.skipped").value(1));
  }

  @Test
  void invalidItemsAreReportedWithoutStoppingOthers() throws Exception {
    String noCorrect =
        """
        {"topicPath":"Java","text":"Bad","explanation":"E","options":[\
        {"text":"A","correct":false},{"text":"B","correct":false},{"text":"C","correct":false}]}\
        """;
    String blankText =
        "{\"topicPath\":\"Java\",\"text\":\" \",\"explanation\":\"E\",\"options\":" + OPTIONS + "}";

    importJson("[" + noCorrect + "," + item("Java", "Good") + "," + blankText + "]")
        .andExpect(jsonPath("$.created").value(1))
        .andExpect(jsonPath("$.errors.length()").value(2))
        .andExpect(jsonPath("$.errors[0].index").value(0))
        .andExpect(
            jsonPath("$.errors[0].message").value("options: exactly one option must be correct"))
        .andExpect(jsonPath("$.errors[1].index").value(2))
        .andExpect(
            jsonPath("$.errors[1].message").value(org.hamcrest.Matchers.startsWith("text:")));
  }

  @Test
  void invalidTopicPathIsReportedAndCreatesNoTopics() throws Exception {
    importJson("[" + item("Java//Streams", "Q1") + "]")
        .andExpect(jsonPath("$.created").value(0))
        .andExpect(
            jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.startsWith("topicPath:")));

    mockMvc.perform(get("/api/admin/topics").with(asAdmin())).andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void emptyImportIsANoOp() throws Exception {
    importJson("[]")
        .andExpect(jsonPath("$.created").value(0))
        .andExpect(jsonPath("$.skipped").value(0));
  }

  @Test
  void importRequiresAdmin() throws Exception {
    mockMvc
        .perform(
            post("/api/admin/questions/import")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[]"))
        .andExpect(status().isForbidden());
  }

  private ResultActions importJson(String json) throws Exception {
    return mockMvc.perform(
        post("/api/admin/questions/import")
            .with(asAdmin())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json));
  }

  private static String item(String topicPath, String text) {
    return "{\"topicPath\":\"%s\",\"text\":\"%s\",\"explanation\":\"Because.\",\"options\":%s}"
        .formatted(topicPath, text, OPTIONS);
  }
}
