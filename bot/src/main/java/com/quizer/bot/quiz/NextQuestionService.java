package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.Button;
import com.quizer.bot.telegram.TelegramSendException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Handles the "Next question" button shown under an answered question. */
@Service
public class NextQuestionService {

  public static final String CALLBACK = "next";
  static final String TRY_AGAIN = "Try again in a moment";
  static final String NOT_SUBSCRIBED = "Subscribe with /start first";

  private static final Logger log = LoggerFactory.getLogger(NextQuestionService.class);

  private final QuestionDelivery delivery;
  private final BotMessenger messenger;

  public NextQuestionService(QuestionDelivery delivery, BotMessenger messenger) {
    this.delivery = delivery;
    this.messenger = messenger;
  }

  public static List<List<Button>> keyboard() {
    return List.of(List.of(new Button("➡️ Next question", CALLBACK)));
  }

  /**
   * Removes the button from the pressed message, then sends a new question outside the schedule.
   *
   * @return a short notification for the pressed button, or null
   */
  public String handle(long chatId, int messageId) {
    try {
      messenger.editKeyboard(chatId, messageId, List.of());
    } catch (TelegramSendException e) {
      if (e.isMessageNotModified()) {
        // The button was already used (double tap): do not send a second question.
        return null;
      }
      log.warn("Could not remove the Next button in chat {}: {}", chatId, e.getMessage());
    }
    String failure;
    try {
      failure =
          switch (delivery.sendNow(chatId)) {
            case NOT_SUBSCRIBED -> NOT_SUBSCRIBED;
            case RETRY_LATER, REJECTED -> TRY_AGAIN;
            default -> null;
          };
    } catch (BackendUnavailableException | RateLimitedException e) {
      log.warn("Next question for chat {} failed: {}", chatId, e.getMessage());
      failure = TRY_AGAIN;
    }
    if (failure != null) {
      restoreButton(chatId, messageId);
    }
    return failure;
  }

  private void restoreButton(long chatId, int messageId) {
    try {
      messenger.editKeyboard(chatId, messageId, keyboard());
    } catch (TelegramSendException e) {
      log.warn("Could not restore the Next button in chat {}: {}", chatId, e.getMessage());
    }
  }
}
