package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.quiz.QuestionDelivery.Result;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.TelegramSendException;
import java.util.List;
import org.junit.jupiter.api.Test;

class NextQuestionServiceTest {

  private static final long CHAT = 1L;
  private static final int MESSAGE = 10;

  private final QuestionDelivery delivery = mock(QuestionDelivery.class);
  private final BotMessenger messenger = mock(BotMessenger.class);
  private final NextQuestionService service = new NextQuestionService(delivery, messenger);

  @Test
  void removesTheButtonThenSendsANewQuestion() {
    when(delivery.sendNow(CHAT)).thenReturn(Result.SENT);

    assertThat(service.handle(CHAT, MESSAGE)).isNull();

    var order = inOrder(messenger, delivery);
    order.verify(messenger).editKeyboard(CHAT, MESSAGE, List.of());
    order.verify(delivery).sendNow(CHAT);
  }

  @Test
  void doubleTapSendsOnlyOneQuestion() {
    doThrow(new TelegramSendException("Bad Request: message is not modified", 400, null, null))
        .when(messenger)
        .editKeyboard(CHAT, MESSAGE, List.of());

    assertThat(service.handle(CHAT, MESSAGE)).isNull();
    verify(delivery, never()).sendNow(anyLong());
  }

  @Test
  void backendDownRestoresTheButton() {
    when(delivery.sendNow(CHAT)).thenThrow(new BackendUnavailableException("down", null));

    assertThat(service.handle(CHAT, MESSAGE)).isEqualTo(NextQuestionService.TRY_AGAIN);
    verify(messenger).editKeyboard(CHAT, MESSAGE, NextQuestionService.keyboard());
  }

  @Test
  void unsubscribedUserIsToldToSubscribe() {
    when(delivery.sendNow(CHAT)).thenReturn(Result.NOT_SUBSCRIBED);

    assertThat(service.handle(CHAT, MESSAGE)).isEqualTo(NextQuestionService.NOT_SUBSCRIBED);
  }

  @Test
  void otherKeyboardErrorsStillSendTheQuestion() {
    doThrow(new TelegramSendException("Internal", 500, null, null))
        .when(messenger)
        .editKeyboard(CHAT, MESSAGE, List.of());
    when(delivery.sendNow(CHAT)).thenReturn(Result.SENT);

    assertThat(service.handle(CHAT, MESSAGE)).isNull();
    verify(delivery).sendNow(CHAT);
  }
}
