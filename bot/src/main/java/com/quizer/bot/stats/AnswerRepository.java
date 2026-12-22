package com.quizer.bot.stats;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnswerRepository extends JpaRepository<AnswerRecord, Long> {

  /** Inserts unless this message was already answered; returns the number of rows inserted. */
  @Modifying
  @Query(
      value =
          "INSERT INTO answer (chat_id, message_id, question_id, question_text, correct,"
              + " answered_at) VALUES (:chatId, :messageId, :questionId, :questionText, :correct,"
              + " :answeredAt) ON CONFLICT (chat_id, message_id) DO NOTHING",
      nativeQuery = true)
  int insertIfAbsent(
      @Param("chatId") long chatId,
      @Param("messageId") int messageId,
      @Param("questionId") long questionId,
      @Param("questionText") String questionText,
      @Param("correct") boolean correct,
      @Param("answeredAt") Instant answeredAt);

  long countByChatIdAndAnsweredAtGreaterThanEqualAndAnsweredAtLessThan(
      long chatId, Instant from, Instant to);

  long countByChatIdAndCorrectTrueAndAnsweredAtGreaterThanEqualAndAnsweredAtLessThan(
      long chatId, Instant from, Instant to);

  List<AnswerRecord> findTop10ByChatIdOrderByAnsweredAtDesc(long chatId);
}
