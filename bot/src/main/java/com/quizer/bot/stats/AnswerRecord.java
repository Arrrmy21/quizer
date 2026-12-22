package com.quizer.bot.stats;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A subscriber's answer to one question message; read-only from JPA (inserted natively). */
@Entity
@Table(name = "answer")
public class AnswerRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "chat_id", nullable = false)
  private long chatId;

  @Column(name = "message_id", nullable = false)
  private int messageId;

  @Column(name = "question_id", nullable = false)
  private long questionId;

  @Column(name = "question_text", nullable = false)
  private String questionText;

  @Column(nullable = false)
  private boolean correct;

  @Column(name = "answered_at", nullable = false)
  private Instant answeredAt;

  protected AnswerRecord() {}

  public String getQuestionText() {
    return questionText;
  }

  public boolean isCorrect() {
    return correct;
  }

  public Instant getAnsweredAt() {
    return answeredAt;
  }
}
