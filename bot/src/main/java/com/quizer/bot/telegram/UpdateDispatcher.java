package com.quizer.bot.telegram;

import com.quizer.bot.command.StartCommandHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.Update;

/** Routes incoming Telegram updates to command handlers. */
@Component
public class UpdateDispatcher implements LongPollingSingleThreadUpdateConsumer {

  private static final Logger log = LoggerFactory.getLogger(UpdateDispatcher.class);

  private final StartCommandHandler startCommandHandler;

  public UpdateDispatcher(StartCommandHandler startCommandHandler) {
    this.startCommandHandler = startCommandHandler;
  }

  @Override
  public void consume(Update update) {
    if (!update.hasMessage() || !update.getMessage().hasText()) {
      return;
    }
    long chatId = update.getMessage().getChatId();
    String text = update.getMessage().getText().trim();
    try {
      if (text.equals("/start") || text.startsWith("/start ")) {
        startCommandHandler.handle(chatId);
      }
    } catch (RuntimeException e) {
      // One failing update must not stop the polling loop.
      log.error("Failed to handle update {} for chat {}", update.getUpdateId(), chatId, e);
    }
  }
}
