package com.quizer.backend.question;

import com.quizer.backend.error.FieldViolation;
import com.quizer.backend.error.InvalidRequestException;
import com.quizer.backend.question.QuestionDtos.ImportError;
import com.quizer.backend.question.QuestionDtos.ImportItem;
import com.quizer.backend.question.QuestionDtos.ImportResult;
import com.quizer.backend.question.QuestionDtos.OptionRequest;
import com.quizer.backend.question.QuestionDtos.QuestionRequest;
import com.quizer.backend.topic.Topic;
import com.quizer.backend.topic.TopicService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class QuestionImportService {

  private static final Logger log = LoggerFactory.getLogger(QuestionImportService.class);

  private enum Outcome {
    CREATED,
    SKIPPED
  }

  private final QuestionService questionService;
  private final QuestionRepository questions;
  private final TopicService topicService;
  private final Validator validator;
  private final TransactionTemplate transaction;

  public QuestionImportService(
      QuestionService questionService,
      QuestionRepository questions,
      TopicService topicService,
      Validator validator,
      TransactionTemplate transaction) {
    this.questionService = questionService;
    this.questions = questions;
    this.topicService = topicService;
    this.validator = validator;
    this.transaction = transaction;
  }

  public ImportResult importAll(List<ImportItem> items) {
    int created = 0;
    int skipped = 0;
    List<ImportError> errors = new ArrayList<>();
    for (int i = 0; i < items.size(); i++) {
      try {
        Outcome outcome = importOne(items.get(i));
        if (outcome == Outcome.CREATED) {
          created++;
        } else {
          skipped++;
        }
      } catch (InvalidRequestException e) {
        errors.add(new ImportError(i, describe(e.violations())));
      } catch (RuntimeException e) {
        log.warn("Import item {} failed", i, e);
        errors.add(new ImportError(i, "could not be saved"));
      }
    }
    log.info("Import finished: created={}, skipped={}, errors={}", created, skipped, errors.size());
    return new ImportResult(created, skipped, errors);
  }

  /** Each item runs in its own transaction, so a failure never leaves half-created topics. */
  private Outcome importOne(ImportItem item) {
    if (item == null) {
      throw new InvalidRequestException("item", "must not be null");
    }
    validate(item);
    return transaction.execute(status -> {
      Topic topic = topicService.findOrCreatePath(item.topicPath());
      if (questions.existsByTopicIdAndText(topic.getId(), item.text().trim())) {
        return Outcome.SKIPPED;
      }
      questionService.create(
          new QuestionRequest(topic.getId(), item.text(), item.explanation(), item.options()));
      return Outcome.CREATED;
    });
  }

  private void validate(ImportItem item) {
    Set<ConstraintViolation<ImportItem>> violations = validator.validate(item);
    if (!violations.isEmpty()) {
      throw new InvalidRequestException(
          violations.stream()
              .map(v -> new FieldViolation(v.getPropertyPath().toString(), v.getMessage()))
              .sorted(Comparator.comparing(FieldViolation::field))
              .toList());
    }
    if (item.options().stream().filter(OptionRequest::correct).count() != 1) {
      throw new InvalidRequestException("options", "exactly one option must be correct");
    }
  }

  private static String describe(List<FieldViolation> violations) {
    return violations.stream()
        .map(v -> v.field() + ": " + v.message())
        .collect(Collectors.joining("; "));
  }
}
