package com.quizer.bot.quiz;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DailyQuestionJobTest {

  private static final Instant NOW = Instant.parse("2026-06-15T06:00:00Z");

  private final SubscriberRepository subscribers = mock(SubscriberRepository.class);
  private final QuestionDelivery delivery = mock(QuestionDelivery.class);
  private final MutableClock clock = new MutableClock(NOW);
  private final DailyQuestionJob job = new DailyQuestionJob(subscribers, delivery, clock);

  @Test
  void deliversToEveryDueSubscriber() {
    when(subscribers.findDueChatIds(NOW)).thenReturn(List.of(1L, 2L));

    job.tick();

    verify(delivery).deliver(1L, NOW);
    verify(delivery).deliver(2L, NOW);
  }

  @Test
  void backendFailureAbortsTheTick() {
    when(subscribers.findDueChatIds(NOW)).thenReturn(List.of(1L, 2L));
    when(delivery.deliver(1L, NOW)).thenThrow(new BackendUnavailableException("down", null));

    job.tick();

    verify(delivery, never()).deliver(eq(2L), any());
  }

  @Test
  void rateLimitAbortsTheTick() {
    when(subscribers.findDueChatIds(NOW)).thenReturn(List.of(1L, 2L));
    when(delivery.deliver(1L, NOW)).thenThrow(new RateLimitedException(5, null));

    job.tick();

    verify(delivery, never()).deliver(eq(2L), any());
  }

  @Test
  void rateLimitPausesTicksUntilRetryAfterHasPassed() {
    when(subscribers.findDueChatIds(any())).thenReturn(List.of(1L));
    when(delivery.deliver(1L, NOW)).thenThrow(new RateLimitedException(120, null));
    job.tick();

    clock.advance(Duration.ofSeconds(60));
    job.tick();
    verify(subscribers, times(1)).findDueChatIds(any());

    clock.advance(Duration.ofSeconds(60));
    job.tick();
    verify(delivery).deliver(1L, NOW.plusSeconds(120));
  }

  @Test
  void otherFailuresOnlySkipThatSubscriber() {
    when(subscribers.findDueChatIds(NOW)).thenReturn(List.of(1L, 2L));
    when(delivery.deliver(anyLong(), any())).thenThrow(new IllegalStateException("boom"));

    job.tick();

    verify(delivery).deliver(2L, NOW);
  }
}
