package com.quizer.backend.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "answer_option")
public class AnswerOption {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "question_id")
  private Question question;

  @Column(nullable = false)
  private String text;

  @Column(nullable = false)
  private boolean correct;

  @Column(nullable = false)
  private int position;

  protected AnswerOption() {}

  AnswerOption(Question question, String text, boolean correct, int position) {
    this.question = question;
    this.text = text;
    this.correct = correct;
    this.position = position;
  }

  public String getText() {
    return text;
  }

  public boolean isCorrect() {
    return correct;
  }

  public int getPosition() {
    return position;
  }
}
