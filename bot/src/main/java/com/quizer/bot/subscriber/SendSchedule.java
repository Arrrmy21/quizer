package com.quizer.bot.subscriber;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class SendSchedule {

  private SendSchedule() {}

  /**
   * The first instant strictly after {@code now} at which the local clock in {@code zone} shows
   * {@code time}. On a DST gap the time is shifted forward by the gap length; on an overlap the
   * earlier offset is used (both are {@link ZonedDateTime#of} semantics).
   */
  public static Instant next(ZoneId zone, LocalTime time, Instant now) {
    LocalDate today = now.atZone(zone).toLocalDate();
    Instant candidate = ZonedDateTime.of(today, time, zone).toInstant();
    if (candidate.isAfter(now)) {
      return candidate;
    }
    return ZonedDateTime.of(today.plusDays(1), time, zone).toInstant();
  }
}
