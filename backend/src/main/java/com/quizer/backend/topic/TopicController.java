package com.quizer.backend.topic;

import com.quizer.backend.topic.TopicDtos.TopicNode;
import com.quizer.backend.topic.TopicDtos.TopicRequest;
import com.quizer.backend.topic.TopicDtos.TopicResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/topics")
public class TopicController {

  private final TopicService topicService;

  public TopicController(TopicService topicService) {
    this.topicService = topicService;
  }

  @GetMapping
  public List<TopicNode> tree() {
    return topicService.tree();
  }

  @PostMapping
  public ResponseEntity<TopicResponse> create(@Valid @RequestBody TopicRequest request) {
    Topic topic = topicService.create(request.name(), request.parentId());
    return ResponseEntity.created(URI.create("/api/admin/topics/" + topic.getId()))
        .body(TopicResponse.from(topic));
  }

  @PutMapping("/{id}")
  public TopicResponse update(@PathVariable long id, @Valid @RequestBody TopicRequest request) {
    return TopicResponse.from(topicService.update(id, request.name(), request.parentId()));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable long id) {
    topicService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
