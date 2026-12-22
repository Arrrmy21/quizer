package com.quizer.backend.question;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "question")
public class Question {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "topic_id", nullable = false)
  private Long topicId;

  @Column(nullable = false)
  private String text;

  @Column(nullable = false)
  private String explanation;

  /** Incremented on every edit; the bot uses it to detect questions changed after sending. */
  @Version
  @Column(nullable = false)
  private long version;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("position")
  private List<AnswerOption> options = new ArrayList<>();

  protected Question() {}

  public Question(Long topicId, String text, String explanation, Instant now) {
    this.topicId = topicId;
    this.text = text;
    this.explanation = explanation;
    this.createdAt = now;
    this.updatedAt = now;
  }

  void update(Long topicId, String text, String explanation, Instant now) {
    this.topicId = topicId;
    this.text = text;
    this.explanation = explanation;
    this.updatedAt = now;
  }

  void addOption(String text, boolean correct) {
    options.add(new AnswerOption(this, text, correct, options.size()));
  }

  void clearOptions() {
    options.clear();
  }

  public Long getId() {
    return id;
  }

  public Long getTopicId() {
    return topicId;
  }

  public String getText() {
    return text;
  }

  public String getExplanation() {
    return explanation;
  }

  public long getVersion() {
    return version;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public List<AnswerOption> getOptions() {
    return Collections.unmodifiableList(options);
  }
}
