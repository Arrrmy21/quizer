package com.quizer.backend.topic;

import com.quizer.backend.error.ConflictException;
import com.quizer.backend.error.InvalidRequestException;
import com.quizer.backend.error.NotFoundException;
import com.quizer.backend.question.QuestionRepository;
import com.quizer.backend.topic.TopicDtos.TopicNode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TopicService {

  static final int MAX_NAME_LENGTH = 200;
  static final String PATH_SEPARATOR = "/";

  private final TopicRepository topics;
  private final QuestionRepository questions;
  private final Clock clock;

  public TopicService(TopicRepository topics, QuestionRepository questions, Clock clock) {
    this.topics = topics;
    this.questions = questions;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<TopicNode> tree() {
    Map<Long, List<Topic>> childrenByParent = new HashMap<>();
    for (Topic topic : topics.findAll()) {
      childrenByParent.computeIfAbsent(topic.getParentId(), k -> new ArrayList<>()).add(topic);
    }
    Map<Long, Long> directCounts = new HashMap<>();
    questions.countPerTopic().forEach(c -> directCounts.put(c.getTopicId(), c.getCount()));
    return buildNodes(null, childrenByParent, directCounts);
  }

  @Transactional
  public Topic create(String rawName, Long parentId) {
    String name = normalizeName(rawName);
    requireParentExists(parentId);
    requireNameFree(parentId, name, null);
    return saveUnique(new Topic(parentId, name, Instant.now(clock)));
  }

  @Transactional
  public Topic update(long id, String rawName, Long parentId) {
    Topic topic = get(id);
    String name = normalizeName(rawName);
    requireParentExists(parentId);
    requireNotOwnDescendant(id, parentId);
    requireNameFree(parentId, name, id);
    topic.moveTo(parentId, name);
    return saveUnique(topic);
  }

  @Transactional
  public void delete(long id) {
    Topic topic = get(id);
    if (topics.existsByParentId(id)) {
      throw new ConflictException("Topic " + id + " has child topics");
    }
    if (questions.existsByTopicId(id)) {
      throw new ConflictException("Topic " + id + " has questions");
    }
    topics.delete(topic);
  }

  /**
   * Resolves a path like {@code "Java/Concurrency"} to its last topic, creating missing topics on
   * the way. Segments are trimmed and matched exactly (case-sensitive).
   */
  @Transactional
  public Topic findOrCreatePath(String path) {
    if (path == null || path.isBlank()) {
      throw new InvalidRequestException("topicPath", "must not be blank");
    }
    Topic current = null;
    for (String segment : path.split(PATH_SEPARATOR, -1)) {
      String name = normalizeSegment(segment);
      Long parentId = current == null ? null : current.getId();
      current =
          topics
              .findByParentIdAndName(parentId, name)
              .orElseGet(() -> topics.saveAndFlush(new Topic(parentId, name, Instant.now(clock))));
    }
    return current;
  }

  @Transactional(readOnly = true)
  public Topic get(long id) {
    return topics
        .findById(id)
        .orElseThrow(() -> new NotFoundException("Topic " + id + " not found"));
  }

  /** Trims and validates a topic name; names must not contain the import path separator. */
  static String normalizeName(String rawName) {
    String name = rawName == null ? "" : rawName.trim();
    if (name.isEmpty()) {
      throw new InvalidRequestException("name", "must not be blank");
    }
    if (name.length() > MAX_NAME_LENGTH) {
      throw new InvalidRequestException(
          "name", "must be at most " + MAX_NAME_LENGTH + " characters");
    }
    if (name.contains(PATH_SEPARATOR)) {
      throw new InvalidRequestException("name", "must not contain '" + PATH_SEPARATOR + "'");
    }
    return name;
  }

  private static String normalizeSegment(String segment) {
    try {
      return normalizeName(segment);
    } catch (InvalidRequestException e) {
      throw new InvalidRequestException("topicPath", "segment '" + segment + "' " + e.getMessage());
    }
  }

  private List<TopicNode> buildNodes(
      Long parentId, Map<Long, List<Topic>> childrenByParent, Map<Long, Long> directCounts) {
    return childrenByParent.getOrDefault(parentId, List.of()).stream()
        .sorted(Comparator.comparing(Topic::getName))
        .map(t -> {
          List<TopicNode> children = buildNodes(t.getId(), childrenByParent, directCounts);
          long count =
              directCounts.getOrDefault(t.getId(), 0L)
                  + children.stream().mapToLong(TopicNode::questionCount).sum();
          return new TopicNode(t.getId(), t.getName(), count, children);
        })
        .toList();
  }

  private void requireParentExists(Long parentId) {
    if (parentId != null && !topics.existsById(parentId)) {
      throw new InvalidRequestException("parentId", "parent topic " + parentId + " not found");
    }
  }

  private void requireNotOwnDescendant(long id, Long newParentId) {
    Set<Long> seen = new HashSet<>();
    Long current = newParentId;
    while (current != null && seen.add(current)) {
      if (current == id) {
        throw new InvalidRequestException(
            "parentId", "a topic cannot be moved under itself or its descendant");
      }
      current = topics.findById(current).map(Topic::getParentId).orElse(null);
    }
  }

  private void requireNameFree(Long parentId, String name, Long selfId) {
    topics
        .findByParentIdAndName(parentId, name)
        .filter(existing -> !Objects.equals(existing.getId(), selfId))
        .ifPresent(existing -> {
          throw duplicateName(name);
        });
  }

  private Topic saveUnique(Topic topic) {
    try {
      return topics.saveAndFlush(topic);
    } catch (DataIntegrityViolationException e) {
      // A concurrent request created the same name between the check and the insert.
      throw duplicateName(topic.getName());
    }
  }

  private static ConflictException duplicateName(String name) {
    return new ConflictException("A topic named '" + name + "' already exists here");
  }
}
