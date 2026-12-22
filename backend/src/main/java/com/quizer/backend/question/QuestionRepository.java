package com.quizer.backend.question;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository
    extends JpaRepository<Question, Long>, JpaSpecificationExecutor<Question> {

  @EntityGraph(attributePaths = "options")
  Optional<Question> findWithOptionsById(Long id);

  boolean existsByTopicId(Long topicId);

  boolean existsByTopicIdAndText(Long topicId, String text);

  // ORDER BY random() scans all matching rows; fine for thousands of questions.
  @Query(
      value = "SELECT id FROM question WHERE topic_id IN (:topicIds) ORDER BY random() LIMIT 1",
      nativeQuery = true)
  Optional<Long> findRandomIdByTopicIds(@Param("topicIds") Collection<Long> topicIds);

  @Query("SELECT q.topicId AS topicId, count(q) AS count FROM Question q GROUP BY q.topicId")
  List<TopicQuestionCount> countPerTopic();

  interface TopicQuestionCount {
    Long getTopicId();

    long getCount();
  }
}
