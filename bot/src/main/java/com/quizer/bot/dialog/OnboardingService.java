package com.quizer.bot.dialog;

import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.OutgoingMessage;
import com.quizer.bot.topics.TopicSelectionService;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Subscriber lifecycle dialog: /start onboarding (time zone, time, topics), /settings and /stop.
 * See docs/architecture.md "Subscriber lifecycle".
 */
@Service
@Transactional
public class OnboardingService {

  private static final DateTimeFormatter TIME_INPUT = DateTimeFormatter.ofPattern("H:mm");
  private static final DateTimeFormatter NEXT_QUESTION =
      DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

  private final SubscriberRepository subscribers;
  private final TopicSelectionService topicSelection;
  private final BotMessenger messenger;
  private final Clock clock;

  public OnboardingService(
      SubscriberRepository subscribers,
      TopicSelectionService topicSelection,
      BotMessenger messenger,
      Clock clock) {
    this.subscribers = subscribers;
    this.topicSelection = topicSelection;
    this.messenger = messenger;
    this.clock = clock;
  }

  public void start(long chatId, String username) {
    Optional<Subscriber> existing = subscribers.findById(chatId);
    if (existing.isPresent() && existing.get().isActive()) {
      messenger.sendText(chatId, BotTexts.ALREADY_SUBSCRIBED);
      return;
    }
    Subscriber subscriber = existing.orElseGet(() -> new Subscriber(chatId, username, now()));
    subscriber.setUsername(username);
    subscriber.setDialogState(DialogState.AWAIT_TIME_ZONE);
    subscribers.save(subscriber);
    messenger.send(chatId, OutgoingMessage.plain(BotTexts.WELCOME, Keyboards.timeZones()));
  }

  /** Free text: interpreted according to the dialog state. */
  public void text(long chatId, String text) {
    Optional<Subscriber> found = subscribers.findById(chatId);
    if (found.isEmpty()) {
      messenger.sendText(chatId, BotTexts.NOT_SUBSCRIBED);
      return;
    }
    Subscriber subscriber = found.get();
    switch (subscriber.getDialogState()) {
      case AWAIT_TIME_ZONE -> applyTimeZone(subscriber, text);
      case AWAIT_TIME -> applyTime(subscriber, text);
      case AWAIT_TOPICS -> messenger.sendText(chatId, BotTexts.USE_TOPIC_BUTTONS);
      case IDLE -> messenger.sendText(chatId, BotTexts.HELP);
    }
  }

  public void timeZoneChosen(long chatId, String zone) {
    subscribers
        .findById(chatId)
        .filter(s -> s.getDialogState() == DialogState.AWAIT_TIME_ZONE)
        .ifPresent(s -> applyTimeZone(s, zone));
  }

  public void settings(long chatId) {
    Optional<Subscriber> found = subscribers.findById(chatId).filter(Subscriber::isActive);
    if (found.isEmpty()) {
      messenger.sendText(chatId, BotTexts.FINISH_SETUP_FIRST);
      return;
    }
    found.get().setDialogState(DialogState.IDLE);
    messenger.send(chatId, OutgoingMessage.plain(BotTexts.SETTINGS, Keyboards.settings()));
  }

  public void settingsChosen(long chatId, String choice) {
    Optional<Subscriber> found = subscribers.findById(chatId).filter(Subscriber::isActive);
    if (found.isEmpty()) {
      messenger.sendText(chatId, BotTexts.FINISH_SETUP_FIRST);
      return;
    }
    Subscriber subscriber = found.get();
    if (CallbackData.SETTINGS_TIME_ZONE.equals(choice)) {
      subscriber.setDialogState(DialogState.AWAIT_TIME_ZONE);
      messenger.send(chatId, OutgoingMessage.plain(BotTexts.ASK_TIME_ZONE, Keyboards.timeZones()));
    } else if (CallbackData.SETTINGS_TIME.equals(choice)) {
      subscriber.setDialogState(DialogState.AWAIT_TIME);
      messenger.sendText(chatId, BotTexts.ASK_TIME);
    } else if (CallbackData.SETTINGS_TOPICS.equals(choice)) {
      topicSelection.begin(subscriber);
    } else if (CallbackData.SETTINGS_ALL_TOPICS.equals(choice)) {
      topicSelection.selectAll(subscriber);
    }
  }

  /** Reopens topic selection for active subscribers or those at the topic step. */
  public void topics(long chatId) {
    Optional<Subscriber> found = subscribers.findById(chatId);
    if (found.isEmpty()) {
      messenger.sendText(chatId, BotTexts.NOT_SUBSCRIBED);
      return;
    }
    Subscriber subscriber = found.get();
    if (!subscriber.isActive() && subscriber.getDialogState() != DialogState.AWAIT_TOPICS) {
      messenger.sendText(chatId, BotTexts.FINISH_SETUP_FIRST);
      return;
    }
    topicSelection.begin(subscriber);
  }

  public void stop(long chatId) {
    subscribers.findById(chatId).ifPresent(subscribers::delete);
    messenger.sendText(chatId, BotTexts.STOPPED);
  }

  private void applyTimeZone(Subscriber subscriber, String input) {
    long chatId = subscriber.getChatId();
    ZoneId zone;
    try {
      zone = ZoneId.of(input.trim());
    } catch (DateTimeException e) {
      messenger.sendText(chatId, BotTexts.INVALID_TIME_ZONE);
      return;
    }
    subscriber.setZoneId(zone);
    if (subscriber.isActive()) {
      finishSettingsChange(subscriber);
    } else {
      subscriber.setDialogState(DialogState.AWAIT_TIME);
      messenger.sendText(chatId, BotTexts.ASK_TIME);
    }
  }

  private void applyTime(Subscriber subscriber, String input) {
    long chatId = subscriber.getChatId();
    LocalTime time;
    try {
      time = LocalTime.parse(input.trim(), TIME_INPUT);
    } catch (DateTimeParseException e) {
      messenger.sendText(chatId, BotTexts.INVALID_TIME);
      return;
    }
    subscriber.setSendTime(time);
    if (subscriber.isActive()) {
      finishSettingsChange(subscriber);
    } else {
      topicSelection.begin(subscriber);
    }
  }

  private void finishSettingsChange(Subscriber subscriber) {
    subscriber.setDialogState(DialogState.IDLE);
    subscriber.scheduleNext(now());
    String next = subscriber.getNextSendAt().atZone(subscriber.getZoneId()).format(NEXT_QUESTION);
    messenger.sendText(subscriber.getChatId(), BotTexts.SAVED_NEXT_QUESTION.formatted(next));
  }

  private Instant now() {
    return Instant.now(clock);
  }
}
