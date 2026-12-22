package com.quizer.bot.telegram;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param token bot token from BotFather; may be empty only when polling is disabled
 * @param pollingEnabled false runs the service without connecting to Telegram (tests, local runs)
 */
@ConfigurationProperties("telegram")
public record TelegramProperties(String token, boolean pollingEnabled) {

  public TelegramProperties {
    if (pollingEnabled && (token == null || token.isBlank())) {
      throw new IllegalArgumentException("TELEGRAM_BOT_TOKEN must be set when polling is enabled");
    }
    if (token == null) {
      token = "";
    }
  }
}
