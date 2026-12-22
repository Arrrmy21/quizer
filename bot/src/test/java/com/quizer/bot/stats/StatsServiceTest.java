package com.quizer.bot.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.quizer.bot.backend.BackendDtos.QuizOption;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.support.BotIntegrationTest;
import com.quizer.bot.support.MutableClock;
import com.quizer.bot.support.TestClockConfig;
import com.quizer.bot.telegram.BotMessenger;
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
class StatsServiceTest {

  private static final long CHAT = 400L;
  private static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");

  @Autowired StatsService stats;
  @Autowired SubscriberRepository subscribers;
  @Autowired AnswerRepository answers;
  @Autowired MutableClock clock;
  @MockitoBean BotMessenger messenger;

  private int nextMessageId = 1;

  @BeforeEach
  void setUp() {
    answers.deleteAll();
    subscribers.deleteAll();
    clock.set(TestClockConfig.START);
    Subscriber s = new Subscriber(CHAT, "dave", TestClockConfig.START);
    s.setZoneId(KYIV);
    s.setSendTime(LocalTime.of(9, 0));
    s.replaceTopicIds(Set.of(1L));
    s.setDialogState(DialogState.IDLE);
    s.activate();
    subscribers.save(s);
  }

  @Test
  void onlyTheFirstTapOnAMessageIsRecorded() {
    assertThat(stats.record(CHAT, 5, question(1, "Q"), true)).isTrue();
    assertThat(stats.record(CHAT, 5, question(1, "Q"), false)).isFalse();

    assertThat(answers.count()).isEqualTo(1);
  }

  @Test
  void answersFromUnknownChatsAreIgnored() {
    assertThat(stats.record(999L, 1, question(1, "Q"), true)).isFalse();
    assertThat(answers.count()).isZero();
  }

  @Test
  void countsCalendarPeriodsInTheSubscribersTimeZone() {
    answerAt("2026-05-20T10:00:00Z", true); // last month
    answerAt("2026-06-05T10:00:00Z", false); // this month only
    answerAt("2026-06-10T10:00:00Z", true); // last week
    answerAt("2026-06-14T21:30:00Z", true); // Monday 00:30 in Kyiv: this week
    answerAt("2026-06-16T10:00:00Z", true); // this week
    answerAt("2026-06-17T08:00:00Z", false); // this week, newest
    clock.set(Instant.parse("2026-06-17T09:00:00Z")); // Wednesday

    String text = stats.render(CHAT, KYIV);

    assertThat(text)
        .contains("<b>All time:</b> 4 of 6 correct · 67%")
        .contains("<b>This week:</b> 2 of 3 correct · 67%")
        .contains("<b>Last week:</b> 1 of 1 correct · 100%")
        .contains("<b>This month:</b> 3 of 5 correct · 60%")
        .contains("<b>Last month:</b> 1 of 1 correct · 100%");
    String recent = text.substring(text.indexOf("Recent answers"));
    assertThat(recent.lines().skip(1).findFirst()).contains("❌ 17 Jun · Question 6 &lt;T&gt;");
  }

  @Test
  void emptyPeriodsSayNoAnswers() {
    answerAt("2026-06-15T10:00:00Z", true);
    clock.set(Instant.parse("2026-06-15T11:00:00Z"));

    assertThat(stats.render(CHAT, KYIV)).contains("<b>Last week:</b> no answers");
  }

  @Test
  void showsHintWhenThereAreNoAnswers() {
    stats.show(CHAT);

    verify(messenger).send(eq(CHAT), argThat(m -> m.text().equals(StatsService.NO_ANSWERS)));
  }

  @Test
  void notSubscribedUserIsToldToStart() {
    stats.show(999L);

    verify(messenger).sendText(999L, StatsService.NOT_SUBSCRIBED);
  }

  @Test
  void recentAnswersShowAtMostTen() {
    for (int i = 0; i < 12; i++) {
      answerAt("2026-06-15T10:%02d:00Z".formatted(i), true);
    }

    String recent = stats.render(CHAT, KYIV).split("Recent answers</b>\n")[1];
    assertThat(recent.lines()).hasSize(10);
  }

  @Test
  void snippetStripsMarkdownAndCodeAndIsShortened() {
    assertThat(StatsService.snippet("What does `volatile` **guarantee**?\n```java\nint x;\n```"))
        .isEqualTo("What does volatile guarantee?");
    assertThat(StatsService.snippet("# Map<K, V> and my_var\n> quoted"))
        .isEqualTo("Map<K, V> and my_var quoted");
    assertThat(StatsService.snippet("x".repeat(100))).hasSize(StatsService.SNIPPET_LENGTH + 1);
  }

  private void answerAt(String instant, boolean correct) {
    clock.set(Instant.parse(instant));
    int id = nextMessageId++;
    stats.record(CHAT, id, question(id, "Question " + id + " <T>"), correct);
  }

  private static QuizQuestion question(long id, String text) {
    return new QuizQuestion(id, 0, text, "E", List.of(new QuizOption(0, "a", true)));
  }
}
