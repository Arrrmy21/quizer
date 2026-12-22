package com.quizer.backend.support;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Test helper for creating topics through the admin API. */
public final class TopicApi {

  private TopicApi() {}

  public static long createTopic(MockMvc mockMvc, String name, Long parentId) throws Exception {
    String body =
        mockMvc
            .perform(
                post("/api/admin/topics")
                    .with(asAdmin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(topicJson(name, parentId)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return ((Number) JsonPath.read(body, "$.id")).longValue();
  }

  public static String topicJson(String name, Long parentId) {
    return "{\"name\":\"%s\",\"parentId\":%s}".formatted(name, parentId);
  }
}
