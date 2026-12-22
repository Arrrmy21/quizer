package com.quizer.bot.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class BackendClientTest {

  private static final String QUESTION =
      """
      {"id":5,"version":2,"text":"Q?","explanation":"E","options":[
       {"position":0,"text":"A","correct":true},{"position":1,"text":"B","correct":false},
       {"position":2,"text":"C","correct":false}]}\
      """;

  private MockRestServiceServer server;
  private BackendClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://backend");
    server = MockRestServiceServer.bindTo(builder).build();
    client = new BackendClient(builder.build());
  }

  @Test
  void parsesTopicTree() {
    server
        .expect(requestTo("http://backend/internal/topics"))
        .andRespond(
            withSuccess(
                """
                [{"id":1,"name":"Java","questionCount":3,"children":[
                  {"id":2,"name":"Streams","questionCount":3,"children":[]}]}]\
                """,
                MediaType.APPLICATION_JSON));

    var topics = client.topics();

    assertThat(topics).hasSize(1);
    assertThat(topics.getFirst().children().getFirst().name()).isEqualTo("Streams");
  }

  @Test
  void randomQuestionSendsCommaSeparatedIds() {
    server
        .expect(requestTo("http://backend/internal/questions/random?topicIds=1,2"))
        .andRespond(withSuccess(QUESTION, MediaType.APPLICATION_JSON));

    var question = client.randomQuestion(List.of(1L, 2L)).orElseThrow();

    assertThat(question.version()).isEqualTo(2);
    assertThat(question.options().getFirst().correct()).isTrue();
  }

  @Test
  void notFoundBecomesEmpty() {
    server
        .expect(requestTo("http://backend/internal/questions/9"))
        .andRespond(withResourceNotFound());

    assertThat(client.question(9)).isEmpty();
  }

  @Test
  void serverErrorIsUnavailable() {
    server.expect(requestTo("http://backend/internal/topics")).andRespond(withServerError());

    assertThatThrownBy(() -> client.topics()).isInstanceOf(BackendUnavailableException.class);
  }

  @Test
  void serverErrorOnOptionalCallIsUnavailable() {
    server.expect(requestTo("http://backend/internal/questions/9")).andRespond(withServerError());

    assertThatThrownBy(() -> client.question(9)).isInstanceOf(BackendUnavailableException.class);
  }
}
