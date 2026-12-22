package com.quizer.bot.stats;

import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.quiz.TelegramHtml;
import com.quizer.bot.subscriber.Subscriber;
import com.quizer.bot.subscriber.SubscriberRepository;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.OutgoingMessage;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records answers and shows a subscriber's statistics and recent answers (ADR-0007). */
@Service
@Transactional
public class StatsService {

  static final String NOT_SUBSCRIBED = "Subscribe with /start to collect statistics.";
  static final String NO_ANSWERS =
      "📊 No answers yet. Answer a question and your statistics will appear here.";
  static final int SNIPPET_LENGTH = 80;

  private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

  private final AnswerRepository answers;
  private final SubscriberRepository subscribers;
  private final BotMessenger messenger;
  private final Clock clock;

  public StatsService(
      AnswerRepository answers,
      SubscriberRepository subscribers,
      BotMessenger messenger,
      Clock clock) {
    this.answers = answers;
    this.subscribers = subscribers;
    this.messenger = messenger;
    this.clock = clock;
  }

  /**
   * Stores the first answer to a question message; later taps on the same message are ignored.
   *
   * @return true if this answer was recorded
   */
  public boolean record(long chatId, int messageId, QuizQuestion question, boolean correct) {
    if (!subscribers.existsById(chatId)) {
      return false;
    }
    String text = snippet(question.text());
    if (text.isEmpty()) {
      text = "Question " + question.id();
    }
    return answers.insertIfAbsent(
            chatId, messageId, question.id(), text, correct, Instant.now(clock))
        > 0;
  }

  @Transactional(readOnly = true)
  public void show(long chatId) {
    Optional<Subscriber> found = subscribers.findById(chatId);
    if (found.isEmpty()) {
      messenger.sendText(chatId, NOT_SUBSCRIBED);
      return;
    }
    messenger.send(
        chatId, OutgoingMessage.html(render(chatId, found.get().getZoneId()), List.of()));
  }

  String render(long chatId, ZoneId zone) {
    Instant now = Instant.now(clock);
    // Upper bound for "all time"; answers are never stamped in the future.
    Instant end = now.plusSeconds(1);
    if (count(chatId, Instant.EPOCH, end).total() == 0) {
      return NO_ANSWERS;
    }
    LocalDate today = LocalDate.ofInstant(now, zone);
    LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate monthStart = today.withDayOfMonth(1);

    StringBuilder text = new StringBuilder("📊 <b>Your stats</b>\n\n");
    line(text, "All time", count(chatId, Instant.EPOCH, end));
    line(text, "This week", count(chatId, start(weekStart, zone), end));
    line(
        text,
        "Last week",
        count(chatId, start(weekStart.minusWeeks(1), zone), start(weekStart, zone)));
    line(text, "This month", count(chatId, start(monthStart, zone), end));
    line(
        text,
        "Last month",
        count(chatId, start(monthStart.minusMonths(1), zone), start(monthStart, zone)));

    text.append("\n🕘 <b>Recent answers</b>\n");
    for (AnswerRecord answer : answers.findTop10ByChatIdOrderByAnsweredAtDesc(chatId)) {
      text.append(answer.isCorrect() ? "✅ " : "❌ ")
          .append(DAY.format(answer.getAnsweredAt().atZone(zone)))
          .append(" · ")
          .append(TelegramHtml.escape(answer.getQuestionText()))
          .append('\n');
    }
    return text.toString().strip();
  }

  private record Count(long correct, long total) {}

  private Count count(long chatId, Instant from, Instant to) {
    return new Count(
        answers.countByChatIdAndCorrectTrueAndAnsweredAtGreaterThanEqualAndAnsweredAtLessThan(
            chatId, from, to),
        answers.countByChatIdAndAnsweredAtGreaterThanEqualAndAnsweredAtLessThan(chatId, from, to));
  }

  private static void line(StringBuilder text, String label, Count count) {
    text.append("<b>").append(label).append(":</b> ");
    if (count.total() == 0) {
      text.append("no answers\n");
      return;
    }
    long percent = Math.round(100.0 * count.correct() / count.total());
    text.append(count.correct())
        .append(" of ")
        .append(count.total())
        .append(" correct · ")
        .append(percent)
        .append("%\n");
  }

  private static Instant start(LocalDate day, ZoneId zone) {
    return day.atStartOfDay(zone).toInstant();
  }

  /** Plain one-line start of the question, without Markdown markers. */
  static String snippet(String markdown) {
    String plain =
        markdown
            .replaceAll("(?s)```.*?```", " ")
            .replaceAll("(?m)^\\s*(#+|>)\\s?", "")
            .replaceAll("[`*]", "")
            .replaceAll("\\s+", " ")
            .strip();
    return plain.length() > SNIPPET_LENGTH ? plain.substring(0, SNIPPET_LENGTH) + "…" : plain;
  }
}
