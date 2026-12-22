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
    return OutgoingMessage.html(questionText(question, order), List.of(buttons));
  }

  /** The question body as sent, reused when the answer is shown. */
  static String questionText(QuizQuestion question, List<Integer> order) {
    String html =
        "❓ <b>Daily question</b>\n\n"
            + TelegramHtml.fromMarkdown(question.text())
            + "\n\n"
            + optionLines(question, order);
    if (html.length() <= MAX_TEXT_LENGTH) {
      return html;
    }
    // Extremely long questions: fall back to escaped source text, cut to fit.
    String options = optionLines(question, order);
    int room = MAX_TEXT_LENGTH - options.length() - 10;
    String source = TelegramHtml.escape(question.text());
    return (source.length() > room ? source.substring(0, Math.max(room, 0)) + "…" : source)
        + "\n\n"
        + options;
  }

  private static String optionLines(QuizQuestion question, List<Integer> order) {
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
          .append(TelegramHtml.escape(option.text()));
    }
    return lines.toString();
  }
}
