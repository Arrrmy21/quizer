package com.quizer.backend.topic;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, Long> {

  Optional<Topic> findByParentIdAndName(Long parentId, String name);

  boolean existsByParentId(Long parentId);
}
