package com.quizer.bot.dialog;

final class BotTexts {

  static final String WELCOME =
      """
      Welcome to Quizer! Every day I will send you one interview question.

      First, choose your time zone (or type one, e.g. Europe/Lisbon):\
      """;
  static final String ASK_TIME_ZONE = "Choose your time zone (or type one, e.g. Europe/Lisbon):";
  static final String INVALID_TIME_ZONE =
      "Unknown time zone. Pick one of the buttons or type an IANA name like Europe/Lisbon.";
  static final String ASK_TIME =
      "At what time should I send the daily question? Reply in HH:mm format, e.g. 09:00.";
  static final String INVALID_TIME = "Please send the time as HH:mm, e.g. 09:00.";
  static final String CHOOSE_TOPICS_NEXT = "Time saved. Next, choose your topics.";
  static final String USE_TOPIC_BUTTONS =
      "Use the buttons above to choose topics, then press Done.";
  static final String ALREADY_SUBSCRIBED =
      "You are already subscribed. Use /settings to change the time, /topics to change topics"
          + " or /stop to unsubscribe.";
  static final String HELP =
      """
      Commands:
      /settings - change time zone or time
      /topics - change topics
      /stop - unsubscribe\
      """;
  static final String NOT_SUBSCRIBED = "Send /start to subscribe.";
  static final String FINISH_SETUP_FIRST = "Finish the setup first: send /start.";
  static final String SETTINGS = "What do you want to change?";
  static final String SAVED_NEXT_QUESTION = "Saved. Next question: %s.";
  static final String STOPPED =
      "You are unsubscribed and your settings are deleted. Send /start any time to subscribe"
          + " again.";

  private BotTexts() {}
}
