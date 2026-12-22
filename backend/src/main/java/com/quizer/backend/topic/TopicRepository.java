package com.quizer.backend.topic;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TopicRepository extends JpaRepository<Topic, Long> {

  Optional<Topic> findByParentIdAndName(Long parentId, String name);

  boolean existsByParentId(Long parentId);

  /** IDs of the given topics and all their descendants; unknown IDs are ignored. */
  @Query(
      value =
          """
          WITH RECURSIVE subtree AS (
              SELECT id FROM topic WHERE id IN (:ids)
              UNION
              SELECT t.id FROM topic t JOIN subtree s ON t.parent_id = s.id
          )
          SELECT id FROM subtree
          """,
      nativeQuery = true)
  List<Long> findSubtreeIds(@Param("ids") Collection<Long> ids);
}
