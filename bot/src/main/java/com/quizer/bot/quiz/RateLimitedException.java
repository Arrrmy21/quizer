package com.quizer.bot.quiz;

/** Telegram asked us to slow down (HTTP 429); the current tick should stop. */
public class RateLimitedException extends RuntimeException {

  private final Integer retryAfterSeconds;

  public RateLimitedException(Integer retryAfterSeconds, Throwable cause) {
    super("Telegram rate limit, retry after " + retryAfterSeconds + "s", cause);
    this.retryAfterSeconds = retryAfterSeconds;
  }

  /** Seconds Telegram asked us to wait, or null if it did not say. */
  public Integer retryAfterSeconds() {
    return retryAfterSeconds;
  }
}
