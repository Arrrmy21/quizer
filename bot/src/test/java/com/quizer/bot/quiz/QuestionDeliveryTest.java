package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.support.BotIntegrationTest;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.TelegramSendException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@BotIntegrationTest
class QuestionDeliveryTest {

  private static final long CHAT = 300L;
  // 09:00 Kyiv on 2026-06-15
  private static final Instant DUE_AT = Instant.parse("2026-06-15T06:00:00Z");
  private static final Instant NOW = Instant.parse("2026-06-15T06:00:30Z");
  private static final Instant NEXT_DAY = Instant.parse("2026-06-16T06:00:00Z");

  @Autowired QuestionDelivery delivery;
  @Autowired SubscriberRepository subscribers;
  @Autowired PlatformTransactionManager transactionManager;
  @MockitoBean BotMessenger messenger;
  @MockitoBean BackendClient backend;

  @BeforeEach
  void setUp() {
    subscribers.deleteAll();
  }

  @Test
  void sendsQuestionAndSchedulesNextDay() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));

    assertThat(delivery.deliver(CHAT, NOW)).isEqualTo(QuestionDelivery.Result.SENT);

    verify(messenger).send(eq(CHAT), argThat(m -> m.html() && m.text().contains("volatile")));
    assertThat(nextSendAt()).isEqualTo(NEXT_DAY);
  }

  @Test
  void notDueIsSkipped() {
    saveDue(Set.of(1L));

    assertThat(delivery.deliver(CHAT, DUE_AT.minusSeconds(1)))
        .isEqualTo(QuestionDelivery.Result.NOT_DUE);
    verifyNoInteractions(messenger, backend);
  }

  @Test
  void noQuestionsTellsUserAndAdvances() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.empty());

    assertThat(delivery.deliver(CHAT, NOW)).isEqualTo(QuestionDelivery.Result.NO_QUESTIONS);

    verify(messenger).send(eq(CHAT), argThat(m -> m.text().equals(QuestionDelivery.NO_QUESTIONS)));
    assertThat(nextSendAt()).isEqualTo(NEXT_DAY);
  }

  @Test
  void backendDownPropagatesAndKeepsSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L)))
        .thenThrow(new BackendUnavailableException("down", null));

    assertThatThrownBy(() -> delivery.deliver(CHAT, NOW))
        .isInstanceOf(BackendUnavailableException.class);
    assertThat(nextSendAt()).isEqualTo(DUE_AT);
  }

  @Test
  void blockedChatDeletesSubscriber() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    doThrow(new TelegramSendException("Forbidden: bot was blocked by the user", 403, null, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThat(delivery.deliver(CHAT, NOW)).isEqualTo(QuestionDelivery.Result.CHAT_GONE);
    assertThat(subscribers.findById(CHAT)).isEmpty();
  }

  @Test
  void temporaryTelegramErrorKeepsSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    doThrow(new TelegramSendException("Internal Server Error", 500, null, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThat(delivery.deliver(CHAT, NOW)).isEqualTo(QuestionDelivery.Result.RETRY_LATER);
    assertThat(nextSendAt()).isEqualTo(DUE_AT);
  }

  @Test
  void permanentTelegramRejectionAdvancesSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    doThrow(new TelegramSendException("Bad Request: can't parse entities", 400, null, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThat(delivery.deliver(CHAT, NOW)).isEqualTo(QuestionDelivery.Result.REJECTED);
    assertThat(nextSendAt()).isEqualTo(NEXT_DAY);
  }

  @Test
  void settingsChangedDuringSendAreNotOverwritten() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    Instant userChosen = Instant.parse("2026-06-15T18:00:00Z");
    doAnswer(
            invocation -> {
              inNewTransaction(() -> {
                Subscriber s = subscribers.findById(CHAT).orElseThrow();
                s.setSendTime(LocalTime.of(21, 0));
                s.setNextSendAt(userChosen);
              });
              return null;
            })
        .when(messenger)
        .send(eq(CHAT), any());

    delivery.deliver(CHAT, NOW);

    Subscriber after = subscribers.findById(CHAT).orElseThrow();
    assertThat(after.getNextSendAt()).isEqualTo(userChosen);
    assertThat(after.getSendTime()).isEqualTo(LocalTime.of(21, 0));
  }

  @Test
  void topicChangeLoadedBeforeDeliveryDoesNotResetSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));

    inNewTransaction(() -> {
      Subscriber stale = subscribers.findById(CHAT).orElseThrow();
      inNewTransaction(() -> delivery.deliver(CHAT, NOW));
      stale.replaceTopicIds(Set.of(1L, 2L));
      stale.setDialogState(DialogState.AWAIT_TOPICS);
    });

    assertThat(nextSendAt()).isEqualTo(NEXT_DAY);
    assertThat(subscribers.findById(CHAT).orElseThrow().getTopicIds()).containsOnly(1L, 2L);
  }

  @Test
  void rateLimitPropagatesAndKeepsSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    doThrow(new TelegramSendException("Too Many Requests", 429, 5, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThatThrownBy(() -> delivery.deliver(CHAT, NOW)).isInstanceOf(RateLimitedException.class);
    assertThat(nextSendAt()).isEqualTo(DUE_AT);
  }

  @Test
  void sendNowIgnoresAndKeepsTheSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));

    assertThat(delivery.sendNow(CHAT)).isEqualTo(QuestionDelivery.Result.SENT);

    verify(messenger).send(eq(CHAT), argThat(m -> m.text().contains("volatile")));
    assertThat(nextSendAt()).isEqualTo(DUE_AT);
  }

  @Test
  void sendNowRejectedByTelegramKeepsTheSchedule() {
    saveDue(Set.of(1L));
    when(backend.randomQuestion(Set.of(1L))).thenReturn(Optional.of(QuizMessagesTest.QUESTION));
    doThrow(new TelegramSendException("Bad Request: can't parse entities", 400, null, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThat(delivery.sendNow(CHAT)).isEqualTo(QuestionDelivery.Result.REJECTED);
    assertThat(nextSendAt()).isEqualTo(DUE_AT);
  }

  @Test
  void sendNowSkipsUnknownAndInactiveChats() {
    subscribers.save(new Subscriber(301L, "x", NOW));

    assertThat(delivery.sendNow(301L)).isEqualTo(QuestionDelivery.Result.NOT_SUBSCRIBED);
    assertThat(delivery.sendNow(999L)).isEqualTo(QuestionDelivery.Result.NOT_SUBSCRIBED);
    verifyNoInteractions(messenger, backend);
  }

  @Test
  void dueQueryReturnsOnlyActiveOverdueSubscribers() {
    saveDue(Set.of(1L));
    Subscriber inactive = new Subscriber(301L, "x", NOW);
    subscribers.save(inactive);

    assertThat(subscribers.findDueChatIds(NOW)).containsExactly(CHAT);
    assertThat(subscribers.findDueChatIds(DUE_AT.minusSeconds(1))).isEmpty();
    assertThat(subscribers.findActiveChatIds()).containsExactly(CHAT);
  }

  private void saveDue(Set<Long> topics) {
    Subscriber s = new Subscriber(CHAT, "carol", DUE_AT.minusSeconds(86_400));
    s.setZoneId(ZoneId.of("Europe/Kyiv"));
    s.setSendTime(LocalTime.of(9, 0));
    s.replaceTopicIds(topics);
    s.setDialogState(DialogState.IDLE);
    s.activate();
    s.setNextSendAt(DUE_AT);
    subscribers.save(s);
  }

  private void inNewTransaction(Runnable action) {
    TransactionTemplate template = new TransactionTemplate(transactionManager);
    template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    template.executeWithoutResult(status -> action.run());
  }

  private Instant nextSendAt() {
    return subscribers.findById(CHAT).orElseThrow().getNextSendAt();
  }
}
