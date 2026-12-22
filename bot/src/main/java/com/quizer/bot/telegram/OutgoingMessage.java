package com.quizer.bot.telegram;

import java.util.List;

/**
 * @param html true when {@code text} is Telegram HTML; plain text otherwise
 * @param keyboard inline keyboard rows; empty for none
 */
public record OutgoingMessage(String text, boolean html, List<List<Button>> keyboard) {

  public OutgoingMessage {
    keyboard = List.copyOf(keyboard.stream().map(List::copyOf).toList());
  }

  public static OutgoingMessage plain(String text) {
    return new OutgoingMessage(text, false, List.of());
  }

  public static OutgoingMessage plain(String text, List<List<Button>> keyboard) {
    return new OutgoingMessage(text, false, keyboard);
  }

  public static OutgoingMessage html(String text, List<List<Button>> keyboard) {
    return new OutgoingMessage(text, true, keyboard);
  }
}
