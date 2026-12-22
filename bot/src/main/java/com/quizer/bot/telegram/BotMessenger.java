package com.quizer.bot.telegram;

import java.util.List;

/**
 * Outbound Telegram operations used by handlers; keeps the library out of handler code.
 *
 * <p>All methods throw {@link TelegramSendException} when Telegram rejects the call.
 */
public interface BotMessenger {

  void send(long chatId, OutgoingMessage message);

  void edit(long chatId, int messageId, OutgoingMessage message);

  /** Replaces only the inline keyboard of a message; an empty list removes it. */
  void editKeyboard(long chatId, int messageId, List<List<Button>> keyboard);

  /** Stops the loading indicator on a pressed button; {@code text} may be null. */
  void answerCallback(String callbackId, String text);

  default void sendText(long chatId, String text) {
    send(chatId, OutgoingMessage.plain(text));
  }
}
