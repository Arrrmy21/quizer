package com.quizer.bot.telegram;

/** Outbound Telegram operations used by handlers; keeps the library out of handler code. */
public interface BotMessenger {

  void sendText(long chatId, String text);
}
