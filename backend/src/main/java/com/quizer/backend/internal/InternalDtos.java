package com.quizer.backend.internal;

import com.quizer.backend.question.AnswerOption;
import com.quizer.backend.question.Question;
import java.util.List;

/** Contract with the bot; changes here must be mirrored in the bot's client DTOs. */
public final class InternalDtos {

  private InternalDtos() {}

  public record InternalOption(int position, String text, boolean correct) {

    static InternalOption from(AnswerOption option) {
      return new InternalOption(option.getPosition(), option.getText(), option.isCorrect());
    }
  }

  public record InternalQuestion(
      long id, long version, String text, String explanation, List<InternalOption> options) {

    static InternalQuestion from(Question q) {
      return new InternalQuestion(
          q.getId(),
          q.getVersion(),
          q.getText(),
          q.getExplanation(),
          q.getOptions().stream().map(InternalOption::from).toList());
    }
  }
}
