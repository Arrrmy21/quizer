package com.quizer.bot.quiz;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Payload of an answer button: {@code a:<questionId>:<version>:<order>:<chosen>}. {@code order}
 * lists option positions in display order (e.g. "2013"), so the result can be rendered with the
 * same letters; {@code chosen} is the display index of the pressed button. Stays well under
 * Telegram's 64-byte limit.
 */
public record AnswerCallback(long questionId, long version, List<Integer> order, int chosen) {

  public static final String PREFIX = "a:";

  public String format() {
    StringBuilder digits = new StringBuilder();
    order.forEach(digits::append);
    return PREFIX + questionId + ":" + version + ":" + digits + ":" + chosen;
  }

  /** The position (as stored in the backend) of the chosen option. */
  public int chosenPosition() {
    return order.get(chosen);
  }

  public static Optional<AnswerCallback> parse(String data) {
    if (data == null || !data.startsWith(PREFIX)) {
      return Optional.empty();
    }
    String[] parts = data.substring(PREFIX.length()).split(":");
    if (parts.length != 4) {
      return Optional.empty();
    }
    try {
      List<Integer> order = new ArrayList<>();
      for (char c : parts[2].toCharArray()) {
        order.add(Character.digit(c, 10));
      }
      int chosen = Integer.parseInt(parts[3]);
      if (order.isEmpty() || order.contains(-1) || chosen < 0 || chosen >= order.size()) {
        return Optional.empty();
      }
      return Optional.of(
          new AnswerCallback(Long.parseLong(parts[0]), Long.parseLong(parts[1]), order, chosen));
    } catch (NumberFormatException e) {
      return Optional.empty();
    }
  }
}
