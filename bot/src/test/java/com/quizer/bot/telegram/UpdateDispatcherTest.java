package com.quizer.bot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.quizer.bot.dialog.OnboardingService;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;

class UpdateDispatcherTest {

  private final OnboardingService onboarding = mock(OnboardingService.class);
  private final BotMessenger messenger = mock(BotMessenger.class);
  private final UpdateDispatcher dispatcher = new UpdateDispatcher(onboarding, messenger);

  @Test
  void routesCommandsIncludingBotNameSuffix() {
    dispatcher.consume(textUpdate(7L, "/start@QuizerBot"));
    dispatcher.consume(textUpdate(7L, "/settings"));
    dispatcher.consume(textUpdate(7L, "/stop"));

    verify(onboarding).start(7L, "alice");
    verify(onboarding).settings(7L);
    verify(onboarding).stop(7L);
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
  void routesSettingsCallbacks() {
    dispatcher.consume(callbackUpdate(7L, "set:time"));

    verify(onboarding).settingsChosen(7L, "set:time");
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
