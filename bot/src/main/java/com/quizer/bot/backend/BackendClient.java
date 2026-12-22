package com.quizer.bot.backend;

import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.backend.BackendDtos.TopicNode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Client for the backend internal API (ADR-0001). */
@Component
public class BackendClient {

  private final RestClient rest;

  public BackendClient(RestClient backendRestClient) {
    this.rest = backendRestClient;
  }

  public List<TopicNode> topics() {
    return call(() ->
        rest.get()
            .uri("/internal/topics")
            .retrieve()
            .body(new ParameterizedTypeReference<List<TopicNode>>() {}));
  }

  /** A random question from the topics' subtrees; empty when there are none. */
  public Optional<QuizQuestion> randomQuestion(Collection<Long> topicIds) {
    String ids = topicIds.stream().map(String::valueOf).collect(Collectors.joining(","));
    return optional(() ->
        rest.get()
            .uri(b -> b.path("/internal/questions/random").queryParam("topicIds", ids).build())
            .retrieve()
            .body(QuizQuestion.class));
  }

  /** The question, or empty if it was deleted. */
  public Optional<QuizQuestion> question(long id) {
    return optional(
        () -> rest.get().uri("/internal/questions/{id}", id).retrieve().body(QuizQuestion.class));
  }

  private static <T> Optional<T> optional(Supplier<T> request) {
    try {
      return Optional.ofNullable(call(request));
    } catch (BackendUnavailableException e) {
      if (e.getCause() instanceof HttpClientErrorException http
          && http.getStatusCode() == HttpStatus.NOT_FOUND) {
        return Optional.empty();
      }
      throw e;
    }
  }

  private static <T> T call(Supplier<T> request) {
    try {
      return request.get();
    } catch (RestClientException e) {
      throw new BackendUnavailableException("Backend call failed: " + e.getMessage(), e);
    }
  }
}
