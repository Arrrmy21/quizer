package com.quizer.bot.topics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.TopicNode;
import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.support.BotIntegrationTest;
import com.quizer.bot.support.TestClockConfig;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.Button;
import com.quizer.bot.telegram.OutgoingMessage;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@BotIntegrationTest
class TopicSelectionServiceTest {

  private static final long CHAT = 200L;
  private static final int MESSAGE = 77;

  // Java(1) > Concurrency(2) > Executors(3); Patterns(4)
  private static final List<TopicNode> TREE =
      List.of(
          new TopicNode(
              1,
              "Java",
              5,
              List.of(
                  new TopicNode(
                      2, "Concurrency", 3, List.of(new TopicNode(3, "Executors", 1, List.of()))))),
          new TopicNode(4, "Patterns", 2, List.of()));

  @Autowired TopicSelectionService selection;
  @Autowired SubscriberRepository subscribers;
  @MockitoBean BotMessenger messenger;
  @MockitoBean BackendClient backend;

  @BeforeEach
  void setUp() {
    subscribers.deleteAll();
    when(backend.topics()).thenReturn(TREE);
  }

  @Test
  void beginShowsRootTopicsWithCounts() {
    Subscriber s = saveAtTopicStep(false, Set.of());

    selection.begin(s);

    verify(messenger)
        .send(
            eq(CHAT),
            argThat(m ->
                labels(m)
                        .containsAll(
                            List.of("Java (5)", "›", "Patterns (2)", "🌐 All topics", "Done"))
                    && !labels(m).contains("‹ Back")));
  }

  @Test
  void toggleSelectsAndEditsTheSameMessage() {
    saveAtTopicStep(false, Set.of());

    selection.handle(CHAT, MESSAGE, "t:x:4:0");

    assertThat(topicIds()).containsExactly(4L);
    verify(messenger)
        .edit(eq(CHAT), eq(MESSAGE), argThat(m -> labels(m).contains("✅ Patterns (2)")));
  }

  @Test
  void allTopicsSelectsEveryRootAndSecondPressClears() {
    saveAtTopicStep(false, Set.of(3L));

    selection.handle(CHAT, MESSAGE, "t:a");

    assertThat(topicIds()).containsExactlyInAnyOrder(1L, 4L);
    verify(messenger)
        .edit(eq(CHAT), eq(MESSAGE), argThat(m -> labels(m).contains("✅ 🌐 All topics")));

    selection.handle(CHAT, MESSAGE, "t:a");

    assertThat(topicIds()).isEmpty();
  }

  @Test
  void allTopicsButtonIsShownOnlyAtTheRoot() {
    saveAtTopicStep(false, Set.of());

    selection.handle(CHAT, MESSAGE, "t:o:1");

    verify(messenger)
        .edit(eq(CHAT), eq(MESSAGE), argThat(m -> !labels(m).contains("🌐 All topics")));
  }

  @Test
  void toggleTwiceDeselects() {
    saveAtTopicStep(false, Set.of(4L));

    selection.handle(CHAT, MESSAGE, "t:x:4:0");

    assertThat(topicIds()).isEmpty();
  }

  @Test
  void openShowsChildrenWithBackButtonAndInheritedMarks() {
    saveAtTopicStep(false, Set.of(1L));

    selection.handle(CHAT, MESSAGE, "t:o:1");

    verify(messenger)
        .edit(
            eq(CHAT),
            eq(MESSAGE),
            argThat(m ->
                m.text().contains("Java")
                    && labels(m).contains("☑️ Concurrency (3)")
                    && labels(m).contains("‹ Back")));
  }

  @Test
  void doneWithoutTopicsAsksToChoose() {
    saveAtTopicStep(false, Set.of());

    String notification = selection.handle(CHAT, MESSAGE, "t:d");

    assertThat(notification).isEqualTo(TopicSelectionService.CHOOSE_AT_LEAST_ONE);
    assertThat(subscribers.findById(CHAT).orElseThrow().isActive()).isFalse();
  }

