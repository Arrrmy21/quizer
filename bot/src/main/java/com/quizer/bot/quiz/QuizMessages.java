package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendDtos.QuizOption;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.telegram.Button;
import com.quizer.bot.telegram.OutgoingMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds the daily question message: question text, options labeled A–D and A–D buttons. */
@Component
public class QuizMessages {

  /** Telegram's limit for message text. */
  public static final int MAX_TEXT_LENGTH = 4096;

  static final String LETTERS = "ABCD";

  // Room kept free for the marks and verdict line that answered() adds to the same message.
  private static final int VERDICT_ROOM = 200;
  // In the fallback for oversized questions, each option keeps at most this many characters.
  private static final int FALLBACK_OPTION_LENGTH = 600;
  private static final String HEADER = "❓ <b>Daily question</b>\n\n";

  private final RandomGenerator random;

  public QuizMessages(RandomGenerator random) {
    this.random = random;
  }

  public OutgoingMessage question(QuizQuestion question) {
    List<QuizOption> shuffled = new ArrayList<>(question.options());
    Collections.shuffle(shuffled, random);
    List<Integer> order = shuffled.stream().map(QuizOption::position).toList();

    List<Button> buttons = new ArrayList<>();
    for (int i = 0; i < shuffled.size(); i++) {
      var callback = new AnswerCallback(question.id(), question.version(), order, i);
      buttons.add(new Button(String.valueOf(LETTERS.charAt(i)), callback.format()));
    }
    return OutgoingMessage.html(questionText(question, order, null), List.of(buttons));
  }

  /**
   * The question as sent, with the chosen and correct options marked and a verdict line. The
   * explanation is not included; see {@link #explanation}.
   */
  public String answered(QuizQuestion question, AnswerCallback answer) {
    List<Integer> order = answer.order();
    int correctIndex = correctDisplayIndex(question, order);
    String verdict =
        answer.chosen() == correctIndex
            ? "✅ <b>Correct!</b>"
            : "❌ <b>Wrong.</b> The correct answer is <b>" + LETTERS.charAt(correctIndex) + "</b>.";
    return questionText(question, order, answer.chosen()) + "\n\n" + verdict;
  }

  public String explanation(QuizQuestion question) {
    return "💡 <b>Explanation</b>\n" + TelegramHtml.fromMarkdown(question.explanation());
  }

  private static int correctDisplayIndex(QuizQuestion question, List<Integer> order) {
    for (int i = 0; i < order.size(); i++) {
      int position = order.get(i);
      boolean correct =
          question.options().stream().anyMatch(o -> o.position() == position && o.correct());
      if (correct) {
        return i;
      }
    }
    throw new IllegalStateException("Question " + question.id() + " has no correct option");
  }

  /** The question body; with {@code chosen} set, options get ✅ (correct) and ❌ (chosen wrong). */
  static String questionText(QuizQuestion question, List<Integer> order, Integer chosen) {
    int limit = MAX_TEXT_LENGTH - VERDICT_ROOM;
    String html =
        HEADER
            + TelegramHtml.fromMarkdown(question.text())
            + "\n\n"
            + optionLines(question, order, chosen, Integer.MAX_VALUE);
    if (html.length() <= limit) {
      return html;
    }
    // Extremely long questions: escaped source text and shortened options, cut to fit.
    String options = optionLines(question, order, chosen, FALLBACK_OPTION_LENGTH);
    int room = limit - HEADER.length() - options.length() - 3;
    String source = TelegramHtml.escape(question.text());
    return HEADER
        + (source.length() > room ? source.substring(0, Math.max(room, 0)) + "…" : source)
        + "\n\n"
        + options;
  }

  private static String optionLines(
      QuizQuestion question, List<Integer> order, Integer chosen, int maxOptionLength) {
    Map<Integer, QuizOption> byPosition =
        question.options().stream()
            .collect(Collectors.toMap(QuizOption::position, Function.identity()));
    StringBuilder lines = new StringBuilder();
    for (int i = 0; i < order.size(); i++) {
      QuizOption option = byPosition.get(order.get(i));
      if (i > 0) {
        lines.append('\n');
      }
      lines
          .append("<b>")
          .append(LETTERS.charAt(i))
          .append(".</b> ")
          .append(TelegramHtml.escape(shorten(option.text(), maxOptionLength)));
      if (chosen != null && option.correct()) {
        lines.append(" ✅");
      } else if (chosen != null && chosen == i) {
        lines.append(" ❌");
      }
    }
    return lines.toString();
  }

  private static String shorten(String text, int maxLength) {
    return text.length() > maxLength ? text.substring(0, maxLength) + "…" : text;
  }
}
