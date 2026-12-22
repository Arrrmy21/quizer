package com.quizer.bot.dialog;

import com.quizer.bot.telegram.Button;
import java.util.ArrayList;
import java.util.List;

final class Keyboards {

  static final List<String> COMMON_TIME_ZONES =
      List.of(
          "Europe/Kyiv",
          "Europe/Warsaw",
          "Europe/Berlin",
          "Europe/London",
          "America/New_York",
          "America/Chicago",
          "America/Los_Angeles",
          "Asia/Dubai",
          "Asia/Kolkata",
          "Asia/Tokyo",
          "UTC");

  private Keyboards() {}

  static List<List<Button>> timeZones() {
    List<List<Button>> rows = new ArrayList<>();
    for (int i = 0; i < COMMON_TIME_ZONES.size(); i += 2) {
      rows.add(
          COMMON_TIME_ZONES.subList(i, Math.min(i + 2, COMMON_TIME_ZONES.size())).stream()
              .map(zone -> new Button(zone, CallbackData.TIME_ZONE + zone))
              .toList());
    }
    return rows;
  }

  static List<List<Button>> settings() {
    return List.of(
        List.of(
            new Button("Time zone", CallbackData.SETTINGS_TIME_ZONE),
            new Button("Time", CallbackData.SETTINGS_TIME)),
        List.of(
            new Button("Topics", CallbackData.SETTINGS_TOPICS),
            new Button("🌐 All topics", CallbackData.SETTINGS_ALL_TOPICS)),
        List.of(new Button("📊 Stats", CallbackData.SETTINGS_STATS)));
  }
}
