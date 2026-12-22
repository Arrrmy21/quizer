package com.quizer.bot.debug;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.quiz.QuestionDelivery;
import com.quizer.bot.quiz.RateLimitedException;
import com.quizer.bot.subscriber.SubscriberRepository;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Sends questions on demand, outside the daily schedule. For local testing only. */
@Service
public class DebugSendService {

  public record SendOutcome(long chatId, String result) {}

  private static final Logger log = LoggerFactory.getLogger(DebugSendService.class);

  private final SubscriberRepository subscribers;
  private final QuestionDelivery delivery;

  public DebugSendService(SubscriberRepository subscribers, QuestionDelivery delivery) {
    this.subscribers = subscribers;
    this.delivery = delivery;
  }

  /** Sends to one chat, or to every active subscriber when {@code chatId} is null. */
  public List<SendOutcome> send(Long chatId) {
    List<Long> targets = chatId != null ? List.of(chatId) : subscribers.findActiveChatIds();
    List<SendOutcome> outcomes = new ArrayList<>();
    for (long target : targets) {
      outcomes.add(new SendOutcome(target, sendOne(target)));
    }
    return outcomes;
  }

  private String sendOne(long chatId) {
    try {
      return delivery.sendNow(chatId).name();
    } catch (BackendUnavailableException e) {
      return "BACKEND_UNAVAILABLE";
    } catch (RateLimitedException e) {
      return "RATE_LIMITED";
    } catch (RuntimeException e) {
      log.error("Debug send to chat {} failed", chatId, e);
      return "FAILED";
    }
  }
}
