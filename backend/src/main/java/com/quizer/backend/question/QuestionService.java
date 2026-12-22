package com.quizer.backend.question;

import com.quizer.backend.error.InvalidRequestException;
import com.quizer.backend.error.NotFoundException;
import com.quizer.backend.question.QuestionDtos.OptionRequest;
import com.quizer.backend.question.QuestionDtos.QuestionRequest;
import com.quizer.backend.topic.TopicRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionService {

  static final int MIN_OPTIONS = 3;
  static final int MAX_OPTIONS = 4;

  private final QuestionRepository questions;
  private final TopicRepository topics;
  private final Clock clock;

  public QuestionService(QuestionRepository questions, TopicRepository topics, Clock clock) {
    this.questions = questions;
    this.topics = topics;
    this.clock = clock;
  }

  @Transactional
  public Question create(QuestionRequest request) {
    validate(request);
    Question question =
        new Question(
            request.topicId(),
            request.text().trim(),
            request.explanation().trim(),
            Instant.now(clock));
    addOptions(question, request.options());
    return questions.save(question);
  }

  @Transactional
  public Question update(long id, QuestionRequest request) {
    Question question = get(id);
    validate(request);
    question.update(
        request.topicId(), request.text().trim(), request.explanation().trim(), Instant.now(clock));
    question.clearOptions();
    // Hibernate inserts before it deletes; flush the removals first so the unique
    // (question_id, position) and one-correct-option constraints are not violated.
    questions.flush();
    addOptions(question, request.options());
    return question;
  }

  @Transactional(readOnly = true)
  public Question get(long id) {
    return questions
        .findWithOptionsById(id)
        .orElseThrow(() -> new NotFoundException("Question " + id + " not found"));
  }

  /** A random question from the given topics and their subtrees; unknown topic IDs are ignored. */
  @Transactional(readOnly = true)
  public Optional<Question> random(Collection<Long> topicIds) {
    if (topicIds.isEmpty()) {
      return Optional.empty();
    }
    List<Long> subtree = topics.findSubtreeIds(topicIds);
    if (subtree.isEmpty()) {
      return Optional.empty();
    }
    return questions.findRandomIdByTopicIds(subtree).flatMap(questions::findWithOptionsById);
  }

  @Transactional
  public void delete(long id) {
    questions.delete(get(id));
  }

  /**
   * @param topicId optional topic filter
   * @param includeDescendants also match questions in the topic's subtree
   * @param query optional case-insensitive substring of the question text
   */
  @Transactional(readOnly = true)
  public Page<Question> search(
      Long topicId, boolean includeDescendants, String query, Pageable pageable) {
    Specification<Question> spec = Specification.unrestricted();
    if (topicId != null) {
      List<Long> topicIds =
          includeDescendants ? topics.findSubtreeIds(List.of(topicId)) : List.of(topicId);
      spec = spec.and((root, cq, cb) -> root.get("topicId").in(topicIds));
    }
    if (query != null && !query.isBlank()) {
      String pattern = "%" + escapeLike(query.trim().toLowerCase()) + "%";
      spec = spec.and((root, cq, cb) -> cb.like(cb.lower(root.get("text")), pattern, '\\'));
    }
    return questions.findAll(spec, pageable);
  }

  private void validate(QuestionRequest request) {
    if (!topics.existsById(request.topicId())) {
      throw new InvalidRequestException("topicId", "topic " + request.topicId() + " not found");
    }
    long correct = request.options().stream().filter(OptionRequest::correct).count();
    if (correct != 1) {
      throw new InvalidRequestException("options", "exactly one option must be correct");
    }
  }

  private static void addOptions(Question question, List<OptionRequest> options) {
    options.forEach(o -> question.addOption(o.text().trim(), o.correct()));
  }

  private static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
