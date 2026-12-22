package com.quizer.bot.dialog;

/** Prefixes of inline button payloads; each payload must stay within Telegram's 64 bytes. */
public final class CallbackData {

  public static final String TIME_ZONE = "tz:";
  public static final String SETTINGS_TIME_ZONE = "set:tz";
  public static final String SETTINGS_TIME = "set:time";
  public static final String SETTINGS_TOPICS = "set:topics";
  public static final String SETTINGS_ALL_TOPICS = "set:all";
  public static final String SETTINGS_STATS = "set:stats";
  public static final String SETTINGS_PREFIX = "set:";

  private CallbackData() {}
}
