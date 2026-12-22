package com.quizer.bot.telegram;

import com.quizer.bot.dialog.CallbackData;
import com.quizer.bot.dialog.OnboardingService;
import com.quizer.bot.quiz.AnswerCallback;
import com.quizer.bot.quiz.AnswerService;
import com.quizer.bot.quiz.NextQuestionService;
import com.quizer.bot.stats.StatsService;
import com.quizer.bot.topics.TopicSelectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.message.Message;

/** Routes incoming Telegram updates to dialog handlers. */
@Component
public class UpdateDispatcher implements LongPollingSingleThreadUpdateConsumer {

  private static final Logger log = LoggerFactory.getLogger(UpdateDispatcher.class);

  private final OnboardingService onboarding;
  private final TopicSelectionService topicSelection;
  private final AnswerService answers;
  private final NextQuestionService nextQuestion;
  private final StatsService stats;
  private final BotMessenger messenger;

  public UpdateDispatcher(
      OnboardingService onboarding,
      TopicSelectionService topicSelection,
      AnswerService answers,
      NextQuestionService nextQuestion,
      StatsService stats,
      BotMessenger messenger) {
    this.onboarding = onboarding;
    this.topicSelection = topicSelection;
    this.answers = answers;
    this.nextQuestion = nextQuestion;
    this.stats = stats;
    this.messenger = messenger;
  }

  @Override
  public void consume(Update update) {
    try {
      if (update.hasCallbackQuery()) {
        handleCallback(update.getCallbackQuery());
      } else if (update.hasMessage() && update.getMessage().hasText()) {
        handleMessage(update.getMessage());
      }
    } catch (RuntimeException e) {
      // One failing update must not stop the polling loop.
      log.error("Failed to handle update {}", update.getUpdateId(), e);
    }
  }

  private void handleMessage(Message message) {
    long chatId = message.getChatId();
    String text = message.getText().trim();
    switch (command(text)) {
      case "/start" -> onboarding.start(chatId, username(message.getFrom()));
      case "/settings" -> onboarding.settings(chatId);
      case "/topics" -> onboarding.topics(chatId);
      case "/stats" -> stats.show(chatId);
      case "/stop" -> onboarding.stop(chatId);
      default -> onboarding.text(chatId, text);
    }
  }

  private void handleCallback(CallbackQuery query) {
    String data = query.getData() == null ? "" : query.getData();
    if (query.getMessage() == null) {
      messenger.answerCallback(query.getId(), null);
      return;
    }
    var callback =
        new IncomingCallback(
            query.getMessage().getChatId(),
            query.getMessage().getMessageId(),
            query.getId(),
            data,
            username(query.getFrom()));
    String notification = null;
    try {
      notification = route(callback);
    } finally {
      messenger.answerCallback(callback.callbackId(), notification);
    }
  }

  /** Returns a short notification shown on the pressed button, or null. */
  private String route(IncomingCallback callback) {
    String data = callback.data();
    if (data.startsWith(AnswerCallback.PREFIX)) {
      return answers.handle(callback.chatId(), callback.messageId(), data);
    }
    if (data.equals(NextQuestionService.CALLBACK)) {
      return nextQuestion.handle(callback.chatId(), callback.messageId());
    }
    if (data.startsWith(TopicSelectionService.PREFIX)) {
      return topicSelection.handle(callback.chatId(), callback.messageId(), data);
    }
    if (data.startsWith(CallbackData.TIME_ZONE)) {
      onboarding.timeZoneChosen(callback.chatId(), data.substring(CallbackData.TIME_ZONE.length()));
    } else if (data.equals(CallbackData.SETTINGS_STATS)) {
      stats.show(callback.chatId());
    } else if (data.startsWith(CallbackData.SETTINGS_PREFIX)) {
      onboarding.settingsChosen(callback.chatId(), data);
    } else {
      log.debug("Ignoring unknown callback data '{}'", data);
    }
    return null;
  }

  /** "/start@QuizerBot payload" → "/start"; non-commands → "". */
  static String command(String text) {
    if (!text.startsWith("/")) {
      return "";
    }
    String first = text.split("\\s+", 2)[0];
    int at = first.indexOf('@');
    return (at < 0 ? first : first.substring(0, at)).toLowerCase();
  }

  private static String username(User user) {
    return user == null ? null : user.getUserName();
  }
}
