package com.quizer.bot.quiz;

/** Telegram asked us to slow down (HTTP 429); the current tick should stop. */
public class RateLimitedException extends RuntimeException {

  public RateLimitedException(Integer retryAfterSeconds, Throwable cause) {
    super("Telegram rate limit, retry after " + retryAfterSeconds + "s", cause);
  }
}
