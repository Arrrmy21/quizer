package com.quizer.bot.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Configuration
public class TelegramConfig {

  @Bean
  BotMessenger botMessenger(TelegramProperties properties) {
    return new TelegramBotMessenger(new OkHttpTelegramClient(properties.token()));
  }

  @Configuration
  @ConditionalOnProperty(name = "telegram.polling-enabled", havingValue = "true")
  static class PollingConfig {

    private static final Logger log = LoggerFactory.getLogger(PollingConfig.class);

    @Bean(destroyMethod = "close")
    TelegramBotsLongPollingApplication telegramBotsApplication() {
      return new TelegramBotsLongPollingApplication();
    }

    @EventListener(ApplicationReadyEvent.class)
    void startPolling(ApplicationReadyEvent event) throws TelegramApiException {
      var context = event.getApplicationContext();
      context
          .getBean(TelegramBotsLongPollingApplication.class)
          .registerBot(
              context.getBean(TelegramProperties.class).token(),
              context.getBean(UpdateDispatcher.class));
      log.info("Telegram long polling started");
    }
  }
}
