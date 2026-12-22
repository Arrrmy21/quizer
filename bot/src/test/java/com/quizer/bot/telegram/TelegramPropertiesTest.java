package com.quizer.bot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TelegramPropertiesTest {

  @Test
  void requiresTokenWhenPollingEnabled() {
    assertThatThrownBy(() -> new TelegramProperties(" ", true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new TelegramProperties(null, true))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void allowsMissingTokenWhenPollingDisabled() {
    assertThat(new TelegramProperties(null, false).token()).isEmpty();
  }

  @Test
  void keepsTokenWhenPollingEnabled() {
    assertThat(new TelegramProperties("abc", true).token()).isEqualTo("abc");
  }
}
