package com.quizer.bot.command;

import com.quizer.bot.telegram.BotMessenger;
import org.springframework.stereotype.Component;

@Component
public class StartCommandHandler {

  private final BotMessenger messenger;

  public StartCommandHandler(BotMessenger messenger) {
    this.messenger = messenger;
  }

  public void handle(long chatId) {
    messenger.sendText(chatId, "Hello");
  }
}
