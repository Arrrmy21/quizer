package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.stats.StatsService;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.TelegramSendException;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class AnswerServiceTest {

  private static final long CHAT = 1L;
  private static final int MESSAGE = 10;
  private static final QuizQuestion QUESTION = QuizMessagesTest.QUESTION; // id 7, version 3

  // Display order: B=position 0 (correct "Visibility"), A=position 2, C=position 1.
  private static final List<Integer> ORDER = List.of(2, 0, 1);

  private final BackendClient backend = mock(BackendClient.class);
  private final BotMessenger messenger = mock(BotMessenger.class);
  private final StatsService stats = mock(StatsService.class);
  private final AnswerService service =
      new AnswerService(backend, messenger, new QuizMessages(RandomGenerator.getDefault()), stats);

  @Test
  void correctAnswerEditsMessageWithVerdictAndExplanation() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));

    String notification = service.handle(CHAT, MESSAGE, callback(1));

    assertThat(notification).isNull();
    verify(messenger)
        .edit(
            eq(CHAT),
            eq(MESSAGE),
            argThat(m ->
                m.html()
                    && m.keyboard().equals(NextQuestionService.keyboard())
                    && m.text().contains("<b>B.</b> Visibility ✅")
                    && m.text().contains("✅ <b>Correct!</b>")
                    && m.text().contains("💡 <b>Explanation</b>\nVisibility.")));
  }

  @Test
  void recordsCorrectAndWrongAnswers() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));

    service.handle(CHAT, MESSAGE, callback(1));
    service.handle(CHAT, MESSAGE + 1, callback(2));

    verify(stats).record(CHAT, MESSAGE, QUESTION, true);
    verify(stats).record(CHAT, MESSAGE + 1, QUESTION, false);
  }

  @Test
  void doubleTapIsNotRecordedAgain() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));
    doThrow(new TelegramSendException("Bad Request: message is not modified", 400, null, null))
        .when(messenger)
        .edit(eq(CHAT), eq(MESSAGE), any());

    service.handle(CHAT, MESSAGE, callback(1));

    verifyNoInteractions(stats);
  }

  @Test
  void statsFailureDoesNotAffectTheAnswer() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));
    when(stats.record(anyLong(), anyInt(), any(), anyBoolean()))
        .thenThrow(new IllegalStateException("db down"));

    assertThat(service.handle(CHAT, MESSAGE, callback(1))).isNull();
  }

  @Test
  void wrongAnswerMarksChoiceAndNamesCorrectLetter() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));

    service.handle(CHAT, MESSAGE, callback(2));

    verify(messenger)
        .edit(
            eq(CHAT),
            eq(MESSAGE),
            argThat(m ->
                m.text().contains("<b>C.</b> Atomicity &lt;of ops&gt; ❌")
                    && m.text().contains("<b>B.</b> Visibility ✅")
                    && m.text().contains("The correct answer is <b>B</b>.")));
  }

  @Test
  void removedQuestion() {
    when(backend.question(7)).thenReturn(Optional.empty());

    assertThat(service.handle(CHAT, MESSAGE, callback(0))).isEqualTo(AnswerService.REMOVED);
    verify(messenger, never()).edit(anyLong(), anyInt(), any());
  }

  @Test
  void changedQuestion() {
    QuizQuestion edited =
        new QuizQuestion(7, 4, QUESTION.text(), QUESTION.explanation(), QUESTION.options());
    when(backend.question(7)).thenReturn(Optional.of(edited));

    assertThat(service.handle(CHAT, MESSAGE, callback(0))).isEqualTo(AnswerService.CHANGED);
  }

  @Test
  void backendDown() {
    when(backend.question(7)).thenThrow(new BackendUnavailableException("down", null));

    assertThat(service.handle(CHAT, MESSAGE, callback(0))).isEqualTo(AnswerService.TRY_AGAIN);
  }

  @Test
  void doubleTapIsIgnoredQuietly() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));
    doThrow(new TelegramSendException("Bad Request: message is not modified", 400, null, null))
        .when(messenger)
        .edit(eq(CHAT), eq(MESSAGE), any());

    assertThat(service.handle(CHAT, MESSAGE, callback(1))).isNull();
  }

  @Test
  void otherEditFailureAsksToRetry() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));
    doThrow(new TelegramSendException("Internal", 500, null, null))
        .when(messenger)
        .edit(eq(CHAT), eq(MESSAGE), any());

    assertThat(service.handle(CHAT, MESSAGE, callback(1))).isEqualTo(AnswerService.TRY_AGAIN);
  }

  @Test
  void longExplanationIsSentAsFollowUp() {
    QuizQuestion verbose =
        new QuizQuestion(7, 3, QUESTION.text(), "y".repeat(4000), QUESTION.options());
    when(backend.question(7)).thenReturn(Optional.of(verbose));

    service.handle(CHAT, MESSAGE, callback(1));

    verify(messenger).edit(eq(CHAT), eq(MESSAGE), argThat(m -> !m.text().contains("Explanation")));
    verify(messenger)
        .send(
            eq(CHAT),
            argThat(m ->
                m.text().startsWith("💡 <b>Explanation</b>")
                    && m.keyboard().equals(NextQuestionService.keyboard())));
  }

  @Test
  void hugeExplanationIsSentInPlainChunks() {
    QuizQuestion huge =
        new QuizQuestion(7, 3, QUESTION.text(), "z".repeat(9000), QUESTION.options());
    when(backend.question(7)).thenReturn(Optional.of(huge));

    service.handle(CHAT, MESSAGE, callback(1));

    verify(messenger, times(3))
        .send(
            eq(CHAT), argThat(m -> !m.html() && m.text().length() <= QuizMessages.MAX_TEXT_LENGTH));
  }

  @Test
  void forgedOptionOrderIsRejected() {
    when(backend.question(7)).thenReturn(Optional.of(QUESTION));

    String forged = new AnswerCallback(7, 3, List.of(0, 7, 7), 1).format();

    assertThat(service.handle(CHAT, MESSAGE, forged)).isEqualTo(AnswerService.CHANGED);
    verify(messenger, never()).edit(anyLong(), anyInt(), any());
  }

  @Test
  void failedFollowUpExplanationKeepsTheButtons() {
    QuizQuestion verbose =
        new QuizQuestion(7, 3, QUESTION.text(), "y".repeat(4000), QUESTION.options());
    when(backend.question(7)).thenReturn(Optional.of(verbose));
    doThrow(new TelegramSendException("Internal", 500, null, null))
        .when(messenger)
        .send(eq(CHAT), any());

    assertThat(service.handle(CHAT, MESSAGE, callback(1))).isEqualTo(AnswerService.TRY_AGAIN);
    verify(messenger, never()).edit(anyLong(), anyInt(), any());
  }

  @Test
  void malformedDataIsIgnored() {
    assertThat(service.handle(CHAT, MESSAGE, "a:broken")).isNull();
    verify(backend, never()).question(anyLong());
  }

  private static String callback(int chosen) {
    return new AnswerCallback(7, 3, ORDER, chosen).format();
  }
}
