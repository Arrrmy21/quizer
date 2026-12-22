package com.quizer.bot.debug;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.debug.DebugSendService.SendOutcome;
import com.quizer.bot.quiz.QuestionDelivery;
import com.quizer.bot.quiz.QuestionDelivery.Result;
import com.quizer.bot.quiz.RateLimitedException;
import com.quizer.bot.subscriber.SubscriberRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class DebugSendServiceTest {

  private final SubscriberRepository subscribers = mock(SubscriberRepository.class);
  private final QuestionDelivery delivery = mock(QuestionDelivery.class);
  private final DebugSendService service = new DebugSendService(subscribers, delivery);

  @Test
  void sendsToOneChat() {
    when(delivery.sendNow(5L)).thenReturn(Result.SENT);

    assertThat(service.send(5L)).containsExactly(new SendOutcome(5L, "SENT"));
  }

  @Test
  void sendsToAllActiveSubscribersAndReportsEachOutcome() {
    when(subscribers.findActiveChatIds()).thenReturn(List.of(1L, 2L, 3L, 4L));
    when(delivery.sendNow(1L)).thenReturn(Result.SENT);
    when(delivery.sendNow(2L)).thenThrow(new BackendUnavailableException("down", null));
    when(delivery.sendNow(3L)).thenThrow(new RateLimitedException(5, null));
    when(delivery.sendNow(4L)).thenThrow(new IllegalStateException("boom"));

    assertThat(service.send(null))
        .containsExactly(
            new SendOutcome(1L, "SENT"),
            new SendOutcome(2L, "BACKEND_UNAVAILABLE"),
            new SendOutcome(3L, "RATE_LIMITED"),
            new SendOutcome(4L, "FAILED"));
    verify(delivery).sendNow(4L);
  }
}
