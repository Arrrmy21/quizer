package com.quizer.bot.subscriber;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Updated from two threads (dialog handlers and the daily job), so only changed columns are
 * written: an update never overwrites columns it did not touch with stale values.
 */
@Entity
@DynamicUpdate
@Table(name = "subscriber")
public class Subscriber {

  @Id
  @Column(name = "chat_id")
  private Long chatId;

  private String username;

  @Column(name = "time_zone")
  private String timeZone;

  @Column(name = "send_time")
  private LocalTime sendTime;

  @Column(name = "next_send_at")
  private Instant nextSendAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "dialog_state", nullable = false)
  private DialogState dialogState;

  /** True once onboarding is finished; only active subscribers receive questions. */
  @Column(nullable = false)
  private boolean active;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "subscriber_topic", joinColumns = @JoinColumn(name = "chat_id"))
  @Column(name = "topic_id")
  private Set<Long> topicIds = new HashSet<>();

  protected Subscriber() {}

  public Subscriber(long chatId, String username, Instant now) {
    this.chatId = chatId;
    this.username = username;
    this.dialogState = DialogState.AWAIT_TIME_ZONE;
    this.active = false;
    this.createdAt = now;
  }

  public long getChatId() {
    return chatId;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public ZoneId getZoneId() {
    return timeZone == null ? null : ZoneId.of(timeZone);
  }

  public void setZoneId(ZoneId zoneId) {
    this.timeZone = zoneId.getId();
  }

  public LocalTime getSendTime() {
    return sendTime;
  }

  public void setSendTime(LocalTime sendTime) {
    this.sendTime = sendTime;
  }

  public Instant getNextSendAt() {
    return nextSendAt;
  }

  public void setNextSendAt(Instant nextSendAt) {
    this.nextSendAt = nextSendAt;
  }

  public DialogState getDialogState() {
    return dialogState;
  }

  public void setDialogState(DialogState dialogState) {
    this.dialogState = dialogState;
  }

  public boolean isActive() {
    return active;
  }

  public void activate() {
    this.active = true;
  }

  public Set<Long> getTopicIds() {
    return Set.copyOf(topicIds);
  }

  public void replaceTopicIds(Collection<Long> ids) {
    topicIds.clear();
    topicIds.addAll(ids);
  }

  /** Schedules the next question after {@code now}, from the current zone and time. */
  public void scheduleNext(Instant now) {
    this.nextSendAt = SendSchedule.next(getZoneId(), sendTime, now);
  }
}
