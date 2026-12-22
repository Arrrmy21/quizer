package com.quizer.backend.topic;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static com.quizer.backend.support.TopicApi.createTopic;
import static com.quizer.backend.support.TopicApi.topicJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
class TopicControllerTest {

  private static final String TOPICS = "/api/admin/topics";

  @Autowired MockMvc mockMvc;
  @Autowired DatabaseCleaner cleaner;

  @BeforeEach
  void clean() {
    cleaner.clean();
  }

  @Test
  void createReturns201WithLocation() throws Exception {
    postTopic("Java", null)
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(".*/\\d+")))
        .andExpect(jsonPath("$.name").value("Java"))
        .andExpect(jsonPath("$.parentId").isEmpty());
  }

  @Test
  void treeIsNestedAndSortedByName() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    createTopic(mockMvc, "General", null);
    long concurrency = createTopic(mockMvc, "Concurrency", java);
    createTopic(mockMvc, "Collections", java);
    createTopic(mockMvc, "Executors", concurrency);

    mockMvc
        .perform(get(TOPICS).with(asAdmin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("General"))
        .andExpect(jsonPath("$[1].name").value("Java"))
        .andExpect(jsonPath("$[1].children[0].name").value("Collections"))
        .andExpect(jsonPath("$[1].children[1].name").value("Concurrency"))
        .andExpect(jsonPath("$[1].children[1].children[0].name").value("Executors"));
  }

  @Test
  void nameIsTrimmed() throws Exception {
    postTopic("  Java  ", null).andExpect(jsonPath("$.name").value("Java"));
  }

  @Test
  void blankNameIsRejected() throws Exception {
    postTopic("   ", null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("name"));
  }

  @Test
  void nameWithSlashIsRejected() throws Exception {
    postTopic("Java/Concurrency", null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("name"));
  }

  @Test
  void tooLongNameIsRejected() throws Exception {
    postTopic("x".repeat(201), null).andExpect(status().isBadRequest());
  }

  @Test
  void duplicateNameUnderSameParentIsConflict() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    createTopic(mockMvc, "Streams", java);

    postTopic("Streams", java).andExpect(status().isConflict());
  }

  @Test
  void duplicateRootNameIsConflict() throws Exception {
    createTopic(mockMvc, "Java", null);

    postTopic("Java", null).andExpect(status().isConflict());
  }

  @Test
  void namesAreCaseSensitive() throws Exception {
    createTopic(mockMvc, "Java", null);

    postTopic("java", null).andExpect(status().isCreated());
  }

  @Test
  void sameNameUnderDifferentParentsIsAllowed() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    long go = createTopic(mockMvc, "Go", null);
    createTopic(mockMvc, "Concurrency", java);

    postTopic("Concurrency", go).andExpect(status().isCreated());
  }

  @Test
  void unknownParentIsRejected() throws Exception {
    postTopic("Orphan", 999L)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("parentId"));
  }

  @Test
  void renameAndMove() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    long patterns = createTopic(mockMvc, "Patterns", null);
    long gof = createTopic(mockMvc, "GoF", java);

    putTopic(gof, "Gang of Four", patterns)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Gang of Four"))
        .andExpect(jsonPath("$.parentId").value(patterns));

    putTopic(gof, "Gang of Four", null).andExpect(jsonPath("$.parentId").isEmpty());
  }

  @Test
  void renameToOwnNameIsAllowed() throws Exception {
    long java = createTopic(mockMvc, "Java", null);

    putTopic(java, "Java", null).andExpect(status().isOk());
  }

  @Test
  void renameToSiblingNameIsConflict() throws Exception {
    createTopic(mockMvc, "Java", null);
    long go = createTopic(mockMvc, "Go", null);

    putTopic(go, "Java", null).andExpect(status().isConflict());
  }

  @Test
  void moveUnderItselfIsRejected() throws Exception {
    long java = createTopic(mockMvc, "Java", null);

    putTopic(java, "Java", java)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("parentId"));
  }

  @Test
  void moveUnderDescendantIsRejected() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    long concurrency = createTopic(mockMvc, "Concurrency", java);
    long executors = createTopic(mockMvc, "Executors", concurrency);

    putTopic(java, "Java", executors).andExpect(status().isBadRequest());
  }

  @Test
  void updateMissingTopicIs404() throws Exception {
    putTopic(999L, "X", null).andExpect(status().isNotFound());
  }

  @Test
  void deleteLeafTopic() throws Exception {
    long java = createTopic(mockMvc, "Java", null);

    mockMvc.perform(delete(TOPICS + "/" + java).with(asAdmin())).andExpect(status().isNoContent());
    mockMvc.perform(get(TOPICS).with(asAdmin())).andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void deleteTopicWithChildrenIsConflict() throws Exception {
    long java = createTopic(mockMvc, "Java", null);
    createTopic(mockMvc, "Streams", java);

    mockMvc.perform(delete(TOPICS + "/" + java).with(asAdmin())).andExpect(status().isConflict());
  }

  @Test
  void deleteMissingTopicIs404() throws Exception {
    mockMvc.perform(delete(TOPICS + "/999").with(asAdmin())).andExpect(status().isNotFound());
  }

  private ResultActions postTopic(String name, Long parentId) throws Exception {
    return mockMvc.perform(
        post(TOPICS)
            .with(asAdmin())
            .contentType(MediaType.APPLICATION_JSON)
            .content(topicJson(name, parentId)));
  }

  private ResultActions putTopic(long id, String name, Long parentId) throws Exception {
    return mockMvc.perform(
        put(TOPICS + "/" + id)
            .with(asAdmin())
            .contentType(MediaType.APPLICATION_JSON)
            .content(topicJson(name, parentId)));
  }
}
