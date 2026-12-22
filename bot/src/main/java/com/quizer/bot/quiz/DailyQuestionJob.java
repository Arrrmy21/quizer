package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.subscriber.SubscriberRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every tick, sends questions to all subscribers whose next_send_at has passed (ADR-0003). */
@Component
@ConditionalOnProperty(name = "quiz.scheduler-enabled", havingValue = "true")
public class DailyQuestionJob {

  private static final Logger log = LoggerFactory.getLogger(DailyQuestionJob.class);

  private final SubscriberRepository subscribers;
  private final QuestionDelivery delivery;
  private final Clock clock;
  // Only touched by the single scheduler thread.
  private Instant pausedUntil = Instant.MIN;

  public DailyQuestionJob(
      SubscriberRepository subscribers, QuestionDelivery delivery, Clock clock) {
    this.subscribers = subscribers;
    this.delivery = delivery;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${quiz.tick}", initialDelayString = "${quiz.tick}")
  public void tick() {
    Instant now = Instant.now(clock);
    if (now.isBefore(pausedUntil)) {
      return;
    }
    List<Long> due = subscribers.findDueChatIds(now);
    for (long chatId : due) {
      try {
        delivery.deliver(chatId, now);
      } catch (RateLimitedException e) {
        if (e.retryAfterSeconds() != null) {
          pausedUntil = now.plusSeconds(e.retryAfterSeconds());
        }
        log.warn("Aborting tick: {}", e.getMessage());
        return;
      } catch (BackendUnavailableException e) {
        // Everyone else would fail the same way; the rest stay due and are retried next tick.
        log.warn("Aborting tick: {}", e.getMessage());
        return;
      } catch (RuntimeException e) {
        log.error("Failed to deliver question to chat {}", chatId, e);
      }
    }
  }
}
