package com.quizer.backend.question;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class QuestionDtos {

  private QuestionDtos() {}

  public record QuestionRequest(
      @NotNull Long topicId,
      @NotBlank String text,
      @NotBlank String explanation,
      @NotNull
          @Size(
              min = QuestionService.MIN_OPTIONS,
              max = QuestionService.MAX_OPTIONS,
              message = "must have 3 or 4 options")
          List<@Valid @NotNull OptionRequest> options) {}

  public record OptionRequest(@NotBlank String text, boolean correct) {}

  /** One item of a bulk import; the topic is referenced by path, e.g. "Java/Concurrency". */
  public record ImportItem(
      @NotBlank String topicPath,
      @NotBlank String text,
      @NotBlank String explanation,
      @NotNull
          @Size(
              min = QuestionService.MIN_OPTIONS,
              max = QuestionService.MAX_OPTIONS,
              message = "must have 3 or 4 options")
          List<@Valid @NotNull OptionRequest> options) {}

  public record ImportError(int index, String message) {}

  public record ImportResult(int created, int skipped, List<ImportError> errors) {}

  public record OptionResponse(int position, String text, boolean correct) {

    static OptionResponse from(AnswerOption option) {
      return new OptionResponse(option.getPosition(), option.getText(), option.isCorrect());
    }
  }

  public record QuestionResponse(
      Long id,
      Long topicId,
      String text,
      String explanation,
      long version,
      Instant createdAt,
      Instant updatedAt,
      List<OptionResponse> options) {

    public static QuestionResponse from(Question q) {
      return new QuestionResponse(
          q.getId(),
          q.getTopicId(),
          q.getText(),
          q.getExplanation(),
          q.getVersion(),
          q.getCreatedAt(),
          q.getUpdatedAt(),
          q.getOptions().stream().map(OptionResponse::from).toList());
    }
  }

  public record QuestionSummary(Long id, Long topicId, String text, Instant updatedAt) {

    static QuestionSummary from(Question q) {
      return new QuestionSummary(q.getId(), q.getTopicId(), q.getText(), q.getUpdatedAt());
    }
  }
}
