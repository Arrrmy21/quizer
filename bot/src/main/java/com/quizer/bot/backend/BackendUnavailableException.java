package com.quizer.bot.backend;

/** The backend could not be reached or failed; the operation may succeed later. */
public class BackendUnavailableException extends RuntimeException {

  public BackendUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
