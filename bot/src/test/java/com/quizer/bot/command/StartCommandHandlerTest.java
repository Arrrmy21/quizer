package com.quizer.bot.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.quizer.bot.telegram.BotMessenger;
import org.junit.jupiter.api.Test;

class StartCommandHandlerTest {

  @Test
  void repliesHello() {
    BotMessenger messenger = mock(BotMessenger.class);

    new StartCommandHandler(messenger).handle(42L);

    verify(messenger).sendText(42L, "Hello");
  }
}
