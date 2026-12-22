package com.quizer.bot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.dialog.OnboardingService;
import com.quizer.bot.quiz.AnswerService;
import com.quizer.bot.quiz.NextQuestionService;
import com.quizer.bot.stats.StatsService;
import com.quizer.bot.topics.TopicSelectionService;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;

class UpdateDispatcherTest {

  private final OnboardingService onboarding = mock(OnboardingService.class);
  private final TopicSelectionService topicSelection = mock(TopicSelectionService.class);
  private final AnswerService answers = mock(AnswerService.class);
  private final NextQuestionService nextQuestion = mock(NextQuestionService.class);
  private final StatsService stats = mock(StatsService.class);
  private final BotMessenger messenger = mock(BotMessenger.class);
  private final UpdateDispatcher dispatcher =
      new UpdateDispatcher(onboarding, topicSelection, answers, nextQuestion, stats, messenger);

  @Test
  void routesCommandsIncludingBotNameSuffix() {
    dispatcher.consume(textUpdate(7L, "/start@QuizerBot"));
    dispatcher.consume(textUpdate(7L, "/settings"));
    dispatcher.consume(textUpdate(7L, "/stop"));
    dispatcher.consume(textUpdate(7L, "/topics"));

    verify(onboarding).start(7L, "alice");
    verify(onboarding).settings(7L);
    verify(onboarding).topics(7L);
    verify(onboarding).stop(7L);
  }

  @Test
  void routesStatsCommandAndSettingsButton() {
    dispatcher.consume(textUpdate(7L, "/stats"));
    dispatcher.consume(callbackUpdate(7L, "set:stats"));

    verify(stats, org.mockito.Mockito.times(2)).show(7L);
    verify(onboarding, org.mockito.Mockito.never()).settingsChosen(7L, "set:stats");
  }

  @Test
  void routesNextQuestionButton() {
    when(nextQuestion.handle(7L, 55)).thenReturn("Try again in a moment");

    dispatcher.consume(callbackUpdate(7L, "next"));

    verify(messenger).answerCallback("cb-1", "Try again in a moment");
  }

  @Test
  void routesPlainTextToDialog() {
    dispatcher.consume(textUpdate(7L, " 09:00 "));

    verify(onboarding).text(7L, "09:00");
  }

  @Test
  void routesTimeZoneCallbackAndAnswersIt() {
    dispatcher.consume(callbackUpdate(7L, "tz:Europe/Kyiv"));

    verify(onboarding).timeZoneChosen(7L, "Europe/Kyiv");
    verify(messenger).answerCallback("cb-1", null);
  }

  @Test
  void routesTopicCallbacksAndShowsTheirNotification() {
    when(topicSelection.handle(7L, 55, "t:d")).thenReturn("Choose at least one topic");

    dispatcher.consume(callbackUpdate(7L, "t:d"));

    verify(messenger).answerCallback("cb-1", "Choose at least one topic");
  }

  @Test
  void routesAnswerCallbacksAndShowsTheirNotification() {
    when(answers.handle(7L, 55, "a:5:0:012:1")).thenReturn("Try again in a moment");

    dispatcher.consume(callbackUpdate(7L, "a:5:0:012:1"));

    verify(messenger).answerCallback("cb-1", "Try again in a moment");
  }

  @Test
  void routesSettingsCallbacks() {
    dispatcher.consume(callbackUpdate(7L, "set:time"));

    verify(onboarding).settingsChosen(7L, "set:time");

    dispatcher.consume(callbackUpdate(7L, "set:all"));

    verify(onboarding).settingsChosen(7L, "set:all");
  }

  @Test
  void answersCallbackEvenWhenHandlerFails() {
    doThrow(new RuntimeException("boom")).when(onboarding).timeZoneChosen(7L, "UTC");

    dispatcher.consume(callbackUpdate(7L, "tz:UTC"));

    verify(messenger).answerCallback("cb-1", null);
  }

  @Test
  void handlerFailureDoesNotPropagate() {
    doThrow(new RuntimeException("boom")).when(onboarding).start(7L, "alice");

    dispatcher.consume(textUpdate(7L, "/start"));
  }

  @Test
  void parsesCommands() {
    assertThat(UpdateDispatcher.command("/Start@Bot payload")).isEqualTo("/start");
    assertThat(UpdateDispatcher.command("hello")).isEmpty();
  }

  private static User alice() {
    User user = new User(1L, "Alice", false);
    user.setUserName("alice");
    return user;
  }

  private static Message message(long chatId) {
    Message message = new Message();
    message.setChat(new Chat(chatId, "private"));
    message.setMessageId(55);
    message.setFrom(alice());
    return message;
  }

  private static Update textUpdate(long chatId, String text) {
    Message message = message(chatId);
    message.setText(text);
    Update update = new Update();
    update.setMessage(message);
    return update;
  }

  private static Update callbackUpdate(long chatId, String data) {
    CallbackQuery query = new CallbackQuery();
    query.setId("cb-1");
    query.setData(data);
    query.setFrom(alice());
    query.setMessage(message(chatId));
    Update update = new Update();
    update.setCallbackQuery(query);
    return update;
  }
}
