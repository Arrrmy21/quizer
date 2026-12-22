package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.subscriber.SendSchedule;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.OutgoingMessage;
import com.quizer.bot.telegram.TelegramSendException;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sends one subscriber's daily question; error handling follows ADR-0003. */
@Service
public class QuestionDelivery {

  static final String NO_QUESTIONS =
      "There are no questions in your topics yet. I will try again tomorrow; use /topics to"
          + " choose other topics.";

  private static final Logger log = LoggerFactory.getLogger(QuestionDelivery.class);

  public enum Result {
    SENT,
    NO_QUESTIONS,
    NOT_DUE,
    NOT_SUBSCRIBED,
    CHAT_GONE,
    REJECTED,
    RETRY_LATER
  }

  private final SubscriberRepository subscribers;
  private final BackendClient backend;
  private final BotMessenger messenger;
  private final QuizMessages messages;

  public QuestionDelivery(
      SubscriberRepository subscribers,
      BackendClient backend,
      BotMessenger messenger,
      QuizMessages messages) {
    this.subscribers = subscribers;
    this.backend = backend;
    this.messenger = messenger;
    this.messages = messages;
  }

  /**
   * @throws com.quizer.bot.backend.BackendUnavailableException backend down; nothing changed
   * @throws RateLimitedException Telegram rate limit; nothing changed
   */
  @Transactional
  public Result deliver(long chatId, Instant now) {
    Optional<Subscriber> found = subscribers.findById(chatId);
    if (found.isEmpty()
        || !found.get().isActive()
        || found.get().getNextSendAt() == null
        || found.get().getNextSendAt().isAfter(now)) {
      return Result.NOT_DUE;
    }
    return send(found.get(), now);
  }

  /**
   * Sends a question right away, ignoring and not changing the schedule (debug API).
   *
   * @throws com.quizer.bot.backend.BackendUnavailableException backend down
   * @throws RateLimitedException Telegram rate limit
   */
  @Transactional
  public Result sendNow(long chatId) {
    Optional<Subscriber> found = subscribers.findById(chatId).filter(Subscriber::isActive);
    return found.isEmpty() ? Result.NOT_SUBSCRIBED : send(found.get(), null);
  }

  /** Sends a question; with {@code scheduleFrom} set, advances the schedule from that instant. */
  private Result send(Subscriber subscriber, Instant scheduleFrom) {
    long chatId = subscriber.getChatId();
    Optional<QuizQuestion> question =
        subscriber.getTopicIds().isEmpty()
            ? Optional.empty()
            : backend.randomQuestion(subscriber.getTopicIds());

    OutgoingMessage message =
        question.map(messages::question).orElseGet(() -> OutgoingMessage.plain(NO_QUESTIONS));
    try {
      messenger.send(chatId, message);
    } catch (TelegramSendException e) {
      if (e.isChatGone()) {
        log.info("Chat {} is gone, deleting subscriber", chatId);
        subscribers.delete(subscriber);
        return Result.CHAT_GONE;
      }
      if (e.errorCode() != null && e.errorCode() == 429) {
        throw new RateLimitedException(e.retryAfterSeconds(), e);
      }
      if (e.errorCode() != null && e.errorCode() == 400) {
        // Telegram will reject this message again; retrying every tick would only spam the log.
        log.error(
            "Telegram rejected question {} for chat {}: {}",
            question.map(QuizQuestion::id).orElse(null),
            chatId,
            e.getMessage());
        advance(subscriber, scheduleFrom);
        return Result.REJECTED;
      }
      log.warn("Temporary failure sending to chat {}: {}", chatId, e.getMessage());
      return Result.RETRY_LATER;
    }
    // Advanced only after a successful send; a crash right here may cause a rare duplicate.
    advance(subscriber, scheduleFrom);
    return question.isPresent() ? Result.SENT : Result.NO_QUESTIONS;
  }

  private void advance(Subscriber subscriber, Instant now) {
    if (now == null) {
      return;
    }
    Instant next = SendSchedule.next(subscriber.getZoneId(), subscriber.getSendTime(), now);
    subscribers.advanceNextSendAt(subscriber.getChatId(), subscriber.getNextSendAt(), next);
  }
}
