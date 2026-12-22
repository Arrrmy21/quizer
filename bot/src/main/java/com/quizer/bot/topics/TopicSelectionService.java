package com.quizer.bot.topics;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.TopicNode;
import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.subscriber.DialogState;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.Button;
import com.quizer.bot.telegram.OutgoingMessage;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inline-keyboard topic picker. Toggles are stored on the subscriber immediately; "Done" finishes
 * onboarding (activates the subscriber) or just closes the picker.
 */
@Service
@Transactional
public class TopicSelectionService {

  public static final String PREFIX = "t:";
  static final String OPEN = "t:o:";
  static final String TOGGLE = "t:x:";
  static final String DONE = "t:d";
  static final String ALL = "t:a";
  static final String ALL_TOPICS_LABEL = "🌐 All topics";
  private static final long ROOT = 0;

  static final String UNAVAILABLE = "Topics are unavailable right now. Try again in a moment.";
  static final String NO_TOPICS = "There are no topics yet. Try /topics again later.";
  static final String CHOOSE_AT_LEAST_ONE = "Choose at least one topic";
  private static final String HEADER =
      "Choose topics for your daily questions. A selected topic includes all its subtopics.";
  private static final DateTimeFormatter FIRST_QUESTION =
      DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

  private static final Logger log = LoggerFactory.getLogger(TopicSelectionService.class);

  private final SubscriberRepository subscribers;
  private final BackendClient backend;
  private final BotMessenger messenger;
  private final Clock clock;

  public TopicSelectionService(
      SubscriberRepository subscribers,
      BackendClient backend,
      BotMessenger messenger,
      Clock clock) {
    this.subscribers = subscribers;
    this.backend = backend;
    this.messenger = messenger;
    this.clock = clock;
  }

  /**
   * Opens the picker in a new message and moves the subscriber to the topic step. During onboarding
   * the step is entered even if the picker cannot be shown, so /topics can retry; an active
   * subscriber stays where they were.
   */
  public void begin(Subscriber subscriber) {
    long chatId = subscriber.getChatId();
    if (!subscriber.isActive()) {
      subscriber.setDialogState(DialogState.AWAIT_TOPICS);
    }
    Optional<TopicTree> tree = loadTree(chatId);
    if (tree.isEmpty()) {
      return;
    }
    if (tree.get().isEmpty()) {
      messenger.sendText(chatId, NO_TOPICS);
      return;
    }
    subscriber.setDialogState(DialogState.AWAIT_TOPICS);
    messenger.send(chatId, render(tree.get(), null, subscriber.getTopicIds()));
  }

  /** Subscribes to every top-level topic at once (from /settings). */
  public void selectAll(Subscriber subscriber) {
    long chatId = subscriber.getChatId();
    Optional<TopicTree> tree = loadTree(chatId);
    if (tree.isEmpty()) {
      return;
    }
    if (tree.get().isEmpty()) {
      messenger.sendText(chatId, NO_TOPICS);
      return;
    }
    subscriber.replaceTopicIds(tree.get().rootIds());
    subscriber.setDialogState(DialogState.IDLE);
    String names =
        tree.get().childrenOf(null).stream()
            .map(TopicNode::name)
            .reduce((a, b) -> a + ", " + b)
            .orElse("");
    messenger.sendText(chatId, "You are now subscribed to all topics: " + names + ".");
  }