  @Test
  void doneFinishesOnboardingAndSchedulesFirstQuestion() {
    saveAtTopicStep(false, Set.of(1L, 3L, 999L));

    selection.handle(CHAT, MESSAGE, "t:d");

    Subscriber s = subscribers.findById(CHAT).orElseThrow();
    assertThat(s.isActive()).isTrue();
    assertThat(s.getDialogState()).isEqualTo(DialogState.IDLE);
    // Executors is covered by Java; 999 is not a known topic.
    assertThat(s.getTopicIds()).containsExactly(1L);
    // 09:00 Kyiv already passed at 13:00 Kyiv → tomorrow 06:00Z.
    assertThat(s.getNextSendAt()).isEqualTo(Instant.parse("2026-06-16T06:00:00Z"));
    verify(messenger).edit(eq(CHAT), eq(MESSAGE), argThat(m -> m.text().startsWith("All set!")));
  }

  @Test
  void doneForActiveSubscriberKeepsSchedule() {
    Subscriber s = saveAtTopicStep(true, Set.of(4L));
    Instant scheduled = s.getNextSendAt();

    selection.handle(CHAT, MESSAGE, "t:d");

    Subscriber saved = subscribers.findById(CHAT).orElseThrow();
    assertThat(saved.getNextSendAt()).isEqualTo(scheduled);
    verify(messenger)
        .edit(eq(CHAT), eq(MESSAGE), argThat(m -> m.text().startsWith("Topics saved.")));
  }

  @Test
  void backendDownOnBeginTellsUser() {
    when(backend.topics()).thenThrow(new BackendUnavailableException("down", null));
    Subscriber s = saveAtTopicStep(false, Set.of());

    selection.begin(s);

    verify(messenger).sendText(eq(CHAT), contains("unavailable"));
  }

  @Test
  void backendDownOnBeginKeepsActiveSubscriberIdle() {
    when(backend.topics()).thenThrow(new BackendUnavailableException("down", null));
    Subscriber s = saveAtTopicStep(true, Set.of(4L));
    s.setDialogState(DialogState.IDLE);

    selection.begin(s);

    assertThat(s.getDialogState()).isEqualTo(DialogState.IDLE);
  }

  @Test
  void malformedButtonDataIsIgnored() {
    saveAtTopicStep(false, Set.of());

    assertThat(selection.handle(CHAT, MESSAGE, "t:x:")).isNull();
    assertThat(selection.handle(CHAT, MESSAGE, "t:x:4")).isNull();
    assertThat(selection.handle(CHAT, MESSAGE, "t:o:abc")).isNull();
    assertThat(topicIds()).isEmpty();
  }

  @Test
  void backendDownOnButtonReturnsNotificationAndKeepsState() {
    saveAtTopicStep(false, Set.of());
    when(backend.topics()).thenThrow(new BackendUnavailableException("down", null));

    String notification = selection.handle(CHAT, MESSAGE, "t:x:4:0");

    assertThat(notification).isEqualTo(TopicSelectionService.UNAVAILABLE);
    assertThat(topicIds()).isEmpty();
    verify(messenger, never()).edit(eq(CHAT), anyInt(), argThat(m -> true));
  }

  @Test
  void buttonsAreIgnoredOutsideTheTopicStep() {
    Subscriber s = saveAtTopicStep(true, Set.of(4L));
    s.setDialogState(DialogState.IDLE);
    subscribers.save(s);

    selection.handle(CHAT, MESSAGE, "t:x:1:0");

    assertThat(topicIds()).containsExactly(4L);
  }

  @Test
  void emptyTreeTellsUser() {
    when(backend.topics()).thenReturn(List.of());
    Subscriber s = saveAtTopicStep(false, Set.of());

    selection.begin(s);

    verify(messenger).sendText(eq(CHAT), contains("no topics yet"));
  }

  private Subscriber saveAtTopicStep(boolean active, Set<Long> topics) {
    Subscriber s = new Subscriber(CHAT, "bob", TestClockConfig.START);
    s.setZoneId(ZoneId.of("Europe/Kyiv"));
    s.setSendTime(LocalTime.of(9, 0));
    s.replaceTopicIds(topics);
    s.setDialogState(DialogState.AWAIT_TOPICS);
    if (active) {
      s.activate();
      s.scheduleNext(TestClockConfig.START);
    }
    return subscribers.save(s);
  }

  private Set<Long> topicIds() {
    return subscribers.findById(CHAT).orElseThrow().getTopicIds();
  }

  private static List<String> labels(OutgoingMessage message) {
    return message.keyboard().stream().flatMap(List::stream).map(Button::text).toList();
  }
}
