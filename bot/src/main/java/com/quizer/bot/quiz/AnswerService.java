package com.quizer.bot.quiz;

import com.quizer.bot.backend.BackendClient;
import com.quizer.bot.backend.BackendDtos.QuizOption;
import com.quizer.bot.backend.BackendDtos.QuizQuestion;
import com.quizer.bot.backend.BackendUnavailableException;
import com.quizer.bot.stats.StatsService;
import com.quizer.bot.telegram.BotMessenger;
import com.quizer.bot.telegram.OutgoingMessage;
import com.quizer.bot.telegram.TelegramSendException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Handles a pressed answer button: marks the result and reveals the explanation. */
@Service
public class AnswerService {

  static final String TRY_AGAIN = "Try again in a moment";
  static final String REMOVED = "This question was removed";
  static final String CHANGED = "This question was changed since it was sent";

  private static final Logger log = LoggerFactory.getLogger(AnswerService.class);

  private final BackendClient backend;
  private final BotMessenger messenger;
  private final QuizMessages messages;
  private final StatsService stats;

  public AnswerService(
      BackendClient backend, BotMessenger messenger, QuizMessages messages, StatsService stats) {
    this.backend = backend;
    this.messenger = messenger;
    this.messages = messages;
    this.stats = stats;
  }

  /**
   * @return a short notification for the pressed button, or null
   */
  public String handle(long chatId, int messageId, String data) {
    Optional<AnswerCallback> parsed = AnswerCallback.parse(data);
    if (parsed.isEmpty()) {
      log.debug("Ignoring malformed answer data '{}'", data);
      return null;
    }
    AnswerCallback answer = parsed.get();

    Optional<QuizQuestion> found;
    try {
      found = backend.question(answer.questionId());
    } catch (BackendUnavailableException e) {
      log.warn("Backend unavailable while answering: {}", e.getMessage());
      return TRY_AGAIN;
    }
    if (found.isEmpty()) {
      return REMOVED;
    }
    QuizQuestion question = found.get();
    if (question.version() != answer.version() || !matchesOptions(answer, question)) {
      return CHANGED;
    }

    try {
      reveal(chatId, messageId, question, answer);
    } catch (TelegramSendException e) {
      if (e.isMessageNotModified()) {
        // Same button pressed twice before the first edit removed the keyboard.
        return null;
      }
      log.warn("Failed to show answer in chat {}: {}", chatId, e.getMessage());
      return TRY_AGAIN;
    }
    try {
      stats.record(chatId, messageId, question, isCorrect(question, answer));
    } catch (RuntimeException e) {
      // The answer is already shown; losing one statistics row must not bother the user.
      log.error("Failed to record answer in chat {}", chatId, e);
    }
    return null;
  }

  private static boolean isCorrect(QuizQuestion question, AnswerCallback answer) {
    int chosen = answer.chosenPosition();
    return question.options().stream().anyMatch(o -> o.position() == chosen && o.correct());
  }

  /** The callback's order must be a permutation of the question's option positions. */
  private static boolean matchesOptions(AnswerCallback answer, QuizQuestion question) {
    Set<Integer> positions =
        question.options().stream().map(QuizOption::position).collect(Collectors.toSet());
    return answer.order().size() == positions.size()
        && Set.copyOf(answer.order()).equals(positions);
  }

  private void reveal(long chatId, int messageId, QuizQuestion question, AnswerCallback answer) {
    String body = messages.answered(question, answer);
    String explanation = messages.explanation(question);
    String combined = body + "\n\n" + explanation;
    // The Next button goes on the last message, below the explanation.
    var next = NextQuestionService.keyboard();
    if (combined.length() <= QuizMessages.MAX_TEXT_LENGTH) {
      messenger.edit(chatId, messageId, OutgoingMessage.html(combined, next));
      return;
    }
    // Explanation first: if it fails, the buttons are still there to try again.
    if (explanation.length() <= QuizMessages.MAX_TEXT_LENGTH) {
      messenger.send(chatId, OutgoingMessage.html(explanation, next));
    } else {
      // Too long for one message: send the Markdown source as plain text in chunks.
      String source = question.explanation();
      for (int i = 0; i < source.length(); i += QuizMessages.MAX_TEXT_LENGTH) {
        int end = Math.min(source.length(), i + QuizMessages.MAX_TEXT_LENGTH);
        boolean last = end == source.length();
        messenger.send(
            chatId, new OutgoingMessage(source.substring(i, end), false, last ? next : List.of()));
      }
    }
    messenger.edit(chatId, messageId, OutgoingMessage.html(body, List.of()));
  }
}
