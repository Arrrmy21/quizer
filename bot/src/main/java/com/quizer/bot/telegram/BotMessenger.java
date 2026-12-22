package com.quizer.bot.telegram;

/**
 * Outbound Telegram operations used by handlers; keeps the library out of handler code.
 *
 * <p>All methods throw {@link TelegramSendException} when Telegram rejects the call.
 */
public interface BotMessenger {

  void send(long chatId, OutgoingMessage message);

  void edit(long chatId, int messageId, OutgoingMessage message);

  /** Stops the loading indicator on a pressed button; {@code text} may be null. */
  void answerCallback(String callbackId, String text);

  default void sendText(long chatId, String text) {
    send(chatId, OutgoingMessage.plain(text));
  }
}
