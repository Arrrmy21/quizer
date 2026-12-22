package com.quizer.bot.telegram;

public class TelegramSendException extends RuntimeException {

  private final Integer errorCode;
  private final Integer retryAfterSeconds;

  public TelegramSendException(
      String message, Integer errorCode, Integer retryAfterSeconds, Throwable cause) {
    super(message, cause);
    this.errorCode = errorCode;
    this.retryAfterSeconds = retryAfterSeconds;
  }

  /** The user blocked the bot or the chat no longer exists; retrying will never succeed. */
  public boolean isChatGone() {
    if (errorCode == null) {
      return false;
    }
    String text = String.valueOf(getMessage()).toLowerCase();
    return errorCode == 403 || (errorCode == 400 && text.contains("chat not found"));
  }

  /** Editing a message with identical content, e.g. after a double tap. */
  public boolean isMessageNotModified() {
    return errorCode != null
        && errorCode == 400
        && String.valueOf(getMessage()).toLowerCase().contains("message is not modified");
  }

  public Integer errorCode() {
    return errorCode;
  }

  public Integer retryAfterSeconds() {
    return retryAfterSeconds;
  }
}
