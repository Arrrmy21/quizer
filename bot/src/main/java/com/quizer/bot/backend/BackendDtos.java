package com.quizer.bot.backend;

import java.util.List;

/** Mirrors the backend internal API (backend: com.quizer.backend.internal.InternalDtos). */
public final class BackendDtos {

  private BackendDtos() {}

  public record TopicNode(long id, String name, long questionCount, List<TopicNode> children) {}

  public record QuizOption(int position, String text, boolean correct) {}

  public record QuizQuestion(
      long id, long version, String text, String explanation, List<QuizOption> options) {}
}
