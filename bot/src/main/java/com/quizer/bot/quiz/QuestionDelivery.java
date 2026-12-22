package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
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
    CHAT_GONE,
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
    Subscriber subscriber = found.get();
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
      log.warn("Temporary failure sending to chat {}: {}", chatId, e.getMessage());
      return Result.RETRY_LATER;
    }
    // Advanced only after a successful send; a crash right here may cause a rare duplicate.
    subscriber.scheduleNext(now);
    return question.isPresent() ? Result.SENT : Result.NO_QUESTIONS;
  }
}
