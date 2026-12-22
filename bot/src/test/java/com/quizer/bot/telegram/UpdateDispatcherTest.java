package com.quizer.bot.telegram;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.quizer.bot.command.StartCommandHandler;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;

class UpdateDispatcherTest {

  private final StartCommandHandler startHandler = mock(StartCommandHandler.class);
  private final UpdateDispatcher dispatcher = new UpdateDispatcher(startHandler);

  @Test
  void routesStartCommand() {
    dispatcher.consume(textUpdate(7L, "/start"));

    verify(startHandler).handle(7L);
  }

  @Test
  void ignoresOtherText() {
    dispatcher.consume(textUpdate(7L, "hi"));

    verifyNoInteractions(startHandler);
  }

  @Test
  void handlerFailureDoesNotPropagate() {
    doThrow(new RuntimeException("boom")).when(startHandler).handle(7L);

    dispatcher.consume(textUpdate(7L, "/start"));
  }

  private static Update textUpdate(long chatId, String text) {
    Chat chat = new Chat(chatId, "private");
    Message message = new Message();
    message.setChat(chat);
    message.setText(text);
    Update update = new Update();
    update.setMessage(message);
    return update;
  }
}
