package com.quizer.bot.subscriber;

/** What the bot expects next from a subscriber. */
public enum DialogState {
  AWAIT_TIME_ZONE,
  AWAIT_TIME,
  AWAIT_TOPICS,
  IDLE
}
