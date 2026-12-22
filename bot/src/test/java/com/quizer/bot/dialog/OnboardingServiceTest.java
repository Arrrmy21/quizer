package com.quizer.bot.dialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.TopicNode;
import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.support.BotIntegrationTest;
import com.quizer.bot.support.TestClockConfig;
import com.quizer.bot.telegram.BotMessenger;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@BotIntegrationTest
class OnboardingServiceTest {

  private static final long CHAT = 100L;

  @Autowired OnboardingService onboarding;
  @Autowired SubscriberRepository subscribers;
  @MockitoBean BotMessenger messenger;
  @MockitoBean BackendClient backend;

  @BeforeEach
  void clean() {
    subscribers.deleteAll();
    when(backend.topics()).thenReturn(List.of(new TopicNode(1, "Java", 3, List.of())));
  }

  @Test
  void startCreatesSubscriberAndAsksForTimeZone() {
    onboarding.start(CHAT, "alice");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getDialogState()).isEqualTo(DialogState.AWAIT_TIME_ZONE);
    assertThat(s.isActive()).isFalse();
    assertThat(s.getUsername()).isEqualTo("alice");
    verify(messenger)
        .send(
            eq(CHAT),
            argThat(m ->
                m.text().startsWith("Welcome")
                    && m.keyboard().getFirst().getFirst().callbackData().equals("tz:Europe/Kyiv")));
  }

  @Test
  void invalidTimeZoneKeepsState() {
    onboarding.start(CHAT, "alice");

    onboarding.text(CHAT, "Mars/Olympus");

    assertThat(state()).isEqualTo(DialogState.AWAIT_TIME_ZONE);
    verify(messenger).sendText(eq(CHAT), contains("Unknown time zone"));
  }

  @Test
  void typedTimeZoneMovesToTimeStep() {
    onboarding.start(CHAT, "alice");

    onboarding.text(CHAT, " Europe/Lisbon ");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getZoneId()).isEqualTo(ZoneId.of("Europe/Lisbon"));
    assertThat(s.getDialogState()).isEqualTo(DialogState.AWAIT_TIME);
  }

  @Test
  void timeZoneButtonMovesToTimeStep() {
    onboarding.start(CHAT, "alice");

    onboarding.timeZoneChosen(CHAT, "Europe/Kyiv");

    assertThat(state()).isEqualTo(DialogState.AWAIT_TIME);
  }

  @Test
  void invalidTimeKeepsState() {
    reachTimeStep();

    onboarding.text(CHAT, "25:99");

    assertThat(state()).isEqualTo(DialogState.AWAIT_TIME);
    verify(messenger).sendText(eq(CHAT), contains("HH:mm"));
  }

  @Test
  void validTimeOpensTopicSelectionWithoutActivating() {
    reachTimeStep();

    onboarding.text(CHAT, "9:05");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getSendTime()).isEqualTo(LocalTime.of(9, 5));
    assertThat(s.getDialogState()).isEqualTo(DialogState.AWAIT_TOPICS);
    assertThat(s.isActive()).isFalse();
    assertThat(s.getNextSendAt()).isNull();
    verify(messenger).send(eq(CHAT), argThat(m -> m.text().startsWith("Choose topics")));
  }

  @Test
  void topicsCommandReopensSelectionForActiveSubscriber() {
    activeSubscriber();

    onboarding.topics(CHAT);

    assertThat(state()).isEqualTo(DialogState.AWAIT_TOPICS);
    verify(messenger).send(eq(CHAT), argThat(m -> m.text().startsWith("Choose topics")));
  }

  @Test
  void topicsCommandBeforeTimeStepAsksToFinishSetup() {
    onboarding.start(CHAT, "alice");
    clearInvocations(messenger);

    onboarding.topics(CHAT);

    verify(messenger).sendText(eq(CHAT), contains("Finish the setup first"));
  }

  @Test
  void startForActiveSubscriberDoesNotRestart() {
    activeSubscriber();

    onboarding.start(CHAT, "alice");

    assertThat(subscribers.findById(CHAT).orElseThrow().isActive()).isTrue();
    verify(messenger).sendText(eq(CHAT), contains("already subscribed"));
  }

  @Test
  void startForUnfinishedSubscriberRestartsOnboarding() {
    reachTimeStep();

    onboarding.start(CHAT, "alice");

    assertThat(state()).isEqualTo(DialogState.AWAIT_TIME_ZONE);
  }

  @Test
  void settingsChangeTimeReschedulesAndReturnsToIdle() {
    activeSubscriber();

    onboarding.settings(CHAT);
    onboarding.settingsChosen(CHAT, CallbackData.SETTINGS_TIME);
    assertThat(state()).isEqualTo(DialogState.AWAIT_TIME);
    onboarding.text(CHAT, "18:30");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getDialogState()).isEqualTo(DialogState.IDLE);
    assertThat(s.isActive()).isTrue();
    // Clock: 2026-06-15T10:00Z = 13:00 Kyiv, so 18:30 Kyiv today.
    assertThat(s.getNextSendAt()).isEqualTo(Instant.parse("2026-06-15T15:30:00Z"));
    verify(messenger).sendText(eq(CHAT), contains("Next question: Mon 15 Jun, 18:30"));
  }

  @Test
  void settingsChangeTimeZoneReschedules() {
    activeSubscriber();

    onboarding.settingsChosen(CHAT, CallbackData.SETTINGS_TIME_ZONE);
    onboarding.timeZoneChosen(CHAT, "UTC");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getDialogState()).isEqualTo(DialogState.IDLE);
    // 09:00 UTC already passed at 10:00 UTC → tomorrow.
    assertThat(s.getNextSendAt()).isEqualTo(Instant.parse("2026-06-16T09:00:00Z"));
  }

  @Test
  void settingsOfferTopicButtons() {
    activeSubscriber();

    onboarding.settings(CHAT);

    verify(messenger)
        .send(
            eq(CHAT),
            argThat(m ->
                m.keyboard().get(1).stream()
                    .map(b -> b.callbackData())
                    .toList()
                    .equals(
                        List.of(CallbackData.SETTINGS_TOPICS, CallbackData.SETTINGS_ALL_TOPICS))));
  }

  @Test
  void settingsTopicsOpensThePicker() {
    activeSubscriber();

    onboarding.settingsChosen(CHAT, CallbackData.SETTINGS_TOPICS);

    assertThat(state()).isEqualTo(DialogState.AWAIT_TOPICS);
    verify(messenger).send(eq(CHAT), argThat(m -> m.text().startsWith("Choose topics")));
  }

  @Test
  void settingsAllTopicsSubscribesToEveryRootTopic() {
    when(backend.topics())
        .thenReturn(
            List.of(
                new TopicNode(1, "Junior", 3, List.of(new TopicNode(4, "OOP", 3, List.of()))),
                new TopicNode(2, "Senior", 2, List.of())));
    activeSubscriber();

    onboarding.settingsChosen(CHAT, CallbackData.SETTINGS_ALL_TOPICS);

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.getTopicIds()).containsExactlyInAnyOrder(1L, 2L);
    assertThat(s.getDialogState()).isEqualTo(DialogState.IDLE);
    verify(messenger).sendText(eq(CHAT), contains("all topics: Junior, Senior"));
  }

  @Test
  void settingsRequireFinishedOnboarding() {
    onboarding.start(CHAT, "alice");
    clearInvocations(messenger);

    onboarding.settings(CHAT);

    verify(messenger).sendText(eq(CHAT), contains("Finish the setup first"));
  }

  @Test
  void stopDeletesSubscriberAndTopics() {
    activeSubscriber();

    onboarding.stop(CHAT);

    assertThat(subscribers.findById(CHAT)).isEmpty();
    verify(messenger).sendText(eq(CHAT), contains("unsubscribed"));
  }

  @Test
  void textFromUnknownChatAsksToStart() {
    onboarding.text(CHAT, "hello");

    verify(messenger).sendText(eq(CHAT), contains("/start"));
  }

  @Test
  void textWhenIdleShowsHelp() {
    activeSubscriber();

    onboarding.text(CHAT, "hello");

    verify(messenger).sendText(eq(CHAT), contains("/settings"));
  }

  private void reachTimeStep() {
    onboarding.start(CHAT, "alice");
    onboarding.timeZoneChosen(CHAT, "Europe/Kyiv");
    clearInvocations(messenger);
  }

  private void activeSubscriber() {
    Subscriber s = new Subscriber(CHAT, "alice", TestClockConfig.START);
    s.setZoneId(ZoneId.of("Europe/Kyiv"));
    s.setSendTime(LocalTime.of(9, 0));
    s.replaceTopicIds(List.of(1L, 2L));
    s.setDialogState(DialogState.IDLE);
    s.activate();
    s.scheduleNext(TestClockConfig.START);
    subscribers.save(s);
  }

  private DialogState state() {
    return subscribers.findById(CHAT).orElseThrow().getDialogState();
  }
}
