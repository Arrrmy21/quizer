package com.quizer.bot.telegram;

import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

public class TelegramBotMessenger implements BotMessenger {

  private final TelegramClient client;

  public TelegramBotMessenger(TelegramClient client) {
    this.client = client;
  }

  @Override
  public void sendText(long chatId, String text) {
    try {
      client.execute(new SendMessage(String.valueOf(chatId), text));
    } catch (TelegramApiException e) {
      throw new TelegramSendException(chatId, e);
    }
  }
}
