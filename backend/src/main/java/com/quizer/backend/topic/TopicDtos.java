package com.quizer.backend.topic;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class TopicDtos {

  private TopicDtos() {}

  public record TopicRequest(
      @NotBlank @Size(max = TopicService.MAX_NAME_LENGTH) String name, Long parentId) {}

  public record TopicResponse(Long id, String name, Long parentId) {

    static TopicResponse from(Topic topic) {
      return new TopicResponse(topic.getId(), topic.getName(), topic.getParentId());
    }
  }

  public record TopicNode(Long id, String name, List<TopicNode> children) {}
}