  /**
   * Handles a "t:" button press.
   *
   * @return a short notification for the pressed button, or null
   */
  public String handle(long chatId, int messageId, String data) {
    Optional<Subscriber> found =
        subscribers.findById(chatId).filter(s -> s.getDialogState() == DialogState.AWAIT_TOPICS);
    if (found.isEmpty()) {
      return null;
    }
    Subscriber subscriber = found.get();
    TopicTree tree;
    try {
      tree = new TopicTree(backend.topics());
    } catch (BackendUnavailableException e) {
      log.warn("Backend unavailable during topic selection: {}", e.getMessage());
      return UNAVAILABLE;
    }

    if (data.equals(DONE)) {
      return finish(subscriber, tree, messageId);
    }
    try {
      navigate(subscriber, tree, messageId, data);
    } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
      log.debug("Ignoring malformed topic data '{}'", data);
    }
    return null;
  }

  private void navigate(Subscriber subscriber, TopicTree tree, int messageId, String data) {
    long chatId = subscriber.getChatId();
    if (data.equals(ALL)) {
      // Toggles: selects every root, or clears the selection if all roots are already selected.
      Set<Long> roots = tree.rootIds();
      Set<Long> selected = subscriber.getTopicIds().containsAll(roots) ? Set.of() : roots;
      subscriber.replaceTopicIds(selected);
      messenger.edit(chatId, messageId, render(tree, null, selected));
      return;
    }
    if (data.startsWith(OPEN)) {
      Long level = level(Long.parseLong(data.substring(OPEN.length())));
      messenger.edit(chatId, messageId, render(tree, level, subscriber.getTopicIds()));
      return;
    }
    if (data.startsWith(TOGGLE)) {
      String[] parts = data.substring(TOGGLE.length()).split(":");
      long topicId = Long.parseLong(parts[0]);
      Long level = level(Long.parseLong(parts[1]));
      Set<Long> selected = new HashSet<>(subscriber.getTopicIds());
      if (!selected.remove(topicId)) {
        selected.add(topicId);
      }
      subscriber.replaceTopicIds(selected);
      messenger.edit(chatId, messageId, render(tree, level, selected));
    }
  }

  private String finish(Subscriber subscriber, TopicTree tree, int messageId) {
    Set<Long> selected = tree.normalize(subscriber.getTopicIds());
    if (selected.isEmpty()) {
      return CHOOSE_AT_LEAST_ONE;
    }
    subscriber.replaceTopicIds(selected);
    subscriber.setDialogState(DialogState.IDLE);
    String text;
    if (subscriber.isActive()) {
      text = "Topics saved.";
    } else {
      subscriber.activate();
      subscriber.scheduleNext(Instant.now(clock));
      String first =
          subscriber.getNextSendAt().atZone(subscriber.getZoneId()).format(FIRST_QUESTION);
      text =
          "All set! You will get one question every day at %s (%s). First question: %s.\n\n"
                  .formatted(subscriber.getSendTime(), subscriber.getZoneId().getId(), first)
              + "Use /settings, /topics or /stop to change things later, /stats to see your results.";
    }
    String topics =
        selected.stream().map(tree::path).sorted().reduce((a, b) -> a + ", " + b).orElse("");
    messenger.edit(
        subscriber.getChatId(), messageId, OutgoingMessage.plain(text + "\nTopics: " + topics));
    return null;
  }

  private Optional<TopicTree> loadTree(long chatId) {
    try {
      return Optional.of(new TopicTree(backend.topics()));
    } catch (BackendUnavailableException e) {
      log.warn("Backend unavailable when opening topic selection: {}", e.getMessage());
      messenger.sendText(chatId, UNAVAILABLE + " Use /topics.");
      return Optional.empty();
    }
  }

  private static Long level(long id) {
    return id == ROOT ? null : id;
  }

  static OutgoingMessage render(TopicTree tree, Long level, Set<Long> selected) {
    List<List<Button>> rows = new ArrayList<>();
    long levelId = level == null ? ROOT : level;
    for (TopicNode node : tree.childrenOf(level)) {
      String mark;
      if (selected.contains(node.id())) {
        mark = "✅ ";
      } else if (tree.hasSelectedAncestor(node.id(), selected)) {
        mark = "☑️ ";
      } else {
        mark = "";
      }
      List<Button> row = new ArrayList<>();
      row.add(
          new Button(
              mark + node.name() + " (" + node.questionCount() + ")",
              TOGGLE + node.id() + ":" + levelId));
      if (!node.children().isEmpty()) {
        row.add(new Button("›", OPEN + node.id()));
      }
      rows.add(row);
    }
    if (level == null) {
      String mark = !selected.isEmpty() && selected.containsAll(tree.rootIds()) ? "✅ " : "";
      rows.add(List.of(new Button(mark + ALL_TOPICS_LABEL, ALL)));
    }
    List<Button> nav = new ArrayList<>();
    if (level != null) {
      Long parent = tree.parentOf(level);
      nav.add(new Button("‹ Back", OPEN + (parent == null ? ROOT : parent)));
    }
    nav.add(new Button("Done", DONE));
    rows.add(nav);
    String location = level == null ? "" : "\n\n📂 " + tree.path(level);
    return OutgoingMessage.plain(HEADER + location, rows);
  }
}
