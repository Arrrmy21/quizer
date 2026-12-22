package com.quizer.bot.subscriber;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class SendScheduleTest {

  private static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");

  @Test
  void laterTodayWhenTimeNotYetPassed() {
    // 10:00 UTC = 13:00 Kyiv (summer, +03:00)
    Instant now = Instant.parse("2026-06-15T10:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(18, 30), now))
        .isEqualTo(Instant.parse("2026-06-15T15:30:00Z"));
  }

  @Test
  void tomorrowWhenTimeAlreadyPassed() {
    Instant now = Instant.parse("2026-06-15T10:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(9, 0), now))
        .isEqualTo(Instant.parse("2026-06-16T06:00:00Z"));
  }

  @Test
  void exactlyNowMeansTomorrow() {
    Instant now = Instant.parse("2026-06-15T06:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(9, 0), now))
        .isEqualTo(Instant.parse("2026-06-16T06:00:00Z"));
  }

  @Test
  void keepsLocalTimeAcrossSpringForward() {
    // Kyiv switches from +02:00 to +03:00 on 2026-03-29 at 03:00 local.
    Instant beforeSwitch = Instant.parse("2026-03-28T08:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(9, 0), beforeSwitch))
        .isEqualTo(Instant.parse("2026-03-29T06:00:00Z"));
  }

  @Test
  void timeInsideTheGapIsShiftedForward() {
    // 03:30 does not exist on 2026-03-29 in Kyiv; it becomes 04:30 (+03:00).
    Instant now = Instant.parse("2026-03-28T22:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(3, 30), now))
        .isEqualTo(Instant.parse("2026-03-29T01:30:00Z"));
  }

  @Test
  void ambiguousTimeOnFallBackUsesEarlierOffset() {
    // On 2026-10-25 03:30 happens twice in Kyiv; the first one is at +03:00.
    Instant now = Instant.parse("2026-10-24T22:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(3, 30), now))
        .isEqualTo(Instant.parse("2026-10-25T00:30:00Z"));
  }

  @Test
  void keepsLocalTimeAcrossFallBack() {
    Instant beforeSwitch = Instant.parse("2026-10-24T08:00:00Z");

    assertThat(SendSchedule.next(KYIV, LocalTime.of(9, 0), beforeSwitch))
        .isEqualTo(Instant.parse("2026-10-25T07:00:00Z"));
  }
}
