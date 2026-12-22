package com.quizer.bot.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TelegramSendExceptionTest {

  @Test
  void blockedBotIsChatGone() {
    assertThat(error(403, "Forbidden: bot was blocked by the user").isChatGone()).isTrue();
  }

  @Test
  void chatNotFoundIsChatGone() {
    assertThat(error(400, "Bad Request: chat not found").isChatGone()).isTrue();
  }

  @Test
  void otherErrorsAreTemporary() {
    assertThat(error(429, "Too Many Requests").isChatGone()).isFalse();
    assertThat(error(500, "Internal").isChatGone()).isFalse();
    assertThat(new TelegramSendException("network", null, null, null).isChatGone()).isFalse();
  }

  @Test
  void detectsMessageNotModified() {
    assertThat(error(400, "Bad Request: message is not modified").isMessageNotModified()).isTrue();
  }

  private static TelegramSendException error(int code, String description) {
    return new TelegramSendException(description, code, null, null);
  }
}
