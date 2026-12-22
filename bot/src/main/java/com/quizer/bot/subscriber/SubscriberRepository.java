package com.quizer.bot.subscriber;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

  @Query(
      "SELECT s.chatId FROM Subscriber s"
          + " WHERE s.active = true AND s.nextSendAt <= :now ORDER BY s.nextSendAt")
  List<Long> findDueChatIds(@Param("now") Instant now);

  @Query("SELECT s.chatId FROM Subscriber s WHERE s.active = true ORDER BY s.chatId")
  List<Long> findActiveChatIds();

  /**
   * Moves next_send_at only if nobody changed it meanwhile (e.g. the user edited settings while the
   * question was being sent); returns the number of rows updated.
   */
  @Modifying
  @Query(
      "UPDATE Subscriber s SET s.nextSendAt = :next"
          + " WHERE s.chatId = :chatId AND s.nextSendAt = :expected")
  int advanceNextSendAt(
      @Param("chatId") long chatId,
      @Param("expected") Instant expected,
      @Param("next") Instant next);
}
