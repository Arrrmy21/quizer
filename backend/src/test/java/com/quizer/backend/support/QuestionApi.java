package com.quizer.backend.support;

import static com.quizer.backend.support.AdminRequests.asAdmin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Test helper for building question JSON and creating questions through the admin API. */
public final class QuestionApi {

  private QuestionApi() {}

  public record Opt(String text, boolean correct) {}

  public static List<Opt> threeOptions() {
    return List.of(new Opt("Right", true), new Opt("Wrong 1", false), new Opt("Wrong 2", false));
  }

  public static String questionJson(
      Long topicId, String text, String explanation, List<Opt> options) {
    String opts =
        options.stream()
            .map(o -> "{\"text\":\"%s\",\"correct\":%s}".formatted(o.text(), o.correct()))
            .collect(Collectors.joining(","));
    return "{\"topicId\":%s,\"text\":\"%s\",\"explanation\":\"%s\",\"options\":[%s]}"
        .formatted(topicId, text, explanation, opts);
  }

  public static long createQuestion(MockMvc mockMvc, long topicId, String text) throws Exception {
    String body =
        mockMvc
            .perform(
                post("/api/admin/questions")
                    .with(asAdmin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(questionJson(topicId, text, "Because.", threeOptions())))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return ((Number) JsonPath.read(body, "$.id")).longValue();
  }
}
