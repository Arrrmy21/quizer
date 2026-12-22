package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import com.quizer.bot.backend.BackendDtos.QuizOption;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.telegram.Button;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class QuizMessagesTest {

  static final QuizQuestion QUESTION =
      new QuizQuestion(
          7,
          3,
          "What does `volatile` guarantee?",
          "Visibility.",
          List.of(
              new QuizOption(0, "Visibility", true),
              new QuizOption(1, "Atomicity <of ops>", false),
              new QuizOption(2, "Ordering only", false)));

  @Test
  void rendersQuestionOptionsAndButtons() {
    var message = new QuizMessages(RandomGenerator.of("L64X128MixRandom")).question(QUESTION);

    assertThat(message.html()).isTrue();
    assertThat(message.text())
        .contains("<code>volatile</code>")
        .contains("Atomicity &lt;of ops&gt;");
    List<Button> buttons = message.keyboard().getFirst();
    assertThat(buttons).extracting(Button::text).containsExactly("A", "B", "C");

    // Each button's display order matches the A/B/C lines in the text.
    for (int i = 0; i < buttons.size(); i++) {
      AnswerCallback callback = AnswerCallback.parse(buttons.get(i).callbackData()).orElseThrow();
      assertThat(callback.questionId()).isEqualTo(7);
      assertThat(callback.version()).isEqualTo(3);
      assertThat(callback.chosen()).isEqualTo(i);
      String optionText = QUESTION.options().get(callback.chosenPosition()).text();
      assertThat(message.text())
          .contains("<b>" + "ABC".charAt(i) + ".</b> " + TelegramHtml.escape(optionText));
    }
  }

  @Test
  void shufflesOptions() {
    QuizMessages messages = new QuizMessages(RandomGenerator.getDefault());
    Set<String> orders = new HashSet<>();
    for (int i = 0; i < 50 && orders.size() < 2; i++) {
      orders.add(messages.question(QUESTION).keyboard().getFirst().getFirst().callbackData());
    }
    assertThat(orders).hasSizeGreaterThan(1);
  }

  @Test
  void veryLongOptionsStayWithinTelegramLimitAfterAnswering() {
    var longOptions =
        new QuizQuestion(
            1,
            0,
            "Q",
            "E",
            List.of(
                new QuizOption(0, "a".repeat(2000), true),
                new QuizOption(1, "b".repeat(2000), false),
                new QuizOption(2, "c".repeat(2000), false),
                new QuizOption(3, "d".repeat(2000), false)));
    QuizMessages messages = new QuizMessages(RandomGenerator.getDefault());

    var message = messages.question(longOptions);
    var answer =
        AnswerCallback.parse(message.keyboard().getFirst().get(1).callbackData()).orElseThrow();

    assertThat(message.text().length()).isLessThanOrEqualTo(QuizMessages.MAX_TEXT_LENGTH);
    assertThat(messages.answered(longOptions, answer).length())
        .isLessThanOrEqualTo(QuizMessages.MAX_TEXT_LENGTH);
  }

  @Test
  void questionNearTheLimitLeavesRoomForTheVerdict() {
    var nearLimit = new QuizQuestion(1, 0, "x".repeat(3950), "E", QUESTION.options());
    QuizMessages messages = new QuizMessages(RandomGenerator.getDefault());
    var answer =
        AnswerCallback.parse(
                messages.question(nearLimit).keyboard().getFirst().get(2).callbackData())
            .orElseThrow();

    assertThat(messages.answered(nearLimit, answer).length())
        .isLessThanOrEqualTo(QuizMessages.MAX_TEXT_LENGTH);
  }

  @Test
  void veryLongQuestionStaysWithinTelegramLimit() {
    var longQuestion = new QuizQuestion(1, 0, "x".repeat(5000), "E", QUESTION.options());

    var message = new QuizMessages(RandomGenerator.getDefault()).question(longQuestion);

    assertThat(message.text().length()).isLessThanOrEqualTo(QuizMessages.MAX_TEXT_LENGTH);
    assertThat(message.text()).contains("<b>A.</b>");
  }
}
