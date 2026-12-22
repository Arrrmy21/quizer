package com.quizer.bot.subscriber;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

  @Query(
      "SELECT s.chatId FROM Subscriber s"
          + " WHERE s.active = true AND s.nextSendAt <= :now ORDER BY s.nextSendAt")
  List<Long> findDueChatIds(@Param("now") Instant now);
}
