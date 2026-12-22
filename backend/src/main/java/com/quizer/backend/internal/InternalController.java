package com.quizer.backend.internal;

import com.quizer.backend.error.NotFoundException;
import com.quizer.backend.internal.InternalDtos.InternalQuestion;
import com.quizer.backend.question.QuestionService;
import com.quizer.backend.topic.TopicDtos.TopicNode;
import com.quizer.backend.topic.TopicService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API for the bot; reachable only on the Compose network, never proxied by nginx (ADR-0001). */
@RestController
@RequestMapping("/internal")
public class InternalController {

  private final TopicService topicService;
  private final QuestionService questionService;

  public InternalController(TopicService topicService, QuestionService questionService) {
    this.topicService = topicService;
    this.questionService = questionService;
  }

  @GetMapping("/topics")
  public List<TopicNode> topics() {
    return topicService.tree();
  }

  @GetMapping("/questions/random")
  public InternalQuestion random(@RequestParam List<Long> topicIds) {
    return questionService
        .random(topicIds)
        .map(InternalQuestion::from)
        .orElseThrow(() -> new NotFoundException("No questions in the selected topics"));
  }

  @GetMapping("/questions/{id}")
  public InternalQuestion question(@PathVariable long id) {
    return InternalQuestion.from(questionService.get(id));
  }
}
