package com.quizer.bot.telegram;

public class TelegramSendException extends RuntimeException {

  public TelegramSendException(long chatId, Throwable cause) {
    super("Failed to send message to chat " + chatId, cause);
  }
}
